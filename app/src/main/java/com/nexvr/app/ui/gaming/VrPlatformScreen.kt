package com.nexvr.app.ui.gaming

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Games
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.nexvr.app.BuildConfig
import com.nexvr.app.config.ApiConfig
import com.nexvr.app.data.model.NexVrSettings
import com.nexvr.app.data.model.RoomEnvironment
import com.nexvr.app.data.preferences.WorkspacePersistedData
import com.nexvr.app.mr.camera.CameraStatus
import com.nexvr.app.mr.hand.GestureState
import com.nexvr.app.mr.hand.HandGestureType
import com.nexvr.app.mr.hand.HandTrackingSnapshot
import com.nexvr.app.ui.components.NexVrLogoMark
import com.nexvr.app.ui.components.NexVrWordmark
import com.nexvr.app.ui.gaming.games.VrCricketGame
import com.nexvr.app.ui.gaming.games.VrFootballGame
import com.nexvr.app.ui.gaming.games.VrFruitKatanaGame
import com.nexvr.app.ui.gaming.games.VrZombieDefenseGame
import com.nexvr.app.ui.mr.HandSkeletonOverlay
import com.nexvr.app.ui.mr.SettingsMutator
import com.nexvr.app.ui.theme.NexBlack
import com.nexvr.app.ui.theme.NexBorder
import com.nexvr.app.ui.theme.NexCyan
import com.nexvr.app.ui.theme.NexError
import com.nexvr.app.ui.theme.NexPurple
import com.nexvr.app.ui.theme.NexSuccess
import com.nexvr.app.ui.theme.NexSurface
import com.nexvr.app.ui.theme.NexSurfaceElevated
import com.nexvr.app.ui.theme.NexTextMuted
import com.nexvr.app.ui.theme.NexTextPrimary
import com.nexvr.app.ui.theme.NexTextSecondary
import com.nexvr.app.ui.theme.NexWarning
import com.nexvr.app.update.UpdateUiState
import com.nexvr.app.vr.audio.VrSoundEffects
import com.nexvr.app.vr.game.VrDifficulty
import com.nexvr.app.vr.game.VrGameId
import com.nexvr.app.vr.game.VrGameManager
import com.nexvr.app.vr.game.VrPlatformSection
import com.nexvr.app.vr.game.VrPlatformState
import com.nexvr.app.vr.input.VrGameInputState
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val PanelBg = Color(0xDC0F1422)
private val PanelBorder = Color(0x6638BDF8)

@Composable
fun VrPlatformEyeViewport(
    platformState: VrPlatformState,
    gameManager: VrGameManager,
    settings: NexVrSettings,
    persistedData: WorkspacePersistedData,
    handSnapshot: HandTrackingSnapshot,
    gestureState: GestureState,
    gameInput: VrGameInputState,
    cameraStatus: CameraStatus,
    updateState: UpdateUiState,
    activeSensorLabel: String,
    soundEffects: VrSoundEffects,
    fps: Int,
    headParallaxX: Float,
    headParallaxY: Float,
    eyeWidthMm: Float,
    onConvergenceChanged: (convPx: Float, normShiftX: Float) -> Unit,
    onUpdateSettings: ((SettingsMutator) -> Unit) -> Unit,
    onSaveDevPlaceholders: (String, String, String) -> Unit,
    onSaveKatanaBest: (Int) -> Unit,
    onSaveZombieBest: (Int) -> Unit,
    onSaveFootballBest: (Int) -> Unit,
    onSaveCricketBest: (Int) -> Unit,
    onRecenterHead: () -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onExitApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    var clockText by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (isActive) {
            clockText = fmt.format(Date())
            delay(10_000L)
        }
    }

    // Show loading indicator briefly before starting a selected game cleanly
    LaunchedEffect(platformState.loadingGame) {
        val pending = platformState.loadingGame ?: return@LaunchedEffect
        delay(340L)
        gameManager.finishLoadingAndEnterGame(pending)
    }

    val density = LocalDensity.current
    val effectiveScale = settings.effectiveUiScale

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val boxWidthPx = with(density) { maxWidth.toPx() }
        val boxHeightPx = with(density) { maxHeight.toPx() }
        val primaryConvPx = if (settings.vrModeEnabled && boxWidthPx > 0f) {
            boxWidthPx * settings.effectiveStereoShiftNorm(eyeWidthMm)
        } else {
            0f
        }
        val convergenceShiftPx = if (settings.vrModeEnabled) primaryConvPx else 0f

        LaunchedEffect(primaryConvPx, convergenceShiftPx, boxWidthPx) {
            onConvergenceChanged(
                primaryConvPx,
                if (boxWidthPx > 0f) convergenceShiftPx / boxWidthPx else 0f
            )
        }

        val userOffsetX = settings.interfaceOffsetX * boxWidthPx
        val userOffsetY = settings.interfaceOffsetY * boxHeightPx
        val uiShiftX = convergenceShiftPx + userOffsetX + (if (settings.headAnchorUiEnabled && platformState.activeGame == null) headParallaxX else 0f)
        val uiShiftY = userOffsetY + (if (settings.headAnchorUiEnabled && platformState.activeGame == null) headParallaxY else 0f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(uiShiftX.roundToInt(), uiShiftY.roundToInt()) }
                .scale(if (platformState.activeGame != null) 1f else effectiveScale)
        ) {
            // Compact Top VR Status Bar (always accessible)
            Surface(
                color = PanelBg,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, PanelBorder),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .zIndex(10f)
                    .padding(top = 6.dp, start = 6.dp, end = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NexVrLogoMark(size = 16.dp)
                    NexVrWordmark(fontSizeSp = 10.5f)
                    Text(clockText, fontSize = 9.5.sp, color = NexTextPrimary, fontWeight = FontWeight.SemiBold)
                    StatusPill(
                        text = if (settings.vrModeEnabled) "VR STEREO" else "MONO",
                        active = settings.vrModeEnabled,
                        accent = NexCyan
                    )
                    StatusPill("LH", handSnapshot.leftHand != null, NexCyan)
                    StatusPill("RH", handSnapshot.rightHand != null, NexPurple)
                    val gestureTag = when (gestureState.activeGesture) {
                        HandGestureType.PINCHING -> "PINCH"
                        HandGestureType.FIST -> "FIST"
                        HandGestureType.OPEN_PALM -> "OPEN"
                        HandGestureType.POINTING -> "POINT"
                        HandGestureType.GAZE_RETICLE -> "GAZE"
                        else -> "IDLE"
                    }
                    StatusPill(gestureTag, gestureTag != "IDLE", Color(0xFF38BDF8))
                    Text("${fps}fps • ${handSnapshot.inferenceTimeMs}ms", fontSize = 9.sp, color = NexTextSecondary)
                    TopActionChip(Icons.Rounded.CenterFocusStrong, "Center", false) {
                        soundEffects.playMenuClick()
                        onRecenterHead()
                    }
                    TopActionChip(Icons.Rounded.ViewInAr, if (settings.vrModeEnabled) "VR Split" else "Mono", settings.vrModeEnabled) {
                        soundEffects.playMenuClick()
                        onUpdateSettings { it.setVrMode(!settings.vrModeEnabled) }
                    }
                    TopActionChip(Icons.AutoMirrored.Rounded.ExitToApp, "Exit", false) {
                        soundEffects.playMenuClick()
                        if (platformState.activeGame != null) {
                            gameManager.exitCurrentGame()
                        } else {
                            onExitApp()
                        }
                    }
                }
            }

            // Active Game OR 5-Section VR Gaming Home
            val currentGame = platformState.activeGame
            if (currentGame != null) {
                val difficulty = platformState.difficultyByGame[currentGame] ?: VrDifficulty.MEDIUM
                when (currentGame) {
                    VrGameId.FRUIT_KATANA -> VrFruitKatanaGame(
                        input = gameInput,
                        difficulty = difficulty,
                        bestScore = persistedData.katanaBestScore,
                        soundEffects = soundEffects,
                        onChangeDifficulty = { gameManager.setDifficulty(currentGame, it) },
                        onSaveBest = onSaveKatanaBest,
                        onBack = { gameManager.exitCurrentGame() }
                    )
                    VrGameId.ZOMBIE_DEFENSE -> VrZombieDefenseGame(
                        input = gameInput,
                        difficulty = difficulty,
                        bestScore = persistedData.zombieBestScore,
                        soundEffects = soundEffects,
                        onChangeDifficulty = { gameManager.setDifficulty(currentGame, it) },
                        onSaveBest = onSaveZombieBest,
                        onBack = { gameManager.exitCurrentGame() }
                    )
                    VrGameId.VR_FOOTBALL -> VrFootballGame(
                        input = gameInput,
                        difficulty = difficulty,
                        bestScore = persistedData.footballBestScore,
                        soundEffects = soundEffects,
                        onChangeDifficulty = { gameManager.setDifficulty(currentGame, it) },
                        onSaveBest = onSaveFootballBest,
                        onBack = { gameManager.exitCurrentGame() }
                    )
                    VrGameId.VR_CRICKET -> VrCricketGame(
                        input = gameInput,
                        difficulty = difficulty,
                        bestScore = persistedData.cricketBestScore,
                        soundEffects = soundEffects,
                        onChangeDifficulty = { gameManager.setDifficulty(currentGame, it) },
                        onSaveBest = onSaveCricketBest,
                        onBack = { gameManager.exitCurrentGame() }
                    )
                }
            } else {
                // Distance quick buttons on left edge
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .zIndex(10f)
                        .padding(start = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = PanelBg,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, PanelBorder),
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable {
                                onUpdateSettings {
                                    it.setWindowDistance((settings.windowDistanceMeters - 0.16f).coerceAtLeast(1.2f))
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Add, contentDescription = "Closer", tint = Color.White, modifier = Modifier.size(15.dp))
                        }
                    }
                    Surface(
                        color = PanelBg,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, PanelBorder),
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable {
                                onUpdateSettings {
                                    it.setWindowDistance((settings.windowDistanceMeters + 0.16f).coerceAtMost(3.2f))
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Farther", tint = Color.White, modifier = Modifier.size(15.dp))
                        }
                    }
                }

                // Main VR Gaming Hub Card Container (5 clean sections)
                Surface(
                    color = PanelBg,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, PanelBorder),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth(0.84f)
                        .padding(top = 42.dp, bottom = 14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Top 5-Section Nav Strip: Home / VR Settings / Hand Calibration / About / Exit
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NavSectionTab(
                                label = VrPlatformSection.GAME_LIBRARY.label,
                                icon = Icons.Rounded.Games,
                                selected = platformState.activeSection == VrPlatformSection.GAME_LIBRARY
                            ) {
                                soundEffects.playMenuClick()
                                gameManager.selectSection(VrPlatformSection.GAME_LIBRARY)
                            }
                            NavSectionTab(
                                label = VrPlatformSection.VR_SETTINGS.label,
                                icon = Icons.Rounded.Settings,
                                selected = platformState.activeSection == VrPlatformSection.VR_SETTINGS
                            ) {
                                soundEffects.playMenuClick()
                                gameManager.selectSection(VrPlatformSection.VR_SETTINGS)
                            }
                            NavSectionTab(
                                label = VrPlatformSection.HAND_CALIBRATION.label,
                                icon = Icons.Rounded.PanTool,
                                selected = platformState.activeSection == VrPlatformSection.HAND_CALIBRATION
                            ) {
                                soundEffects.playMenuClick()
                                gameManager.selectSection(VrPlatformSection.HAND_CALIBRATION)
                            }
                            NavSectionTab(
                                label = VrPlatformSection.ABOUT_DEVELOPER.label,
                                icon = Icons.Rounded.Info,
                                selected = platformState.activeSection == VrPlatformSection.ABOUT_DEVELOPER
                            ) {
                                soundEffects.playMenuClick()
                                gameManager.selectSection(VrPlatformSection.ABOUT_DEVELOPER)
                            }
                            Surface(
                                color = NexError.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, NexError.copy(alpha = 0.55f)),
                                modifier = Modifier.clickable {
                                    soundEffects.playMenuClick()
                                    onExitApp()
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null, tint = NexError, modifier = Modifier.size(13.dp))
                                    Text("Exit", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = NexError)
                                }
                            }
                        }

                        when (platformState.activeSection) {
                            VrPlatformSection.GAME_LIBRARY -> GameLibrarySection(
                                persistedData = persistedData,
                                loadingGame = platformState.loadingGame,
                                handSnapshot = handSnapshot,
                                cameraStatus = cameraStatus,
                                onPlayGame = { gameId ->
                                    soundEffects.playMenuClick()
                                    gameManager.startLoadingGame(gameId)
                                }
                            )
                            VrPlatformSection.VR_SETTINGS -> VrSettingsSection(
                                settings = settings,
                                activeSensorLabel = activeSensorLabel,
                                updateState = updateState,
                                onUpdate = onUpdateSettings,
                                onRecenter = onRecenterHead,
                                onCheckUpdates = onCheckUpdates,
                                onDownloadUpdate = onDownloadUpdate,
                                onInstallUpdate = onInstallUpdate
                            )
                            VrPlatformSection.HAND_CALIBRATION -> HandCalibrationSection(
                                settings = settings,
                                handSnapshot = handSnapshot,
                                gestureState = gestureState,
                                cameraStatus = cameraStatus,
                                onUpdate = onUpdateSettings
                            )
                            VrPlatformSection.ABOUT_DEVELOPER -> AboutDeveloperSection(
                                settings = settings,
                                updateState = updateState,
                                onSavePlaceholders = onSaveDevPlaceholders,
                                onCheckUpdates = onCheckUpdates
                            )
                        }
                    }
                }
            }

            // Loading Overlay when user taps Play on any game
            platformState.loadingGame?.let { loading ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(NexBlack.copy(alpha = 0.78f))
                        .zIndex(15f),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = NexSurfaceElevated,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, NexCyan),
                        modifier = Modifier.fillMaxWidth(0.55f)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(color = NexCyan, modifier = Modifier.size(30.dp))
                            Text("Loading ${loading.title}...", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NexCyan)
                            Text(loading.controlsHint, fontSize = 10.sp, color = NexTextSecondary)
                        }
                    }
                }
            }
        }

        // Unified Hand Tracking Skeleton + Reticle Overlay rendered symmetrically
        if (settings.handTrackingEnabled || settings.gazeFallbackEnabled) {
            HandSkeletonOverlay(
                snapshot = handSnapshot,
                gesture = gestureState,
                showSkeleton = settings.handTrackingEnabled && settings.showHandSkeleton,
                showPointer = settings.pointerVisible,
                stereoConvergencePx = 0f,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun GameLibrarySection(
    persistedData: WorkspacePersistedData,
    loadingGame: VrGameId?,
    handSnapshot: HandTrackingSnapshot,
    cameraStatus: CameraStatus,
    onPlayGame: (VrGameId) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Select a VR Game", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NexCyan)
                Text(
                    if (handSnapshot.isAvailable && cameraStatus.isBound) {
                        "Rear camera hand tracking ready — keep headset camera window uncovered."
                    } else {
                        "Gaze Reticle & Volume Up / Controller fallback active."
                    },
                    fontSize = 9.5.sp,
                    color = NexTextSecondary
                )
            }
        }

        val games = VrGameId.entries
        for (rowIdx in 0..1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (colIdx in 0..1) {
                    val game = games[rowIdx * 2 + colIdx]
                    val best = when (game) {
                        VrGameId.FRUIT_KATANA -> persistedData.katanaBestScore
                        VrGameId.ZOMBIE_DEFENSE -> persistedData.zombieBestScore
                        VrGameId.VR_FOOTBALL -> persistedData.footballBestScore
                        VrGameId.VR_CRICKET -> persistedData.cricketBestScore
                    }
                    VrGameCard(
                        gameId = game,
                        bestScore = best,
                        isLoading = loadingGame == game,
                        onPlay = { onPlayGame(game) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun VrGameCard(
    gameId: VrGameId,
    bestScore: Int,
    isLoading: Boolean,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when (gameId) {
        VrGameId.FRUIT_KATANA -> Color(0xFFF97316)
        VrGameId.ZOMBIE_DEFENSE -> Color(0xFF22C55E)
        VrGameId.VR_FOOTBALL -> NexCyan
        VrGameId.VR_CRICKET -> Color(0xFFEAB308)
    }

    Surface(
        color = NexSurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Custom procedural thumbnail icon
                Surface(
                    color = accent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                    modifier = Modifier.size(44.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        when (gameId) {
                            VrGameId.FRUIT_KATANA -> {
                                drawCircle(Color(0xFF16A34A), radius = w * 0.30f, center = Offset(w * 0.45f, h * 0.55f))
                                drawCircle(Color(0xFFEF4444), radius = w * 0.20f, center = Offset(w * 0.45f, h * 0.55f))
                                drawLine(NexCyan, Offset(w * 0.15f, h * 0.85f), Offset(w * 0.85f, h * 0.15f), strokeWidth = 4f, cap = StrokeCap.Round)
                            }
                            VrGameId.ZOMBIE_DEFENSE -> {
                                drawCircle(Color(0xFF4ADE80), radius = w * 0.24f, center = Offset(w * 0.5f, h * 0.48f))
                                drawCircle(NexCyan, radius = w * 0.34f, center = Offset(w * 0.5f, h * 0.48f), style = Stroke(width = 2.5f))
                                drawLine(NexCyan, Offset(w * 0.5f, h * 0.08f), Offset(w * 0.5f, h * 0.88f), strokeWidth = 1.6f)
                            }
                            VrGameId.VR_FOOTBALL -> {
                                drawRect(Color.White.copy(alpha = 0.25f), topLeft = Offset(w * 0.18f, h * 0.18f), size = Size(w * 0.64f, h * 0.35f), style = Stroke(width = 2.5f))
                                drawCircle(Color.White, radius = w * 0.18f, center = Offset(w * 0.5f, h * 0.68f))
                                drawCircle(Color(0xFF1F2937), radius = w * 0.08f, center = Offset(w * 0.5f, h * 0.68f))
                            }
                            VrGameId.VR_CRICKET -> {
                                drawLine(Color(0xFFE5C185), Offset(w * 0.3f, h * 0.82f), Offset(w * 0.72f, h * 0.22f), strokeWidth = 8f, cap = StrokeCap.Round)
                                drawCircle(Color(0xFFDC2626), radius = w * 0.13f, center = Offset(w * 0.32f, h * 0.34f))
                            }
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(gameId.title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NexTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Best: $bestScore", fontSize = 9.5.sp, color = accent, fontWeight = FontWeight.SemiBold)
                }
            }

            Text(
                gameId.shortDescription,
                fontSize = 9.5.sp,
                color = NexTextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Button(
                onClick = onPlay,
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = NexBlack),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(color = NexBlack, modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Play", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun VrSettingsSection(
    settings: NexVrSettings,
    activeSensorLabel: String,
    updateState: UpdateUiState,
    onUpdate: ((SettingsMutator) -> Unit) -> Unit,
    onRecenter: () -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("VR Display, Lens & Environment Settings", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NexCyan)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { onUpdate { it.setVrMode(true) } },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (settings.vrModeEnabled) NexCyan else NexSurfaceElevated,
                    contentColor = if (settings.vrModeEnabled) NexBlack else NexTextPrimary
                ),
                modifier = Modifier.weight(1f)
            ) { Text("VR Headset Split", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
            Button(
                onClick = { onUpdate { it.setVrMode(false) } },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (!settings.vrModeEnabled) NexPurple else NexSurfaceElevated,
                    contentColor = NexTextPrimary
                ),
                modifier = Modifier.weight(1f)
            ) { Text("Single Screen (Mono)", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
        }

        VrSliderRow("Eye Separation (IPD)", "${settings.ipdMm.toInt()} mm", settings.ipdMm, 55f..75f) { v ->
            onUpdate { it.setIpdMm(v) }
        }
        VrSliderRow("Horizontal Convergence Fine-Tune", String.format(Locale.US, "%+.3f", settings.uiConvergenceOffset), settings.uiConvergenceOffset, -0.08f..0.08f) { v ->
            onUpdate { it.setUiConvergence(v) }
        }
        VrSliderRow("Screen-to-Lens Distance", "${settings.screenToLensMm.toInt()} mm", settings.screenToLensMm, 35f..80f) { v ->
            onUpdate { it.setScreenToLensMm(v) }
        }
        VrToggleRow("Lens Edge Straightening (Barrel Warp)", settings.barrelDistortionEnabled) { v ->
            onUpdate { it.setBarrelDistortion(v) }
        }
        if (settings.barrelDistortionEnabled) {
            VrSliderRow("Distortion Strength", String.format(Locale.US, "%.2f", settings.edgeStraightening), settings.edgeStraightening, 0.0f..0.32f) { v ->
                onUpdate { it.setEdgeStraightening(v) }
            }
        }
        VrToggleRow("Head Movement Tracking ($activeSensorLabel)", settings.headTrackingEnabled) { v ->
            onUpdate { it.setHeadTracking(v) }
        }
        VrSliderRow("Gyroscope Sensitivity", String.format(Locale.US, "%.2fx", settings.gyroSensitivity), settings.gyroSensitivity, 0.3f..2.5f) { v ->
            onUpdate { it.setGyroSensitivity(v) }
        }
        VrToggleRow("Rotate Camera 180° (Upside-down mount)", settings.cameraFlip180) { v ->
            onUpdate { it.setCameraFlip180(v) }
        }
        VrSliderRow("Screen Brightness", "${(settings.screenLight * 100).toInt()}%", settings.screenLight, 0.35f..1.0f) { v ->
            onUpdate { it.setScreenLight(v) }
        }
        VrToggleRow("Game Sound Effects", settings.soundEffectsEnabled) { v ->
            onUpdate { it.setSoundEffectsEnabled(v) }
        }
        VrSliderRow("Game Sound FX Volume", "${(settings.audioVolume * 100).toInt()}%", settings.audioVolume, 0.0f..1.0f) { v ->
            onUpdate { it.setAudioVolume(v) }
        }

        // Arena backdrop chips
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            RoomEnvironment.entries.forEach { env ->
                val sel = settings.roomEnvironment == env
                Surface(
                    color = if (sel) NexCyan.copy(alpha = 0.24f) else NexBlack,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (sel) NexCyan else NexBorder),
                    modifier = Modifier.clickable { onUpdate { it.setRoomEnvironment(env) } }
                ) {
                    Text(env.label, fontSize = 9.5.sp, color = if (sel) NexCyan else NexTextSecondary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onRecenter, border = BorderStroke(1.dp, NexCyan)) {
                Text("Recenter View", fontSize = 10.sp, color = NexCyan)
            }
            OutlinedButton(onClick = onCheckUpdates, border = BorderStroke(1.dp, NexPurple)) {
                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = NexPurple, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp))
                Text(updateState.statusMessage.take(36), fontSize = 9.5.sp, color = NexPurple)
            }
            if (updateState.isUpdateAvailable) {
                Button(
                    onClick = { if (updateState.downloadedApkPath != null) onInstallUpdate() else onDownloadUpdate() },
                    colors = ButtonDefaults.buttonColors(containerColor = NexSuccess, contentColor = NexBlack)
                ) {
                    Text(if (updateState.downloadedApkPath != null) "Install APK" else "Update Now", fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun HandCalibrationSection(
    settings: NexVrSettings,
    handSnapshot: HandTrackingSnapshot,
    gestureState: GestureState,
    cameraStatus: CameraStatus,
    onUpdate: ((SettingsMutator) -> Unit) -> Unit
) {
    var testPinchCount by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Rear-Camera Hand Tracking Calibration", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NexCyan)

        // Headset Physical Rear-Camera Visibility Requirement Card
        Surface(
            color = NexWarning.copy(alpha = 0.14f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, NexWarning.copy(alpha = 0.6f))
        ) {
            Row(
                modifier = Modifier.padding(9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Warning, contentDescription = null, tint = NexWarning, modifier = Modifier.size(18.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Physical Headset Camera Window Required", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = NexWarning)
                    Text(
                        "Keep your smartphone's rear camera completely uncovered (remove/open the front visor plate). Hand tracking cannot see your hands if blocked by the headset.",
                        fontSize = 9.sp,
                        color = NexTextSecondary
                    )
                }
            }
        }

        // Live MediaPipe & Camera Telemetry
        Surface(
            color = NexBlack,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, NexBorder)
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    "Camera: ${if (cameraStatus.isBound) cameraStatus.resolutionLabel else "Not Bound"}  •  Tracker: ${handSnapshot.activeDelegate} (${handSnapshot.inferenceTimeMs}ms)",
                    fontSize = 9.5.sp,
                    color = if (handSnapshot.isAvailable && cameraStatus.isBound) NexSuccess else NexWarning
                )
                handSnapshot.errorMessage?.let { msg ->
                    Text(msg, fontSize = 9.sp, color = NexError)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    StatusPill("Left: ${handSnapshot.leftHand?.let { "${(it.confidence * 100).toInt()}%" } ?: "--"}", handSnapshot.leftHand != null, NexCyan)
                    StatusPill("Right: ${handSnapshot.rightHand?.let { "${(it.confidence * 100).toInt()}%" } ?: "--"}", handSnapshot.rightHand != null, NexPurple)
                    StatusPill("Point", gestureState.activeGesture == HandGestureType.POINTING, NexCyan)
                    StatusPill("Pinch", gestureState.activeGesture == HandGestureType.PINCHING, NexSuccess)
                    StatusPill("Open", gestureState.activeGesture == HandGestureType.OPEN_PALM, Color(0xFF38BDF8))
                    StatusPill("Fist", gestureState.activeGesture == HandGestureType.FIST, NexWarning)
                }
            }
        }

        // Interactive Test Button & Flashlight Helper
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = { testPinchCount++ },
                colors = ButtonDefaults.buttonColors(containerColor = NexCyan, contentColor = NexBlack)
            ) {
                Text("Pinch / Click Test ($testPinchCount)", fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = { onUpdate { it.setFlashlightEnabled(!settings.flashlightEnabled) } },
                border = BorderStroke(1.dp, if (settings.flashlightEnabled) NexWarning else NexBorder)
            ) {
                Icon(
                    if (settings.flashlightEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                    contentDescription = null,
                    tint = if (settings.flashlightEnabled) NexWarning else NexTextSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(if (settings.flashlightEnabled) "Torch ON" else "Torch OFF", fontSize = 10.sp)
            }
        }

        VrToggleRow("Enable Real-Time Hand Tracking", settings.handTrackingEnabled) { v ->
            onUpdate { it.setHandTracking(v) }
        }
        VrToggleRow("Show Virtual Hand Skeleton", settings.showHandSkeleton) { v ->
            onUpdate { it.setShowHandSkeleton(v) }
        }
        VrToggleRow("Mirror Hand X Axis", settings.mirrorHandX) { v ->
            onUpdate { it.setMirrorHandX(v) }
        }
        VrSliderRow("Pinch Detection Sensitivity", String.format(Locale.US, "%.2f", settings.pinchThreshold), settings.pinchThreshold, 0.22f..0.52f) { v ->
            onUpdate { it.setPinchThreshold(v) }
        }
        VrSliderRow("Pointer Smoothing", "${(settings.pointerSmoothing * 100).toInt()}%", settings.pointerSmoothing, 0.15f..0.85f) { v ->
            onUpdate { it.setPointerSmoothing(v) }
        }
        VrSliderRow("Rear Camera Zoom", String.format(Locale.US, "%.2fx", settings.passthroughZoom), settings.passthroughZoom, 0.85f..1.6f) { v ->
            onUpdate { it.setPassthroughZoom(v) }
        }
        VrToggleRow("Gaze Reticle Fallback", settings.gazeFallbackEnabled) { v ->
            onUpdate { it.setGazeFallbackEnabled(v) }
        }
        VrToggleRow("Click with Volume Up Button", settings.volumeButtonClickEnabled) { v ->
            onUpdate { it.setVolumeButtonClick(v) }
        }
    }
}

@Composable
private fun AboutDeveloperSection(
    settings: NexVrSettings,
    updateState: UpdateUiState,
    onSavePlaceholders: (String, String, String) -> Unit,
    onCheckUpdates: () -> Unit
) {
    var devContact by remember(settings.developerContactNumber) { mutableStateOf(settings.developerContactNumber) }
    var supportContact by remember(settings.supportContact) { mutableStateOf(settings.supportContact) }
    var supportInfo by remember(settings.supportInfo) { mutableStateOf(settings.supportInfo) }
    var savedMsg by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("About & Developer Information", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NexCyan)

        Surface(
            color = NexSurfaceElevated,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, NexBorder)
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("NexVR Gaming Platform v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})", fontWeight = FontWeight.Bold, color = NexTextPrimary, fontSize = 12.sp)
                Text("Developer: ${ApiConfig.DEVELOPER_NAME}", fontWeight = FontWeight.SemiBold, color = NexCyan, fontSize = 11.5.sp)
                Text("AI Development Assistance: ${ApiConfig.AI_ASSISTANCE}", color = NexTextPrimary, fontSize = 11.sp)
                Text("GitHub: ${ApiConfig.GITHUB_REPOSITORY_URL}", color = NexTextSecondary, fontSize = 9.5.sp)
            }
        }

        Surface(
            color = NexSurfaceElevated,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, NexPurple.copy(alpha = 0.45f))
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Developer Contact & Support (Editable Placeholders)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NexPurple)
                PlaceholderField("Developer Contact Number", devContact, "Not set — tap to add contact number") { devContact = it }
                PlaceholderField("Support Contact", supportContact, "Not set — tap to add support contact") { supportContact = it }
                PlaceholderField("Support Information", supportInfo, "Not set — tap to add support details") { supportInfo = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = {
                            onSavePlaceholders(devContact, supportContact, supportInfo)
                            savedMsg = "Saved"
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NexCyan, contentColor = NexBlack),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) { Text("Save Placeholders", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = onCheckUpdates, border = BorderStroke(1.dp, NexCyan)) {
                        Text("Check Updates", fontSize = 10.sp, color = NexCyan)
                    }
                    if (savedMsg.isNotBlank()) {
                        Text(savedMsg, fontSize = 10.sp, color = NexSuccess)
                    }
                }
                if (updateState.statusMessage.isNotBlank()) {
                    Text(updateState.statusMessage, fontSize = 9.5.sp, color = NexTextSecondary)
                }
            }
        }
    }
}

@Composable
private fun PlaceholderField(
    label: String,
    value: String,
    placeholder: String,
    onChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, fontSize = 9.5.sp, color = NexTextSecondary)
        Surface(
            color = NexBlack,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, NexBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                if (value.isBlank()) {
                    Text(placeholder, fontSize = 10.sp, color = NexTextMuted)
                }
                BasicTextField(
                    value = value,
                    onValueChange = onChange,
                    singleLine = true,
                    textStyle = TextStyle(color = NexTextPrimary, fontSize = 10.sp),
                    cursorBrush = SolidColor(NexCyan),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun NavSectionTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) NexCyan.copy(alpha = 0.22f) else NexSurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (selected) NexCyan else NexBorder),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = if (selected) NexCyan else NexTextSecondary, modifier = Modifier.size(13.dp))
            Text(label, fontSize = 10.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, color = if (selected) NexCyan else NexTextSecondary)
        }
    }
}

@Composable
private fun StatusPill(text: String, active: Boolean, accent: Color) {
    Surface(
        color = if (active) accent.copy(alpha = 0.22f) else NexBlack,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, if (active) accent.copy(alpha = 0.8f) else Color(0xFF4B5563))
    ) {
        Text(
            text = text,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (active) accent else NexTextMuted,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
    }
}

@Composable
private fun TopActionChip(icon: ImageVector, label: String, active: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (active) NexCyan.copy(alpha = 0.25f) else Color(0x441F2937),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, if (active) NexCyan else NexBorder),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(icon, contentDescription = null, tint = if (active) NexCyan else Color.White, modifier = Modifier.size(11.dp))
            Text(label, fontSize = 9.sp, color = if (active) NexCyan else Color.White)
        }
    }
}

@Composable
private fun VrToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 10.5.sp, color = NexTextPrimary, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = NexBlack, checkedTrackColor = NexCyan)
        )
    }
}

@Composable
private fun VrSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 10.sp, color = NexTextPrimary)
            Text(valueText, fontSize = 10.sp, color = NexCyan, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = NexCyan, activeTrackColor = NexCyan),
            modifier = Modifier.height(24.dp)
        )
    }
}
