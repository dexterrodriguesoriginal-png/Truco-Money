package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.audio.VoiceAndSoundManager
import com.example.domain.GraphicsQuality
import com.example.domain.SeatPlayer
import com.example.domain.SubRoundOutcome
import com.example.domain.TeamId
import com.example.domain.TrucoCard
import com.example.domain.TrucoEngine
import com.example.domain.TrucoMatchState
import com.example.scene3d.TrucoTableGLRenderer
import com.example.scene3d.TrucoTableGLSurfaceView
import com.example.ui.theme.BotecoBgDark
import com.example.ui.theme.CrimsonTruco
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextCream
import com.example.ui.theme.TextMuted
import kotlin.math.abs

@Composable
fun Match3DScreen(
    viewModel: TrucoViewModel,
    onExitMatch: () -> Unit
) {
    BackHandler {
        onExitMatch()
    }

    val context = LocalContext.current
    val matchState by viewModel.matchState.collectAsStateWithLifecycle()
    val showCameraHint by viewModel.showCameraHint.collectAsStateWithLifecycle()
    val cameraYawDeg by viewModel.cameraYawDeg.collectAsStateWithLifecycle()
    val graphicsQuality by viewModel.graphicsQuality.collectAsStateWithLifecycle()
    val isMicEnabled by viewModel.voiceAndSound.isMicEnabled.collectAsStateWithLifecycle()
    val voiceAmplitude by viewModel.voiceAndSound.voiceAmplitude.collectAsStateWithLifecycle()
    val isSoundEnabled by viewModel.voiceAndSound.isSoundEffectsEnabled.collectAsStateWithLifecycle()

    var viewportWidthPx by remember { mutableIntStateOf(1080) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showRulesDialog by remember { mutableStateOf(false) }
    var showMicExplanationDialog by remember { mutableStateOf(false) }
    var selectedPlayerForModeration by remember { mutableStateOf<SeatPlayer?>(null) }

    val glRenderer = remember(context) {
        TrucoTableGLRenderer(context.applicationContext, viewModel.cameraController)
    }

    // Keep renderer synchronized with match state, graphics quality, and voice amplitude
    glRenderer.matchState = matchState
    glRenderer.isAvatarPreviewMode = false
    glRenderer.localVoiceAmplitude = voiceAmplitude
    glRenderer.graphicsQuality = graphicsQuality

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.voiceAndSound.setMicrophoneActive(active = true, hasRecordPermission = true)
        } else {
            viewModel.showBanner("Permissão de microfone recusada. Use as reações rápidas na mesa!")
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.voiceAndSound.stopMicrophone()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BotecoBgDark)
            .onSizeChanged { viewportWidthPx = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    viewModel.onCameraDragged(
                        deltaX = dragAmount.x,
                        screenWidthPx = viewportWidthPx.toFloat(),
                        deltaY = dragAmount.y
                    )
                }
            }
            .testTag("match_3d_viewport")
    ) {
        // 1. Real-Time 3D OpenGL ES 2.0 Scene (Photorealistic PBR Boteco, Round Wood Table, Lathe Props & Characters)
        AndroidView(
            factory = { ctx ->
                TrucoTableGLSurfaceView(ctx, glRenderer)
            },
            update = { view ->
                view.renderer.matchState = matchState
                view.renderer.localVoiceAmplitude = voiceAmplitude
                view.renderer.graphicsQuality = graphicsQuality
            },
            modifier = Modifier.fillMaxSize()
        )

        // 2. 3D-Projected Floating Character Nameplates with Circular Badge & Green Voice Waveform
        Floating3DCharacterNameplatesOverlay(
            state = matchState,
            cameraYawDeg = cameraYawDeg,
            onPlayerModerateClick = { seatPlayer ->
                if (!seatPlayer.isHuman) {
                    selectedPlayerForModeration = seatPlayer
                }
            }
        )

        // 3. Fixed Top Cinematic HUD Overlay (TRUCO MONEY Crest, ESPADILHA vs COPO DE LEITE Scoreboard & Controls)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TopCinematicScoreboardBar(
                state = matchState,
                isMicEnabled = isMicEnabled,
                voiceAmplitude = voiceAmplitude,
                isSoundEnabled = isSoundEnabled,
                onToggleMic = {
                    if (isMicEnabled) {
                        viewModel.voiceAndSound.stopMicrophone()
                    } else {
                        val hasPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) {
                            viewModel.voiceAndSound.setMicrophoneActive(true, true)
                        } else {
                            showMicExplanationDialog = true
                        }
                    }
                },
                onToggleSound = { viewModel.voiceAndSound.toggleSoundEffects() },
                onRecenterCamera = { viewModel.recenterCameraToFront() },
                onOpenRules = { showRulesDialog = true },
                onOpenSettings = { showSettingsDialog = true },
                onExitMatch = onExitMatch
            )

            Spacer(modifier = Modifier.height(3.dp))

            // Camera Panorama Direction Indicator & Seated Players Strip
            CameraPanoramaCompassBar(
                state = matchState,
                cameraYawDeg = cameraYawDeg,
                localVoiceAmplitude = voiceAmplitude,
                onPlayerModerateClick = { seatPlayer ->
                    if (!seatPlayer.isHuman) {
                        selectedPlayerForModeration = seatPlayer
                    }
                }
            )

            // Initial First-Person Camera Onboarding Hint
            AnimatedVisibility(visible = showCameraHint) {
                Surface(
                    color = Color(0xCC120D08),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, GoldPrimary),
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .testTag("camera_drag_hint_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Swipe,
                            contentDescription = null,
                            tint = GoldPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.camera_drag_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextCream
                        )
                    }
                }
            }
        }

        // 4. Fixed Bottom HUD Overlay in Thumb Reach (First-Person Hands, Fanned Vintage Cards, "Você" Badge & Beveled Buttons)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0x88110A05),
                            Color(0xE60D0704)
                        )
                    )
                )
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Compact Round Status & Table Cards Pill
            RoundStatusAndTableCardsStrip(state = matchState)

            Spacer(modifier = Modifier.height(4.dp))

            // Quick Social Reactions Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VoiceAndSoundManager.QUICK_REACTIONS.forEach { reaction ->
                    Surface(
                        color = Color(0xCC1E140C),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { viewModel.triggerQuickReaction(reaction) }
                    ) {
                        Text(
                            text = reaction,
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldAccent,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Player's Foreground Fanned Vintage Cards held by First-Person Hands
            val mySeat = matchState.seats.firstOrNull()
            val myHand = mySeat?.hand ?: emptyList()

            if (myHand.isNotEmpty() && !matchState.isHandOver && !matchState.isMatchOver) {
                FirstPersonHandsAndFannedCards(
                    hand = myHand,
                    selectedCardIndex = matchState.selectedCardIndex,
                    variant = matchState.variant,
                    viraCard = matchState.viraCard,
                    onSelectCard = { idx -> viewModel.selectCardInHand(idx) }
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Reference-Style Bottom Action Bar: "Você" + "SUA VEZ" row above wide "JOGAR CARTA" & "PEDIR TRUCO" buttons
            CinematicBottomActionBar(
                state = matchState,
                localVoiceAmplitude = voiceAmplitude,
                isMicEnabled = isMicEnabled,
                onPlayCard = { faceDown -> viewModel.playSelectedHumanCard(faceDown = faceDown) },
                onCallTrucoOrRaise = { viewModel.onHumanCallTrucoOrRaise() },
                onAcceptTruco = { viewModel.onHumanAcceptTruco() },
                onFoldTruco = { viewModel.onHumanFoldTruco() },
                onNextHandOrRematch = { viewModel.startNextHandOrRematch() }
            )
        }
    }

    // Microphone Permission Explanation Dialog
    if (showMicExplanationDialog) {
        AlertDialog(
            onDismissRequest = { showMicExplanationDialog = false },
            title = { Text("Conversa por Voz e Lip-Sync 3D") },
            text = {
                Text(stringResource(R.string.mic_permission_rationale))
            },
            confirmButton = {
                Button(
                    onClick = {
                        showMicExplanationDialog = false
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                ) {
                    Text("Autorizar Microfone")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMicExplanationDialog = false }) {
                    Text("Continuar Sem Voz")
                }
            }
        )
    }

    // Graphics Quality & 3D Camera Settings Dialog
    if (showSettingsDialog) {
        GraphicsAndCameraSettingsDialog(
            currentQuality = graphicsQuality,
            initialSensitivityPercent = viewModel.cameraController.sensitivityPercent,
            onSelectQuality = { viewModel.setGraphicsQuality(it) },
            onUpdateSensitivity = { viewModel.updateCameraSensitivity(it) },
            onRecenterCamera = {
                viewModel.recenterCameraToFront()
                showSettingsDialog = false
            },
            onDismiss = { showSettingsDialog = false }
        )
    }

    // Official Truco Rules Dialog
    if (showRulesDialog) {
        AlertDialog(
            onDismissRequest = { showRulesDialog = false },
            title = { Text("Regras Oficiais: ${matchState.variant.titlePt}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    matchState.variant.rulesBullets.forEach { bullet ->
                        Text(
                            text = "• $bullet",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showRulesDialog = false }) {
                    Text("Entendi")
                }
            }
        )
    }

    // Block / Report Player Social Safety Dialog
    val targetPlayer = selectedPlayerForModeration
    if (targetPlayer != null) {
        AlertDialog(
            onDismissRequest = { selectedPlayerForModeration = null },
            title = { Text("Segurança Social: ${targetPlayer.displayName}") },
            text = {
                Text("Você pode silenciar/bloquear este jogador ou enviar uma denúncia de conduta para a moderação.")
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            viewModel.blockOrReportPlayer(
                                targetPlayerId = targetPlayer.playerId,
                                targetPlayerName = targetPlayer.displayName,
                                actionType = "BLOCK",
                                reason = "Bloqueado pelo jogador durante a partida"
                            )
                            selectedPlayerForModeration = null
                        }
                    ) {
                        Text("Bloquear")
                    }
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonTruco),
                        onClick = {
                            viewModel.blockOrReportPlayer(
                                targetPlayerId = targetPlayer.playerId,
                                targetPlayerName = targetPlayer.displayName,
                                actionType = "REPORT",
                                reason = "Denúncia de abuso/spam na mesa"
                            )
                            selectedPlayerForModeration = null
                        }
                    ) {
                        Text("Denunciar")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedPlayerForModeration = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun Floating3DCharacterNameplatesOverlay(
    state: TrucoMatchState,
    cameraYawDeg: Float,
    onPlayerModerateClick: (SeatPlayer) -> Unit
) {
    val seatAngles = when (state.seats.size) {
        2 -> listOf(0f, 0f)
        4 -> listOf(0f, -45f, 0f, 45f)
        else -> listOf(0f, -52f, -26f, 0f, 26f, 52f)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenW = maxWidth
        val screenH = maxHeight

        state.seats.forEachIndexed { idx, seat ->
            if (idx == 0) return@forEachIndexed
            val seatAngle = seatAngles.getOrElse(idx) { 0f }
            val relativeDeg = seatAngle - cameraYawDeg
            if (abs(relativeDeg) <= 44f) {
                val normX = (0.5f + (relativeDeg / 78f)).coerceIn(0.12f, 0.88f)
                val xOffset = (screenW * normX) - 56.dp
                // Positioned above shoulder level so character faces in the 3D viewport remain 100% unobstructed
                val yOffset = screenH * 0.19f + (if (idx % 2 == 0) 18.dp else 0.dp)

                val isAlly = seat.team == TeamId.TEAM_A
                val roleLabel = if (isAlly) "(EQUIPE)" else "(ADVERSÁRIO)"
                val isTurn = state.currentTurnSeat == seat.seatIndex && !state.isHandOver && !state.isMatchOver

                Surface(
                    color = Color(0xBF100B07),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        width = if (isTurn) 1.5.dp else 1.dp,
                        color = if (isTurn) GoldPrimary else if (isAlly) SuccessGreen else GoldPrimary.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier
                        .offset(x = xOffset, y = yOffset)
                        .clip(RoundedCornerShape(50))
                        .clickable { onPlayerModerateClick(seat) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(Color(0xFF5A3E24), Color(0xFF1E130B))
                                    )
                                )
                                .border(1.dp, if (isAlly) SuccessGreen else GoldPrimary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = seat.displayName.take(1).uppercase(),
                                color = GoldAccent,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp
                            )
                        }

                        Spacer(modifier = Modifier.width(5.dp))

                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = seat.displayName,
                                    color = TextCream,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                                VoiceEqualizerBars(isActive = seat.isSpeaking || isTurn)
                            }
                            Text(
                                text = seat.lastReactionText ?: roleLabel,
                                color = if (seat.lastReactionText != null) GoldPrimary else TextMuted,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceEqualizerBars(isActive: Boolean) {
    val heights = if (isActive) {
        listOf(4.dp, 8.dp, 6.dp, 10.dp, 7.dp, 9.dp, 5.dp)
    } else {
        listOf(2.dp, 5.dp, 3.dp, 6.dp, 4.dp, 5.dp, 2.dp)
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(1.2.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(10.dp)
    ) {
        heights.forEach { barH ->
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(barH)
                    .clip(RoundedCornerShape(1.dp))
                    .background(if (isActive) Color(0xFF45F068) else Color(0x9935B852))
            )
        }
    }
}

@Composable
private fun TopCinematicScoreboardBar(
    state: TrucoMatchState,
    isMicEnabled: Boolean,
    voiceAmplitude: Float,
    isSoundEnabled: Boolean,
    onToggleMic: () -> Unit,
    onToggleSound: () -> Unit,
    onRecenterCamera: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenSettings: () -> Unit,
    onExitMatch: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Row 1: Left TRUCO MONEY Crest + ONLINE Status | Right Utility Controls (Always fits phone width!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = Color(0xE6142818),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.2.dp, GoldPrimary)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "A♠ 7♥",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = GoldAccent
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "TRUCO MONEY",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = GoldPrimary
                        )
                    }
                }

                Surface(
                    color = Color(0xCC0D0A07),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, Color(0x44FFFFFF))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(SuccessGreen)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "SALA ${state.roomCode}",
                            fontSize = 9.sp,
                            color = TextCream
                        )
                    }
                }
            }

            // Right Utility Controls
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                IconButton(
                    onClick = onToggleMic,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("btn_toggle_mic")
                ) {
                    Icon(
                        imageVector = if (isMicEnabled) Icons.Default.Mic else Icons.Default.MicOff,
                        contentDescription = if (isMicEnabled) "Desligar Microfone" else "Ativar Microfone",
                        tint = if (isMicEnabled && voiceAmplitude > 0.08f) SuccessGreen
                        else if (isMicEnabled) GoldPrimary
                        else TextMuted,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(
                    onClick = onToggleSound,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = if (isSoundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = "Alternar Som",
                        tint = if (isSoundEnabled) GoldAccent else TextMuted,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(
                    onClick = onRecenterCamera,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("btn_recenter_camera")
                ) {
                    Icon(
                        imageVector = Icons.Default.CenterFocusStrong,
                        contentDescription = "Centralizar Câmera na Frente",
                        tint = GoldPrimary,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(
                    onClick = onOpenRules,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Regras da Variante",
                        tint = TextCream,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("btn_camera_settings")
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Qualidade Gráfica e Câmera 3D",
                        tint = TextCream,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(
                    onClick = onExitMatch,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("btn_exit_table")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = "Sair da Mesa",
                        tint = CrimsonTruco,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // Row 2: Centered Reference-Style Beveled Scoreboard (ESPADILHA [3] | [0] COPO DE LEITE + "1 PONTO")
        Surface(
            color = Color(0xEE18110C),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.4.dp, GoldPrimary)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                // Left Team: ESPADILHA (Crimson Gradient Pill)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF5A1111), Color(0xFF8C1C1C))
                            )
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = TeamId.TEAM_A.scoreboardTitle,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextCream,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${state.teamAScore}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = GoldAccent
                        )
                    }
                }

                Text(
                    text = " | ",
                    color = GoldPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )

                // Right Team: COPO DE LEITE (Dark Slate Gradient Pill)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF1F262E), Color(0xFF12171C))
                            )
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${state.teamBScore}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = GoldAccent
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = TeamId.TEAM_B.scoreboardTitle,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextCream,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Gold Beveled Sub-Pill: "1 PONTO" / "3 PONTOS" + Vaza Dots
        Surface(
            color = Color(0xFF281B0B),
            shape = RoundedCornerShape(bottomStart = 9.dp, bottomEnd = 9.dp),
            border = BorderStroke(1.dp, GoldPrimary)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val pointLabel = if (state.currentStakes == 1) "1 PONTO" else "${state.currentStakes} PONTOS"
                Text(
                    text = pointLabel,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = GoldAccent
                )
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (vazaIdx in 0..2) {
                        val outcome = state.subRoundOutcomes.getOrNull(vazaIdx)
                        val dotColor = when (outcome) {
                            SubRoundOutcome.TEAM_A -> SuccessGreen
                            SubRoundOutcome.TEAM_B -> CrimsonTruco
                            SubRoundOutcome.TIE -> GoldPrimary
                            null -> Color(0x55FFFFFF)
                        }
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraPanoramaCompassBar(
    state: TrucoMatchState,
    cameraYawDeg: Float,
    localVoiceAmplitude: Float,
    onPlayerModerateClick: (SeatPlayer) -> Unit
) {
    val directionLabel = when {
        cameraYawDeg < -18f -> "← ESQUERDA (${cameraYawDeg.toInt()}°)"
        cameraYawDeg > 18f -> "DIREITA (+${cameraYawDeg.toInt()}°) →"
        else -> "VISÃO CENTRAL (${cameraYawDeg.toInt()}°)"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = Color(0xBF1B120B),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f))
        ) {
            Text(
                text = directionLabel,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = GoldAccent,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }

        state.seats.forEach { seat ->
            val isTurn = state.currentTurnSeat == seat.seatIndex && !state.isHandOver && !state.isMatchOver
            val isSpeakingNow = if (seat.isHuman) localVoiceAmplitude > 0.08f else seat.isSpeaking
            val teamColor = if (seat.team == TeamId.TEAM_A) SuccessGreen else CrimsonTruco

            Surface(
                color = if (isTurn) Color(0xE62B1F11) else Color(0xA6120C07),
                shape = RoundedCornerShape(50),
                border = BorderStroke(
                    width = if (isTurn) 1.4.dp else 1.dp,
                    color = if (isTurn) GoldPrimary else teamColor.copy(alpha = 0.5f)
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable { onPlayerModerateClick(seat) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(teamColor)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (seat.isHuman) "Você" else seat.displayName,
                        fontSize = 10.sp,
                        fontWeight = if (isTurn) FontWeight.Bold else FontWeight.Medium,
                        color = if (isTurn) GoldAccent else TextCream
                    )
                    if (isSpeakingNow) {
                        Spacer(modifier = Modifier.width(4.dp))
                        VoiceEqualizerBars(isActive = true)
                    }
                    if (!seat.isHuman) {
                        Spacer(modifier = Modifier.width(3.dp))
                        Icon(
                            imageVector = Icons.Default.Report,
                            contentDescription = "Bloquear ou Denunciar",
                            tint = TextMuted.copy(alpha = 0.7f),
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundStatusAndTableCardsStrip(state: TrucoMatchState) {
    Surface(
        color = Color(0xCC160E08),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val viraBadge = if (state.viraCard != null && state.manilhaRankPaulista != null) {
                    "Vira: ${state.viraCard.code} • Manilha: ${state.manilhaRankPaulista.symbol}"
                } else {
                    "Truco Mineiro • Manilhas Fixas (4♣ 7♥ A♠ 7♦)"
                }
                Text(
                    text = viraBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = GoldAccent
                )
                Text(
                    text = "${state.subRoundNumber}ª Vaza • ${state.mode.titlePt}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }

            Text(
                text = state.statusMessage,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = TextCream,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (state.cardsOnTable.isNotEmpty()) {
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.cardsOnTable.forEach { played ->
                        val cardLabel = if (played.isFaceDown) "🂠 Encoberta" else played.card.code
                        val cColor = if (played.team == TeamId.TEAM_A) SuccessGreen else CrimsonTruco
                        Surface(
                            color = Color(0xFF21160D),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, cColor)
                        ) {
                            Text(
                                text = "${played.playerName}: $cardLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextCream,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FirstPersonHandsAndFannedCards(
    hand: List<TrucoCard>,
    selectedCardIndex: Int,
    variant: com.example.domain.TrucoVariant,
    viraCard: TrucoCard?,
    onSelectCard: (Int) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(136.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Fanned Vintage Aged-Parchment Cards (3♣, 7♥, A♠ style from reference image)
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.padding(bottom = 10.dp)
        ) {
            hand.forEachIndexed { idx, card ->
                val isSelected = idx == selectedCardIndex
                val manilhaTitle = TrucoEngine.getManilhaTitlePt(
                    card = card,
                    variant = variant,
                    viraCard = viraCard
                )
                val fanAngle = when (hand.size) {
                    3 -> (idx - 1) * 11f
                    2 -> (idx - 0.5f) * 10f
                    else -> 0f
                }
                val fanOffsetX = when (hand.size) {
                    3 -> ((idx - 1) * -10).dp
                    else -> 0.dp
                }
                val liftY = if (isSelected) (-12).dp else 0.dp

                VintageFannedCardItem(
                    card = card,
                    isSelected = isSelected,
                    manilhaBadge = manilhaTitle,
                    rotationDeg = fanAngle,
                    onClick = { onSelectCard(idx) },
                    testTag = "player_card_$idx",
                    modifier = Modifier.offset(x = fanOffsetX, y = liftY)
                )
            }
        }

        // First-Person Hands & Wristwatch Forearm Silhouette gripping the fanned cards
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 36.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.Bottom
        ) {
            Box(
                modifier = Modifier
                    .width(90.dp)
                    .height(20.dp)
                    .offset(x = 18.dp, y = 4.dp)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 16.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color(0xFF2B1D14),
                                Color(0xFF9E6B47),
                                Color(0xFFB87F58)
                            )
                        )
                    )
                    .border(1.dp, Color(0x553A2110), RoundedCornerShape(topStart = 20.dp, topEnd = 16.dp))
            )
            Spacer(modifier = Modifier.width(24.dp))
            Box(
                modifier = Modifier
                    .width(84.dp)
                    .height(20.dp)
                    .offset(x = (-18).dp, y = 4.dp)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 20.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color(0xFFB87F58),
                                Color(0xFF9E6B47),
                                Color(0xFF7A4E31)
                            )
                        )
                    )
                    .border(1.dp, Color(0x553A2110), RoundedCornerShape(topStart = 16.dp, topEnd = 20.dp))
            )
        }
    }
}

@Composable
private fun VintageFannedCardItem(
    card: TrucoCard,
    isSelected: Boolean,
    manilhaBadge: String?,
    rotationDeg: Float,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val suitColor = if (card.isRed) Color(0xFFB8201A) else Color(0xFF171614)
    val borderColor = when {
        isSelected -> GoldPrimary
        manilhaBadge != null -> GoldAccent
        else -> Color(0xFF8C7A5B)
    }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFFEBDDC3)
        ),
        border = BorderStroke(if (isSelected) 2.5.dp else 1.2.dp, borderColor),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (isSelected) 14.dp else 6.dp
        ),
        modifier = modifier
            .graphicsLayer {
                rotationZ = rotationDeg
            }
            .width(if (isSelected) 84.dp else 78.dp)
            .height(if (isSelected) 120.dp else 112.dp)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFF3E7CE),
                            Color(0xFFE5D4B3),
                            Color(0xFFD6C19A)
                        )
                    )
                )
                .padding(6.dp)
        ) {
            Column(
                modifier = Modifier.align(Alignment.TopStart),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = card.rank.symbol,
                    color = suitColor,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    lineHeight = 18.sp
                )
                Text(
                    text = card.suit.symbol,
                    color = suitColor,
                    fontSize = 15.sp,
                    lineHeight = 15.sp
                )
            }

            if (manilhaBadge != null) {
                Surface(
                    color = Color(0xFF281B0B),
                    shape = RoundedCornerShape(5.dp),
                    border = BorderStroke(1.dp, GoldPrimary),
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Text(
                        text = manilhaBadge.substringBefore(" "),
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldAccent,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }

            Text(
                text = card.suit.symbol,
                color = suitColor,
                fontSize = 34.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center)
            )

            Text(
                text = "${card.rank.symbol}${card.suit.symbol}",
                color = suitColor,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                modifier = Modifier.align(Alignment.BottomEnd)
            )
        }
    }
}

@Composable
private fun CinematicBottomActionBar(
    state: TrucoMatchState,
    localVoiceAmplitude: Float,
    isMicEnabled: Boolean,
    onPlayCard: (faceDown: Boolean) -> Unit,
    onCallTrucoOrRaise: () -> Unit,
    onAcceptTruco: () -> Unit,
    onFoldTruco: () -> Unit,
    onNextHandOrRematch: () -> Unit
) {
    // 1. Hand Over or Match Over state
    if (state.isHandOver || state.isMatchOver) {
        Button(
            onClick = onNextHandOrRematch,
            colors = ButtonDefaults.buttonColors(
                containerColor = GoldPrimary,
                contentColor = Color(0xFF1A1300)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("btn_next_hand")
        ) {
            Text(
                text = if (state.isMatchOver) "JOGAR REVANCHE NA MESA 3D" else "PRÓXIMA MÃO",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
        }
        return
    }

    // 2. Pending Truco Call from Opponents -> Show ACEITAR / CORRER / AUMENTAR
    val pending = state.pendingTrucoCall
    if (pending != null && pending.callerTeam == TeamId.TEAM_B) {
        val nextRaise = TrucoEngine.getNextStakes(pending.proposedStakes, state.variant)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onAcceptTruco,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF1F6E27),
                    contentColor = TextCream
                ),
                border = BorderStroke(1.5.dp, GoldPrimary),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_accept_truco")
            ) {
                Text(stringResource(R.string.btn_accept_truco), fontWeight = FontWeight.ExtraBold)
            }
            OutlinedButton(
                onClick = onFoldTruco,
                border = BorderStroke(1.5.dp, CrimsonTruco),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_run_truco")
            ) {
                Text(stringResource(R.string.btn_run_truco), color = CrimsonTruco, fontWeight = FontWeight.ExtraBold)
            }
            if (nextRaise != null) {
                Button(
                    onClick = onCallTrucoOrRaise,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF8B1A1A),
                        contentColor = TextCream
                    ),
                    border = BorderStroke(1.5.dp, GoldPrimary),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("VALE $nextRaise!", fontWeight = FontWeight.ExtraBold)
                }
            }
        }
        return
    }

    // 3. Mobile-Responsive Reference Layout (matches right-side phone mockup in image_1f107d80.png):
    // Row A: "Você" badge + "SUA VEZ" gold emblem + optional "ENCOBERTA" chip
    // Row B: Full-width [ JOGAR CARTA ] and [ PEDIR TRUCO ] beveled buttons so text NEVER truncates!
    val isMyTurn = state.currentTurnSeat == 0 && pending == null
    val nextStakes = TrucoEngine.getNextStakes(state.currentStakes, state.variant)
    val baseStakes = state.variant.stakesLadder.first()
    val maoEspecial = TrucoEngine.WINNING_SCORE - baseStakes
    val canCallTruco = isMyTurn &&
        nextStakes != null &&
        state.lastCallerTeam != TeamId.TEAM_A &&
        state.teamAScore < maoEspecial &&
        state.teamBScore < maoEspecial

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Row A: "Você" badge + "SUA VEZ" gold emblem + optional "ENCOBERTA" chip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left "Você" Portrait Badge
            Surface(
                color = Color(0xD9120C07),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.2.dp, GoldPrimary)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF3A2818))
                            .border(1.dp, GoldPrimary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = GoldAccent,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Você",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextCream
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    VoiceEqualizerBars(isActive = isMicEnabled && localVoiceAmplitude > 0.06f)
                }
            }

            // Center Gold Beveled "SUA VEZ" Emblem
            Surface(
                color = if (isMyTurn) Color(0xFF332208) else Color(0x991A120A),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.4.dp, if (isMyTurn) GoldAccent else GoldPrimary.copy(alpha = 0.4f))
            ) {
                Text(
                    text = if (isMyTurn) "SUA VEZ" else "AGUARDE A VEZ",
                    color = if (isMyTurn) GoldAccent else TextMuted,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                )
            }

            // Right Optional "JOGAR ENCOBERTA" Pill on 2nd or 3rd sub-round
            if (state.subRoundNumber > 1) {
                Surface(
                    color = if (isMyTurn) Color(0xFF1E3524) else Color(0x66152218),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(enabled = isMyTurn) { onPlayCard(true) }
                        .testTag("btn_play_hidden_card")
                ) {
                    Text(
                        text = "🂠 ENCOBERTA",
                        color = if (isMyTurn) GoldAccent else TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(48.dp))
            }
        }

        // Row B: Wide Beveled "JOGAR CARTA" and "PEDIR TRUCO" Buttons (Never truncated!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { onPlayCard(false) },
                enabled = isMyTurn,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF1F6E24),
                    contentColor = TextCream,
                    disabledContainerColor = Color(0x6619381B),
                    disabledContentColor = TextMuted
                ),
                border = BorderStroke(1.5.dp, GoldPrimary),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_play_card")
            ) {
                Icon(
                    imageVector = Icons.Default.Style,
                    contentDescription = null,
                    tint = GoldAccent,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.btn_play_card),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }

            Button(
                onClick = onCallTrucoOrRaise,
                enabled = canCallTruco,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF8E1B1B),
                    contentColor = TextCream,
                    disabledContainerColor = Color(0x664A1515),
                    disabledContentColor = TextMuted
                ),
                border = BorderStroke(1.5.dp, GoldPrimary),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_call_truco")
            ) {
                Icon(
                    imageVector = Icons.Default.Campaign,
                    contentDescription = null,
                    tint = GoldAccent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (nextStakes != null) TrucoEngine.getTrucoCallLabelPt(nextStakes) else stringResource(R.string.btn_call_truco),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GraphicsAndCameraSettingsDialog(
    currentQuality: GraphicsQuality,
    initialSensitivityPercent: Int,
    onSelectQuality: (GraphicsQuality) -> Unit,
    onUpdateSensitivity: (Int) -> Unit,
    onRecenterCamera: () -> Unit,
    onDismiss: () -> Unit
) {
    var sliderSens by remember { mutableIntStateOf(initialSensitivityPercent) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Qualidade Gráfica 3D e Câmera") },
        text = {
            Column {
                Text(
                    text = "Qualidade Gráfica e Iluminação PBR:",
                    style = MaterialTheme.typography.titleMedium,
                    color = GoldPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GraphicsQuality.entries.forEach { preset ->
                        FilterChip(
                            selected = currentQuality == preset,
                            onClick = { onSelectQuality(preset) },
                            label = { Text(preset.titlePt) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GoldPrimary,
                                selectedLabelColor = Color(0xFF1A1300)
                            ),
                            modifier = Modifier.testTag("quality_chip_${preset.name}")
                        )
                    }
                }
                Text(
                    text = currentQuality.descriptionPt,
                    style = MaterialTheme.typography.bodySmall,
                    color = GoldAccent
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Sensibilidade do giro da câmera em 1ª pessoa: $sliderSens%",
                    style = MaterialTheme.typography.titleMedium
                )
                Slider(
                    value = sliderSens.toFloat(),
                    onValueChange = {
                        sliderSens = it.toInt()
                        onUpdateSensitivity(sliderSens)
                    },
                    valueRange = 20f..200f
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "• Arraste horizontalmente para olhar Pedrão, Rogério, Toninho, Marcão e Neco ao redor da mesa (±78°).\n• Mesmo na qualidade Baixa, os modelos humanos mantêm anatomia natural e texturas fotorrealistas sem blocos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Fechar")
            }
        },
        dismissButton = {
            TextButton(onClick = onRecenterCamera) {
                Text("Centralizar Visão")
            }
        }
    )
}
