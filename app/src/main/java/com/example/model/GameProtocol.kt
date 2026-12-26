package com.example.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object GameProtocol {
    const val SERVICE_NAME: String = "CaraACaraGame"
    val APP_UUID: UUID = UUID.fromString("8a9f2d40-7c3b-4e1a-9b5f-3d2e1a0c4b6e")

    private const val TYPE_JOIN = "JOIN"
    private const val TYPE_SUBMIT_WORD = "SUBMIT_WORD"
    private const val TYPE_REVEAL_SELF = "REVEAL_SELF"
    private const val TYPE_WELCOME = "WELCOME"
    private const val TYPE_LOBBY_UPDATE = "LOBBY_UPDATE"
    private const val TYPE_START_WRITING = "START_WRITING"
    private const val TYPE_WRITING_PROGRESS = "WRITING_PROGRESS"
    private const val TYPE_ROUND_ACTIVE = "ROUND_ACTIVE"
    private const val TYPE_RETURN_TO_LOBBY = "RETURN_TO_LOBBY"
    private const val TYPE_ROOM_NOTICE = "ROOM_NOTICE"
    private const val TYPE_ERROR = "ERROR"
    private const val TYPE_HOST_CLOSED = "HOST_CLOSED"

    sealed interface Message {
        data class Join(val playerName: String) : Message
        data class SubmitWord(val word: String) : Message
        data object RevealSelf : Message

        data class Welcome(val yourPlayerId: String, val hostName: String) : Message
        data class LobbyUpdate(val players: List<PlayerInfo>) : Message
        data class StartWriting(
            val roundNumber: Int,
            val targetPlayerId: String,
            val targetPlayerName: String,
            val targetColorIndex: Int,
            val progress: List<WritingProgressItem>,
        ) : Message
        data class WritingProgress(val progress: List<WritingProgressItem>) : Message
        data class RoundActive(
            val roundNumber: Int,
            val cards: List<BoardCard>,
        ) : Message
        data class ReturnToLobby(val players: List<PlayerInfo>) : Message
        data class RoomNotice(val message: String) : Message
        data class Error(val reason: String) : Message
        data object HostClosed : Message
    }

    fun encode(message: Message): String {
        val json = JSONObject()
        when (message) {
            is Message.Join -> {
                json.put("type", TYPE_JOIN)
                json.put("playerName", message.playerName)
            }
            is Message.SubmitWord -> {
                json.put("type", TYPE_SUBMIT_WORD)
                json.put("word", message.word)
            }
            Message.RevealSelf -> {
                json.put("type", TYPE_REVEAL_SELF)
            }
            is Message.Welcome -> {
                json.put("type", TYPE_WELCOME)
                json.put("yourPlayerId", message.yourPlayerId)
                json.put("hostName", message.hostName)
            }
            is Message.LobbyUpdate -> {
                json.put("type", TYPE_LOBBY_UPDATE)
                json.put("players", encodePlayers(message.players))
            }
            is Message.StartWriting -> {
                json.put("type", TYPE_START_WRITING)
                json.put("roundNumber", message.roundNumber)
                json.put("targetPlayerId", message.targetPlayerId)
                json.put("targetPlayerName", message.targetPlayerName)
                json.put("targetColorIndex", message.targetColorIndex)
                json.put("progress", encodeProgress(message.progress))
            }
            is Message.WritingProgress -> {
                json.put("type", TYPE_WRITING_PROGRESS)
                json.put("progress", encodeProgress(message.progress))
            }
            is Message.RoundActive -> {
                json.put("type", TYPE_ROUND_ACTIVE)
                json.put("roundNumber", message.roundNumber)
                json.put("cards", encodeCards(message.cards))
            }
            is Message.ReturnToLobby -> {
                json.put("type", TYPE_RETURN_TO_LOBBY)
                json.put("players", encodePlayers(message.players))
            }
            is Message.RoomNotice -> {
                json.put("type", TYPE_ROOM_NOTICE)
                json.put("message", message.message)
            }
            is Message.Error -> {
                json.put("type", TYPE_ERROR)
                json.put("reason", message.reason)
            }
            Message.HostClosed -> {
                json.put("type", TYPE_HOST_CLOSED)
            }
        }
        return json.toString()
    }

    fun decode(raw: String): Message? {
        return try {
            val json = JSONObject(raw)
            when (json.optString("type")) {
                TYPE_JOIN -> Message.Join(json.getString("playerName"))
                TYPE_SUBMIT_WORD -> Message.SubmitWord(json.getString("word"))
                TYPE_REVEAL_SELF -> Message.RevealSelf
                TYPE_WELCOME -> Message.Welcome(
                    yourPlayerId = json.getString("yourPlayerId"),
                    hostName = json.getString("hostName"),
                )
                TYPE_LOBBY_UPDATE -> Message.LobbyUpdate(
                    players = decodePlayers(json.getJSONArray("players")),
                )
                TYPE_START_WRITING -> Message.StartWriting(
                    roundNumber = json.getInt("roundNumber"),
                    targetPlayerId = json.getString("targetPlayerId"),
                    targetPlayerName = json.getString("targetPlayerName"),
                    targetColorIndex = json.getInt("targetColorIndex"),
                    progress = decodeProgress(json.getJSONArray("progress")),
                )
                TYPE_WRITING_PROGRESS -> Message.WritingProgress(
                    progress = decodeProgress(json.getJSONArray("progress")),
                )
                TYPE_ROUND_ACTIVE -> Message.RoundActive(
                    roundNumber = json.getInt("roundNumber"),
                    cards = decodeCards(json.getJSONArray("cards")),
                )
                TYPE_RETURN_TO_LOBBY -> Message.ReturnToLobby(
                    players = decodePlayers(json.getJSONArray("players")),
                )
                TYPE_ROOM_NOTICE -> Message.RoomNotice(json.getString("message"))
                TYPE_ERROR -> Message.Error(json.getString("reason"))
                TYPE_HOST_CLOSED -> Message.HostClosed
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun encodePlayers(players: List<PlayerInfo>): JSONArray {
        val array = JSONArray()
        players.forEach { p ->
            array.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("isHost", p.isHost)
                    put("colorIndex", p.colorIndex)
                },
            )
        }
        return array
    }

    private fun decodePlayers(array: JSONArray): List<PlayerInfo> {
        return buildList(array.length()) {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                add(
                    PlayerInfo(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        isHost = obj.getBoolean("isHost"),
                        colorIndex = obj.getInt("colorIndex"),
                    ),
                )
            }
        }
    }

    private fun encodeProgress(items: List<WritingProgressItem>): JSONArray {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("playerId", item.playerId)
                    put("playerName", item.playerName)
                    put("colorIndex", item.colorIndex)
                    put("isReady", item.isReady)
                },
            )
        }
        return array
    }

    private fun decodeProgress(array: JSONArray): List<WritingProgressItem> {
        return buildList(array.length()) {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                add(
                    WritingProgressItem(
                        playerId = obj.getString("playerId"),
                        playerName = obj.getString("playerName"),
                        colorIndex = obj.getInt("colorIndex"),
                        isReady = obj.getBoolean("isReady"),
                    ),
                )
            }
        }
    }

    private fun encodeCards(cards: List<BoardCard>): JSONArray {
        val array = JSONArray()
        cards.forEach { card ->
            array.put(
                JSONObject().apply {
                    put("playerId", card.playerId)
                    put("playerName", card.playerName)
                    put("colorIndex", card.colorIndex)
                    if (card.identity != null) {
                        put("identity", card.identity)
                    } else {
                        put("identity", JSONObject.NULL)
                    }
                    put("isSelf", card.isSelf)
                    put("hasRevealed", card.hasRevealed)
                    put("writtenByMe", card.writtenByMe)
                },
            )
        }
        return array
    }

    private fun decodeCards(array: JSONArray): List<BoardCard> {
        return buildList(array.length()) {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val identity = if (obj.isNull("identity")) null else obj.optString("identity")
                add(
                    BoardCard(
                        playerId = obj.getString("playerId"),
                        playerName = obj.getString("playerName"),
                        colorIndex = obj.getInt("colorIndex"),
                        identity = identity,
                        isSelf = obj.getBoolean("isSelf"),
                        hasRevealed = obj.getBoolean("hasRevealed"),
                        writtenByMe = obj.getBoolean("writtenByMe"),
                    ),
                )
            }
        }
    }
}
