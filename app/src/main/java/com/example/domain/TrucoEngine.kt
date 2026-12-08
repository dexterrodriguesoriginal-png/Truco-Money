package com.example.domain

import kotlin.random.Random

enum class GraphicsQuality(
    val titlePt: String,
    val descriptionPt: String,
    val shaderLevel: Int,
    val meshSegments: Int
) {
    LOW(
        titlePt = "Baixa (Economia de Bateria)",
        descriptionPt = "Mantém personagens humanos realistas e mesa redonda 3D, reduzindo reflexos PBR e bokeh.",
        shaderLevel = 0,
        meshSegments = 16
    ),
    MEDIUM(
        titlePt = "Média (Equilibrada)",
        descriptionPt = "Iluminação quente de boteco, sombras suaves na mesa e texturas de alta definição.",
        shaderLevel = 1,
        meshSegments = 24
    ),
    HIGH(
        titlePt = "Alta (60 FPS HD)",
        descriptionPt = "Materiais PBR completos, reflexo especular na madeira e vidro, e animação facial fluida.",
        shaderLevel = 2,
        meshSegments = 32
    ),
    ULTRA(
        titlePt = "Ultra Cinematográfica",
        descriptionPt = "Subsurface scattering na pele, rim-light dourado, bokeh de luzes e máxima subdivisão 3D.",
        shaderLevel = 3,
        meshSegments = 48
    )
}

enum class Suit(val symbol: String, val labelPt: String, val paulistaManilhaBonus: Int) {
    DIAMONDS("♦", "Ouros", 1),   // Pica-fumo / Ouro
    SPADES("♠", "Espadas", 2),   // Espadilha
    HEARTS("♥", "Copas", 3),     // Copas
    CLUBS("♣", "Paus", 4)        // Zap
}

enum class Rank(val symbol: String, val baseStrength: Int) {
    FOUR("4", 1),
    FIVE("5", 2),
    SIX("6", 3),
    SEVEN("7", 4),
    QUEEN("Q", 5),
    JACK("J", 6),
    KING("K", 7),
    ACE("A", 8),
    TWO("2", 9),
    THREE("3", 10);

    fun nextInPaulistaCycle(): Rank {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

data class TrucoCard(
    val rank: Rank,
    val suit: Suit
) {
    val code: String get() = "${rank.symbol}${suit.symbol}"
    val isRed: Boolean get() = suit == Suit.HEARTS || suit == Suit.DIAMONDS

    override fun toString(): String = code
}

enum class TrucoVariant(
    val titlePt: String,
    val subtitlePt: String,
    val stakesLadder: List<Int>,
    val rulesBullets: List<String>
) {
    PAULISTA(
        titlePt = "Truco Paulista",
        subtitlePt = "Manilha variável (carta acima do Vira) • Tentos: 1, 3, 6, 9, 12",
        stakesLadder = listOf(1, 3, 6, 9, 12),
        rulesBullets = listOf(
            "Baralho limpo de 40 cartas (sem 8, 9, 10 e curingas).",
            "Ordem comum: 4 < 5 < 6 < 7 < Q < J < K < A < 2 < 3.",
            "Manilha variável: é a carta imediatamente superior ao Vira no ciclo.",
            "Força das Manilhas: Ouros ♦ (Ouro) < Espadas ♠ (Espadilha) < Copas ♥ < Paus ♣ (Zap).",
            "Pontuação da mão: começa valendo 1 tento; Truco (3), Seis (6), Nove (9) e Doze (12).",
            "Empate (Cangar): Se empatar a 1ª vaza, quem fizer a 2ª leva. Se empatar a 2ª ou 3ª, leva quem fez a 1ª vaza."
        )
    ),
    MINEIRO(
        titlePt = "Truco Mineiro",
        subtitlePt = "Manilhas fixas (4♣, 7♥, A♠, 7♦) • Tentos: 2, 4, 6, 10, 12",
        stakesLadder = listOf(2, 4, 6, 10, 12),
        rulesBullets = listOf(
            "Baralho limpo de 40 cartas (sem Vira).",
            "Manilhas fixas (da menor para a maior): 7♦ (Sete de Ouros) < A♠ (Espadilha) < 7♥ (Sete de Copas) < 4♣ (Zap).",
            "Ordem comum: 4 < 5 < 6 < 7 < Q < J < K < A < 2 < 3.",
            "Pontuação da mão: começa valendo 2 tentos; Truco (4), Seis (6), Dez (10) e Doze (12).",
            "Vence a partida a equipe que atingir 12 tentos primeiro."
        )
    )
}

enum class MatchMode(
    val id: String,
    val titlePt: String,
    val seatCount: Int,
    val descriptionPt: String
) {
    SOLO_1V1("SOLO_1V1", "Individual (1x1)", 2, "Mano a mano: você contra Toninho sentado à sua frente na mesa redonda."),
    DUO_2V2("DUO_2V2", "Duplas (2x2)", 4, "Quatro lugares na mesa: seu parceiro à frente e adversários nas laterais."),
    TRIO_3V3("TRIO_3V3", "Trios (3x3 - 6 lugares)", 6, "Mesa completa com 6 jogadores: Pedrão e Rogério à esquerda, Toninho à frente, Marcão e Neco à direita.")
}

enum class TeamId(val labelPt: String, val scoreboardTitle: String) {
    TEAM_A("Nossa Equipe", "ESPADILHA"),
    TEAM_B("Adversários", "COPO DE LEITE")
}

enum class SubRoundOutcome {
    TEAM_A,
    TEAM_B,
    TIE
}

data class PlayedCardOnTable(
    val seatIndex: Int,
    val playerName: String,
    val team: TeamId,
    val card: TrucoCard,
    val isFaceDown: Boolean = false
)

data class PendingTrucoCall(
    val callerSeatIndex: Int,
    val callerName: String,
    val callerTeam: TeamId,
    val proposedStakes: Int
)

data class AvatarVisualConfig(
    val skinTone: String = "WARM_TAN",
    val faceShape: String = "CHISELED",
    val hairStyle: String = "SHORT_FADE",
    val hairColor: String = "DARK_BROWN",
    val beardStyle: String = "GOATEE",
    val bodyBuild: String = "ATHLETIC",
    val outfitStyle: String = "SAMBA_SHIRT",
    val outfitColor: String = "EMERALD_GOLD",
    val accessory: String = "AVIATOR_GLASSES",
    val expressionStyle: String = "CONFIDENT_SMIRK",
    val deckTheme: String = "ROYAL_DOURADO",
    val tableTheme: String = "MADEIRA_RUSTICA_BOTECO",
    val characterArchetypeIndex: Int = 0 // 0=Pedrão, 1=Toninho, 2=Marcão, 3=Neco
)

data class SeatPlayer(
    val seatIndex: Int,
    val playerId: String,
    val displayName: String,
    val team: TeamId,
    val isHuman: Boolean,
    val avatar: AvatarVisualConfig,
    val hand: List<TrucoCard> = emptyList(),
    val isSpeaking: Boolean = false,
    val lastReactionText: String? = null
)

data class TrucoMatchState(
    val variant: TrucoVariant = TrucoVariant.PAULISTA,
    val mode: MatchMode = MatchMode.TRIO_3V3,
    val environmentId: String = "BOTECO_BAIRRO",
    val roomCode: String = "LOCAL",
    val seats: List<SeatPlayer> = emptyList(),
    val viraCard: TrucoCard? = null,
    val manilhaRankPaulista: Rank? = null,
    val teamAScore: Int = 0,
    val teamBScore: Int = 0,
    val currentStakes: Int = 1,
    val lastCallerTeam: TeamId? = null,
    val pendingTrucoCall: PendingTrucoCall? = null,
    val handNumber: Int = 1,
    val subRoundNumber: Int = 1, // 1, 2, or 3 ("vaza")
    val subRoundOutcomes: List<SubRoundOutcome> = emptyList(),
    val cardsOnTable: List<PlayedCardOnTable> = emptyList(),
    val handStarterSeat: Int = 0,
    val subRoundStarterSeat: Int = 0,
    val currentTurnSeat: Int = 0,
    val selectedCardIndex: Int = 0,
    val statusMessage: String = "Sua vez de jogar!",
    val isHandOver: Boolean = false,
    val isMatchOver: Boolean = false,
    val matchWinner: TeamId? = null,
    val matchLog: List<String> = emptyList()
)

object TrucoEngine {

    const val WINNING_SCORE = 12

    fun createClean40CardDeck(): List<TrucoCard> {
        val deck = mutableListOf<TrucoCard>()
        for (suit in Suit.entries) {
            for (rank in Rank.entries) {
                deck.add(TrucoCard(rank = rank, suit = suit))
            }
        }
        return deck
    }

    fun getCardStrength(
        card: TrucoCard,
        variant: TrucoVariant,
        viraCard: TrucoCard?
    ): Int {
        return when (variant) {
            TrucoVariant.PAULISTA -> {
                val manilhaRank = viraCard?.rank?.nextInPaulistaCycle()
                if (manilhaRank != null && card.rank == manilhaRank) {
                    100 + card.suit.paulistaManilhaBonus
                } else {
                    card.rank.baseStrength
                }
            }
            TrucoVariant.MINEIRO -> {
                when {
                    card.rank == Rank.FOUR && card.suit == Suit.CLUBS -> 104     // Zap
                    card.rank == Rank.SEVEN && card.suit == Suit.HEARTS -> 103   // Sete de Copas
                    card.rank == Rank.ACE && card.suit == Suit.SPADES -> 102     // Espadilha
                    card.rank == Rank.SEVEN && card.suit == Suit.DIAMONDS -> 101 // Sete de Ouros
                    else -> card.rank.baseStrength
                }
            }
        }
    }

    fun isManilha(card: TrucoCard, variant: TrucoVariant, viraCard: TrucoCard?): Boolean {
        return getCardStrength(card, variant, viraCard) > 100
    }

    fun getManilhaTitlePt(card: TrucoCard, variant: TrucoVariant, viraCard: TrucoCard?): String? {
        val strength = getCardStrength(card, variant, viraCard)
        return when (strength) {
            104 -> "ZAP (♣)"
            103 -> "COPAS (♥)"
            102 -> "ESPADILHA (♠)"
            101 -> if (variant == TrucoVariant.PAULISTA) "OURO (♦)" else "7 OUROS (♦)"
            else -> null
        }
    }

    fun getNextStakes(currentStakes: Int, variant: TrucoVariant): Int? {
        val ladder = variant.stakesLadder
        val idx = ladder.indexOf(currentStakes)
        return if (idx in 0 until ladder.lastIndex) {
            ladder[idx + 1]
        } else {
            null
        }
    }

    fun getTrucoCallLabelPt(nextStakes: Int): String {
        return when (nextStakes) {
            3, 4 -> "PEDIR TRUCO"
            6 -> "PEDIR SEIS (6)"
            9 -> "PEDIR NOVE (9)"
            10 -> "PEDIR DEZ (10)"
            12 -> "PEDIR DOZE (12)"
            else -> "AUMENTAR ($nextStakes)"
        }
    }

    fun evaluateSubRound(
        cardsOnTable: List<PlayedCardOnTable>,
        variant: TrucoVariant,
        viraCard: TrucoCard?
    ): Pair<SubRoundOutcome, Int?> {
        require(cardsOnTable.isNotEmpty()) { "cardsOnTable cannot be empty" }
        val scored = cardsOnTable.map { played ->
            val strength = if (played.isFaceDown) 0 else getCardStrength(played.card, variant, viraCard)
            played to strength
        }
        val maxStrength = scored.maxOf { it.second }
        val topPlays = scored.filter { it.second == maxStrength }.map { it.first }
        val topTeams = topPlays.map { it.team }.toSet()

        return if (topTeams.size > 1) {
            SubRoundOutcome.TIE to null
        } else {
            val winnerPlay = topPlays.first()
            val outcome = if (winnerPlay.team == TeamId.TEAM_A) SubRoundOutcome.TEAM_A else SubRoundOutcome.TEAM_B
            outcome to winnerPlay.seatIndex
        }
    }

    fun evaluateHandWinner(outcomes: List<SubRoundOutcome>): TeamId? {
        if (outcomes.isEmpty()) return null

        val teamAWins = outcomes.count { it == SubRoundOutcome.TEAM_A }
        val teamBWins = outcomes.count { it == SubRoundOutcome.TEAM_B }

        if (teamAWins >= 2) return TeamId.TEAM_A
        if (teamBWins >= 2) return TeamId.TEAM_B

        val firstOutcome = outcomes[0]
        if (outcomes.size >= 2) {
            val secondOutcome = outcomes[1]
            if (firstOutcome == SubRoundOutcome.TIE && secondOutcome != SubRoundOutcome.TIE) {
                return if (secondOutcome == SubRoundOutcome.TEAM_A) TeamId.TEAM_A else TeamId.TEAM_B
            }
            if (firstOutcome != SubRoundOutcome.TIE && secondOutcome == SubRoundOutcome.TIE) {
                return if (firstOutcome == SubRoundOutcome.TEAM_A) TeamId.TEAM_A else TeamId.TEAM_B
            }
        }

        if (outcomes.size == 3) {
            val thirdOutcome = outcomes[2]
            if (thirdOutcome != SubRoundOutcome.TIE) {
                return if (thirdOutcome == SubRoundOutcome.TEAM_A) TeamId.TEAM_A else TeamId.TEAM_B
            }
            if (firstOutcome != SubRoundOutcome.TIE) {
                return if (firstOutcome == SubRoundOutcome.TEAM_A) TeamId.TEAM_A else TeamId.TEAM_B
            }
        }

        return null
    }

    fun isHandDecided(outcomes: List<SubRoundOutcome>): Boolean {
        if (evaluateHandWinner(outcomes) != null) return true
        return outcomes.size >= 3
    }

    /**
     * Creates a new match with 2, 4, or 6 seats around the 3D table.
     * Characters match the exact cast and seating layout from the user's reference concept:
     * - Seat 1 (Front-Left): Pedrão (Chapéu Panamá e camisa floral)
     * - Seat 2 (Back-Left): Rogério (Camisa listrada rubro-negra e bigode)
     * - Seat 3 (Center Front): Toninho (Boné e camisa cáqui aberta apontando pra mesa)
     * - Seat 4 (Back-Right): Marcão (Boné para trás e óculos escuros)
     * - Seat 5 (Front-Right): Neco (Boina, óculos, barba grisalha e suspensório amarelo)
     */
    fun createMatch(
        variant: TrucoVariant,
        mode: MatchMode,
        environmentId: String,
        humanPlayerId: String,
        humanName: String,
        humanAvatar: AvatarVisualConfig,
        customSeatNames: List<String>? = null,
        roomCode: String = "BOTECO-3D",
        random: Random = Random.Default
    ): TrucoMatchState {
        val castByMode = when (mode) {
            MatchMode.SOLO_1V1 -> listOf(
                // Seat 1: Directly in front
                "Toninho" to AvatarVisualConfig(
                    skinTone = "WARM_TAN", faceShape = "CHISELED", hairStyle = "SHORT_FADE",
                    beardStyle = "GOATEE", outfitStyle = "JACKET_VIP", outfitColor = "EMERALD_GOLD",
                    accessory = "NONE", characterArchetypeIndex = 1
                )
            )
            MatchMode.DUO_2V2 -> listOf(
                // Seat 1: Left opponent
                "Rogério" to AvatarVisualConfig(
                    skinTone = "MEDIUM_BRONZE", faceShape = "STRONG_JAW", hairStyle = "SHORT_FADE",
                    beardStyle = "MUSTACHE", outfitStyle = "STREET_JERSEY", outfitColor = "CRIMSON_RED",
                    accessory = "NONE", characterArchetypeIndex = 0
                ),
                // Seat 2: Partner in front
                "Pedrão" to AvatarVisualConfig(
                    skinTone = "WARM_TAN", faceShape = "CLASSIC", hairStyle = "WAVY_MEDIUM",
                    beardStyle = "FULL_BEARD", outfitStyle = "SAMBA_SHIRT", outfitColor = "EMERALD_GOLD",
                    accessory = "FEDORA_HAT", characterArchetypeIndex = 0
                ),
                // Seat 3: Right opponent
                "Toninho" to AvatarVisualConfig(
                    skinTone = "WARM_TAN", faceShape = "CHISELED", hairStyle = "SHORT_FADE",
                    beardStyle = "GOATEE", outfitStyle = "JACKET_VIP", outfitColor = "GOLD_YELLOW",
                    accessory = "NONE", characterArchetypeIndex = 1
                )
            )
            MatchMode.TRIO_3V3 -> listOf(
                // Seat 1 (Near Left): Pedrão
                "Pedrão" to AvatarVisualConfig(
                    skinTone = "WARM_TAN", faceShape = "CLASSIC", hairStyle = "WAVY_MEDIUM",
                    beardStyle = "FULL_BEARD", outfitStyle = "SAMBA_SHIRT", outfitColor = "EMERALD_GOLD",
                    accessory = "FEDORA_HAT", characterArchetypeIndex = 0
                ),
                // Seat 2 (Far Left): Rogério
                "Rogério" to AvatarVisualConfig(
                    skinTone = "MEDIUM_BRONZE", faceShape = "STRONG_JAW", hairStyle = "SHORT_FADE",
                    beardStyle = "MUSTACHE", outfitStyle = "STREET_JERSEY", outfitColor = "CRIMSON_RED",
                    accessory = "NONE", characterArchetypeIndex = 2
                ),
                // Seat 3 (Center Front): Toninho
                "Toninho" to AvatarVisualConfig(
                    skinTone = "WARM_TAN", faceShape = "CHISELED", hairStyle = "SHORT_FADE",
                    beardStyle = "GOATEE", outfitStyle = "JACKET_VIP", outfitColor = "EMERALD_GOLD",
                    accessory = "NONE", characterArchetypeIndex = 1
                ),
                // Seat 4 (Far Right): Marcão
                "Marcão" to AvatarVisualConfig(
                    skinTone = "MEDIUM_BRONZE", faceShape = "ATHLETIC", hairStyle = "BUZZ_CUT",
                    beardStyle = "GOATEE", outfitStyle = "POLO_BOTECO", outfitColor = "EMERALD_GOLD",
                    accessory = "AVIATOR_GLASSES", characterArchetypeIndex = 2
                ),
                // Seat 5 (Near Right): Neco
                "Neco" to AvatarVisualConfig(
                    skinTone = "DEEP_BROWN", faceShape = "CLASSIC", hairStyle = "BUZZ_CUT",
                    hairColor = "GRAY_SILVER", beardStyle = "FULL_BEARD", outfitStyle = "SAMBA_SHIRT",
                    outfitColor = "GOLD_YELLOW", accessory = "AVIATOR_GLASSES", characterArchetypeIndex = 3
                )
            )
        }

        val seats = (0 until mode.seatCount).map { seatIdx ->
            val team = if (seatIdx % 2 == 0) TeamId.TEAM_A else TeamId.TEAM_B
            if (seatIdx == 0) {
                SeatPlayer(
                    seatIndex = 0,
                    playerId = humanPlayerId,
                    displayName = humanName,
                    team = TeamId.TEAM_A,
                    isHuman = true,
                    avatar = humanAvatar
                )
            } else {
                val preset = castByMode[(seatIdx - 1) % castByMode.size]
                val overrideName = customSeatNames?.getOrNull(seatIdx)?.takeIf { it.isNotBlank() }
                SeatPlayer(
                    seatIndex = seatIdx,
                    playerId = "seat_$seatIdx",
                    displayName = overrideName ?: preset.first,
                    team = team,
                    isHuman = false,
                    avatar = preset.second
                )
            }
        }

        val initialState = TrucoMatchState(
            variant = variant,
            mode = mode,
            environmentId = environmentId,
            roomCode = roomCode,
            seats = seats,
            teamAScore = 0,
            teamBScore = 0,
            currentStakes = variant.stakesLadder.first(),
            handNumber = 1,
            handStarterSeat = 0
        )

        return dealNewHand(initialState, starterSeat = 0, random = random)
    }

    fun dealNewHand(
        state: TrucoMatchState,
        starterSeat: Int,
        random: Random = Random.Default
    ): TrucoMatchState {
        val shuffled = createClean40CardDeck().shuffled(random)
        var cursor = 0
        val updatedSeats = state.seats.map { seat ->
            val hand = shuffled.subList(cursor, cursor + 3)
            cursor += 3
            seat.copy(hand = hand, lastReactionText = null)
        }
        val vira = if (state.variant == TrucoVariant.PAULISTA) shuffled[cursor] else null
        val manilhaRank = vira?.rank?.nextInPaulistaCycle()
        val initialStakes = state.variant.stakesLadder.first()

        val maoEspecialScore = WINNING_SCORE - initialStakes
        val isMaoDeOnzeOrDez = (state.teamAScore == maoEspecialScore) xor (state.teamBScore == maoEspecialScore)
        val effectiveStakes = if (isMaoDeOnzeOrDez) {
            getNextStakes(initialStakes, state.variant) ?: initialStakes
        } else {
            initialStakes
        }

        val starterName = updatedSeats[starterSeat].displayName
        val viraInfo = if (vira != null && manilhaRank != null) {
            "Vira: ${vira.code} (Manilhas: ${manilhaRank.symbol})"
        } else {
            "Manilhas Fixas: 4♣, 7♥, A♠, 7♦"
        }

        return state.copy(
            seats = updatedSeats,
            viraCard = vira,
            manilhaRankPaulista = manilhaRank,
            currentStakes = effectiveStakes,
            lastCallerTeam = null,
            pendingTrucoCall = null,
            subRoundNumber = 1,
            subRoundOutcomes = emptyList(),
            cardsOnTable = emptyList(),
            handStarterSeat = starterSeat,
            subRoundStarterSeat = starterSeat,
            currentTurnSeat = starterSeat,
            selectedCardIndex = 0,
            isHandOver = false,
            statusMessage = "Mão #${state.handNumber} • $viraInfo • Vez de $starterName",
            matchLog = (listOf("Mão #${state.handNumber} iniciada ($viraInfo)") + state.matchLog).take(16)
        )
    }

    fun playCard(
        state: TrucoMatchState,
        seatIndex: Int,
        cardIndex: Int,
        faceDown: Boolean = false
    ): TrucoMatchState {
        if (state.isMatchOver || state.isHandOver || state.pendingTrucoCall != null) return state
        if (seatIndex != state.currentTurnSeat) return state

        val seat = state.seats.getOrNull(seatIndex) ?: return state
        if (cardIndex !in seat.hand.indices) return state

        val chosenCard = seat.hand[cardIndex]
        val remainingHand = seat.hand.toMutableList().also { it.removeAt(cardIndex) }
        val canHideCard = state.subRoundNumber > 1 && faceDown

        val updatedSeats = state.seats.map {
            if (it.seatIndex == seatIndex) {
                it.copy(hand = remainingHand)
            } else {
                it
            }
        }

        val playedEntry = PlayedCardOnTable(
            seatIndex = seatIndex,
            playerName = seat.displayName,
            team = seat.team,
            card = chosenCard,
            isFaceDown = canHideCard
        )
        val newCardsOnTable = state.cardsOnTable + playedEntry
        val playDesc = if (canHideCard) "${seat.displayName} jogou encoberta" else "${seat.displayName} jogou ${chosenCard.code}"

        if (newCardsOnTable.size < state.seats.size) {
            val nextSeat = (seatIndex + 1) % state.seats.size
            val nextName = updatedSeats[nextSeat].displayName
            return state.copy(
                seats = updatedSeats,
                cardsOnTable = newCardsOnTable,
                currentTurnSeat = nextSeat,
                selectedCardIndex = 0,
                statusMessage = "$playDesc • Vez de $nextName",
                matchLog = (listOf(playDesc) + state.matchLog).take(16)
            )
        }

        val (subOutcome, winningSeat) = evaluateSubRound(
            cardsOnTable = newCardsOnTable,
            variant = state.variant,
            viraCard = state.viraCard
        )
        val newOutcomes = state.subRoundOutcomes + subOutcome
        val handWinner = evaluateHandWinner(newOutcomes)

        if (handWinner != null || newOutcomes.size >= 3) {
            return finishHand(
                state = state.copy(
                    seats = updatedSeats,
                    cardsOnTable = newCardsOnTable,
                    subRoundOutcomes = newOutcomes
                ),
                winningTeam = handWinner,
                reason = when (handWinner) {
                    TeamId.TEAM_A -> "${TeamId.TEAM_A.scoreboardTitle} venceu a mão (+${state.currentStakes} pts)!"
                    TeamId.TEAM_B -> "${TeamId.TEAM_B.scoreboardTitle} venceu a mão (+${state.currentStakes} pts)!"
                    null -> "Mão empatada nas 3 vazas! Nenhum ponto atribuído."
                }
            )
        }

        val nextStarter = winningSeat ?: state.subRoundStarterSeat
        val nextStarterName = updatedSeats[nextStarter].displayName
        val vazaMsg = when (subOutcome) {
            SubRoundOutcome.TEAM_A -> "${state.subRoundNumber}ª vaza: ${TeamId.TEAM_A.scoreboardTitle} levou!"
            SubRoundOutcome.TEAM_B -> "${state.subRoundNumber}ª vaza: ${TeamId.TEAM_B.scoreboardTitle} levou!"
            SubRoundOutcome.TIE -> "${state.subRoundNumber}ª vaza empatou (Cangou)!"
        }

        return state.copy(
            seats = updatedSeats,
            cardsOnTable = emptyList(),
            subRoundNumber = state.subRoundNumber + 1,
            subRoundOutcomes = newOutcomes,
            subRoundStarterSeat = nextStarter,
            currentTurnSeat = nextStarter,
            selectedCardIndex = 0,
            statusMessage = "$vazaMsg • Vez de $nextStarterName",
            matchLog = (listOf(vazaMsg, playDesc) + state.matchLog).take(16)
        )
    }

    fun requestTrucoOrRaise(
        state: TrucoMatchState,
        callerSeatIndex: Int
    ): TrucoMatchState {
        if (state.isMatchOver || state.isHandOver) return state
        val caller = state.seats.getOrNull(callerSeatIndex) ?: return state

        val baseStakes = state.variant.stakesLadder.first()
        val maoEspecial = WINNING_SCORE - baseStakes
        if (state.teamAScore >= maoEspecial || state.teamBScore >= maoEspecial) {
            return state.copy(statusMessage = "Proibido pedir Truco na Mão de $maoEspecial!")
        }

        val currentBase = state.pendingTrucoCall?.proposedStakes ?: state.currentStakes
        if (state.lastCallerTeam == caller.team && state.pendingTrucoCall == null) {
            return state
        }
        val nextStakes = getNextStakes(currentBase, state.variant) ?: return state

        val call = PendingTrucoCall(
            callerSeatIndex = callerSeatIndex,
            callerName = caller.displayName,
            callerTeam = caller.team,
            proposedStakes = nextStakes
        )

        val updatedSeats = state.seats.map {
            if (it.seatIndex == callerSeatIndex) {
                it.copy(lastReactionText = "TRUCO! VALE $nextStakes!")
            } else {
                it
            }
        }

        val msg = "${caller.displayName} gritou: TRUCO! VALE $nextStakes PONTOS!"
        return state.copy(
            seats = updatedSeats,
            pendingTrucoCall = call,
            lastCallerTeam = caller.team,
            statusMessage = msg,
            matchLog = (listOf(msg) + state.matchLog).take(16)
        )
    }

    fun acceptTrucoCall(state: TrucoMatchState): TrucoMatchState {
        val pending = state.pendingTrucoCall ?: return state
        val msg = "Pedido aceito! A mão agora vale ${pending.proposedStakes} pontos!"
        return state.copy(
            currentStakes = pending.proposedStakes,
            pendingTrucoCall = null,
            statusMessage = msg,
            matchLog = (listOf(msg) + state.matchLog).take(16)
        )
    }

    fun foldTrucoCall(state: TrucoMatchState): TrucoMatchState {
        val pending = state.pendingTrucoCall ?: return state
        val msg = "Correram do pedido de ${pending.proposedStakes}! ${pending.callerTeam.scoreboardTitle} leva ${state.currentStakes} pontos."
        return finishHand(
            state = state.copy(pendingTrucoCall = null),
            winningTeam = pending.callerTeam,
            reason = msg
        )
    }

    private fun finishHand(
        state: TrucoMatchState,
        winningTeam: TeamId?,
        reason: String
    ): TrucoMatchState {
        val newTeamAScore = if (winningTeam == TeamId.TEAM_A) {
            (state.teamAScore + state.currentStakes).coerceAtMost(WINNING_SCORE)
        } else {
            state.teamAScore
        }
        val newTeamBScore = if (winningTeam == TeamId.TEAM_B) {
            (state.teamBScore + state.currentStakes).coerceAtMost(WINNING_SCORE)
        } else {
            state.teamBScore
        }

        val matchWinner = when {
            newTeamAScore >= WINNING_SCORE -> TeamId.TEAM_A
            newTeamBScore >= WINNING_SCORE -> TeamId.TEAM_B
            else -> null
        }

        return state.copy(
            teamAScore = newTeamAScore,
            teamBScore = newTeamBScore,
            pendingTrucoCall = null,
            isHandOver = true,
            isMatchOver = matchWinner != null,
            matchWinner = matchWinner,
            statusMessage = if (matchWinner != null) {
                "FIM DE PARTIDA! ${matchWinner.scoreboardTitle} venceu por $newTeamAScore a $newTeamBScore!"
            } else {
                reason
            },
            matchLog = (listOf(reason) + state.matchLog).take(16)
        )
    }

    fun chooseBestBotCardIndex(state: TrucoMatchState, botSeatIndex: Int): Int {
        val bot = state.seats.getOrNull(botSeatIndex) ?: return 0
        if (bot.hand.isEmpty()) return 0

        val currentHighestOnTable = state.cardsOnTable.maxOfOrNull {
            if (it.isFaceDown) 0 else getCardStrength(it.card, state.variant, state.viraCard)
        } ?: 0

        val winningCandidates = bot.hand.mapIndexed { index, card ->
            index to getCardStrength(card, state.variant, state.viraCard)
        }.filter { it.second > currentHighestOnTable }

        return if (winningCandidates.isNotEmpty()) {
            winningCandidates.minBy { it.second }.first
        } else {
            bot.hand.indices.minBy { idx ->
                getCardStrength(bot.hand[idx], state.variant, state.viraCard)
            }
        }
    }

    fun shouldBotAcceptTruco(state: TrucoMatchState, responderTeam: TeamId): Boolean {
        val teamSeats = state.seats.filter { it.team == responderTeam }
        val maxStrength = teamSeats.flatMap { it.hand }
            .maxOfOrNull { getCardStrength(it, state.variant, state.viraCard) } ?: 0
        return maxStrength >= 7
    }
}
