package com.nexvr.app.ui.gaming.games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import com.nexvr.app.ui.theme.NexBlack
import com.nexvr.app.ui.theme.NexCyan
import com.nexvr.app.ui.theme.NexError
import com.nexvr.app.ui.theme.NexPurple
import com.nexvr.app.ui.theme.NexSuccess
import com.nexvr.app.ui.theme.NexSurface
import com.nexvr.app.ui.theme.NexSurfaceElevated
import com.nexvr.app.ui.theme.NexTextPrimary
import com.nexvr.app.ui.theme.NexTextSecondary
import com.nexvr.app.ui.theme.NexWarning
import com.nexvr.app.vr.audio.VrSoundEffects
import com.nexvr.app.vr.game.VrDifficulty
import com.nexvr.app.vr.input.VrGameInputState
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

private enum class FruitKind(
    val outer: Color,
    val inner: Color,
    val radius: Float,
    val points: Int,
    val isBomb: Boolean = false
) {
    WATERMELON(Color(0xFF16A34A), Color(0xFFEF4444), 0.068f, 15),
    APPLE(Color(0xFFDC2626), Color(0xFFFEF3C7), 0.052f, 10),
    ORANGE(Color(0xFFF97316), Color(0xFFFED7AA), 0.050f, 10),
    PINEAPPLE(Color(0xFFEAB308), Color(0xFFFEF08A), 0.060f, 20),
    MANGO(Color(0xFFFB7185), Color(0xFFFDE047), 0.054f, 15),
    BOMB(Color(0xFF1F2937), Color(0xFFEF4444), 0.056f, 0, isBomb = true)
}

private data class FlyingFruit(
    val id: Int,
    val kind: FruitKind,
    var x: Float,
    var y: Float,
    var depthZ: Float,
    var vx: Float,
    var vy: Float,
    var rotRad: Float,
    var spin: Float,
    var sliced: Boolean = false
)

private data class SlicedFruitHalf(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val color: Color,
    val core: Color,
    val radius: Float,
    var alpha: Float = 1f
)

private data class FruitSplash(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val color: Color,
    var life: Float = 1f
)

@Composable
fun VrFruitKatanaGame(
    input: VrGameInputState,
    difficulty: VrDifficulty,
    bestScore: Int,
    soundEffects: VrSoundEffects,
    onChangeDifficulty: (VrDifficulty) -> Unit,
    onSaveBest: (Int) -> Unit,
    onBack: () -> Unit
) {
    var score by remember { mutableIntStateOf(0) }
    var lives by remember { mutableIntStateOf(3) }
    var level by remember { mutableIntStateOf(1) }
    var comboCount by remember { mutableIntStateOf(0) }
    var comboBanner by remember { mutableStateOf("") }
    var paused by remember { mutableStateOf(false) }
    var gameOver by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }

    val fruits = remember { mutableStateListOf<FlyingFruit>() }
    val halves = remember { mutableStateListOf<SlicedFruitHalf>() }
    val splashes = remember { mutableStateListOf<FruitSplash>() }
    val bladeTrail = remember { mutableStateListOf<Offset>() }

    var touchX by remember { mutableFloatStateOf(0.5f) }
    var touchY by remember { mutableFloatStateOf(0.5f) }
    var prevBladeX by remember { mutableFloatStateOf(0.5f) }
    var prevBladeY by remember { mutableFloatStateOf(0.5f) }
    var nextId by remember { mutableIntStateOf(1) }
    var spawnAccumMs by remember { mutableIntStateOf(0) }
    var comboWindowMs by remember { mutableIntStateOf(0) }
    var lastFrameTrigger by remember { mutableStateOf(false) }

    fun resetGame() {
        fruits.clear()
        halves.clear()
        splashes.clear()
        bladeTrail.clear()
        score = 0
        lives = 3
        level = 1
        comboCount = 0
        comboBanner = ""
        paused = false
        gameOver = false
        spawnAccumMs = 0
    }

    LaunchedEffect(paused, gameOver, difficulty) {
        while (isActive && !paused && !gameOver) {
            delay(30L)
            tick++
            spawnAccumMs += 30
            if (comboWindowMs > 0) {
                comboWindowMs -= 30
                if (comboWindowMs <= 0) {
                    if (comboCount >= 2) {
                        score += comboCount * 10
                        comboBanner = "x$comboCount COMBO!"
                    }
                    comboCount = 0
                }
            }

            level = 1 + (score / 120)
            val spawnPeriod = (1150 - level * 85) / difficulty.speedMultiplier
            if (spawnAccumMs >= spawnPeriod.toInt().coerceAtLeast(380)) {
                spawnAccumMs = 0
                val count = if (level >= 3 && Random.nextFloat() < 0.45f) 2 else 1
                repeat(count) {
                    val allowBomb = level >= 2 && Random.nextFloat() < 0.16f
                    val kind = if (allowBomb) {
                        FruitKind.BOMB
                    } else {
                        val safe = FruitKind.entries.filter { !it.isBomb }
                        safe[Random.nextInt(safe.size)]
                    }
                    val startX = Random.nextFloat() * 0.64f + 0.18f
                    val vx = ((0.5f - startX) * 0.55f) + (Random.nextFloat() - 0.5f) * 0.25f
                    fruits.add(
                        FlyingFruit(
                            id = nextId++,
                            kind = kind,
                            x = startX,
                            y = 1.04f,
                            depthZ = Random.nextFloat() * 0.25f + 0.10f,
                            vx = vx * difficulty.speedMultiplier,
                            vy = -(Random.nextFloat() * 0.34f + 1.05f) * (0.95f + level * 0.03f),
                            rotRad = Random.nextFloat() * 6.28f,
                            spin = (Random.nextFloat() - 0.5f) * 4.5f
                        )
                    )
                }
            }

            // Blade position from real Camera Hand OR fallback pointer / touch
            val bx = if (input.usingCameraHands) input.aimX else touchX
            val by = if (input.usingCameraHands) input.aimY else touchY
            val segLen = hypot(bx - prevBladeX, by - prevBladeY)
            val justTriggered = input.triggerJustPressed && !lastFrameTrigger
            lastFrameTrigger = input.triggerJustPressed

            val slashActive = (input.usingCameraHands && (input.swingSpeed >= 0.30f || segLen >= 0.014f || justTriggered)) ||
                (!input.usingCameraHands && (segLen >= 0.012f || justTriggered))

            if (segLen > 0.004f || justTriggered) {
                bladeTrail.add(Offset(bx, by))
                if (bladeTrail.size > 12) bladeTrail.removeAt(0)
            } else if (bladeTrail.isNotEmpty()) {
                bladeTrail.removeAt(0)
            }

            // Slash ray segment (extend slightly when button/gaze tap launches diagonal slash)
            val ax = if (justTriggered && segLen < 0.03f) (bx - 0.10f).coerceIn(0f, 1f) else prevBladeX
            val ay = if (justTriggered && segLen < 0.03f) (by + 0.08f).coerceIn(0f, 1f) else prevBladeY
            val cx = if (justTriggered && segLen < 0.03f) (bx + 0.10f).coerceIn(0f, 1f) else bx
            val cy = if (justTriggered && segLen < 0.03f) (by - 0.08f).coerceIn(0f, 1f) else by
            if (justTriggered && segLen < 0.03f) {
                bladeTrail.clear()
                bladeTrail.add(Offset(ax, ay))
                bladeTrail.add(Offset(bx, by))
                bladeTrail.add(Offset(cx, cy))
            }
            prevBladeX = bx
            prevBladeY = by

            val dt = 0.030f
            val removed = mutableListOf<FlyingFruit>()
            for (f in fruits) {
                f.x += f.vx * dt
                f.y += f.vy * dt
                f.vy += 1.28f * dt
                f.rotRad += f.spin * dt

                if (!f.sliced && slashActive && segmentCircleHit(ax, ay, cx, cy, f.x, f.y, f.kind.radius * 1.15f)) {
                    f.sliced = true
                    removed.add(f)
                    if (f.kind.isBomb) {
                        soundEffects.playBombBuzz()
                        lives = (lives - 1).coerceAtLeast(0)
                        comboCount = 0
                        comboBanner = "BOMB HIT!"
                        repeat(12) {
                            splashes.add(
                                FruitSplash(
                                    x = f.x,
                                    y = f.y,
                                    vx = (Random.nextFloat() - 0.5f) * 0.9f,
                                    vy = (Random.nextFloat() - 0.5f) * 0.9f,
                                    color = NexError
                                )
                            )
                        }
                        if (lives <= 0) {
                            gameOver = true
                            onSaveBest(score)
                        }
                    } else {
                        comboCount++
                        comboWindowMs = 420
                        soundEffects.playSwordSlice(comboCount)
                        score += f.kind.points
                        halves.add(SlicedFruitHalf(f.x - 0.015f, f.y, -0.22f, -0.18f, f.kind.outer, f.kind.inner, f.kind.radius * 0.72f))
                        halves.add(SlicedFruitHalf(f.x + 0.015f, f.y, 0.22f, -0.12f, f.kind.outer, f.kind.inner, f.kind.radius * 0.72f))
                        repeat(8) {
                            splashes.add(
                                FruitSplash(
                                    x = f.x,
                                    y = f.y,
                                    vx = (Random.nextFloat() - 0.5f) * 0.75f,
                                    vy = (Random.nextFloat() - 0.5f) * 0.75f,
                                    color = f.kind.inner
                                )
                            )
                        }
                    }
                } else if (f.y > 1.14f && f.vy > 0f) {
                    removed.add(f)
                    if (!f.kind.isBomb && !f.sliced) {
                        lives = (lives - 1).coerceAtLeast(0)
                        if (lives <= 0) {
                            gameOver = true
                            onSaveBest(score)
                        }
                    }
                }
            }
            fruits.removeAll(removed)

            val deadHalves = mutableListOf<SlicedFruitHalf>()
            for (h in halves) {
                h.x += h.vx * dt
                h.y += h.vy * dt
                h.vy += 1.45f * dt
                h.alpha = (h.alpha - 0.028f).coerceAtLeast(0f)
                if (h.alpha <= 0.02f || h.y > 1.15f) deadHalves.add(h)
            }
            halves.removeAll(deadHalves)

            val deadSplashes = mutableListOf<FruitSplash>()
            for (s in splashes) {
                s.x += s.vx * dt
                s.y += s.vy * dt
                s.life -= 0.045f
                if (s.life <= 0f) deadSplashes.add(s)
            }
            splashes.removeAll(deadSplashes)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val headOffsetX = (-input.headYawDeg * 0.0045f).coerceIn(-0.18f, 0.18f)
        val headOffsetY = (input.headPitchDeg * 0.0045f).coerceIn(-0.14f, 0.14f)

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        touchX = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        touchY = (change.position.y / size.height.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        touchX = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        touchY = (offset.y / size.height.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            @Suppress("UNUSED_EXPRESSION")
            tick

            // 3D Sunset Dojang Sky & Timber Floor Horizon shifting gently with 3DoF Head Pose
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x55131E3A), Color(0x44421A34), Color(0x550E1117))
                )
            )
            val horizonY = h * (0.68f + headOffsetY)
            drawLine(
                color = Color(0x44F59E0B),
                start = Offset(0f, horizonY),
                end = Offset(w, horizonY),
                strokeWidth = 2f
            )
            for (i in -4..4) {
                val gx = w * (0.5f + headOffsetX + i * 0.18f)
                drawLine(
                    color = Color(0x28F59E0B),
                    start = Offset(w * (0.5f + headOffsetX + i * 0.06f), horizonY),
                    end = Offset(gx, h),
                    strokeWidth = 1.8f
                )
            }

            // Flying 3D Fruits & Bombs
            fruits.forEach { fruit ->
                val cx = (fruit.x + headOffsetX * 0.5f) * w
                val cy = (fruit.y + headOffsetY * 0.5f) * h
                val r = fruit.kind.radius * minOf(w, h) * (1.12f - fruit.depthZ * 0.35f)
                drawCircle(color = fruit.kind.outer, radius = r, center = Offset(cx, cy))
                drawCircle(color = fruit.kind.inner.copy(alpha = 0.78f), radius = r * 0.65f, center = Offset(cx, cy))
                if (fruit.kind.isBomb) {
                    val spark = Offset(cx + cos(fruit.rotRad) * r, cy - r * 0.9f)
                    drawLine(color = Color(0xFFFDE047), start = Offset(cx, cy - r * 0.7f), end = spark, strokeWidth = 3.5f)
                    drawCircle(color = Color(0xFFEF4444), radius = 5f, center = spark)
                } else {
                    val stem = Offset(cx + cos(fruit.rotRad) * r * 0.4f, cy - r * 0.85f)
                    drawCircle(color = Color(0xFFDCFCE7), radius = r * 0.18f, center = stem)
                }
            }

            // Sliced Halves & Juice Splashes
            halves.forEach { half ->
                val cx = (half.x + headOffsetX * 0.5f) * w
                val cy = (half.y + headOffsetY * 0.5f) * h
                val r = half.radius * minOf(w, h)
                drawArc(
                    color = half.color.copy(alpha = half.alpha),
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(cx - r, cy - r),
                    size = Size(r * 2f, r * 2f)
                )
                drawArc(
                    color = half.core.copy(alpha = half.alpha),
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(cx - r * 0.72f, cy - r * 0.72f),
                    size = Size(r * 1.44f, r * 1.44f)
                )
            }

            splashes.forEach { s ->
                drawCircle(
                    color = s.color.copy(alpha = s.life.coerceIn(0f, 1f)),
                    radius = 6f * s.life,
                    center = Offset((s.x + headOffsetX * 0.5f) * w, (s.y + headOffsetY * 0.5f) * h)
                )
            }

            // Glowing Katana Slash Trail
            if (bladeTrail.size >= 2) {
                val trailPath = Path().apply {
                    moveTo(bladeTrail.first().x * w, bladeTrail.first().y * h)
                    for (i in 1 until bladeTrail.size) {
                        lineTo(bladeTrail[i].x * w, bladeTrail[i].y * h)
                    }
                }
                drawPath(trailPath, color = NexCyan.copy(alpha = 0.38f), style = Stroke(width = 16f, cap = StrokeCap.Round))
                drawPath(trailPath, color = Color.White, style = Stroke(width = 5f, cap = StrokeCap.Round))
            }
        }

        // Compact Top Scoreboard
        Surface(
            color = NexSurface.copy(alpha = 0.88f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, NexCyan.copy(alpha = 0.45f)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 42.dp, start = 8.dp, end = 8.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Score: $score", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NexCyan)
                Text("Lv $level", fontSize = 10.sp, color = NexTextSecondary)
                Text("Lives: ${"♥".repeat(lives).ifEmpty { "0" }}", fontSize = 11.sp, color = NexError, fontWeight = FontWeight.Bold)
                if (comboBanner.isNotBlank()) {
                    Text(comboBanner, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = NexWarning)
                }
                Text("Best: ${maxOf(bestScore, score)}", fontSize = 10.sp, color = NexSuccess)
                OutlinedButton(onClick = { paused = !paused }, border = BorderStroke(1.dp, NexCyan)) {
                    Text(if (paused) "Resume" else "Pause", fontSize = 9.sp, color = NexCyan)
                }
                OutlinedButton(onClick = onBack, border = BorderStroke(1.dp, NexPurple)) {
                    Text("Exit", fontSize = 9.sp, color = NexPurple)
                }
            }
        }

        // Difficulty Selector Chips bottom-left
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            VrDifficulty.entries.forEach { d ->
                FilterChip(
                    selected = difficulty == d,
                    onClick = { onChangeDifficulty(d) },
                    label = { Text(d.label, fontSize = 9.5.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NexCyan.copy(alpha = 0.25f),
                        selectedLabelColor = NexCyan
                    )
                )
            }
        }

        if (paused || gameOver) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(NexBlack.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = NexSurfaceElevated,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, if (gameOver) NexError else NexCyan),
                    modifier = Modifier.fillMaxWidth(0.62f)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (gameOver) "Dojang Run Complete" else "Fruit Katana Paused",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (gameOver) NexError else NexCyan
                        )
                        Text(
                            text = "Final Score: $score  |  Best: ${maxOf(bestScore, score)}",
                            fontSize = 12.sp,
                            color = NexTextPrimary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { if (gameOver) resetGame() else paused = false },
                                colors = ButtonDefaults.buttonColors(containerColor = NexCyan, contentColor = NexBlack)
                            ) {
                                Text(if (gameOver) "Play Again" else "Resume", fontWeight = FontWeight.Bold)
                            }
                            if (!gameOver) {
                                OutlinedButton(onClick = { resetGame() }) {
                                    Text("Restart")
                                }
                            }
                            OutlinedButton(onClick = onBack) {
                                Text("Library")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun segmentCircleHit(
    x1: Float, y1: Float,
    x2: Float, y2: Float,
    cx: Float, cy: Float,
    r: Float
): Boolean {
    val dx = x2 - x1
    val dy = y2 - y1
    val lenSq = dx * dx + dy * dy
    if (lenSq < 1e-6f) {
        return hypot(cx - x1, cy - y1) <= r
    }
    val t = (((cx - x1) * dx + (cy - y1) * dy) / lenSq).coerceIn(0f, 1f)
    val projX = x1 + t * dx
    val projY = y1 + t * dy
    return hypot(cx - projX, cy - projY) <= r
}
