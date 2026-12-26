package com.example.model

data class PlayerInfo(
    val id: String,
    val name: String,
    val isHost: Boolean,
    val colorIndex: Int,
)

data class BluetoothDeviceItem(
    val name: String,
    val address: String,
    val isPaired: Boolean,
)

data class WritingProgressItem(
    val playerId: String,
    val playerName: String,
    val colorIndex: Int,
    val isReady: Boolean,
)

data class BoardCard(
    val playerId: String,
    val playerName: String,
    val colorIndex: Int,
    val identity: String?,
    val isSelf: Boolean,
    val hasRevealed: Boolean,
    val writtenByMe: Boolean,
)

enum class AppScreen {
    Home,
    JoinDiscovery,
    Lobby,
    Writing,
    Playing,
}

data class BluetoothStatus(
    val isSupported: Boolean = true,
    val isEnabled: Boolean = false,
    val hasPermissions: Boolean = false,
)

data class GameUiState(
    val screen: AppScreen = AppScreen.Home,
    val playerName: String = "",
    val bluetoothStatus: BluetoothStatus = BluetoothStatus(),
    val isHost: Boolean = false,
    val selfPlayerId: String = "",
    val hostName: String = "",
    val players: List<PlayerInfo> = emptyList(),
    // Discovery & connection
    val pairedDevices: List<BluetoothDeviceItem> = emptyList(),
    val nearbyDevices: List<BluetoothDeviceItem> = emptyList(),
    val isScanning: Boolean = false,
    val connectingDeviceName: String? = null,
    // Round & writing phase
    val roundNumber: Int = 0,
    val targetPlayerId: String = "",
    val targetPlayerName: String = "",
    val targetColorIndex: Int = 0,
    val wordDraft: String = "",
    val hasSubmittedWord: Boolean = false,
    val writingProgress: List<WritingProgressItem> = emptyList(),
    // Playing phase
    val boardCards: List<BoardCard> = emptyList(),
    // Transient feedback
    val errorMessage: String? = null,
    val infoMessage: String? = null,
) {
    val selfCard: BoardCard?
        get() = boardCards.firstOrNull { it.isSelf }

    val otherCards: List<BoardCard>
        get() = boardCards.filter { !it.isSelf }

    val readyCount: Int
        get() = writingProgress.count { it.isReady }
}
