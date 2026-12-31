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
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

// =====================================================================
// 1. ZOMBIE SURVIVAL VR
// =====================================================================

private data class VrZombie(
    val id: Int,
    var laneX: Float,   // -0.42..0.42 normalized horizontal world offset
    var depthZ: Float,  // 1.0 (far horizon) -> 0.08 (player face)
    var hp: Int,
    val maxHp: Int,
    val speed: Float,
    var walkPhase: Float,
    var hitFlashFrames: Int = 0
)

private data class LaserShot(
    val id: Int,
    val targetX: Float,
    val targetY: Float,
    var ttlFrames: Int,
    val hit: Boolean
)

@Composable
fun ZombieSurvivalVrGame(
    gestureState: GestureState,
    bestScore: Int,
    onSaveBest: (Int) -> Unit,
    onBack: () -> Unit
) {
    var score by remember { mutableIntStateOf(0) }
    var wave by remember { mutableIntStateOf(1) }
    var health by remember { mutableIntStateOf(100) }
    var ammo by remember { mutableIntStateOf(10) }
    val maxAmmo = 10
    var reloading by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var gameOver by remember { mutableStateOf(false) }
    var killedInWave by remember { mutableIntStateOf(0) }
    var hurtFlash by remember { mutableIntStateOf(0) }
    var nextId by remember { mutableIntStateOf(1) }

    val zombies = remember { mutableStateListOf<VrZombie>() }
    val shots = remember { mutableStateListOf<LaserShot>() }

    fun spawnZombie() {
        val maxHp = if (wave >= 3 && Random.nextFloat() < 0.35f) 3 else if (wave >= 2) 2 else 1
        zombies.add(
            VrZombie(
                id = nextId++,
                laneX = -0.36f + Random.nextFloat() * 0.72f,
                depthZ = 1.0f,
                hp = maxHp,
                maxHp = maxHp,
                speed = 0.0045f + (wave - 1) * 0.0014f + Random.nextFloat() * 0.002f,
                walkPhase = Random.nextFloat() * 6.28f
            )
        )
    }

    fun restart() {
        score = 0; wave = 1; health = 100; ammo = maxAmmo; reloading = false
        paused = false; gameOver = false; killedInWave = 0; hurtFlash = 0
        zombies.clear(); shots.clear()
        repeat(2) { spawnZombie() }
    }

    fun triggerReload() {
        if (!reloading && ammo < maxAmmo && !gameOver) {
            reloading = true
        }
    }

    fun fireAt(nx: Float, ny: Float) {
        if (paused || gameOver || reloading) return
        if (ammo <= 0) {
            triggerReload()
            return
        }
        ammo--
        if (ammo == 0) triggerReload()

        // Find closest-to-viewer zombie intersecting reticle ray
        var bestIdx = -1
        var smallestZ = 99f
        zombies.forEachIndexed { idx, z ->
            val persp = (1.15f - z.depthZ).coerceIn(0.18f, 1.0f)
            val zx = 0.5f + z.laneX * persp
            val zy = 0.44f + (1.0f - z.depthZ) * 0.20f
            val bodyW = 0.11f * persp
            val bodyH = 0.25f * persp
            val dist = hypot((nx - zx) / bodyW, (ny - zy) / bodyH)
            if (dist <= 1.25f && z.depthZ < smallestZ) {
                smallestZ = z.depthZ
                bestIdx = idx
            }
        }

        val hit = bestIdx >= 0
        shots.add(LaserShot(nextId++, nx, ny, ttlFrames = 6, hit = hit))

        if (hit) {
            val z = zombies[bestIdx]
            val persp = (1.15f - z.depthZ).coerceIn(0.18f, 1.0f)
            val zy = 0.44f + (1.0f - z.depthZ) * 0.20f
            val isHeadshot = ny < (zy - 0.06f * persp)
            val dmg = if (isHeadshot) 2 else 1
            z.hp -= dmg
            z.hitFlashFrames = 5
            if (z.hp <= 0) {
                zombies.removeAt(bestIdx)
                score += if (isHeadshot) 35 * wave else 20 * wave
                killedInWave++
                if (killedInWave >= 4 + wave * 2) {
                    wave++
                    killedInWave = 0
                    health = (health + 15).coerceAtMost(100)
                }
            }
        }
    }

    LaunchedEffect(Unit) { repeat(2) { spawnZombie() } }

    LaunchedEffect(reloading) {
        if (reloading) {
            delay(850L)
            ammo = maxAmmo
            reloading = false
        }
    }

    LaunchedEffect(gestureState.pinchJustStarted) {
        if (!paused && !gameOver && gestureState.pinchJustStarted && gestureState.pointerActive) {
            fireAt(gestureState.pointerX, gestureState.pointerY)
        }
    }

    LaunchedEffect(paused, gameOver, wave) {
        var tick = 0
        while (isActive && !paused && !gameOver) {
            tick++
            if (tick % (36 - (wave * 3).coerceAtMost(20)) == 0 && zombies.size < (3 + wave).coerceAtMost(7)) {
                spawnZombie()
            }
            if (hurtFlash > 0) hurtFlash--

            val sIter = shots.listIterator()
            while (sIter.hasNext()) {
                val s = sIter.next()
                s.ttlFrames--
                if (s.ttlFrames <= 0) sIter.remove()
            }

            val zIter = zombies.listIterator()
            while (zIter.hasNext()) {
                val z = zIter.next()
                z.depthZ -= z.speed
                z.walkPhase += 0.18f
                if (z.hitFlashFrames > 0) z.hitFlashFrames--
                if (z.depthZ <= 0.10f) {
                    zIter.remove()
                    health = (health - 20).coerceAtLeast(0)
                    hurtFlash = 6
                    if (health <= 0) {
                        gameOver = true
                        onSaveBest(score)
                    }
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
            Text("Wave $wave • Score $score", color = NexCyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            Text("Ammo $ammo/$maxAmmo", color = if (reloading) NexWarning else NexTextPrimary, fontSize = 10.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedButton(onClick = { triggerReload() }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp), modifier = Modifier.height(24.dp)) {
                    Text(if (reloading) "..." else "Reload", fontSize = 9.sp, color = NexWarning)
                }
                OutlinedButton(onClick = { paused = !paused }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp), modifier = Modifier.height(24.dp)) {
                    Icon(if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, contentDescription = null, tint = NexCyan, modifier = Modifier.size(12.dp))
                }
            }
        }

        LinearProgressIndicator(
            progress = { health / 100f },
            color = if (health > 40) NexSuccess else NexError,
            trackColor = NexBlack,
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).height(5.dp)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(12.dp))
                .pointerInput(paused, gameOver) {
                    detectTapGestures { pos ->
                        if (size.width > 0 && size.height > 0) {
                            fireAt(pos.x / size.width, pos.y / size.height)
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                // Atmospheric night cemetery sky + horizon mist
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF070B16), Color(0xFF141E2B), Color(0xFF0D1418))
                    )
                )
                drawCircle(Color(0x33D8E6FF), radius = w * 0.11f, center = Offset(w * 0.78f, h * 0.22f))
                // Perspective path lines
                drawLine(Color(0x4438BDF8), Offset(w * 0.5f, h * 0.44f), Offset(0f, h), strokeWidth = 2f)
                drawLine(Color(0x4438BDF8), Offset(w * 0.5f, h * 0.44f), Offset(w, h), strokeWidth = 2f)

                // Draw zombies back-to-front
                zombies.sortedByDescending { it.depthZ }.forEach { z ->
                    val persp = (1.15f - z.depthZ).coerceIn(0.18f, 1.0f)
                    val cx = (0.5f + z.laneX * persp) * w
                    val cy = (0.44f + (1.0f - z.depthZ) * 0.20f + sin(z.walkPhase) * 0.015f) * h
                    val sc = minOf(w, h) * 0.26f * persp
                    val coat = if (z.hitFlashFrames > 0) Color.White else Color(0xFF2D4A3E)
                    val skin = if (z.hitFlashFrames > 0) NexError else Color(0xFF6B8E6E)

                    // 3D shaded legs & torso
                    drawRect(Color(0xFF1E293B), Offset(cx - sc * 0.24f, cy + sc * 0.35f), Size(sc * 0.20f, sc * 0.55f))
                    drawRect(Color(0xFF1E293B), Offset(cx + sc * 0.04f, cy + sc * 0.35f), Size(sc * 0.20f, sc * 0.55f))
                    drawRect(coat, Offset(cx - sc * 0.28f, cy - sc * 0.15f), Size(sc * 0.56f, sc * 0.54f))
                    // Outstretched arms
                    drawLine(skin, Offset(cx - sc * 0.28f, cy - sc * 0.05f), Offset(cx - sc * 0.56f, cy + sc * 0.12f), strokeWidth = sc * 0.13f, cap = StrokeCap.Round)
                    drawLine(skin, Offset(cx + sc * 0.28f, cy - sc * 0.05f), Offset(cx + sc * 0.56f, cy + sc * 0.12f), strokeWidth = sc * 0.13f, cap = StrokeCap.Round)
                    // Head + glowing eyes
                    drawCircle(skin, radius = sc * 0.21f, center = Offset(cx, cy - sc * 0.36f))
                    drawCircle(Color(0xFFFF3B30), radius = (sc * 0.045f).coerceAtLeast(2f), center = Offset(cx - sc * 0.08f, cy - sc * 0.38f))
                    drawCircle(Color(0xFFFF3B30), radius = (sc * 0.045f).coerceAtLeast(2f), center = Offset(cx + sc * 0.08f, cy - sc * 0.38f))
                }

                // Laser shots
                shots.forEach { s ->
                    val tx = s.targetX * w
                    val ty = s.targetY * h
                    drawLine(if (s.hit) NexCyan else NexWarning, Offset(w * 0.5f, h), Offset(tx, ty), strokeWidth = 5f)
                    if (s.hit) drawCircle(NexError.copy(alpha = 0.7f), radius = 22f, center = Offset(tx, ty))
                }

                if (hurtFlash > 0) {
                    drawRect(NexError.copy(alpha = 0.28f))
                }
            }

            if (paused || gameOver) {
                Surface(
                    color = NexSurface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, if (gameOver) NexError else NexCyan),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            if (gameOver) "Overrun! Game Over" else "Paused",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (gameOver) NexError else NexCyan
                        )
                        Text("Score: $score • Best: $bestScore • Wave $wave", color = NexTextPrimary, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!gameOver) {
                                Button(onClick = { paused = false }, colors = ButtonDefaults.buttonColors(containerColor = NexCyan, contentColor = NexBlack)) {
                                    Text("Resume", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                            }
                            Button(onClick = { restart() }, colors = ButtonDefaults.buttonColors(containerColor = NexPurple, contentColor = NexTextPrimary)) {
                                Text("Restart", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

// =====================================================================
// 2. KATANA BLOCK SLICER (BLADE RUSH) — Sunset Lake & Sky Lanterns
// =====================================================================

enum class KatanaDifficulty(val label: String, val baseSpeed: Float, val spawnEveryTicks: Int) {
    RIVER("River", 0.008f, 34),
    LANTERNS("Lanterns", 0.013f, 24),
    STORM("Storm", 0.019f, 16)
}

private enum class SliceDirection(val glyph: String) {
    ANY("✦"), LEFT("←"), RIGHT("→"), UP("↑"), DOWN("↓")
}

private data class KatanaBlock(
    val id: Int,
    var x: Float,
    var y: Float,
    var z: Float,      // 1.0 -> 0.1
    val dir: SliceDirection,
    val accent: Color
)

private data class SkyLantern(
    val id: Int,
    var x: Float,
    var y: Float,
    val speedY: Float,
    val scale: Float
)

private data class WaterRipple(
    val x: Float,
    val y: Float,
    var radius: Float,
    var alpha: Float
)

@Composable
fun KatanaBlockSlicerGame(
    gestureState: GestureState,
    bestScore: Int,
    onSaveBest: (Int) -> Unit,
    onBack: () -> Unit
) {
    var difficulty by remember { mutableStateOf(KatanaDifficulty.LANTERNS) }
    var score by remember { mutableIntStateOf(0) }
    var combo by remember { mutableIntStateOf(1) }
    var missed by remember { mutableIntStateOf(0) }
    var sliced by remember { mutableIntStateOf(0) }
    var paused by remember { mutableStateOf(false) }
    var gameOver by remember { mutableStateOf(false) }
    var timeLeft by remember { mutableIntStateOf(50) }
    var nextId by remember { mutableIntStateOf(1) }
    var animTime by remember { mutableFloatStateOf(0f) }

    val blocks = remember { mutableStateListOf<KatanaBlock>() }
    val trail = remember { mutableStateListOf<Offset>() }
    val ripples = remember { mutableStateListOf<WaterRipple>() }
    val lanterns = remember {
        mutableStateListOf<SkyLantern>().apply {
            repeat(9) { idx ->
                add(
                    SkyLantern(
                        idx + 1,
                        0.08f + Random.nextFloat() * 0.84f,
                        0.10f + Random.nextFloat() * 0.42f,
                        0.0008f + Random.nextFloat() * 0.001f,
                        0.7f + Random.nextFloat() * 0.6f
                    )
                )
            }
        }
    }

    fun restart(newDiff: KatanaDifficulty = difficulty) {
        difficulty = newDiff
        score = 0; combo = 1; missed = 0; sliced = 0; timeLeft = 50
        paused = false; gameOver = false
        blocks.clear(); trail.clear(); ripples.clear()
    }

    fun trySliceSegment(x0: Float, y0: Float, x1: Float, y1: Float) {
        if (paused || gameOver) return
        val dx = x1 - x0
        val dy = y1 - y0
        val dist = hypot(dx, dy)
        if (dist < 0.015f) return

        val iter = blocks.listIterator()
        while (iter.hasNext()) {
            val b = iter.next()
            val persp = (1.15f - b.z).coerceIn(0.25f, 1.1f)
            val hitR = 0.095f * persp
            if (hypot(x1 - b.x, y1 - b.y) <= hitR || hypot((x0 + x1) * 0.5f - b.x, (y0 + y1) * 0.5f - b.y) <= hitR) {
                val dirOk = when (b.dir) {
                    SliceDirection.ANY -> true
                    SliceDirection.LEFT -> dx < -abs(dy) * 0.4f
                    SliceDirection.RIGHT -> dx > abs(dy) * 0.4f
                    SliceDirection.UP -> dy < -abs(dx) * 0.4f
                    SliceDirection.DOWN -> dy > abs(dx) * 0.4f
                }
                iter.remove()
                ripples.add(WaterRipple(b.x, 0.72f + Random.nextFloat() * 0.16f, 0.02f, 0.8f))
                if (dirOk) {
                    sliced++
                    score += 25 * combo
                    combo = (combo + 1).coerceAtMost(8)
                } else {
                    combo = 1
                    score += 5
                }
            }
        }
    }

    LaunchedEffect(paused, gameOver) {
        while (isActive && !paused && !gameOver) {
            delay(1000L)
            timeLeft--
            if (timeLeft <= 0) {
                gameOver = true
                onSaveBest(score)
            }
        }
    }

    // Track hand swipe motion as blade movement
    var prevHandPos by remember { mutableStateOf<Offset?>(null) }
    LaunchedEffect(gestureState.pointerX, gestureState.pointerY, gestureState.pointerActive) {
        if (!paused && !gameOver && gestureState.pointerActive) {
            val cur = Offset(gestureState.pointerX, gestureState.pointerY)
            prevHandPos?.let { prev ->
                if (hypot(cur.x - prev.x, cur.y - prev.y) > 0.022f) {
                    trail.add(cur)
                    if (trail.size > 14) trail.removeAt(0)
                    trySliceSegment(prev.x, prev.y, cur.x, cur.y)
                }
            }
            prevHandPos = cur
        }
    }

    LaunchedEffect(paused, gameOver, difficulty) {
        var tick = 0
        while (isActive && !paused && !gameOver) {
            tick++
            animTime += 0.04f
            if (tick % difficulty.spawnEveryTicks == 0 && blocks.size < 6) {
                val dirs = SliceDirection.entries
                val d = if (difficulty == KatanaDifficulty.RIVER) SliceDirection.ANY else dirs[Random.nextInt(dirs.size)]
                blocks.add(
                    KatanaBlock(
                        id = nextId++,
                        x = 0.18f + Random.nextFloat() * 0.64f,
                        y = 0.24f + Random.nextFloat() * 0.44f,
                        z = 1.0f,
                        dir = d,
                        accent = if (Random.nextBoolean()) NexCyan else NexMagenta
                    )
                )
            }

            lanterns.forEach { l ->
                l.y -= l.speedY
                if (l.y < -0.05f) {
                    l.y = 0.54f
                    l.x = 0.08f + Random.nextFloat() * 0.84f
                }
            }

            val rIter = ripples.listIterator()
            while (rIter.hasNext()) {
                val r = rIter.next()
                r.radius += 0.008f
                r.alpha -= 0.035f
                if (r.alpha <= 0f) rIter.remove()
            }

            val bIter = blocks.listIterator()
            while (bIter.hasNext()) {
                val b = bIter.next()
                b.z -= difficulty.baseSpeed
                if (b.z <= 0.12f) {
                    bIter.remove()
                    missed++
                    combo = 1
                }
            }
            if (trail.size > 1 && tick % 3 == 0) trail.removeAt(0)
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
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                KatanaDifficulty.entries.forEach { d ->
                    FilterChip(
                        selected = difficulty == d,
                        onClick = { restart(d) },
                        label = { Text(d.label, fontSize = 9.sp) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFFF97316).copy(alpha = 0.30f), selectedLabelColor = Color(0xFFFDBA74))
                    )
                }
            }
            Text("$score (x$combo) • ${timeLeft}s", color = NexCyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            OutlinedButton(onClick = { paused = !paused }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp), modifier = Modifier.height(24.dp)) {
                Icon(if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, contentDescription = null, tint = NexCyan, modifier = Modifier.size(12.dp))
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(12.dp))
                .pointerInput(paused, gameOver, difficulty) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        if (size.width > 0 && size.height > 0) {
                            val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                            val ny = (change.position.y / size.height).coerceIn(0f, 1f)
                            val px = ((change.position.x - drag.x) / size.width).coerceIn(0f, 1f)
                            val py = ((change.position.y - drag.y) / size.height).coerceIn(0f, 1f)
                            trail.add(Offset(nx, ny))
                            if (trail.size > 14) trail.removeAt(0)
                            trySliceSegment(px, py, nx, ny)
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                // Sunset lake sky & reflective water
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF1D1B3A), Color(0xFF8C3B4A), Color(0xFFE58C4C)),
                        startY = 0f,
                        endY = h * 0.60f
                    ),
                    size = Size(w, h * 0.60f)
                )
                drawCircle(Color(0x99FDE68A), radius = w * 0.085f, center = Offset(w * 0.5f, h * 0.50f))
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF282038), Color(0xFF0A1424)),
                        startY = h * 0.60f,
                        endY = h
                    ),
                    topLeft = Offset(0f, h * 0.60f),
                    size = Size(w, h * 0.40f)
                )

                // Floating sky lanterns
                lanterns.forEach { l ->
                    val lx = l.x * w
                    val ly = l.y * h
                    drawCircle(Color(0x44FBBF24), radius = 14f * l.scale, center = Offset(lx, ly))
                    drawRect(Color(0xFFF59E0B), Offset(lx - 5f * l.scale, ly - 7f * l.scale), Size(10f * l.scale, 13f * l.scale))
                }

                // Water ripples
                ripples.forEach { r ->
                    drawOval(
                        color = NexCyan.copy(alpha = r.alpha.coerceIn(0f, 1f)),
                        topLeft = Offset((r.x - r.radius) * w, (r.y - r.radius * 0.3f) * h),
                        size = Size(r.radius * 2f * w, r.radius * 0.6f * h),
                        style = Stroke(width = 2.5f)
                    )
                }

                // 3D approaching directional slice blocks
                blocks.sortedByDescending { it.z }.forEach { b ->
                    val persp = (1.15f - b.z).coerceIn(0.25f, 1.1f)
                    val sz = minOf(w, h) * 0.16f * persp
                    val cx = b.x * w
                    val cy = b.y * h
                    drawRect(Color(0xCC1E293B), Offset(cx - sz * 0.5f, cy - sz * 0.5f), Size(sz, sz))
                    drawRect(b.accent, Offset(cx - sz * 0.5f, cy - sz * 0.5f), Size(sz, sz), style = Stroke(width = 3.5f))
                    // Directional indicator arrow inside cube
                    val arrowLen = sz * 0.28f
                    when (b.dir) {
                        SliceDirection.LEFT -> drawLine(Color.White, Offset(cx + arrowLen, cy), Offset(cx - arrowLen, cy), strokeWidth = 4f)
                        SliceDirection.RIGHT -> drawLine(Color.White, Offset(cx - arrowLen, cy), Offset(cx + arrowLen, cy), strokeWidth = 4f)
                        SliceDirection.UP -> drawLine(Color.White, Offset(cx, cy + arrowLen), Offset(cx, cy - arrowLen), strokeWidth = 4f)
                        SliceDirection.DOWN -> drawLine(Color.White, Offset(cx, cy - arrowLen), Offset(cx, cy + arrowLen), strokeWidth = 4f)
                        SliceDirection.ANY -> drawCircle(Color.White, radius = sz * 0.18f, center = Offset(cx, cy), style = Stroke(width = 3f))
                    }
                }

                // Luminous katana slash trail
                if (trail.size >= 2) {
                    val path = Path()
                    trail.forEachIndexed { idx, p ->
                        val pt = Offset(p.x * w, p.y * h)
                        if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                    }
                    drawPath(path, NexCyan.copy(alpha = 0.45f), style = Stroke(width = 14f, cap = StrokeCap.Round))
                    drawPath(path, Color.White, style = Stroke(width = 4f, cap = StrokeCap.Round))
                }
            }

            if (paused || gameOver) {
                val total = (sliced + missed).coerceAtLeast(1)
                val acc = (sliced * 100) / total
                val stars = when {
                    score >= 500 && acc >= 75 -> 3
                    score >= 220 -> 2
                    else -> 1
                }
                Surface(
                    color = NexSurface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color(0xFFF97316)),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(if (gameOver) "Blade Rush Complete!" else "Paused", style = MaterialTheme.typography.titleMedium, color = Color(0xFFFDBA74))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            repeat(3) { i ->
                                Icon(Icons.Rounded.Star, contentDescription = null, tint = if (i < stars) Color(0xFFFACC15) else NexTextMuted, modifier = Modifier.size(20.dp))
                            }
                        }
                        Text("Score: $score • Best: $bestScore • Accuracy: $acc%", color = NexTextPrimary, fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!gameOver) {
                                Button(onClick = { paused = false }, colors = ButtonDefaults.buttonColors(containerColor = NexCyan, contentColor = NexBlack)) {
                                    Text("Resume", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                            }
                            Button(onClick = { restart(difficulty) }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF97316), contentColor = NexBlack)) {
                                Text("Play Again", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

// =====================================================================
// 3. VR SPACE TARGET SHOOTER
// =====================================================================

private data class SpaceEnemy(
    val id: Int,
    var x: Float,
    var y: Float,
    var z: Float,      // 1.0 -> 0.1
    val isDrone: Boolean,
    var spin: Float
)

private data class ExplosionParticle(
    var x: Float,
    var y: Float,
    val vx: Float,
    val vy: Float,
    var life: Int,
    val color: Color
)

@Composable
fun SpaceTargetShooterGame(
    gestureState: GestureState,
    bestScore: Int,
    onSaveBest: (Int) -> Unit,
    onBack: () -> Unit
) {
    var level by remember { mutableIntStateOf(1) }
    var score by remember { mutableIntStateOf(0) }
    var combo by remember { mutableIntStateOf(1) }
    var shield by remember { mutableIntStateOf(100) }
    var kills by remember { mutableIntStateOf(0) }
    var paused by remember { mutableStateOf(false) }
    var gameOver by remember { mutableStateOf(false) }
    var nextId by remember { mutableIntStateOf(1) }

    val enemies = remember { mutableStateListOf<SpaceEnemy>() }
    val particles = remember { mutableStateListOf<ExplosionParticle>() }
    val lasers = remember { mutableStateListOf<LaserShot>() }
    val stars = remember { List(48) { Triple(Random.nextFloat(), Random.nextFloat(), 0.4f + Random.nextFloat() * 1.4f) } }

    fun spawnEnemy() {
        enemies.add(
            SpaceEnemy(
                id = nextId++,
                x = 0.16f + Random.nextFloat() * 0.68f,
                y = 0.16f + Random.nextFloat() * 0.64f,
                z = 1.0f,
                isDrone = Random.nextFloat() < 0.45f,
                spin = Random.nextFloat() * 6.28f
            )
        )
    }

    fun restart() {
        level = 1; score = 0; combo = 1; shield = 100; kills = 0; paused = false; gameOver = false
        enemies.clear(); particles.clear(); lasers.clear()
        repeat(3) { spawnEnemy() }
    }

    fun shootAt(nx: Float, ny: Float) {
        if (paused || gameOver) return
        val hitIdx = enemies.indexOfFirst { e ->
            val persp = (1.15f - e.z).coerceIn(0.25f, 1.15f)
            hypot(nx - e.x, ny - e.y) <= 0.10f * persp
        }
        val hit = hitIdx >= 0
        lasers.add(LaserShot(nextId++, nx, ny, ttlFrames = 5, hit = hit))
        if (hit) {
            val e = enemies.removeAt(hitIdx)
            val col = if (e.isDrone) NexMagenta else NexCyan
            repeat(8) {
                val ang = Random.nextFloat() * 6.28f
                val spd = 0.006f + Random.nextFloat() * 0.012f
                particles.add(ExplosionParticle(e.x, e.y, cos(ang) * spd, sin(ang) * spd, 12, col))
            }
            kills++
            score += (if (e.isDrone) 35 else 20) * combo
            combo = (combo + 1).coerceAtMost(8)
            if (kills % 8 == 0) {
                level++
                shield = (shield + 10).coerceAtMost(100)
            }
            spawnEnemy()
        } else {
            combo = 1
        }
    }

    LaunchedEffect(Unit) { repeat(3) { spawnEnemy() } }

    LaunchedEffect(gestureState.pinchJustStarted) {
        if (!paused && !gameOver && gestureState.pinchJustStarted && gestureState.pointerActive) {
            shootAt(gestureState.pointerX, gestureState.pointerY)
        }
    }

    LaunchedEffect(paused, gameOver, level) {
        var tick = 0
        while (isActive && !paused && !gameOver) {
            tick++
            if (tick % (28 - (level * 2).coerceAtMost(14)) == 0 && enemies.size < 6) spawnEnemy()

            lasers.listIterator().apply {
                while (hasNext()) {
                    val l = next()
                    l.ttlFrames--
                    if (l.ttlFrames <= 0) remove()
                }
            }
            particles.listIterator().apply {
                while (hasNext()) {
                    val p = next()
                    p.x += p.vx; p.y += p.vy; p.life--
                    if (p.life <= 0) remove()
                }
            }
            val eIter = enemies.listIterator()
            while (eIter.hasNext()) {
                val e = eIter.next()
                e.z -= 0.0055f + level * 0.0012f
                e.spin += 0.08f
                if (e.z <= 0.12f) {
                    eIter.remove()
                    combo = 1
                    shield = (shield - 20).coerceAtLeast(0)
                    if (shield <= 0) {
                        gameOver = true
                        onSaveBest(score)
                    }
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
            Text("Lv $level • $score (x$combo)", color = NexCyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            Text("Shield $shield%", color = if (shield > 40) NexSuccess else NexError, fontSize = 10.sp)
            OutlinedButton(onClick = { paused = !paused }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp), modifier = Modifier.height(24.dp)) {
                Icon(if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, contentDescription = null, tint = NexCyan, modifier = Modifier.size(12.dp))
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 6.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF03050C))
                .pointerInput(paused, gameOver) {
                    detectTapGestures { pos ->
                        if (size.width > 0 && size.height > 0) {
                            shootAt(pos.x / size.width, pos.y / size.height)
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                stars.forEach { (sx, sy, sz) ->
                    drawCircle(Color.White.copy(alpha = 0.55f), radius = sz, center = Offset(sx * w, sy * h))
                }
                enemies.sortedByDescending { it.z }.forEach { e ->
                    val persp = (1.15f - e.z).coerceIn(0.22f, 1.15f)
                    val r = minOf(w, h) * 0.085f * persp
                    val c = Offset(e.x * w, e.y * h)
                    if (e.isDrone) {
                        // Rotating enemy drone diamond + core
                        val path = Path().apply {
                            moveTo(c.x + cos(e.spin) * r, c.y + sin(e.spin) * r)
                            lineTo(c.x + cos(e.spin + 1.57f) * r, c.y + sin(e.spin + 1.57f) * r)
                            lineTo(c.x + cos(e.spin + 3.14f) * r, c.y + sin(e.spin + 3.14f) * r)
                            lineTo(c.x + cos(e.spin + 4.71f) * r, c.y + sin(e.spin + 4.71f) * r)
                            close()
                        }
                        drawPath(path, NexMagenta.copy(alpha = 0.30f))
                        drawPath(path, NexMagenta, style = Stroke(width = 3f))
                        drawCircle(NexError, radius = r * 0.3f, center = c)
                    } else {
                        // Jagged asteroid target
                        drawCircle(Color(0xFF334155), radius = r, center = c)
                        drawCircle(NexCyan, radius = r, center = c, style = Stroke(width = 2.5f))
                    }
                }
                lasers.forEach { l ->
                    val tx = l.targetX * w
                    val ty = l.targetY * h
                    drawLine(NexCyan, Offset(w * 0.25f, h), Offset(tx, ty), strokeWidth = 4f)
                    drawLine(NexMagenta, Offset(w * 0.75f, h), Offset(tx, ty), strokeWidth = 4f)
                }
                particles.forEach { p ->
                    drawCircle(p.color.copy(alpha = (p.life / 12f).coerceIn(0f, 1f)), radius = 5f, center = Offset(p.x * w, p.y * h))
                }
            }

            if (paused || gameOver) {
                Surface(
                    color = NexSurface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, if (gameOver) NexError else NexCyan),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(if (gameOver) "Hull Breached!" else "Paused", style = MaterialTheme.typography.titleMedium, color = if (gameOver) NexError else NexCyan)
                        Text("Score: $score • Best: $bestScore • Level $level", color = NexTextPrimary, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!gameOver) {
                                Button(onClick = { paused = false }, colors = ButtonDefaults.buttonColors(containerColor = NexCyan, contentColor = NexBlack)) {
                                    Text("Resume", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                            }
                            Button(onClick = { restart() }, colors = ButtonDefaults.buttonColors(containerColor = NexPurple, contentColor = NexTextPrimary)) {
                                Text("Restart", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
