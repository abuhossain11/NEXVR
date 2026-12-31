package com.nexvr.app.ui.mr

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Games
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexvr.app.mr.hand.GestureState
import com.nexvr.app.mr.hand.HandTrackingSnapshot
import com.nexvr.app.ui.theme.NexBlack
import com.nexvr.app.ui.theme.NexBorder
import com.nexvr.app.ui.theme.NexCyan
import com.nexvr.app.ui.theme.NexError
import com.nexvr.app.ui.theme.NexMagenta
import com.nexvr.app.ui.theme.NexPurple
import com.nexvr.app.ui.theme.NexSuccess
import com.nexvr.app.ui.theme.NexSurface
import com.nexvr.app.ui.theme.NexSurfaceElevated
import com.nexvr.app.ui.theme.NexTextMuted
import com.nexvr.app.ui.theme.NexTextPrimary
import com.nexvr.app.ui.theme.NexTextSecondary
import com.nexvr.app.ui.theme.NexWarning
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

private enum class MiniGameSelection {
    HUB,
    ZOMBIE_SURVIVAL,
    KATANA_SLICER,
    SPACE_SHOOTER
}

@Composable
fun SpatialGamesHubApp(
    handSnapshot: HandTrackingSnapshot,
    gestureState: GestureState,
    zombieBest: Int,
    katanaBest: Int,
    spaceBest: Int,
    onSaveZombieBest: (Int) -> Unit,
    onSaveKatanaBest: (Int) -> Unit,
    onSaveSpaceBest: (Int) -> Unit,
    onOpenMarvelHero: () -> Unit
) {
    var activeGame by remember { mutableStateOf(MiniGameSelection.HUB) }

    when (activeGame) {
        MiniGameSelection.HUB -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("NexVR 3D Games Hub", style = MaterialTheme.typography.titleMedium, color = NexCyan)
                Text(
                    "Play with 3D hand tracking, gaze reticle, controller, or touch.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NexTextSecondary
                )

                GameLaunchCard(
                    title = "1. Zombie Survival VR",
                    description = "Defend against advancing 3D zombie waves with headshots, ammo reload & shield HUD.",
                    bestScore = zombieBest,
                    accent = NexError,
                    onPlay = { activeGame = MiniGameSelection.ZOMBIE_SURVIVAL }
                )

                GameLaunchCard(
                    title = "2. Katana Block Slicer (Blade Rush)",
                    description = "Slice directional glowing blocks over a sunset lake with sky lanterns (River / Lanterns / Storm).",
                    bestScore = katanaBest,
                    accent = Color(0xFFF97316),
                    onPlay = { activeGame = MiniGameSelection.KATANA_SLICER }
                )

                GameLaunchCard(
                    title = "3. VR Space Target Shooter",
                    description = "Blast approaching asteroids & enemy drones across a 360° starfield with laser combos.",
                    bestScore = spaceBest,
                    accent = NexCyan,
                    onPlay = { activeGame = MiniGameSelection.SPACE_SHOOTER }
                )

                Surface(
                    color = NexSurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, NexPurple.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenMarvelHero)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Marvel 3D Hero Showcase", fontWeight = FontWeight.Bold, color = NexPurple, fontSize = 12.sp)
                            Text("Interactive 3D character viewer in your room", fontSize = 10.sp, color = NexTextSecondary)
                        }
                        Icon(Icons.Rounded.AccessibilityNew, contentDescription = null, tint = NexPurple, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        MiniGameSelection.ZOMBIE_SURVIVAL -> ZombieSurvivalVrGame(
            gestureState = gestureState,
            bestScore = zombieBest,
            onSaveBest = onSaveZombieBest,
            onBack = { activeGame = MiniGameSelection.HUB }
        )
        MiniGameSelection.KATANA_SLICER -> KatanaBlockSlicerGame(
            gestureState = gestureState,
            bestScore = katanaBest,
            onSaveBest = onSaveKatanaBest,
            onBack = { activeGame = MiniGameSelection.HUB }
        )
        MiniGameSelection.SPACE_SHOOTER -> SpaceTargetShooterGame(
            gestureState = gestureState,
            bestScore = spaceBest,
            onSaveBest = onSaveSpaceBest,
            onBack = { activeGame = MiniGameSelection.HUB }
        )
    }
}

@Composable
private fun GameLaunchCard(
    title: String,
    description: String,
    bestScore: Int,
    accent: Color,
    onPlay: () -> Unit
) {
    Surface(
        color = NexSurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onPlay)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(title, fontWeight = FontWeight.Bold, color = accent, fontSize = 13.sp)
                Text(description, fontSize = 11.sp, color = NexTextSecondary)
                Text("Best: $bestScore", fontSize = 10.sp, color = NexTextMuted)
            }
            Button(
                onClick = onPlay,
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = NexBlack),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(30.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                Text("Play", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun PulseCatchGame(
    handSnapshot: HandTrackingSnapshot,
    bestScore: Int,
    onSaveBest: (Int) -> Unit,
    onBack: () -> Unit
) {
    var score by remember { mutableIntStateOf(0) }
    var combo by remember { mutableIntStateOf(1) }
    var timeLeft by remember { mutableIntStateOf(45) }
    var gameOver by remember { mutableStateOf(false) }
    var nextId by remember { mutableIntStateOf(1) }
    val orbs = remember { mutableStateListOf<FallingOrb>() }

    fun restart() {
        score = 0
        combo = 1
        timeLeft = 45
        gameOver = false
        orbs.clear()
    }

    LaunchedEffect(gameOver) {
        while (isActive && !gameOver) {
            delay(1000L)
            timeLeft--
            if (timeLeft <= 0) {
                gameOver = true
                onSaveBest(score)
            }
        }
    }

    LaunchedEffect(gameOver) {
        var tick = 0
        while (isActive && !gameOver) {
            tick++
            if (tick % 14 == 0 && orbs.size < 7) {
                val hazard = Random.nextFloat() < 0.18f
                orbs.add(
                    FallingOrb(
                        id = nextId++,
                        x = 0.12f + Random.nextFloat() * 0.76f,
                        y = 0.04f,
                        speed = 0.011f + Random.nextFloat() * 0.008f,
                        color = if (hazard) NexError else if (Random.nextBoolean()) NexCyan else NexPurple,
                        isHazard = hazard
                    )
                )
            }

            val handsPoints = buildList {
                handSnapshot.leftHand?.let {
                    add(it.palmCenter.x to it.palmCenter.y)
                    add(it.indexTip.x to it.indexTip.y)
                }
                handSnapshot.rightHand?.let {
                    add(it.palmCenter.x to it.palmCenter.y)
                    add(it.indexTip.x to it.indexTip.y)
                }
            }

            val iter = orbs.listIterator()
            while (iter.hasNext()) {
                val orb = iter.next()
                orb.y += orb.speed
                var hit = false
                for ((hx, hy) in handsPoints) {
                    if (hypot(hx - orb.x, hy - orb.y) < 0.095f) {
                        hit = true
                        break
                    }
                }
                if (hit) {
                    iter.remove()
                    if (orb.isHazard) {
                        score = (score - 15).coerceAtLeast(0)
                        combo = 1
                    } else {
                        score += 10 * combo
                        combo = (combo + 1).coerceAtMost(5)
                    }
                } else if (orb.y > 0.96f) {
                    iter.remove()
                    if (!orb.isHazard) combo = 1
                }
            }
            delay(33L)
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp), modifier = Modifier.height(26.dp)) {
                Text("Back", fontSize = 10.sp, color = NexCyan)
            }
            Text("Score: $score (x$combo)", fontWeight = FontWeight.Bold, color = NexCyan, fontSize = 12.sp)
            Text("${timeLeft}s • Best $bestScore", color = NexTextSecondary, fontSize = 11.sp)
            OutlinedButton(onClick = { restart() }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp), modifier = Modifier.height(26.dp)) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = NexPurple, modifier = Modifier.size(13.dp))
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 6.dp)
                .background(NexBlack, RoundedCornerShape(12.dp))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                orbs.forEach { orb ->
                    val c = Offset(orb.x * w, orb.y * h)
                    drawCircle(orb.color.copy(alpha = 0.25f), radius = 26f, center = c)
                    drawCircle(orb.color, radius = 15f, center = c)
                    drawCircle(NexTextPrimary, radius = 5f, center = c)
                }

                // Hand catchers
                handSnapshot.leftHand?.let {
                    val p = Offset(it.palmCenter.x * w, it.palmCenter.y * h)
                    drawCircle(NexCyan, radius = 26f, center = p, style = Stroke(width = 4f))
                }
                handSnapshot.rightHand?.let {
                    val p = Offset(it.palmCenter.x * w, it.palmCenter.y * h)
                    drawCircle(NexPurple, radius = 26f, center = p, style = Stroke(width = 4f))
                }
            }

            if (gameOver) {
                Surface(
                    color = NexSurface.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, NexCyan),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Time Up!", style = MaterialTheme.typography.titleLarge, color = NexCyan)
                        Text("Final Score: $score", fontWeight = FontWeight.Bold, color = NexTextPrimary)
                        Button(onClick = { restart() }, colors = ButtonDefaults.buttonColors(containerColor = NexCyan, contentColor = NexBlack)) {
                            Text("Play Again", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NeonTargetStrikeGame(
    gestureState: GestureState,
    bestScore: Int,
    onSaveBest: (Int) -> Unit,
    onBack: () -> Unit
) {
    var difficulty by remember { mutableStateOf(TargetDifficulty.NORMAL) }
    var score by remember { mutableIntStateOf(0) }
    var hits by remember { mutableIntStateOf(0) }
    var shots by remember { mutableIntStateOf(0) }
    var timeLeft by remember { mutableIntStateOf(40) }
    var gameOver by remember { mutableStateOf(false) }
    var nextId by remember { mutableIntStateOf(1) }
    val targets = remember { mutableStateListOf<SpatialTarget>() }

    fun spawnTarget() {
        targets.add(
            SpatialTarget(
                id = nextId++,
                x = 0.14f + Random.nextFloat() * 0.72f,
                y = 0.16f + Random.nextFloat() * 0.68f,
                radius = difficulty.radius,
                color = if (Random.nextBoolean()) NexCyan else NexMagenta
            )
        )
    }

    fun restart() {
        score = 0; hits = 0; shots = 0; timeLeft = 40; gameOver = false
        targets.clear()
        repeat(3) { spawnTarget() }
    }

    LaunchedEffect(Unit) { repeat(3) { spawnTarget() } }

    LaunchedEffect(gameOver) {
        while (isActive && !gameOver) {
            delay(1000L)
            timeLeft--
            if (timeLeft <= 0) {
                gameOver = true
                onSaveBest(score)
            }
        }
    }

    LaunchedEffect(difficulty, gameOver) {
        while (isActive && !gameOver) {
            delay(difficulty.speedMs)
            if (targets.size < 4) spawnTarget()
        }
    }

    // Detect pinch-to-shoot at current pointer position
    LaunchedEffect(gestureState.pinchJustStarted) {
        if (!gameOver && gestureState.pinchJustStarted && gestureState.pointerActive) {
            shots++
            val hitIdx = targets.indexOfFirst { t ->
                hypot(t.x - gestureState.pointerX, t.y - gestureState.pointerY) <= t.radius * 1.45f
            }
            if (hitIdx >= 0) {
                targets.removeAt(hitIdx)
                hits++
                score += when (difficulty) {
                    TargetDifficulty.EASY -> 10
                    TargetDifficulty.NORMAL -> 20
                    TargetDifficulty.PRO -> 35
                }
                spawnTarget()
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp), modifier = Modifier.height(26.dp)) {
                Text("Back", fontSize = 10.sp, color = NexCyan)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TargetDifficulty.entries.forEach { d ->
                    FilterChip(
                        selected = difficulty == d,
                        onClick = { difficulty = d; restart() },
                        label = { Text(d.label, fontSize = 9.sp) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NexPurple.copy(alpha = 0.25f), selectedLabelColor = NexPurple)
                    )
                }
            }
            Text("Score $score • ${timeLeft}s", color = NexCyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NexBlack, RoundedCornerShape(12.dp))
                .pointerInput(gameOver, difficulty) {
                    detectTapGestures { offset ->
                        if (gameOver || size.width <= 0 || size.height <= 0) return@detectTapGestures
                        val tx = offset.x / size.width.toFloat()
                        val ty = offset.y / size.height.toFloat()
                        shots++
                        val hitIdx = targets.indexOfFirst { t ->
                            hypot(t.x - tx, t.y - ty) <= t.radius * 1.45f
                        }
                        if (hitIdx >= 0) {
                            targets.removeAt(hitIdx)
                            hits++
                            score += when (difficulty) {
                                TargetDifficulty.EASY -> 10
                                TargetDifficulty.NORMAL -> 20
                                TargetDifficulty.PRO -> 35
                            }
                            spawnTarget()
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                targets.forEach { t ->
                    val c = Offset(t.x * w, t.y * h)
                    val rPx = t.radius * minOf(w, h)
                    drawCircle(t.color.copy(alpha = 0.2f), radius = rPx * 1.3f, center = c)
                    drawCircle(t.color, radius = rPx, center = c, style = Stroke(width = 4f))
                    drawCircle(NexTextPrimary, radius = rPx * 0.35f, center = c)
                }
            }

            if (gameOver) {
                val acc = if (shots > 0) (hits * 100) / shots else 0
                Surface(
                    color = NexSurface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, NexPurple),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Round Complete", style = MaterialTheme.typography.titleLarge, color = NexPurple)
                        Text("Score: $score (Best: $bestScore)", color = NexTextPrimary, fontWeight = FontWeight.Bold)
                        Text("Accuracy: $acc% ($hits/$shots)", color = NexTextSecondary, fontSize = 12.sp)
                        Button(onClick = { restart() }, colors = ButtonDefaults.buttonColors(containerColor = NexCyan, contentColor = NexBlack)) {
                            Text("Restart", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

private data class Vec3(val x: Float, val y: Float, val z: Float)
private data class Face3D(
    val p0: Vec3,
    val p1: Vec3,
    val p2: Vec3,
    val p3: Vec3,
    val color: Color
)

private enum class HeroAnglePreset(val label: String, val yawDeg: Float, val pitchDeg: Float) {
    FRONT("Front", 12f, -6f),
    HERO_LOW("Hero Low", -28f, -18f),
    PROFILE("Side", 78f, -4f),
    BACK("Back Crest", 178f, -8f)
}

/**
 * Interactive real-time 3D procedural Arachnid/Web-Hero character showcase with true 3D vertex
 * transforms, Blinn-style surface shading, wireframe toggle, AR room placement, and hand-gesture
 * rotation/zoom.
 */
@Composable
fun MarvelHero3DShowcaseApp(
    gestureState: GestureState,
    placeInRoom: Boolean,
    onTogglePlaceInRoom: (Boolean) -> Unit
) {
    var yawDeg by remember { mutableFloatStateOf(15f) }
    var pitchDeg by remember { mutableFloatStateOf(-8f) }
    var zoom by remember { mutableFloatStateOf(1.0f) }
    var wireframe by remember { mutableStateOf(false) }
    var autoSpin by remember { mutableStateOf(true) }
    var heroPose by remember { mutableIntStateOf(0) }
    var animPhase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(autoSpin) {
        while (isActive) {
            animPhase += 0.06f
            if (autoSpin) yawDeg = (yawDeg + 0.9f) % 360f
            delay(32L)
        }
    }

    // Support hand-gesture orbit rotation & two-hand zoom
    LaunchedEffect(gestureState.dragDeltaX, gestureState.dragDeltaY, gestureState.isPinching, gestureState.twoHandScaleDelta) {
        if (gestureState.isPinching) {
            autoSpin = false
            yawDeg += gestureState.dragDeltaX * 260f
            pitchDeg = (pitchDeg + gestureState.dragDeltaY * 180f).coerceIn(-55f, 55f)
        }
        if (gestureState.twoHandActive) {
            zoom = (zoom * gestureState.twoHandScaleDelta).coerceIn(0.55f, 2.1f)
        }
    }

    val heroRed = Color(0xFFE11D48)
    val heroDarkRed = Color(0xFF9F1239)
    val heroBlue = Color(0xFF1D4ED8)
    val heroDarkBlue = Color(0xFF1E3A8A)
    val heroEye = Color(0xFFF8FAFC)
    val heroEmblem = Color(0xFF0F172A)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (placeInRoom) Color.Transparent else NexBlack)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("3D Spider-Hero Showcase", style = MaterialTheme.typography.titleMedium, color = heroRed)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(
                    selected = placeInRoom,
                    onClick = { onTogglePlaceInRoom(!placeInRoom) },
                    label = { Text("In Room", fontSize = 10.sp) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NexCyan.copy(alpha = 0.25f), selectedLabelColor = NexCyan)
                )
                FilterChip(
                    selected = wireframe,
                    onClick = { wireframe = !wireframe },
                    label = { Text("Mesh", fontSize = 10.sp) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NexPurple.copy(alpha = 0.25f), selectedLabelColor = NexPurple)
                )
            }
        }

        // 3D Viewport
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(if (placeInRoom) Color.Transparent else Color(0xFF070A14))
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        autoSpin = false
                        yawDeg += drag.x * 0.6f
                        pitchDeg = (pitchDeg + drag.y * 0.45f).coerceIn(-55f, 55f)
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val breath = sin(animPhase) * 0.025f
                val armSwing = when (heroPose) {
                    1 -> 0.24f
                    2 -> -0.22f
                    else -> sin(animPhase * 0.8f) * 0.06f
                }

                val faces = buildList {
                    // Boots & calves (red/blue)
                    addBox(Vec3(-0.24f, -0.95f, -0.10f), Vec3(0.18f, 0.40f, 0.22f), heroRed)
                    addBox(Vec3(0.06f, -0.95f, -0.10f), Vec3(0.18f, 0.40f, 0.22f), heroRed)
                    // Thighs (blue)
                    addBox(Vec3(-0.23f, -0.55f, -0.09f), Vec3(0.18f, 0.42f, 0.20f), heroBlue)
                    addBox(Vec3(0.05f, -0.55f, -0.09f), Vec3(0.18f, 0.42f, 0.20f), heroBlue)
                    // Pelvis (red)
                    addBox(Vec3(-0.23f, -0.15f, -0.11f), Vec3(0.46f, 0.16f, 0.24f), heroDarkRed)
                    // Torso core (blue sides + red chest)
                    addBox(Vec3(-0.22f, 0.01f + breath, -0.12f), Vec3(0.44f, 0.44f, 0.24f), heroBlue)
                    addBox(Vec3(-0.17f, 0.10f + breath, -0.135f), Vec3(0.34f, 0.34f, 0.27f), heroRed)
                    // Chest spider emblem
                    addBox(Vec3(-0.05f, 0.22f + breath, -0.15f), Vec3(0.10f, 0.12f, 0.30f), heroEmblem)
                    // Shoulders & arms (dynamic pose)
                    addBox(Vec3(-0.40f, 0.18f + breath + armSwing, -0.08f), Vec3(0.16f, 0.32f, 0.18f), heroRed)
                    addBox(Vec3(0.24f, 0.18f + breath - armSwing, -0.08f), Vec3(0.16f, 0.32f, 0.18f), heroRed)
                    // Forearms + web-shooter gloves
                    addBox(Vec3(-0.42f, -0.14f + breath + armSwing, -0.14f), Vec3(0.14f, 0.30f, 0.16f), heroBlue)
                    addBox(Vec3(0.28f, -0.14f + breath - armSwing, -0.14f), Vec3(0.14f, 0.30f, 0.16f), heroBlue)
                    addBox(Vec3(-0.41f, -0.26f + breath + armSwing, -0.16f), Vec3(0.12f, 0.12f, 0.14f), heroRed)
                    addBox(Vec3(0.29f, -0.26f + breath - armSwing, -0.16f), Vec3(0.12f, 0.12f, 0.14f), heroRed)
                    // Head + glowing angular visor eyes
                    addBox(Vec3(-0.15f, 0.48f + breath, -0.14f), Vec3(0.30f, 0.34f, 0.28f), heroRed)
                    addBox(Vec3(-0.12f, 0.61f + breath, -0.155f), Vec3(0.09f, 0.08f, 0.04f), heroEye)
                    addBox(Vec3(0.03f, 0.61f + breath, -0.155f), Vec3(0.09f, 0.08f, 0.04f), heroEye)
                    // Holographic pedestal ring
                    addBox(Vec3(-0.45f, -1.02f, -0.45f), Vec3(0.90f, 0.05f, 0.90f), heroDarkBlue)
                }

                val yaw = yawDeg * (PI.toFloat() / 180f)
                val pitch = pitchDeg * (PI.toFloat() / 180f)
                val cy = cos(yaw)
                val sy = sin(yaw)
                val cp = cos(pitch)
                val sp = sin(pitch)

                fun rotate(v: Vec3): Vec3 {
                    val x1 = v.x * cy - v.z * sy
                    val z1 = v.x * sy + v.z * cy
                    val y2 = v.y * cp - z1 * sp
                    val z2 = v.y * sp + z1 * cp
                    return Vec3(x1, y2, z2)
                }

                fun project(v: Vec3): Offset {
                    val camDist = 3.2f
                    val fovScale = minOf(w, h) * 0.85f * zoom
                    val z = (camDist - v.z).coerceAtLeast(0.6f)
                    return Offset(
                        x = w * 0.5f + (v.x / z) * fovScale,
                        y = h * 0.52f - (v.y / z) * fovScale
                    )
                }

                val lightDir = Vec3(0.45f, 0.65f, 0.60f)

                val projected = faces.map { f ->
                    val r0 = rotate(f.p0)
                    val r1 = rotate(f.p1)
                    val r2 = rotate(f.p2)
                    val r3 = rotate(f.p3)
                    val avgZ = (r0.z + r1.z + r2.z + r3.z) * 0.25f

                    // Compute surface normal for real 3D lighting
                    val ux = r1.x - r0.x; val uy = r1.y - r0.y; val uz = r1.z - r0.z
                    val vx = r2.x - r0.x; val vy = r2.y - r0.y; val vz = r2.z - r0.z
                    var nx = uy * vz - uz * vy
                    var ny = uz * vx - ux * vz
                    var nz = ux * vy - uy * vx
                    val nLen = max(0.001f, kotlin.math.sqrt(nx * nx + ny * ny + nz * nz))
                    nx /= nLen; ny /= nLen; nz /= nLen
                    val diffuse = (nx * lightDir.x + ny * lightDir.y + nz * lightDir.z).coerceIn(0.25f, 1.0f)

                    QuadRender(
                        a = project(r0),
                        b = project(r1),
                        c = project(r2),
                        d = project(r3),
                        depth = avgZ,
                        shadedColor = Color(
                            red = (f.color.red * diffuse).coerceIn(0f, 1f),
                            green = (f.color.green * diffuse).coerceIn(0f, 1f),
                            blue = (f.color.blue * diffuse).coerceIn(0f, 1f),
                            alpha = 0.96f
                        )
                    )
                }.sortedBy { it.depth }

                projected.forEach { q ->
                    val path = Path().apply {
                        moveTo(q.a.x, q.a.y)
                        lineTo(q.b.x, q.b.y)
                        lineTo(q.c.x, q.c.y)
                        lineTo(q.d.x, q.d.y)
                        close()
                    }
                    if (wireframe) {
                        drawPath(path, color = NexCyan, style = Stroke(width = 1.6f))
                    } else {
                        drawPath(path, color = q.shadedColor)
                        drawPath(path, color = Color.Black.copy(alpha = 0.25f), style = Stroke(width = 1f))
                    }
                }
            }
        }

        // Camera angle presets & zoom controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HeroAnglePreset.entries.forEach { preset ->
                OutlinedButton(
                    onClick = { autoSpin = false; yawDeg = preset.yawDeg; pitchDeg = preset.pitchDeg },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    modifier = Modifier.height(26.dp).weight(1f)
                ) {
                    Text(preset.label, fontSize = 9.sp, color = NexCyan)
                }
            }
            OutlinedButton(
                onClick = { heroPose = (heroPose + 1) % 3 },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                modifier = Modifier.height(26.dp)
            ) {
                Text(
                    when (heroPose) {
                        1 -> "Web Pose"
                        2 -> "Heroic"
                        else -> "Idle"
                    },
                    fontSize = 9.sp,
                    color = NexTextPrimary
                )
            }
            OutlinedButton(
                onClick = { autoSpin = !autoSpin },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                modifier = Modifier.height(26.dp)
            ) {
                Text(if (autoSpin) "Pause" else "Spin", fontSize = 9.sp, color = NexPurple)
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Zoom", fontSize = 11.sp, color = NexTextSecondary)
            Slider(
                value = zoom,
                onValueChange = { zoom = it },
                valueRange = 0.55f..2.1f,
                colors = SliderDefaults.colors(thumbColor = heroRed, activeTrackColor = heroRed),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private data class QuadRender(
    val a: Offset,
    val b: Offset,
    val c: Offset,
    val d: Offset,
    val depth: Float,
    val shadedColor: Color
)

private fun MutableList<Face3D>.addBox(min: Vec3, size: Vec3, color: Color) {
    val x0 = min.x; val y0 = min.y; val z0 = min.z
    val x1 = min.x + size.x; val y1 = min.y + size.y; val z1 = min.z + size.z
    val p000 = Vec3(x0, y0, z0); val p100 = Vec3(x1, y0, z0)
    val p110 = Vec3(x1, y1, z0); val p010 = Vec3(x0, y1, z0)
    val p001 = Vec3(x0, y0, z1); val p101 = Vec3(x1, y0, z1)
    val p111 = Vec3(x1, y1, z1); val p011 = Vec3(x0, y1, z1)

    add(Face3D(p001, p101, p111, p011, color)) // Front
    add(Face3D(p100, p000, p010, p110, color)) // Back
    add(Face3D(p000, p001, p011, p010, color)) // Left
    add(Face3D(p101, p100, p110, p111, color)) // Right
    add(Face3D(p011, p111, p110, p010, color)) // Top
    add(Face3D(p000, p100, p101, p001, color)) // Bottom
}
