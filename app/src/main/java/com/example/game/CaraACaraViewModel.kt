package com.example.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.bluetooth.BluetoothGameTransport
import com.example.bluetooth.BluetoothPermissions
import com.example.model.AppScreen
import com.example.model.BluetoothDeviceItem
import com.example.model.GameProtocol
import com.example.model.GameUiState
import com.example.model.PlayerInfo
import com.example.model.WritingProgressItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CaraACaraViewModel(
    application: Application,
) : AndroidViewModel(application) {

    private val transport = BluetoothGameTransport(application.applicationContext)

    private val _uiState = MutableStateFlow(
        GameUiState(
            bluetoothStatus = BluetoothPermissions.readStatus(application.applicationContext),
        ),
    )
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    // Authoritative Host-side state (accessed only on Main dispatcher via viewModelScope)
    private var hostPhase: HostPhase = HostPhase.Idle
    private val hostPlayers = mutableListOf<PlayerInfo>()
    private var hostRoundNumber: Int = 0
    private var hostColorCounter: Int = 0
    private var writerToTarget: Map<String, String> = emptyMap()
    private val submittedWordsByWriter = mutableMapOf<String, String>()
    private val targetToWord = mutableMapOf<String, String>()
    private val revealedPlayerIds = mutableSetOf<String>()

    private enum class HostPhase {
        Idle,
        Lobby,
        Writing,
        Playing,
    }

    private companion object {
        const val HOST_PLAYER_ID = "host"
    }

    fun refreshBluetoothStatus() {
        val status = BluetoothPermissions.readStatus(getApplication())
        _uiState.update { it.copy(bluetoothStatus = status) }
    }

    fun updatePlayerName(name: String) {
        val trimmed = name.take(22)
        _uiState.update { it.copy(playerName = trimmed, errorMessage = null) }
    }

    fun updateWordDraft(word: String) {
        val cleaned = word.replace("\n", " ").take(48)
        _uiState.update { it.copy(wordDraft = cleaned, errorMessage = null) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    fun startHostingRoom() {
        val app = getApplication<Application>()
        refreshBluetoothStatus()
        val state = _uiState.value
        val name = state.playerName.trim()

        if (name.isEmpty()) {
            _uiState.update { it.copy(errorMessage = app.getString(R.string.error_enter_name)) }
            return
        }
        if (!state.bluetoothStatus.isSupported) {
            _uiState.update { it.copy(errorMessage = app.getString(R.string.bt_unavailable_body)) }
            return
        }
        if (!state.bluetoothStatus.hasPermissions) {
            _uiState.update { it.copy(errorMessage = app.getString(R.string.bt_permission_body)) }
            return
        }
        if (!state.bluetoothStatus.isEnabled) {
            _uiState.update { it.copy(errorMessage = app.getString(R.string.bt_disabled_body)) }
            return
        }

        resetHostState()
        hostPhase = HostPhase.Lobby
        hostColorCounter = 1
        val hostInfo = PlayerInfo(
            id = HOST_PLAYER_ID,
            name = name,
            isHost = true,
            colorIndex = 0,
        )
        hostPlayers.add(hostInfo)

        _uiState.update {
            it.copy(
                screen = AppScreen.Lobby,
                isHost = true,
                selfPlayerId = HOST_PLAYER_ID,
                hostName = name,
                players = hostPlayers.toList(),
                roundNumber = 0,
                boardCards = emptyList(),
                writingProgress = emptyList(),
                errorMessage = null,
                infoMessage = null,
            )
        }

        transport.startHostServer(
            onClientConnected = { _ ->
                // Client sends Join message right after socket connects
            },
            onClientMessage = { clientId, message ->
                viewModelScope.launch {
                    handleHostIncomingMessage(clientId, message)
                }
            },
            onClientDisconnected = { clientId ->
                viewModelScope.launch {
                    handleHostClientDisconnected(clientId)
                }
            },
            onServerError = {
                viewModelScope.launch {
                    resetHostState()
                    _uiState.update {
                        it.copy(
                            screen = AppScreen.Home,
                            isHost = false,
                            players = emptyList(),
                            errorMessage = app.getString(R.string.error_start_server),
                        )
                    }
                }
            },
        )
    }

    fun openJoinScreen() {
        val app = getApplication<Application>()
        refreshBluetoothStatus()
        val state = _uiState.value
        val name = state.playerName.trim()

        if (name.isEmpty()) {
            _uiState.update { it.copy(errorMessage = app.getString(R.string.error_enter_name)) }
            return
        }
        if (!state.bluetoothStatus.isSupported) {
            _uiState.update { it.copy(errorMessage = app.getString(R.string.bt_unavailable_body)) }
            return
        }
        if (!state.bluetoothStatus.hasPermissions) {
            _uiState.update { it.copy(errorMessage = app.getString(R.string.bt_permission_body)) }
            return
        }
        if (!state.bluetoothStatus.isEnabled) {
            _uiState.update { it.copy(errorMessage = app.getString(R.string.bt_disabled_body)) }
            return
        }

        val unnamed = app.getString(R.string.device_unnamed)
        val paired = transport.getPairedDevices(unnamed)
        _uiState.update {
            it.copy(
                screen = AppScreen.JoinDiscovery,
                isHost = false,
                pairedDevices = paired,
                nearbyDevices = emptyList(),
                connectingDeviceName = null,
                errorMessage = null,
                infoMessage = null,
            )
        }
        startBluetoothScan()
    }

    fun startBluetoothScan() {
        val app = getApplication<Application>()
        val unnamed = app.getString(R.string.device_unnamed)
        val paired = transport.getPairedDevices(unnamed)
        _uiState.update {
            it.copy(
                pairedDevices = paired,
                nearbyDevices = emptyList(),
                isScanning = true,
                errorMessage = null,
            )
        }

        val started = transport.startDiscovery(
            unnamedFallback = unnamed,
            onDeviceFound = { device ->
                viewModelScope.launch {
                    _uiState.update { current ->
                        val updatedNearby = (current.nearbyDevices.filterNot { it.address == device.address } + device)
                            .sortedBy { it.name.lowercase() }
                        current.copy(nearbyDevices = updatedNearby)
                    }
                }
            },
            onDiscoveryFinished = {
                viewModelScope.launch {
                    _uiState.update { it.copy(isScanning = false) }
                }
            },
        )
        if (!started) {
            _uiState.update { it.copy(isScanning = false) }
        }
    }

    fun stopBluetoothScan() {
        transport.stopDiscovery()
        _uiState.update { it.copy(isScanning = false) }
    }

    fun connectToDevice(device: BluetoothDeviceItem) {
        val app = getApplication<Application>()
        val myName = _uiState.value.playerName.trim()
        stopBluetoothScan()

        _uiState.update {
            it.copy(
                connectingDeviceName = device.name,
                errorMessage = null,
            )
        }

        transport.connectToHost(
            deviceAddress = device.address,
            onConnected = {
                transport.sendToHost(GameProtocol.Message.Join(myName))
            },
            onHostMessage = { message ->
                viewModelScope.launch {
                    handleGuestIncomingMessage(message)
                }
            },
            onDisconnected = {
                viewModelScope.launch {
                    val currentScreen = _uiState.value.screen
                    if (currentScreen != AppScreen.Home && currentScreen != AppScreen.JoinDiscovery) {
                        _uiState.update {
                            it.copy(
                                screen = AppScreen.Home,
                                players = emptyList(),
                                boardCards = emptyList(),
                                connectingDeviceName = null,
                                errorMessage = it.errorMessage ?: app.getString(R.string.error_connection_lost),
                            )
                        }
                    } else {
                        _uiState.update { it.copy(connectingDeviceName = null) }
                    }
                }
            },
            onConnectError = {
                viewModelScope.launch {
                    _uiState.update {
                        it.copy(
                            connectingDeviceName = null,
                            errorMessage = app.getString(R.string.error_could_not_connect),
                        )
                    }
                }
            },
        )
    }

    fun startRoundAsHost() {
        if (!_uiState.value.isHost || hostPlayers.size < 2) return

        hostRoundNumber += 1
        hostPhase = HostPhase.Writing
        submittedWordsByWriter.clear()
        targetToWord.clear()
        revealedPlayerIds.clear()

        writerToTarget = RoundAssignmentEngine.generateRingAssignments(
            players = hostPlayers,
            previousAssignments = writerToTarget,
        )

        val progress = buildWritingProgress()

        // Update host's own UI
        val hostTargetId = writerToTarget[HOST_PLAYER_ID].orEmpty()
        val hostTarget = hostPlayers.firstOrNull { it.id == hostTargetId }

        _uiState.update {
            it.copy(
                screen = AppScreen.Writing,
                roundNumber = hostRoundNumber,
                targetPlayerId = hostTargetId,
                targetPlayerName = hostTarget?.name.orEmpty(),
                targetColorIndex = hostTarget?.colorIndex ?: 0,
                wordDraft = "",
                hasSubmittedWord = false,
                writingProgress = progress,
                boardCards = emptyList(),
                errorMessage = null,
                infoMessage = null,
            )
        }

        // Send tailored target to each connected guest
        hostPlayers.filterNot { it.isHost }.forEach { guest ->
            val targetId = writerToTarget[guest.id].orEmpty()
            val target = hostPlayers.firstOrNull { it.id == targetId }
            transport.sendToClient(
                clientId = guest.id,
                message = GameProtocol.Message.StartWriting(
                    roundNumber = hostRoundNumber,
                    targetPlayerId = targetId,
                    targetPlayerName = target?.name.orEmpty(),
                    targetColorIndex = target?.colorIndex ?: 0,
                    progress = progress,
                ),
            )
        }
    }

    fun submitWrittenWord() {
        val word = _uiState.value.wordDraft.trim()
        if (word.isEmpty() || _uiState.value.hasSubmittedWord) return

        _uiState.update {
            it.copy(
                hasSubmittedWord = true,
                errorMessage = null,
            )
        }

        if (_uiState.value.isHost) {
            recordWordSubmission(HOST_PLAYER_ID, word)
        } else {
            transport.sendToHost(GameProtocol.Message.SubmitWord(word))
        }
    }

    fun revealMyIdentity() {
        val state = _uiState.value
        if (state.screen != AppScreen.Playing) return
        if (state.selfCard?.hasRevealed == true) return

        if (state.isHost) {
            revealedPlayerIds.add(HOST_PLAYER_ID)
            broadcastPersonalizedBoards()
        } else {
            transport.sendToHost(GameProtocol.Message.RevealSelf)
        }
    }

    fun returnToLobbyAsHost() {
        if (!_uiState.value.isHost) return
        hostPhase = HostPhase.Lobby
        submittedWordsByWriter.clear()
        targetToWord.clear()
        revealedPlayerIds.clear()

        val playersSnapshot = hostPlayers.toList()
        _uiState.update {
            it.copy(
                screen = AppScreen.Lobby,
                players = playersSnapshot,
                boardCards = emptyList(),
                writingProgress = emptyList(),
                wordDraft = "",
                hasSubmittedWord = false,
                errorMessage = null,
            )
        }
        transport.broadcastToClients(GameProtocol.Message.ReturnToLobby(playersSnapshot))
    }

    fun navigateBackToHome() {
        stopBluetoothScan()
        val wasHost = _uiState.value.isHost
        if (wasHost) {
            resetHostState()
            viewModelScope.launch {
                transport.broadcastHostClosedAndClose()
            }
        } else {
            transport.closeConnections()
        }

        _uiState.update {
            it.copy(
                screen = AppScreen.Home,
                isHost = false,
                selfPlayerId = "",
                hostName = "",
                players = emptyList(),
                connectingDeviceName = null,
                isScanning = false,
                roundNumber = 0,
                targetPlayerId = "",
                targetPlayerName = "",
                wordDraft = "",
                hasSubmittedWord = false,
                writingProgress = emptyList(),
                boardCards = emptyList(),
                errorMessage = null,
                infoMessage = null,
            )
        }
        refreshBluetoothStatus()
    }

    private fun handleHostIncomingMessage(clientId: String, message: GameProtocol.Message) {
        val app = getApplication<Application>()
        when (message) {
            is GameProtocol.Message.Join -> {
                if (hostPhase != HostPhase.Lobby) {
                    transport.sendToClient(
                        clientId,
                        GameProtocol.Message.Error(app.getString(R.string.error_room_in_game)),
                    )
                    return
                }
                val cleanName = message.playerName.trim().ifEmpty { "Jogador" }.take(22)
                val existing = hostPlayers.firstOrNull { it.id == clientId }
                if (existing == null) {
                    val newPlayer = PlayerInfo(
                        id = clientId,
                        name = cleanName,
                        isHost = false,
                        colorIndex = hostColorCounter++,
                    )
                    hostPlayers.add(newPlayer)
                    val hostName = _uiState.value.hostName
                    transport.sendToClient(
                        clientId,
                        GameProtocol.Message.Welcome(
                            yourPlayerId = clientId,
                            hostName = hostName,
                        ),
                    )
                    val snapshot = hostPlayers.toList()
                    _uiState.update {
                        it.copy(
                            players = snapshot,
                            infoMessage = app.getString(R.string.info_player_joined, cleanName),
                        )
                    }
                    transport.broadcastToClients(GameProtocol.Message.LobbyUpdate(snapshot))
                }
            }
            is GameProtocol.Message.SubmitWord -> {
                if (hostPhase == HostPhase.Writing) {
                    val word = message.word.trim().take(48)
                    if (word.isNotEmpty()) {
                        recordWordSubmission(clientId, word)
                    }
                }
            }
            GameProtocol.Message.RevealSelf -> {
                if (hostPhase == HostPhase.Playing) {
                    revealedPlayerIds.add(clientId)
                    broadcastPersonalizedBoards()
                }
            }
            else -> Unit
        }
    }

    private fun recordWordSubmission(writerId: String, word: String) {
        val targetId = writerToTarget[writerId] ?: return
        submittedWordsByWriter[writerId] = word
        targetToWord[targetId] = word

        val progress = buildWritingProgress()
        val allSubmitted = hostPlayers.all { it.id in submittedWordsByWriter }

        if (allSubmitted) {
            hostPhase = HostPhase.Playing
            broadcastPersonalizedBoards()
        } else {
            _uiState.update { it.copy(writingProgress = progress) }
            transport.broadcastToClients(GameProtocol.Message.WritingProgress(progress))
        }
    }

    private fun broadcastPersonalizedBoards() {
        val playersSnapshot = hostPlayers.toList()

        // Host's own board (host's identity is hidden unless host tapped Reveal)
        val hostBoard = RoundAssignmentEngine.buildPersonalizedBoard(
            viewerId = HOST_PLAYER_ID,
            players = playersSnapshot,
            writerToTarget = writerToTarget,
            targetToWord = targetToWord,
            revealedPlayerIds = revealedPlayerIds,
        )
        _uiState.update {
            it.copy(
                screen = AppScreen.Playing,
                players = playersSnapshot,
                boardCards = hostBoard,
                errorMessage = null,
            )
        }

        // Tailored board for each guest (each guest's own identity is redacted unless revealed)
        playersSnapshot.filterNot { it.isHost }.forEach { guest ->
            val guestBoard = RoundAssignmentEngine.buildPersonalizedBoard(
                viewerId = guest.id,
                players = playersSnapshot,
                writerToTarget = writerToTarget,
                targetToWord = targetToWord,
                revealedPlayerIds = revealedPlayerIds,
            )
            transport.sendToClient(
                clientId = guest.id,
                message = GameProtocol.Message.RoundActive(
                    roundNumber = hostRoundNumber,
                    cards = guestBoard,
                ),
            )
        }
    }

    private fun handleHostClientDisconnected(clientId: String) {
        val app = getApplication<Application>()
        val removed = hostPlayers.firstOrNull { it.id == clientId } ?: return
        hostPlayers.removeAll { it.id == clientId }
        val leaveNotice = app.getString(R.string.info_player_left, removed.name)

        when (hostPhase) {
            HostPhase.Lobby -> {
                val snapshot = hostPlayers.toList()
                _uiState.update { it.copy(players = snapshot, infoMessage = leaveNotice) }
                transport.broadcastToClients(GameProtocol.Message.LobbyUpdate(snapshot))
                transport.broadcastToClients(GameProtocol.Message.RoomNotice(leaveNotice))
            }
            HostPhase.Writing -> {
                // Return to lobby so nobody gets stuck waiting for a disconnected player's word
                hostPhase = HostPhase.Lobby
                submittedWordsByWriter.clear()
                targetToWord.clear()
                revealedPlayerIds.clear()
                val snapshot = hostPlayers.toList()
                _uiState.update {
                    it.copy(
                        screen = AppScreen.Lobby,
                        players = snapshot,
                        writingProgress = emptyList(),
                        wordDraft = "",
                        hasSubmittedWord = false,
                        infoMessage = leaveNotice,
                    )
                }
                transport.broadcastToClients(GameProtocol.Message.ReturnToLobby(snapshot))
                transport.broadcastToClients(GameProtocol.Message.RoomNotice(leaveNotice))
            }
            HostPhase.Playing -> {
                if (hostPlayers.size < 2) {
                    hostPhase = HostPhase.Lobby
                    val snapshot = hostPlayers.toList()
                    _uiState.update {
                        it.copy(
                            screen = AppScreen.Lobby,
                            players = snapshot,
                            boardCards = emptyList(),
                            infoMessage = leaveNotice,
                        )
                    }
                    transport.broadcastToClients(GameProtocol.Message.ReturnToLobby(snapshot))
                    transport.broadcastToClients(GameProtocol.Message.RoomNotice(leaveNotice))
                } else {
                    _uiState.update { it.copy(infoMessage = leaveNotice) }
                    transport.broadcastToClients(GameProtocol.Message.RoomNotice(leaveNotice))
                    broadcastPersonalizedBoards()
                }
            }
            HostPhase.Idle -> Unit
        }
    }

    private fun handleGuestIncomingMessage(message: GameProtocol.Message) {
        val app = getApplication<Application>()
        when (message) {
            is GameProtocol.Message.Welcome -> {
                _uiState.update {
                    it.copy(
                        screen = AppScreen.Lobby,
                        selfPlayerId = message.yourPlayerId,
                        hostName = message.hostName,
                        connectingDeviceName = null,
                        errorMessage = null,
                    )
                }
            }
            is GameProtocol.Message.LobbyUpdate -> {
                _uiState.update {
                    it.copy(
                        players = message.players,
                        connectingDeviceName = null,
                    )
                }
            }
            is GameProtocol.Message.StartWriting -> {
                _uiState.update {
                    it.copy(
                        screen = AppScreen.Writing,
                        roundNumber = message.roundNumber,
                        targetPlayerId = message.targetPlayerId,
                        targetPlayerName = message.targetPlayerName,
                        targetColorIndex = message.targetColorIndex,
                        wordDraft = "",
                        hasSubmittedWord = false,
                        writingProgress = message.progress,
                        boardCards = emptyList(),
                        errorMessage = null,
                    )
                }
            }
            is GameProtocol.Message.WritingProgress -> {
                _uiState.update { it.copy(writingProgress = message.progress) }
            }
            is GameProtocol.Message.RoundActive -> {
                _uiState.update {
                    it.copy(
                        screen = AppScreen.Playing,
                        roundNumber = message.roundNumber,
                        boardCards = message.cards,
                        errorMessage = null,
                    )
                }
            }
            is GameProtocol.Message.ReturnToLobby -> {
                _uiState.update {
                    it.copy(
                        screen = AppScreen.Lobby,
                        players = message.players,
                        boardCards = emptyList(),
                        writingProgress = emptyList(),
                        wordDraft = "",
                        hasSubmittedWord = false,
                    )
                }
            }
            is GameProtocol.Message.RoomNotice -> {
                _uiState.update { it.copy(infoMessage = message.message) }
            }
            is GameProtocol.Message.Error -> {
                transport.closeConnections()
                _uiState.update {
                    it.copy(
                        screen = AppScreen.JoinDiscovery,
                        connectingDeviceName = null,
                        errorMessage = message.reason,
                    )
                }
            }
            GameProtocol.Message.HostClosed -> {
                transport.closeConnections()
                _uiState.update {
                    it.copy(
                        screen = AppScreen.Home,
                        players = emptyList(),
                        boardCards = emptyList(),
                        connectingDeviceName = null,
                        errorMessage = app.getString(R.string.error_host_closed),
                    )
                }
            }
            else -> Unit
        }
    }

    private fun buildWritingProgress(): List<WritingProgressItem> {
        return hostPlayers.map { player ->
            WritingProgressItem(
                playerId = player.id,
                playerName = player.name,
                colorIndex = player.colorIndex,
                isReady = player.id in submittedWordsByWriter,
            )
        }
    }

    private fun resetHostState() {
        hostPhase = HostPhase.Idle
        hostPlayers.clear()
        hostRoundNumber = 0
        hostColorCounter = 0
        writerToTarget = emptyMap()
        submittedWordsByWriter.clear()
        targetToWord.clear()
        revealedPlayerIds.clear()
    }

    override fun onCleared() {
        super.onCleared()
        transport.dispose()
    }
}
