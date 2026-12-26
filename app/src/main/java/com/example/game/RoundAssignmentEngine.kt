package com.example.game

import com.example.model.BoardCard
import com.example.model.PlayerInfo
import kotlin.random.Random

/**
 * Core rules engine for Cara a Cara:
 * 1. Forms a random cyclic assignment (derangement) so every player writes for another player,
 *    never for themselves, and every player receives exactly one secret identity.
 * 2. Builds a strictly redacted per-viewer board so each player sees all other identities
 *    while their own remains hidden until they explicitly choose to reveal it.
 */
object RoundAssignmentEngine {

    /**
     * Generates a cyclic ring assignment: writerId -> targetId.
     * Example for 3 players [A, B, C]: A -> B, B -> C, C -> A.
     */
    fun generateRingAssignments(
        players: List<PlayerInfo>,
        previousAssignments: Map<String, String> = emptyMap(),
        random: Random = Random.Default,
    ): Map<String, String> {
        require(players.size >= 2) { "São necessários pelo menos 2 jogadores." }

        var bestCandidate: Map<String, String> = emptyMap()
        val maxAttempts = if (players.size >= 3 && previousAssignments.isNotEmpty()) 12 else 1

        repeat(maxAttempts) {
            val ring = players.shuffled(random)
            val candidate = buildMap(ring.size) {
                for (i in ring.indices) {
                    val writer = ring[i]
                    val target = ring[(i + 1) % ring.size]
                    put(writer.id, target.id)
                }
            }
            bestCandidate = candidate
            val hasRepeat = candidate.any { (writerId, targetId) ->
                previousAssignments[writerId] == targetId
            }
            if (!hasRepeat) {
                return candidate
            }
        }
        return bestCandidate
    }

    /**
     * Constructs the board visible to [viewerId].
     * Enforces secrecy at the data level: [viewerId]'s own identity is always null
     * unless [viewerId] is in [revealedPlayerIds].
     */
    fun buildPersonalizedBoard(
        viewerId: String,
        players: List<PlayerInfo>,
        writerToTarget: Map<String, String>,
        targetToWord: Map<String, String>,
        revealedPlayerIds: Set<String>,
    ): List<BoardCard> {
        val viewerTargetId = writerToTarget[viewerId]
        return players.map { player ->
            val isSelf = player.id == viewerId
            val hasRevealed = player.id in revealedPlayerIds
            val visibleIdentity = if (isSelf && !hasRevealed) {
                null
            } else {
                targetToWord[player.id]
            }
            BoardCard(
                playerId = player.id,
                playerName = player.name,
                colorIndex = player.colorIndex,
                identity = visibleIdentity,
                isSelf = isSelf,
                hasRevealed = hasRevealed,
                writtenByMe = player.id == viewerTargetId,
            )
        }
    }
}
