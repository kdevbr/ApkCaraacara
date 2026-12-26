package com.example

import com.example.game.RoundAssignmentEngine
import com.example.model.BoardCard
import com.example.model.GameProtocol
import com.example.model.PlayerInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoundAssignmentEngineTest {

    private val threePlayers = listOf(
        PlayerInfo(id = "p1", name = "Lucas", isHost = true, colorIndex = 0),
        PlayerInfo(id = "p2", name = "Ana", isHost = false, colorIndex = 1),
        PlayerInfo(id = "p3", name = "Pedro", isHost = false, colorIndex = 2),
    )

    @Test
    fun generateRingAssignments_threePlayers_formsValidDerangementCycle() {
        val assignments = RoundAssignmentEngine.generateRingAssignments(
            players = threePlayers,
            random = Random(42),
        )

        assertEquals(3, assignments.size)
        threePlayers.forEach { player ->
            val target = assignments[player.id]
            assertNotEquals("Player must never write for themselves", player.id, target)
        }
        assertEquals(threePlayers.map { it.id }.toSet(), assignments.values.toSet())
    }

    @Test
    fun buildPersonalizedBoard_hidesOnlyViewerOwnIdentityUntilRevealed() {
        val writerToTarget = mapOf("p1" to "p2", "p2" to "p3", "p3" to "p1")
        val targetToWord = mapOf("p1" to "Chaves", "p2" to "Neymar", "p3" to "Abacaxi")

        val boardForP1 = RoundAssignmentEngine.buildPersonalizedBoard(
            viewerId = "p1",
            players = threePlayers,
            writerToTarget = writerToTarget,
            targetToWord = targetToWord,
            revealedPlayerIds = emptySet(),
        )

        val p1Card = boardForP1.first { it.playerId == "p1" }
        val p2Card = boardForP1.first { it.playerId == "p2" }
        val p3Card = boardForP1.first { it.playerId == "p3" }

        assertTrue(p1Card.isSelf)
        assertNull("Viewer's own identity must be hidden", p1Card.identity)
        assertEquals("Neymar", p2Card.identity)
        assertTrue(p2Card.writtenByMe)
        assertEquals("Abacaxi", p3Card.identity)

        val boardAfterReveal = RoundAssignmentEngine.buildPersonalizedBoard(
            viewerId = "p1",
            players = threePlayers,
            writerToTarget = writerToTarget,
            targetToWord = targetToWord,
            revealedPlayerIds = setOf("p1"),
        )
        assertEquals("Chaves", boardAfterReveal.first { it.playerId == "p1" }.identity)
    }

    @Test
    fun protocolRoundTrip_preservesNullSelfIdentityAndCards() {
        val original = GameProtocol.Message.RoundActive(
            roundNumber = 2,
            cards = listOf(
                BoardCard("p1", "Lucas", 0, null, isSelf = true, hasRevealed = false, writtenByMe = false),
                BoardCard("p2", "Ana", 1, "Faustão", isSelf = false, hasRevealed = false, writtenByMe = true),
            ),
        )

        val encoded = GameProtocol.encode(original)
        val decoded = GameProtocol.decode(encoded)
        assertEquals(original, decoded)
    }
}
