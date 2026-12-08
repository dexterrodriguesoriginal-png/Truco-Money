package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.VoiceAndSoundManager
import com.example.data.MatchHistoryRecord
import com.example.data.ModerationLog
import com.example.data.TrucoRepository
import com.example.data.TrucoRoom
import com.example.data.UserProfile
import com.example.domain.AvatarVisualConfig
import com.example.domain.GraphicsQuality
import com.example.domain.MatchMode
import com.example.domain.TeamId
import com.example.domain.TrucoEngine
import com.example.domain.TrucoMatchState
import com.example.domain.TrucoVariant
import com.example.scene3d.FirstPersonCameraController
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class TrucoScreenDestination {
    LOBBY,
    MATCH_3D,
    AVATAR_STUDIO,
    ONLINE_ROOMS,
    CHAMPIONSHIPS_AND_STORE
}

data class EnvironmentOption(
    val id: String,
    val titlePt: String,
    val subtitlePt: String,
    val isPlayableNow: Boolean,
    val badgePt: String
)

class TrucoViewModel(
    private val repository: TrucoRepository,
    private val currentUserId: String,
    defaultDisplayName: String
) : ViewModel() {

    companion object {
        private const val TAG = "TrucoViewModel"
        private const val STOP_TIMEOUT_MILLIS = 5000L

        val ENVIRONMENTS = listOf(
            EnvironmentOption(
                id = "BOTECO_BAIRRO",
                titlePt = "Boteco do Bairro (Tradicional)",
                subtitlePt = "Mesa redonda de madeira maciça, azulejos portugueses, chope gelado, luzes quentes e bandeira do Brasil.",
                isPlayableNow = true,
                badgePt = "JOGÁVEL EM 3D"
            ),
            EnvironmentOption(
                id = "BAR_SOFISTICADO",
                titlePt = "Bar Lounge Vila Madalena",
                subtitlePt = "Acabamento elegante em madeira nobre, iluminação intimista e pano azul royal.",
                isPlayableNow = false,
                badgePt = "Em breve"
            ),
            EnvironmentOption(
                id = "SALAO_OFICIAL",
                titlePt = "Salão Oficial do Clube do Truco",
                subtitlePt = "Salão dedicado para partidas ranqueadas e mesas profissionais.",
                isPlayableNow = false,
                badgePt = "Em breve"
            ),
            EnvironmentOption(
                id = "ARENA_NACIONAL",
                titlePt = "Arena Nacional Truco Money",
                subtitlePt = "Auditório lotado com iluminação de palco para finais de campeonatos.",
                isPlayableNow = false,
                badgePt = "Em breve"
            ),
            EnvironmentOption(
                id = "PRAIA_QUIOSQUE",
                titlePt = "Quiosque Litoral Brasileiro",
                subtitlePt = "Expansão futura de verão à beira-mar com brisa e mesas ao pôr do sol.",
                isPlayableNow = false,
                badgePt = "Em breve"
            )
        )
    }

    val cameraController = FirstPersonCameraController(initialSensitivityPercent = 100)
    val voiceAndSound = VoiceAndSoundManager(viewModelScope)

    private val _currentDestination = MutableStateFlow(TrucoScreenDestination.LOBBY)
    val currentDestination: StateFlow<TrucoScreenDestination> = _currentDestination.asStateFlow()

    private val _graphicsQuality = MutableStateFlow(GraphicsQuality.ULTRA)
    val graphicsQuality: StateFlow<GraphicsQuality> = _graphicsQuality.asStateFlow()

    private val _cameraYawDeg = MutableStateFlow(0f)
    val cameraYawDeg: StateFlow<Float> = _cameraYawDeg.asStateFlow()

    private val _selectedVariant = MutableStateFlow(TrucoVariant.PAULISTA)
    val selectedVariant: StateFlow<TrucoVariant> = _selectedVariant.asStateFlow()

    private val _selectedMode = MutableStateFlow(MatchMode.TRIO_3V3)
    val selectedMode: StateFlow<MatchMode> = _selectedMode.asStateFlow()

    private val _selectedEnvironmentId = MutableStateFlow("BOTECO_BAIRRO")
    val selectedEnvironmentId: StateFlow<String> = _selectedEnvironmentId.asStateFlow()

    private val _matchState = MutableStateFlow(
        TrucoEngine.createMatch(
            variant = TrucoVariant.PAULISTA,
            mode = MatchMode.TRIO_3V3,
            environmentId = "BOTECO_BAIRRO",
            humanPlayerId = currentUserId,
            humanName = defaultDisplayName.ifBlank { "Truqueiro" },
            humanAvatar = AvatarVisualConfig()
        )
    )
    val matchState: StateFlow<TrucoMatchState> = _matchState.asStateFlow()

    private val _showCameraHint = MutableStateFlow(true)
    val showCameraHint: StateFlow<Boolean> = _showCameraHint.asStateFlow()

    private val _toastBanner = MutableStateFlow<String?>(null)
    val toastBanner: StateFlow<String?> = _toastBanner.asStateFlow()

    private var botTurnJob: Job? = null

    val userProfileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { profile ->
            if (profile != null) {
                cameraController.sensitivityPercent = profile.cameraSensitivityPercent.toInt()
            }
            UiState.Success(profile)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing user profile", rootError)
            emit(UiState.Error(rootError.message ?: "Erro ao carregar perfil"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val matchHistoryState: StateFlow<UiState<List<MatchHistoryRecord>>> = repository.observeMatchHistory(currentUserId)
        .map<List<MatchHistoryRecord>, UiState<List<MatchHistoryRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing match history", rootError)
            emit(UiState.Error(rootError.message ?: "Erro ao carregar histórico"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val moderationLogsState: StateFlow<UiState<List<ModerationLog>>> = repository.observeModerationLogs(currentUserId)
        .map<List<ModerationLog>, UiState<List<ModerationLog>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing moderation logs", rootError)
            emit(UiState.Error(rootError.message ?: "Erro ao carregar bloqueios/denúncias"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val myRoomsState: StateFlow<UiState<List<TrucoRoom>>> = repository.observeMyTrucoRooms(currentUserId)
        .map<List<TrucoRoom>, UiState<List<TrucoRoom>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing rooms", rootError)
            emit(UiState.Error(rootError.message ?: "Erro ao carregar salas online"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    init {
        viewModelScope.launch {
            repository.ensureOrCreateProfile(defaultDisplayName.ifBlank { "Truqueiro" })
        }
    }

    fun navigateTo(destination: TrucoScreenDestination) {
        if (destination != TrucoScreenDestination.MATCH_3D) {
            voiceAndSound.stopMicrophone()
        }
        _currentDestination.value = destination
    }

    fun setGraphicsQuality(quality: GraphicsQuality) {
        _graphicsQuality.value = quality
    }

    fun selectVariant(variant: TrucoVariant) {
        _selectedVariant.value = variant
    }

    fun selectMode(mode: MatchMode) {
        _selectedMode.value = mode
    }

    fun selectEnvironment(env: EnvironmentOption) {
        if (!env.isPlayableNow) {
            showBanner("${env.titlePt}: Cenário planejado para atualização futura (Em breve).")
            return
        }
        _selectedEnvironmentId.value = env.id
    }

    fun showBanner(message: String) {
        _toastBanner.value = message
    }

    fun clearBanner() {
        _toastBanner.value = null
    }

    fun start3DMatch(
        customRoomCode: String = "BOTECO-3D",
        customSeatNames: List<String>? = null
    ) {
        botTurnJob?.cancel()
        val profile = (userProfileState.value as? UiState.Success)?.data
        val humanName = profile?.displayName ?: "Truqueiro"
        val avatar = profile?.toAvatarVisualConfig() ?: AvatarVisualConfig()

        cameraController.resetToFront()
        _cameraYawDeg.value = 0f
        _showCameraHint.value = true

        val freshState = TrucoEngine.createMatch(
            variant = _selectedVariant.value,
            mode = _selectedMode.value,
            environmentId = _selectedEnvironmentId.value,
            humanPlayerId = currentUserId,
            humanName = humanName,
            humanAvatar = avatar,
            customSeatNames = customSeatNames,
            roomCode = customRoomCode
        )
        _matchState.value = freshState
        _currentDestination.value = TrucoScreenDestination.MATCH_3D
        scheduleBotActionIfNeeded()
    }

    fun onCameraDragged(deltaX: Float, screenWidthPx: Float, deltaY: Float = 0f) {
        cameraController.onHorizontalDrag(deltaX, screenWidthPx, deltaY)
        _cameraYawDeg.value = cameraController.targetYawDeg
        if (cameraController.hasUserDragged && _showCameraHint.value) {
            _showCameraHint.value = false
        }
    }

    fun recenterCameraToFront() {
        cameraController.resetToFront()
        _cameraYawDeg.value = 0f
    }

    fun updateCameraSensitivity(percent: Int) {
        cameraController.sensitivityPercent = percent.coerceIn(20, 200)
    }

    fun selectCardInHand(index: Int) {
        val current = _matchState.value
        val myHand = current.seats.firstOrNull()?.hand ?: return
        if (index in myHand.indices) {
            _matchState.value = current.copy(selectedCardIndex = index)
        }
    }

    fun playSelectedHumanCard(faceDown: Boolean = false) {
        val current = _matchState.value
        if (current.currentTurnSeat != 0 || current.isHandOver || current.isMatchOver || current.pendingTrucoCall != null) {
            return
        }
        val myHand = current.seats.firstOrNull()?.hand ?: return
        val safeIdx = current.selectedCardIndex.coerceIn(0, (myHand.size - 1).coerceAtLeast(0))

        voiceAndSound.playCardSlapSound()
        val nextState = TrucoEngine.playCard(
            state = current,
            seatIndex = 0,
            cardIndex = safeIdx,
            faceDown = faceDown
        )
        applyNewMatchState(nextState)
    }

    fun onHumanCallTrucoOrRaise() {
        val current = _matchState.value
        if (current.isHandOver || current.isMatchOver) return
        voiceAndSound.playTrucoShoutSound()
        val nextState = TrucoEngine.requestTrucoOrRaise(current, callerSeatIndex = 0)
        applyNewMatchState(nextState)
    }

    fun onHumanAcceptTruco() {
        val current = _matchState.value
        if (current.pendingTrucoCall == null) return
        val nextState = TrucoEngine.acceptTrucoCall(current)
        applyNewMatchState(nextState)
    }

    fun onHumanFoldTruco() {
        val current = _matchState.value
        if (current.pendingTrucoCall == null) return
        val nextState = TrucoEngine.foldTrucoCall(current)
        applyNewMatchState(nextState)
    }

    fun startNextHandOrRematch() {
        botTurnJob?.cancel()
        val current = _matchState.value
        if (current.isMatchOver) {
            start3DMatch(customRoomCode = current.roomCode)
            return
        }
        val nextStarter = (current.handStarterSeat + 1) % current.seats.size
        val nextState = TrucoEngine.dealNewHand(
            state = current.copy(handNumber = current.handNumber + 1),
            starterSeat = nextStarter
        )
        _matchState.value = nextState
        scheduleBotActionIfNeeded()
    }

    fun triggerQuickReaction(reactionText: String) {
        if (!voiceAndSound.canTriggerReaction()) {
            showBanner("Aguarde 2 segundos entre reações rápidas (controle anti-spam).")
            return
        }
        voiceAndSound.markReactionTriggered()
        val current = _matchState.value
        val updatedSeats = current.seats.map {
            if (it.seatIndex == 0) it.copy(lastReactionText = reactionText, isSpeaking = true) else it
        }
        _matchState.value = current.copy(
            seats = updatedSeats,
            statusMessage = "Você: \"$reactionText\""
        )
        viewModelScope.launch {
            delay(1800)
            val latest = _matchState.value
            _matchState.value = latest.copy(
                seats = latest.seats.map {
                    if (it.seatIndex == 0) it.copy(lastReactionText = null, isSpeaking = false) else it
                }
            )
        }
    }

    private fun applyNewMatchState(nextState: TrucoMatchState) {
        val previous = _matchState.value
        _matchState.value = nextState

        if (!previous.isHandOver && nextState.isHandOver) {
            voiceAndSound.playHandWinSound()
        }

        if (nextState.roomCode != "BOTECO-3D" && nextState.roomCode != "LOCAL") {
            viewModelScope.launch {
                val statusStr = if (nextState.isMatchOver) "FINISHED" else "IN_PROGRESS"
                val viraStr = nextState.viraCard?.code ?: "FIXA"
                val payload = "VIRA:$viraStr|HAND:${nextState.handNumber}|VAZA:${nextState.subRoundNumber}"
                repository.syncRoomState(
                    roomCode = nextState.roomCode,
                    status = statusStr,
                    teamAScore = nextState.teamAScore,
                    teamBScore = nextState.teamBScore,
                    currentStakes = nextState.currentStakes,
                    turnSeatIndex = nextState.currentTurnSeat,
                    statePayload = payload
                )
            }
        }

        if (!previous.isMatchOver && nextState.isMatchOver && nextState.matchWinner != null) {
            val profile = (userProfileState.value as? UiState.Success)?.data
            viewModelScope.launch {
                repository.recordMatchResult(
                    variant = nextState.variant.name,
                    mode = nextState.mode.id,
                    environmentId = nextState.environmentId,
                    roomCode = nextState.roomCode,
                    teamAName = TeamId.TEAM_A.scoreboardTitle,
                    teamBName = TeamId.TEAM_B.scoreboardTitle,
                    teamAScore = nextState.teamAScore,
                    teamBScore = nextState.teamBScore,
                    winnerTeam = nextState.matchWinner.name,
                    summary = "${nextState.variant.titlePt} (${nextState.mode.titlePt}): ${nextState.teamAScore} x ${nextState.teamBScore}",
                    currentMatchesPlayed = profile?.matchesPlayed ?: 0L,
                    currentMatchesWon = profile?.matchesWon ?: 0L
                )
            }
        }

        scheduleBotActionIfNeeded()
    }

    private fun scheduleBotActionIfNeeded() {
        botTurnJob?.cancel()
        val state = _matchState.value
        if (state.isMatchOver || state.isHandOver) return

        val pending = state.pendingTrucoCall
        if (pending != null && pending.callerTeam == TeamId.TEAM_A) {
            botTurnJob = viewModelScope.launch {
                delay(900)
                val current = _matchState.value
                if (current.pendingTrucoCall?.callerTeam == TeamId.TEAM_A) {
                    val accept = TrucoEngine.shouldBotAcceptTruco(current, TeamId.TEAM_B)
                    val updated = if (accept) {
                        TrucoEngine.acceptTrucoCall(current)
                    } else {
                        TrucoEngine.foldTrucoCall(current)
                    }
                    applyNewMatchState(updated)
                }
            }
            return
        }

        if (pending != null && pending.callerTeam == TeamId.TEAM_B) {
            return
        }

        val activeSeatIndex = state.currentTurnSeat
        val activeSeat = state.seats.getOrNull(activeSeatIndex) ?: return
        if (!activeSeat.isHuman) {
            botTurnJob = viewModelScope.launch {
                _matchState.value = _matchState.value.let { s ->
                    s.copy(
                        seats = s.seats.map {
                            if (it.seatIndex == activeSeatIndex) it.copy(isSpeaking = true) else it.copy(isSpeaking = false)
                        }
                    )
                }
                delay(750)
                val latest = _matchState.value
                if (latest.isHandOver || latest.isMatchOver || latest.currentTurnSeat != activeSeatIndex) return@launch

                val cleaned = latest.copy(
                    seats = latest.seats.map {
                        if (it.seatIndex == activeSeatIndex) it.copy(isSpeaking = false) else it
                    }
                )

                val bestCardIdx = TrucoEngine.chooseBestBotCardIndex(cleaned, activeSeatIndex)
                voiceAndSound.playCardSlapSound()
                val afterPlay = TrucoEngine.playCard(
                    state = cleaned,
                    seatIndex = activeSeatIndex,
                    cardIndex = bestCardIdx,
                    faceDown = false
                )
                applyNewMatchState(afterPlay)
            }
        }
    }

    fun saveAvatarCustomization(
        displayName: String,
        avatar: AvatarVisualConfig,
        sensitivityPercent: Int
    ) {
        viewModelScope.launch {
            cameraController.sensitivityPercent = sensitivityPercent
            val res = repository.updateAvatarAndPreferences(
                displayName = displayName,
                avatar = avatar,
                cameraSensitivityPercent = sensitivityPercent
            )
            if (res.isSuccess) {
                val current = _matchState.value
                val updatedSeats = current.seats.map {
                    if (it.seatIndex == 0) it.copy(displayName = displayName, avatar = avatar) else it
                }
                _matchState.value = current.copy(seats = updatedSeats)
                showBanner("Avatar 3D e preferências salvos na nuvem!")
            } else {
                showBanner("Não foi possível salvar: ${res.exceptionOrNull()?.localizedMessage}")
            }
        }
    }

    fun createOnlineRoom(
        customCode: String,
        visibility: String
    ) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        val hostName = profile?.displayName ?: "Truqueiro"
        viewModelScope.launch {
            val res = repository.createOnlineTrucoRoom(
                roomCode = customCode,
                hostName = hostName,
                mode = _selectedMode.value.id,
                variant = _selectedVariant.value.name,
                visibility = visibility,
                environmentId = _selectedEnvironmentId.value
            )
            res.onSuccess { createdCode ->
                showBanner("Mesa online '$createdCode' criada! Entrando na mesa 3D...")
                start3DMatch(customRoomCode = createdCode)
            }.onFailure { err ->
                showBanner("Falha ao criar mesa: ${err.localizedMessage}")
            }
        }
    }

    fun joinOnlineRoom(roomCodeInput: String) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        val playerName = profile?.displayName ?: "Truqueiro"
        viewModelScope.launch {
            val res = repository.joinTrucoRoomByCode(roomCodeInput, playerName)
            res.onSuccess { room ->
                val mode = MatchMode.entries.firstOrNull { it.id == room.mode } ?: MatchMode.TRIO_3V3
                val variant = TrucoVariant.entries.firstOrNull { it.name == room.variant } ?: TrucoVariant.PAULISTA
                _selectedMode.value = mode
                _selectedVariant.value = variant
                showBanner("Conectado à mesa '${room.roomCode}' (${room.seatNames.size} jogadores)!")
                start3DMatch(
                    customRoomCode = room.roomCode,
                    customSeatNames = room.seatNames
                )
            }.onFailure { err ->
                showBanner("Erro ao entrar na mesa: ${err.localizedMessage}")
            }
        }
    }

    fun blockOrReportPlayer(
        targetPlayerId: String,
        targetPlayerName: String,
        actionType: String,
        reason: String
    ) {
        viewModelScope.launch {
            val res = repository.submitModerationAction(
                targetPlayerId = targetPlayerId,
                targetPlayerName = targetPlayerName,
                actionType = actionType,
                reason = reason
            )
            if (res.isSuccess) {
                val label = if (actionType == "REPORT") "Denúncia registrada" else "Jogador bloqueado e silenciado"
                showBanner("$label contra $targetPlayerName.")
            } else {
                showBanner("Falha ao registrar ação de segurança.")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        botTurnJob?.cancel()
        voiceAndSound.stopMicrophone()
    }
}
