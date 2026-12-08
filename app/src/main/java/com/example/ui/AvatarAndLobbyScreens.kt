package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.MatchHistoryRecord
import com.example.data.ModerationLog
import com.example.data.TrucoRoom
import com.example.data.UserProfile
import com.example.data.attemptAutoSignIn
import com.example.data.onGoogleSignInClicked
import com.example.data.signOut
import com.example.domain.AvatarVisualConfig
import com.example.domain.MatchMode
import com.example.domain.TrucoVariant
import com.example.scene3d.FirstPersonCameraController
import com.example.scene3d.TrucoTableGLRenderer
import com.example.scene3d.TrucoTableGLSurfaceView
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.BotecoBgDark
import com.example.ui.theme.BotecoCardDark
import com.example.ui.theme.BotecoSurfaceDark
import com.example.ui.theme.CrimsonTruco
import com.example.ui.theme.FeltEmerald
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextCream
import com.example.ui.theme.TextMuted

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = BotecoBgDark
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = BotecoSurfaceDark),
                border = BorderStroke(1.5.dp, GoldPrimary.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_boteco_hero_1796742505667),
                        contentDescription = "Mesa de Truco 3D no Boteco Brasileiro",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    Surface(
                        color = FeltEmerald,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "TRUCO SOCIAL 3D • CÂMERA EM 1ª PESSOA",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldAccent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "TRUCO MONEY",
                        style = MaterialTheme.typography.displayLarge,
                        color = GoldPrimary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Sente-se à mesa em 3D, personalize seu avatar, olhe ao redor do boteco e jogue Truco Paulista ou Mineiro (1x1, Duplas e Trios de 6 lugares) com seus amigos.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextMuted,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(22.dp))

                    Button(
                        onClick = {
                            isLoading = true
                            errorMessage = null
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isLoading = false
                                }
                            )
                        },
                        enabled = !isLoading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldPrimary,
                            contentColor = Color(0xFF1A1300)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = Color(0xFF1A1300),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.btn_sign_in_google),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }

                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CrimsonTruco,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = stringResource(R.string.demo_coins_disclaimer),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun MainFeatureScreen(
    viewModel: TrucoViewModel,
    onSignOutRequested: () -> Unit
) {
    val destination by viewModel.currentDestination.collectAsStateWithLifecycle()
    val toastBanner by viewModel.toastBanner.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastBanner) {
        val msg = toastBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    if (destination == TrucoScreenDestination.MATCH_3D) {
        Match3DScreen(
            viewModel = viewModel,
            onExitMatch = { viewModel.navigateTo(TrucoScreenDestination.LOBBY) }
        )
        return
    }

    if (destination != TrucoScreenDestination.LOBBY) {
        BackHandler {
            viewModel.navigateTo(TrucoScreenDestination.LOBBY)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = BotecoBgDark,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = BotecoSurfaceDark,
                contentColor = TextCream
            ) {
                NavigationBarItem(
                    selected = destination == TrucoScreenDestination.LOBBY,
                    onClick = { viewModel.navigateTo(TrucoScreenDestination.LOBBY) },
                    icon = { Icon(Icons.Default.SportsEsports, contentDescription = "Boteco 3D") },
                    label = { Text("Boteco 3D") },
                    modifier = Modifier.testTag("nav_lobby")
                )
                NavigationBarItem(
                    selected = destination == TrucoScreenDestination.AVATAR_STUDIO,
                    onClick = { viewModel.navigateTo(TrucoScreenDestination.AVATAR_STUDIO) },
                    icon = { Icon(Icons.Default.Person, contentDescription = "Avatar 3D") },
                    label = { Text("Avatar 3D") },
                    modifier = Modifier.testTag("nav_avatar")
                )
                NavigationBarItem(
                    selected = destination == TrucoScreenDestination.ONLINE_ROOMS,
                    onClick = { viewModel.navigateTo(TrucoScreenDestination.ONLINE_ROOMS) },
                    icon = { Icon(Icons.Default.Groups, contentDescription = "Salas Online") },
                    label = { Text("Salas Online") },
                    modifier = Modifier.testTag("nav_rooms")
                )
                NavigationBarItem(
                    selected = destination == TrucoScreenDestination.CHAMPIONSHIPS_AND_STORE,
                    onClick = { viewModel.navigateTo(TrucoScreenDestination.CHAMPIONSHIPS_AND_STORE) },
                    icon = { Icon(Icons.Default.EmojiEvents, contentDescription = "Torneios & Loja") },
                    label = { Text("Torneios") },
                    modifier = Modifier.testTag("nav_tournaments")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when (destination) {
                TrucoScreenDestination.LOBBY -> LobbyScreen(
                    viewModel = viewModel,
                    onSignOutRequested = onSignOutRequested
                )
                TrucoScreenDestination.AVATAR_STUDIO -> AvatarStudioScreen(
                    viewModel = viewModel
                )
                TrucoScreenDestination.ONLINE_ROOMS -> OnlineRoomsAndSocialScreen(
                    viewModel = viewModel
                )
                TrucoScreenDestination.CHAMPIONSHIPS_AND_STORE -> ChampionshipsAndComplianceScreen(
                    viewModel = viewModel
                )
                TrucoScreenDestination.MATCH_3D -> Unit
            }
        }
    }
}

@Composable
private fun LobbyScreen(
    viewModel: TrucoViewModel,
    onSignOutRequested: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val historyState by viewModel.matchHistoryState.collectAsStateWithLifecycle()
    val selectedVariant by viewModel.selectedVariant.collectAsStateWithLifecycle()
    val selectedMode by viewModel.selectedMode.collectAsStateWithLifecycle()
    val selectedEnvId by viewModel.selectedEnvironmentId.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            // Header bar with user profile & sign out
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "TRUCO MONEY 3D",
                        style = MaterialTheme.typography.headlineMedium,
                        color = GoldPrimary
                    )
                    Text(
                        text = "Olá, ${profile?.displayName ?: "Truqueiro"} • ${profile?.matchesWon ?: 0} vitórias / ${profile?.matchesPlayed ?: 0} partidas",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = BotecoCardDark,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = "${profile?.demoCoins ?: 1000} Fichas Demo",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldAccent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            signOut(credentialManager, scope, onSignOutComplete = onSignOutRequested)
                        },
                        modifier = Modifier.testTag("btn_sign_out")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sair da Conta",
                            tint = TextMuted
                        )
                    }
                }
            }
        }

        // Hero Banner & Instant 3D Table CTA
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = BotecoSurfaceDark),
                border = BorderStroke(1.5.dp, GoldPrimary)
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_boteco_hero_1796742505667),
                            contentDescription = "Cenário Boteco 3D",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color(0xE60A140F))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp)
                        ) {
                            Surface(
                                color = GoldPrimary,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "CÂMERA 3D EM 1ª PESSOA • OPENGL ES 2.0",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF1A1300),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${selectedVariant.titlePt} • ${selectedMode.titlePt}",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextCream
                            )
                        }
                    }

                    Column(modifier = Modifier.padding(16.dp)) {
                        Button(
                            onClick = { viewModel.start3DMatch() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldPrimary,
                                contentColor = Color(0xFF1A1300)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("btn_start_3d_match")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "SENTAR NA MESA 3D E JOGAR AGORA",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }
        }

        // 1. Mode Selection (1v1, 2v2, 3v3 with 6 seats)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = BotecoSurfaceDark)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "1. Modo de Mesa e Lugares em 3D",
                        style = MaterialTheme.typography.titleMedium,
                        color = GoldPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    MatchMode.entries.forEach { mode ->
                        val isSelected = selectedMode == mode
                        Surface(
                            color = if (isSelected) BotecoCardDark else Color.Transparent,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) GoldPrimary else FeltEmerald.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { viewModel.selectMode(mode) }
                                .testTag("mode_option_${mode.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mode.titlePt,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (isSelected) GoldAccent else TextCream
                                    )
                                    Text(
                                        text = mode.descriptionPt,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextMuted
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Selecionado",
                                        tint = GoldPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Variant & Official Rules Selection (Truco Paulista vs Truco Mineiro)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = BotecoSurfaceDark)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "2. Variante Oficial e Regras da Partida",
                        style = MaterialTheme.typography.titleMedium,
                        color = GoldPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TrucoVariant.entries.forEach { variant ->
                            val isSelected = selectedVariant == variant
                            FilterChip(
                                selected = isSelected,
                                onClick = { viewModel.selectVariant(variant) },
                                label = { Text(variant.titlePt) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GoldPrimary,
                                    selectedLabelColor = Color(0xFF1A1300)
                                ),
                                modifier = Modifier.testTag("variant_chip_${variant.name}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = selectedVariant.subtitlePt,
                        style = MaterialTheme.typography.labelLarge,
                        color = GoldAccent
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    selectedVariant.rulesBullets.forEach { rule ->
                        Text(
                            text = "• $rule",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }

        // 3. 3D Environments (Boteco playable now; future scenarios marked "Em breve")
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = BotecoSurfaceDark)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "3. Ambientes 3D (Cenários Cosméticos)",
                        style = MaterialTheme.typography.titleMedium,
                        color = GoldPrimary
                    )
                    Text(
                        text = "Os cenários são puramente visuais e nunca alteram as regras ou dão vantagem.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    TrucoViewModel.ENVIRONMENTS.forEach { env ->
                        val isSelected = selectedEnvId == env.id && env.isPlayableNow
                        Surface(
                            color = if (isSelected) BotecoCardDark else Color(0x6613241B),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) GoldPrimary else Color(0x33FFFFFF)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { viewModel.selectEnvironment(env) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = env.titlePt,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (env.isPlayableNow) TextCream else TextMuted
                                    )
                                    Text(
                                        text = env.subtitlePt,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextMuted
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    color = if (env.isPlayableNow) SuccessGreen else Color(0xFF2D3A32),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (!env.isPlayableNow) {
                                            Icon(
                                                imageVector = Icons.Default.Lock,
                                                contentDescription = null,
                                                tint = TextMuted,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                        }
                                        Text(
                                            text = env.badgePt,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (env.isPlayableNow) Color.Black else TextMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Recent Match History from Firestore
        item {
            Text(
                text = "Histórico Recente de Partidas (Cloud Firestore)",
                style = MaterialTheme.typography.titleMedium,
                color = GoldPrimary
            )
        }

        when (val history = historyState) {
            is UiState.Loading -> {
                item {
                    CircularProgressIndicator(color = GoldPrimary)
                }
            }
            is UiState.Error -> {
                item {
                    Text(text = history.message, color = CrimsonTruco)
                }
            }
            is UiState.Success -> {
                if (history.data.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = BotecoSurfaceDark)
                        ) {
                            Text(
                                text = "Nenhuma partida concluída ainda. Entre na mesa 3D e vença até 12 tentos para registrar seu histórico!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(history.data.take(6), key = { it.id }) { rec ->
                        MatchHistoryCard(rec)
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun MatchHistoryCard(record: MatchHistoryRecord) {
    val won = record.winnerTeam == "TEAM_A"
    Surface(
        color = BotecoSurfaceDark,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (won) SuccessGreen.copy(alpha = 0.5f) else CrimsonTruco.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (won) "VITÓRIA • ${record.variant}" else "DERROTA • ${record.variant}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (won) SuccessGreen else CrimsonTruco
                )
                Text(
                    text = record.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextCream
                )
            }
            Text(
                text = "${record.teamAScore} x ${record.teamBScore}",
                style = MaterialTheme.typography.titleLarge,
                color = GoldPrimary
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AvatarStudioScreen(
    viewModel: TrucoViewModel
) {
    val context = LocalContext.current
    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val existingProfile = (profileState as? UiState.Success)?.data

    var displayName by remember(existingProfile?.displayName) {
        mutableStateOf(existingProfile?.displayName ?: "Truqueiro")
    }
    var characterArchetypeIndex by remember {
        mutableIntStateOf(0)
    }
    var skinTone by remember(existingProfile?.skinTone) {
        mutableStateOf(existingProfile?.skinTone ?: "WARM_TAN")
    }
    var faceShape by remember(existingProfile?.faceShape) {
        mutableStateOf(existingProfile?.faceShape ?: "CHISELED")
    }
    var hairStyle by remember(existingProfile?.hairStyle) {
        mutableStateOf(existingProfile?.hairStyle ?: "SHORT_FADE")
    }
    var hairColor by remember(existingProfile?.hairColor) {
        mutableStateOf(existingProfile?.hairColor ?: "DARK_BROWN")
    }
    var beardStyle by remember(existingProfile?.beardStyle) {
        mutableStateOf(existingProfile?.beardStyle ?: "GOATEE")
    }
    var bodyBuild by remember(existingProfile?.bodyBuild) {
        mutableStateOf(existingProfile?.bodyBuild ?: "ATHLETIC")
    }
    var outfitStyle by remember(existingProfile?.outfitStyle) {
        mutableStateOf(existingProfile?.outfitStyle ?: "SAMBA_SHIRT")
    }
    var outfitColor by remember(existingProfile?.outfitColor) {
        mutableStateOf(existingProfile?.outfitColor ?: "EMERALD_GOLD")
    }
    var accessory by remember(existingProfile?.accessory) {
        mutableStateOf(existingProfile?.accessory ?: "AVIATOR_GLASSES")
    }
    var expressionStyle by remember(existingProfile?.expressionStyle) {
        mutableStateOf(existingProfile?.expressionStyle ?: "CONFIDENT_SMIRK")
    }
    var deckTheme by remember(existingProfile?.deckTheme) {
        mutableStateOf(existingProfile?.deckTheme ?: "ROYAL_DOURADO")
    }
    var tableTheme by remember(existingProfile?.tableTheme) {
        mutableStateOf(existingProfile?.tableTheme ?: "FELTRO_VERDE_BOTECO")
    }
    var sensitivityPercent by remember(existingProfile?.cameraSensitivityPercent) {
        mutableIntStateOf((existingProfile?.cameraSensitivityPercent ?: 100L).toInt())
    }
    var previewYawDeg by remember { mutableFloatStateOf(0f) }

    val liveConfig = AvatarVisualConfig(
        skinTone = skinTone,
        faceShape = faceShape,
        hairStyle = hairStyle,
        hairColor = hairColor,
        beardStyle = beardStyle,
        bodyBuild = bodyBuild,
        outfitStyle = outfitStyle,
        outfitColor = outfitColor,
        accessory = accessory,
        expressionStyle = expressionStyle,
        deckTheme = deckTheme,
        tableTheme = tableTheme,
        characterArchetypeIndex = characterArchetypeIndex
    )

    val previewRenderer = remember(context) {
        TrucoTableGLRenderer(context.applicationContext, FirstPersonCameraController()).apply {
            isAvatarPreviewMode = true
        }
    }
    previewRenderer.isAvatarPreviewMode = true
    previewRenderer.previewAvatarConfig = liveConfig
    previewRenderer.previewRotationYawDeg = previewYawDeg

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Estúdio de Avatar 3D & Cosméticos",
                style = MaterialTheme.typography.headlineMedium,
                color = GoldPrimary
            )
            Text(
                text = "Arraste o personagem 3D fotorrealista abaixo para girar. Roupas, acessórios, baralhos e mesas são 100% cosméticos e não oferecem vantagem competitiva.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
        }

        // Live 3D OpenGL ES Avatar Viewport
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            previewYawDeg = (previewYawDeg + dragAmount.x * 0.45f) % 360f
                        }
                    }
            ) {
                AndroidView(
                    factory = { ctx ->
                        TrucoTableGLSurfaceView(ctx, previewRenderer)
                    },
                    update = { view ->
                        view.renderer.previewAvatarConfig = liveConfig
                        view.renderer.previewRotationYawDeg = previewYawDeg
                    },
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    color = Color(0xCC13241B),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                ) {
                    Text(
                        text = "Arraste para girar seu Avatar 3D (${previewYawDeg.toInt()}°)",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldAccent,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Photorealistic 3D Character Archetype Selector
        item {
            AvatarOptionSelectorCard(
                title = "Modelo Humano 3D Base (Elenco do Boteco)",
                options = listOf(
                    "0" to "Pedrão (Chapéu Panamá & Camisa Tropical)",
                    "1" to "Toninho (Boné de Couro & Camisa de Boteco)",
                    "2" to "Marcão (Boné Praiano & Óculos Escuros)",
                    "3" to "Neco (Veterano de Boina & Suspensório)"
                ),
                selectedKey = characterArchetypeIndex.toString(),
                onSelect = { characterArchetypeIndex = it.toIntOrNull() ?: 0 }
            )
        }

        // Display Name & Camera Sensitivity
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = BotecoSurfaceDark)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it.take(40) },
                        label = { Text("Nome de Exibição na Mesa") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_avatar_name")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Sensibilidade da Câmera 3D em 1ª Pessoa: $sensitivityPercent%",
                        style = MaterialTheme.typography.labelLarge,
                        color = GoldAccent
                    )
                    Slider(
                        value = sensitivityPercent.toFloat(),
                        onValueChange = { sensitivityPercent = it.toInt() },
                        valueRange = 20f..200f
                    )
                }
            }
        }

        // Trait Selectors
        item {
            AvatarOptionSelectorCard(
                title = "Subsurface Scattering & Tom de Pele PBR",
                options = listOf(
                    "LIGHT_OLIVE" to "Oliva Claro",
                    "WARM_TAN" to "Moreno Dourado",
                    "MEDIUM_BRONZE" to "Bronze",
                    "DEEP_BROWN" to "Pardo Escuro",
                    "DARK_EBONY" to "Ébano"
                ),
                selectedKey = skinTone,
                onSelect = { skinTone = it }
            )
        }

        item {
            AvatarOptionSelectorCard(
                title = "Rosto, Traços Faciais & Corpo",
                options = listOf(
                    "CHISELED" to "Rosto Marcado",
                    "CLASSIC" to "Clássico",
                    "STRONG_JAW" to "Maxilar Forte",
                    "SLIM" to "Fino"
                ),
                selectedKey = faceShape,
                onSelect = { faceShape = it }
            )
        }

        item {
            AvatarOptionSelectorCard(
                title = "Estrutura Corporal",
                options = listOf(
                    "SLIM" to "Esguio",
                    "ATHLETIC" to "Atlético",
                    "BROAD" to "Forte / Largo"
                ),
                selectedKey = bodyBuild,
                onSelect = { bodyBuild = it }
            )
        }

        item {
            AvatarOptionSelectorCard(
                title = "Cabelo & Cor",
                options = listOf(
                    "SHORT_FADE" to "Degradê Curto",
                    "CURLY_CROWN" to "Cacheado Afro",
                    "WAVY_MEDIUM" to "Ondulado Médio",
                    "BUZZ_CUT" to "Raspado",
                    "DREADS_SHORT" to "Dreads Curtos"
                ),
                selectedKey = hairStyle,
                onSelect = { hairStyle = it }
            )
        }

        item {
            AvatarOptionSelectorCard(
                title = "Cor do Cabelo e Barba",
                options = listOf(
                    "BLACK" to "Preto",
                    "DARK_BROWN" to "Castanho Escuro",
                    "CHESTNUT" to "Castanho Avermelhado",
                    "GRAY_SILVER" to "Grisalho Mestre",
                    "BLONDE_GOLD" to "Loiro Dourado"
                ),
                selectedKey = hairColor,
                onSelect = { hairColor = it }
            )
        }

        item {
            AvatarOptionSelectorCard(
                title = "Barba e Bigode",
                options = listOf(
                    "NONE" to "Sem Barba",
                    "GOATEE" to "Cavanhaque",
                    "FULL_BEARD" to "Barba Fechada",
                    "MUSTACHE" to "Bigode de Respeito"
                ),
                selectedKey = beardStyle,
                onSelect = { beardStyle = it }
            )
        }

        item {
            AvatarOptionSelectorCard(
                title = "Roupas e Estilo",
                options = listOf(
                    "SAMBA_SHIRT" to "Camisa Boteco Aberta",
                    "JACKET_VIP" to "Jaqueta VIP Noturna",
                    "POLO_BOTECO" to "Camisa Polo Clássica",
                    "STREET_JERSEY" to "Camisa de Várzea Brasileira"
                ),
                selectedKey = outfitStyle,
                onSelect = { outfitStyle = it }
            )
        }

        item {
            AvatarOptionSelectorCard(
                title = "Cor da Roupa",
                options = listOf(
                    "EMERALD_GOLD" to "Verde Esmeralda & Ouro",
                    "CRIMSON_RED" to "Vermelho Rubi",
                    "ROYAL_BLUE" to "Azul Royal",
                    "GOLD_YELLOW" to "Amarelo Ouro",
                    "CHARCOAL" to "Preto Grafite"
                ),
                selectedKey = outfitColor,
                onSelect = { outfitColor = it }
            )
        }

        item {
            AvatarOptionSelectorCard(
                title = "Acessórios & Expressão",
                options = listOf(
                    "AVIATOR_GLASSES" to "Óculos Aviador",
                    "FEDORA_HAT" to "Chapéu Panamá de Boteco",
                    "GOLD_CHAIN" to "Corrente Dourada",
                    "NONE" to "Sem Acessório"
                ),
                selectedKey = accessory,
                onSelect = { accessory = it }
            )
        }

        item {
            AvatarOptionSelectorCard(
                title = "Tema Cosmético da Mesa 3D",
                options = listOf(
                    "FELTRO_VERDE_BOTECO" to "Feltro Verde Boteco Tradicional",
                    "AZUL_REAL_VIP" to "Pano Azul Royal Lounge",
                    "VERMELHO_IMPERIAL" to "Pano Vermelho Imperial"
                ),
                selectedKey = tableTheme,
                onSelect = { tableTheme = it }
            )
        }

        item {
            Button(
                onClick = {
                    viewModel.saveAvatarCustomization(
                        displayName = displayName,
                        avatar = liveConfig,
                        sensitivityPercent = sensitivityPercent
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldPrimary,
                    contentColor = Color(0xFF1A1300)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("btn_save_avatar")
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "SALVAR AVATAR 3D E PREFERÊNCIAS",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AvatarOptionSelectorCard(
    title: String,
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = BotecoSurfaceDark),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = GoldPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                options.forEach { (key, label) ->
                    FilterChip(
                        selected = selectedKey == key,
                        onClick = { onSelect(key) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GoldPrimary,
                            selectedLabelColor = Color(0xFF1A1300)
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun OnlineRoomsAndSocialScreen(
    viewModel: TrucoViewModel
) {
    val context = LocalContext.current
    val roomsState by viewModel.myRoomsState.collectAsStateWithLifecycle()
    val moderationState by viewModel.moderationLogsState.collectAsStateWithLifecycle()

    var roomCodeInput by remember { mutableStateOf("BOTECO77") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Salas Online, Convites & Segurança Social",
                style = MaterialTheme.typography.headlineMedium,
                color = GoldPrimary
            )
            Text(
                text = "Crie uma mesa privada ou pública no Cloud Firestore, compartilhe o código com amigos ou entre em uma sala existente.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = BotecoSurfaceDark)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Código da Mesa Privada / Convite",
                        style = MaterialTheme.typography.titleMedium,
                        color = GoldPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = roomCodeInput,
                        onValueChange = { roomCodeInput = it.uppercase().take(12) },
                        label = { Text("Código da Sala (ex: BOTECO77)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_room_code")
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel.createOnlineRoom(roomCodeInput, "PRIVATE") },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldPrimary,
                                contentColor = Color(0xFF1A1300)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_create_private_room")
                        ) {
                            Text("Criar Mesa", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { viewModel.joinOnlineRoom(roomCodeInput) },
                            border = BorderStroke(1.dp, GoldPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_join_room_by_code")
                        ) {
                            Text("Entrar por Código", color = GoldAccent)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Vem jogar Truco 3D comigo no TRUCO MONEY! Entre na minha mesa com o código: $roomCodeInput"
                                )
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Convidar Amigos"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Compartilhar Código / Link de Convite")
                    }
                }
            }
        }

        item {
            Text(
                text = "Minhas Salas Sincronizadas (Firestore)",
                style = MaterialTheme.typography.titleMedium,
                color = GoldPrimary
            )
        }

        when (val rState = roomsState) {
            is UiState.Loading -> item { CircularProgressIndicator(color = GoldPrimary) }
            is UiState.Error -> item { Text(rState.message, color = CrimsonTruco) }
            is UiState.Success -> {
                if (rState.data.isEmpty()) {
                    item {
                        Text(
                            text = "Nenhuma sala online criada ainda. Crie uma sala acima para sincronizar o estado da mesa no Firestore.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted
                        )
                    }
                } else {
                    items(rState.data, key = { it.id }) { room ->
                        OnlineRoomCard(
                            room = room,
                            onEnterRoom = { viewModel.joinOnlineRoom(room.roomCode) }
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Jogadores Bloqueados e Denúncias Registradas",
                style = MaterialTheme.typography.titleMedium,
                color = GoldPrimary
            )
        }

        when (val mState = moderationState) {
            is UiState.Loading -> item { CircularProgressIndicator(color = GoldPrimary) }
            is UiState.Error -> item { Text(mState.message, color = CrimsonTruco) }
            is UiState.Success -> {
                if (mState.data.isEmpty()) {
                    item {
                        Text(
                            text = "Nenhum bloqueio ou denúncia registrada. Na mesa 3D, toque no nome de qualquer jogador para bloquear ou denunciar abusos.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted
                        )
                    }
                } else {
                    items(mState.data, key = { it.id }) { log ->
                        ModerationLogItem(log)
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun OnlineRoomCard(
    room: TrucoRoom,
    onEnterRoom: () -> Unit
) {
    Surface(
        color = BotecoSurfaceDark,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, FeltEmerald),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Sala ${room.roomCode} • ${room.variant} (${room.mode})",
                    style = MaterialTheme.typography.titleMedium,
                    color = GoldAccent
                )
                Text(
                    text = "Status: ${room.status} • Placar: ${room.teamAScore} x ${room.teamBScore} • ${room.seatNames.size} jogadores",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted
                )
            }
            Button(onClick = onEnterRoom) {
                Text("Abrir Mesa")
            }
        }
    }
}

@Composable
private fun ModerationLogItem(log: ModerationLog) {
    Surface(
        color = BotecoSurfaceDark,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CrimsonTruco.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Security,
                contentDescription = null,
                tint = CrimsonTruco
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "${log.actionType}: ${log.targetPlayerName}",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextCream
                )
                Text(
                    text = log.reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted
                )
            }
        }
    }
}

@Composable
private fun ChampionshipsAndComplianceScreen(
    viewModel: TrucoViewModel
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Campeonatos, Loja Cosmética & Conformidade Legal",
                style = MaterialTheme.typography.headlineMedium,
                color = GoldPrimary
            )
        }

        // 1. Google Play Policy & Legal Compliance Section (Required by Prompt Section 12)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = BotecoSurfaceDark),
                border = BorderStroke(1.5.dp, AmberWarm)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = AmberWarm
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Análise das Políticas da Google Play e Legislação",
                            style = MaterialTheme.typography.titleMedium,
                            color = GoldAccent
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "• Pagamentos, Apostas e Resgates Desativados: De acordo com as Políticas do Programa para Desenvolvedores da Google Play (Jogos de Azar, Apostas com Dinheiro Real e Contests) e a legislação brasileira aplicável (Lei nº 14.790/2023 sobre apostas de quota fixa e regulamentação da SPA/MF), moedas virt compradas com dinheiro real NÃO podem ser transferidas entre jogadores, apostadas com possibilidade de saque, convertidas em dinheiro ou resgatadas por prêmios com valor monetário sem licença regulatória federal e aprovação específica da Google Play.\n\n• Fichas de Demonstração (Protótipo): As fichas exibidas neste protótipo são gratuitas, exclusivas para teste social e demonstração, não possuem valor financeiro real e não podem ser compradas, transferidas ou sacadas.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextCream
                    )
                }
            }
        }

        // 2. Cosmetic Store Preview (Demo items only, no real payments enabled)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = BotecoSurfaceDark)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Storefront,
                            contentDescription = null,
                            tint = GoldPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Vitrine Cosmética (Modo Demonstração / Teste)",
                            style = MaterialTheme.typography.titleMedium,
                            color = GoldPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Todos os itens abaixo são estritamente cosméticos (não alteram as cartas nem oferecem vantagem competitiva). Pagamentos reais estão desativados.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    val demoItems = listOf(
                        "Baralho Royal Dourado (Cosmético - Demonstração)" to " Liberado no Estúdio de Avatar",
                        "Pano Azul Royal Lounge (Cosmético - Demonstração)" to "Liberado no Estúdio de Avatar",
                        "Chapéu Panamá de Boteco (Cosmético - Demonstração)" to "Liberado no Estúdio de Avatar",
                        "Jaqueta VIP Noturna (Cosmético - Demonstração)" to "Liberado no Estúdio de Avatar"
                    )
                    demoItems.forEach { (itemTitle, status) ->
                        Surface(
                            color = BotecoCardDark,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(itemTitle, style = MaterialTheme.typography.labelLarge, color = TextCream)
                                    Text(status, style = MaterialTheme.typography.bodyMedium, color = SuccessGreen)
                                }
                                OutlinedButton(
                                    onClick = { viewModel.navigateTo(TrucoScreenDestination.AVATAR_STUDIO) }
                                ) {
                                    Text("Equipar")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Future Championships Architecture (Section 13)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = BotecoSurfaceDark)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = GoldPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Arquitetura de Campeonatos (Fase Social de Testes)",
                            style = MaterialTheme.typography.titleMedium,
                            color = GoldPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "• Formato Publicado: Chaves eliminatórias de 8 e 16 equipes (Duplas 2x2 e Trios 3x3), melhor de 3 quedas de 12 tentos.\n• Tabela e Classificação: Sincronização de resultados auditáveis por partida e histórico de mãos.\n• Moderação e Contestação: Registro integrado de denúncias, revisão de logs de jogadas do servidor e árbitro de mesa.\n• Status Atual: Torneios pagos e premiações financeiras estão desativados até validação jurídica e aprovação da plataforma.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}
