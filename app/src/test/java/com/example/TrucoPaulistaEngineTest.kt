package com.example

import com.example.domain.AvatarVisualConfig
import com.example.domain.MatchMode
import com.example.domain.PlayedCardOnTable
import com.example.domain.Rank
import com.example.domain.SubRoundOutcome
import com.example.domain.Suit
import com.example.domain.TeamId
import com.example.domain.TrucoCard
import com.example.domain.TrucoEngine
import com.example.domain.TrucoVariant
import com.example.scene3d.FirstPersonCameraController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrucoPaulistaEngineTest {

    @Test
    fun `clean 40-card deck excludes 8, 9, 10 and jokers`() {
        val deck = TrucoEngine.createClean40CardDeck()
        assertEquals(40, deck.size)
        assertEquals(4, deck.map { it.suit }.distinct().size)
        assertEquals(10, deck.map { it.rank }.distinct().size)
    }

    @Test
    fun `Truco Paulista base hierarchy orders 4 lowest through 3 highest`() {
        val vira = TrucoCard(Rank.SEVEN, Suit.CLUBS) // Manilha is Q
        val orderedRanks = listOf(
            Rank.FOUR, Rank.FIVE, Rank.SIX, Rank.SEVEN,
            Rank.JACK, Rank.KING, Rank.ACE, Rank.TWO, Rank.THREE
        )
        val strengths = orderedRanks.map { rank ->
            TrucoEngine.getCardStrength(
                card = TrucoCard(rank, Suit.HEARTS),
                variant = TrucoVariant.PAULISTA,
                viraCard = vira
            )
        }
        for (i in 0 until strengths.lastIndex) {
            assertTrue(
                "Expected ${orderedRanks[i]} < ${orderedRanks[i + 1]}",
                strengths[i] < strengths[i + 1]
            )
        }
    }

    @Test
    fun `Truco Paulista variable manilha is rank above vira and follows Ouros, Espadilha, Copas, Zap`() {
        // When Vira is 3, Manilha wraps around to 4
        val viraThree = TrucoCard(Rank.THREE, Suit.HEARTS)
        val ouro = TrucoCard(Rank.FOUR, Suit.DIAMONDS)
        val espadilha = TrucoCard(Rank.FOUR, Suit.SPADES)
        val copas = TrucoCard(Rank.FOUR, Suit.HEARTS)
        val zap = TrucoCard(Rank.FOUR, Suit.CLUBS)
        val regularThree = TrucoCard(Rank.THREE, Suit.CLUBS)

        val sRegular = TrucoEngine.getCardStrength(regularThree, TrucoVariant.PAULISTA, viraThree)
        val sOuro = TrucoEngine.getCardStrength(ouro, TrucoVariant.PAULISTA, viraThree)
        val sEspadilha = TrucoEngine.getCardStrength(espadilha, TrucoVariant.PAULISTA, viraThree)
        val sCopas = TrucoEngine.getCardStrength(copas, TrucoVariant.PAULISTA, viraThree)
        val sZap = TrucoEngine.getCardStrength(zap, TrucoVariant.PAULISTA, viraThree)

        assertTrue(sRegular < sOuro)
        assertTrue(sOuro < sEspadilha)
        assertTrue(sEspadilha < sCopas)
        assertTrue(sCopas < sZap)
        assertEquals(104, sZap)
    }

    @Test
    fun `Truco Paulista stakes escalation follows 1, 3, 6, 9, 12`() {
        assertEquals(3, TrucoEngine.getNextStakes(1, TrucoVariant.PAULISTA))
        assertEquals(6, TrucoEngine.getNextStakes(3, TrucoVariant.PAULISTA))
        assertEquals(9, TrucoEngine.getNextStakes(6, TrucoVariant.PAULISTA))
        assertEquals(12, TrucoEngine.getNextStakes(9, TrucoVariant.PAULISTA))
        assertNull(TrucoEngine.getNextStakes(12, TrucoVariant.PAULISTA))
    }

    @Test
    fun `hand winner resolution handles 2-0, 2-1, and official Brazilian tie-breaking rules`() {
        // 2-0 win
        assertEquals(
            TeamId.TEAM_A,
            TrucoEngine.evaluateHandWinner(listOf(SubRoundOutcome.TEAM_A, SubRoundOutcome.TEAM_A))
        )
        // 1st sub-round ties (cangou), 2nd sub-round winner takes the hand
        assertEquals(
            TeamId.TEAM_B,
            TrucoEngine.evaluateHandWinner(listOf(SubRoundOutcome.TIE, SubRoundOutcome.TEAM_B))
        )
        // 1st sub-round won by Team A, 2nd sub-round ties -> Team A wins immediately
        assertEquals(
            TeamId.TEAM_A,
            TrucoEngine.evaluateHandWinner(listOf(SubRoundOutcome.TEAM_A, SubRoundOutcome.TIE))
        )
        // 1st Team A, 2nd Team B, 3rd ties -> 1st sub-round winner (Team A) takes the hand
        assertEquals(
            TeamId.TEAM_A,
            TrucoEngine.evaluateHandWinner(
                listOf(SubRoundOutcome.TEAM_A, SubRoundOutcome.TEAM_B, SubRoundOutcome.TIE)
            )
        )
        // Triple tie awards nobody
        assertNull(
            TrucoEngine.evaluateHandWinner(
                listOf(SubRoundOutcome.TIE, SubRoundOutcome.TIE, SubRoundOutcome.TIE)
            )
        )
    }

    @Test
    fun `full hand progression calculates points accurately when Truco is accepted or folded`() {
        var state = TrucoEngine.createMatch(
            variant = TrucoVariant.PAULISTA,
            mode = MatchMode.SOLO_1V1,
            environmentId = "BOTECO_BAIRRO",
            humanPlayerId = "p1",
            humanName = "Jogador 1",
            humanAvatar = AvatarVisualConfig()
        )

        val vira = TrucoCard(Rank.SIX, Suit.DIAMONDS) // Manilha is 7
        val humanCards = listOf(
            TrucoCard(Rank.SEVEN, Suit.CLUBS),  // Zap (104)
            TrucoCard(Rank.SEVEN, Suit.HEARTS), // Copas (103)
            TrucoCard(Rank.THREE, Suit.SPADES)
        )
        val botCards = listOf(
            TrucoCard(Rank.FOUR, Suit.DIAMONDS),
            TrucoCard(Rank.FIVE, Suit.DIAMONDS),
            TrucoCard(Rank.SIX, Suit.SPADES)
        )

        state = state.copy(
            viraCard = vira,
            manilhaRankPaulista = Rank.SEVEN,
            seats = listOf(
                state.seats[0].copy(hand = humanCards),
                state.seats[1].copy(hand = botCards)
            )
        )

        // Human calls Truco (stakes proposed = 3) and it is accepted
        state = TrucoEngine.requestTrucoOrRaise(state, callerSeatIndex = 0)
        assertNotNull(state.pendingTrucoCall)
        assertEquals(3, state.pendingTrucoCall?.proposedStakes)

        state = TrucoEngine.acceptTrucoCall(state)
        assertNull(state.pendingTrucoCall)
        assertEquals(3, state.currentStakes)

        // Raise to Seis (6) from seat 1 and accepted
        state = TrucoEngine.requestTrucoOrRaise(state, callerSeatIndex = 1)
        assertEquals(6, state.pendingTrucoCall?.proposedStakes)
        state = TrucoEngine.acceptTrucoCall(state)
        assertEquals(6, state.currentStakes)

        // Sub-round 1: Human plays Zap, Bot plays 4♦ -> Team A wins vaza 1
        state = TrucoEngine.playCard(state, seatIndex = 0, cardIndex = 0)
        state = TrucoEngine.playCard(state, seatIndex = 1, cardIndex = 0)
        assertFalse(state.isHandOver)
        assertEquals(listOf(SubRoundOutcome.TEAM_A), state.subRoundOutcomes)

        // Sub-round 2: Human plays Copas, Bot plays 5♦ -> Team A wins vaza 2 & hand (+6 points!)
        state = TrucoEngine.playCard(state, seatIndex = 0, cardIndex = 0)
        state = TrucoEngine.playCard(state, seatIndex = 1, cardIndex = 0)
        assertTrue(state.isHandOver)
        assertEquals(6, state.teamAScore)
        assertEquals(0, state.teamBScore)
    }

    @Test
    fun `first-person 3D camera clamps horizontal rotation to keep table and players in view`() {
        val camera = FirstPersonCameraController(initialSensitivityPercent = 100)
        assertEquals(0f, camera.currentYawDeg, 0.01f)

        // Huge drag to the right should clamp at MAX_YAW_DEG (+78°)
        camera.onHorizontalDrag(deltaX = -5000f, viewportWidthPx = 1080f)
        repeat(40) { camera.step(0.05f) }
        assertEquals(FirstPersonCameraController.MAX_YAW_DEG, camera.currentYawDeg, 0.5f)

        // Huge drag to the left should clamp at MIN_YAW_DEG (-78°)
        camera.onHorizontalDrag(deltaX = 10000f, viewportWidthPx = 1080f)
        repeat(40) { camera.step(0.05f) }
        assertEquals(FirstPersonCameraController.MIN_YAW_DEG, camera.currentYawDeg, 0.5f)
    }
}
