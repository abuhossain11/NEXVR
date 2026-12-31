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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexvr.app.ui.theme.NexBlack
import com.nexvr.app.ui.theme.NexCyan
import com.nexvr.app.ui.theme.NexError
import com.nexvr.app.ui.theme.NexMagenta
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
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

private data class CartoonZombie(
    val id: Int,
    var laneX: Float,
    var depthZ: Float, // 1.0 (far) .. 0.10 (player)
    var hp: Int,
    val maxHp: Int,
    val speed: Float,
    var walkPhase: Float,
    var flashFrames: Int = 0
)

private data class BlasterBeam(
    val targetX: Float,
    val targetY: Float,
    var ttl: Int,
    val hit: Boolean,
    val critical: Boolean
)

@Composable
fun VrZombieDefenseGame(
    input: VrGameInputState,
    difficulty: VrDifficulty,
    bestScore: Int,
    soundEffects: VrSoundEffects,
    onChangeDifficulty: (VrDifficulty) -> Unit,
    onSaveBest: (Int) -> Unit,
    onBack: () -> Unit
) {
    var score by remember { mutableIntStateOf(0) }
    var wave by remember { mutableIntStateOf(1) }
    var health by remember { mutableIntStateOf(100) }
    var ammo by remember { mutableIntStateOf(12) }
    val maxAmmo = 12
    var reloading by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var gameOver by remember { mutableStateOf(false) }
    var statusTag by remember { mutableStateOf("") }
    var hurtFlash by remember { mutableIntStateOf(0) }
    var tick by remember { mutableIntStateOf(0) }

    val zombies = remember { mutableStateListOf<CartoonZombie>() }
    val beams = remember { mutableStateListOf<BlasterBeam>() }

    var nextId by remember { mutableIntStateOf(1) }
    var spawnedInWave by remember { mutableIntStateOf(0) }
    var spawnAccumMs by remember { mutableIntStateOf(0) }
    var touchAimX by remember { mutableFloatStateOf(0.5f) }
    var touchAimY by remember { mutableFloatStateOf(0.5f) }
    var manualFire by remember { mutableStateOf(false) }
    var wasFist by remember { mutableStateOf(false) }
    var lastTrigger by remember { mutableStateOf(false) }
    var lastTriggerMs by remember { mutableStateOf(0L) }

    val headShiftX = (-input.headYawDeg * 0.0055f).coerceIn(-0.22f, 0.22f)
    val headShiftY = (input.headPitchDeg * 0.0055f).coerceIn(-0.16f, 0.16f)
    val aimX = if (input.usingCameraHands) input.aimX else touchAimX
    val aimY = if (input.usingCameraHands) input.aimY else touchAimY

    fun resetGame() {
        zombies.clear()
        beams.clear()
        score = 0
        wave = 1
        health = 100
        ammo = maxAmmo
        reloading = false
        paused = false
        gameOver = false
        spawnedInWave = 0
        spawnAccumMs = 0
        hurtFlash = 0
        statusTag = "Wave 1"
    }

    fun triggerFire(ax: Float, ay: Float) {
        if (paused || gameOver || reloading) return
        if (ammo <= 0) {
            reloading = true
            statusTag = "Reloading..."
            return
        }
        ammo--
        soundEffects.playLaserShot()
        if (ammo == 0) {
            reloading = true
            statusTag = "Auto-Reloading..."
        }

        // Hit test nearest zombie in world projection
        val target = zombies.sortedBy { it.depthZ }.firstOrNull { z ->
            val scale = (1.18f - z.depthZ * 0.72f).coerceIn(0.30f, 1.2f)
            val zx = 0.5f + z.laneX * scale + headShiftX
            val zy = 0.56f - (1f - z.depthZ) * 0.04f + headShiftY
            val hitW = 0.09f * scale
            val hitH = 0.22f * scale
            abs(ax - zx) <= hitW && ay in (zy - hitH * 0.88f)..(zy + hitH * 0.35f)
        }

        if (target != null) {
            val scale = (1.18f - target.depthZ * 0.72f).coerceIn(0.30f, 1.2f)
            val headCenterY = 0.56f - (1f - target.depthZ) * 0.04f - 0.14f * scale + headShiftY
            val critical = abs(ay - headCenterY) <= 0.055f * scale
            target.hp -= if (critical) 2 else 1
            target.flashFrames = 4
            target.depthZ = (target.depthZ + 0.05f).coerceAtMost(0.95f)
            soundEffects.playZombieHit()
            statusTag = if (critical) "CRITICAL HIT!" else "HIT!"
            beams.add(BlasterBeam(ax, ay, ttl = 5, hit = true, critical = critical))
            if (target.hp <= 0) {
                zombies.remove(target)
                score += if (critical) 25 else 15
            }
        } else {
            beams.add(BlasterBeam(ax, ay, ttl = 4, hit = false, critical = false))
        }
    }

    LaunchedEffect(reloading) {
        if (reloading) {
            delay(800L)
            ammo = maxAmmo
            reloading = false
            statusTag = ""
        }
    }

    LaunchedEffect(paused, gameOver, difficulty) {
        while (isActive && !paused && !gameOver) {
            delay(32L)
            tick++
            spawnAccumMs += 32

            if (hurtFlash > 0) hurtFlash--

            // Detect blaster trigger from hand Pinch, Fist squeeze, or tap/button
            val fistJustClosed = input.usingCameraHands && input.fistActive && !wasFist
            wasFist = input.fistActive
            val triggerClick = input.triggerJustPressed && !lastTrigger
            lastTrigger = input.triggerJustPressed

            if (triggerClick || fistJustClosed || manualFire) {
                if (triggerClick || fistJustClosed) lastTriggerMs = System.currentTimeMillis()
                manualFire = false
                triggerFire(aimX, aimY)
            }
            // Open hand reloads quickly when low on ammo
            if (input.usingCameraHands && input.openPalmActive && ammo < maxAmmo && !reloading) {
                reloading = true
                statusTag = "Quick Reload!"
            }

            val waveQuota = 5 + wave * 3
            val interval = ((1450 - wave * 110) / difficulty.speedMultiplier).toInt().coerceAtLeast(440)
            if (spawnedInWave < waveQuota && spawnAccumMs >= interval) {
                spawnAccumMs = 0
                spawnedInWave++
                val maxHp = if (wave >= 3 && Random.nextFloat() < 0.35f) 3 else 2
                zombies.add(
                    CartoonZombie(
                        id = nextId++,
                        laneX = (Random.nextFloat() - 0.5f) * 0.72f,
                        depthZ = 1.0f,
                        hp = maxHp,
                        maxHp = maxHp,
                        speed = (0.085f + wave * 0.015f) * difficulty.speedMultiplier,
                        walkPhase = Random.nextFloat() * 6.28f
                    )
                )
            } else if (spawnedInWave >= waveQuota && zombies.isEmpty()) {
                wave++
                spawnedInWave = 0
                ammo = maxAmmo
                statusTag = "Wave $wave Starting!"
            }

            val dt = 0.032f
            val reached = mutableListOf<CartoonZombie>()
            for (z in zombies) {
                z.depthZ -= z.speed * dt
                z.walkPhase += 0.24f
                if (z.flashFrames > 0) z.flashFrames--
                if (z.depthZ <= 0.11f) reached.add(z)
            }
            if (reached.isNotEmpty()) {
                zombies.removeAll(reached)
                health = (health - 18 * reached.size).coerceAtLeast(0)
                hurtFlash = 7
                soundEffects.playPlayerHurt()
                if (health <= 0) {
                    gameOver = true
                    onSaveBest(score)
                }
            }

            val expired = beams.filter { it.ttl <= 1 }
            beams.removeAll(expired)
            for (i in beams.indices) {
                beams[i] = beams[i].copy(ttl = beams[i].ttl - 1)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        touchAimX = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        touchAimY = (change.position.y / size.height.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { pos ->
                        if (System.currentTimeMillis() - lastTriggerMs > 180L) {
                            touchAimX = (pos.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                            touchAimY = (pos.y / size.height.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                            manualFire = true
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            @Suppress("UNUSED_EXPRESSION")
            tick

            // Foggy arcade corridor anchored to player 3DoF head tracking
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x550F172A), Color(0x441E1B4B), Color(0x66090D16))
                )
            )
            val vpX = w * (0.5f + headShiftX)
            val vpY = h * (0.50f + headShiftY)
            for (lane in -3..3) {
                drawLine(
                    color = NexCyan.copy(alpha = 0.20f),
                    start = Offset(vpX + lane * 14f, vpY),
                    end = Offset(vpX + lane * w * 0.24f, h),
                    strokeWidth = 1.6f
                )
            }

            // Draw farthest zombies first (painter's order)
            zombies.sortedByDescending { it.depthZ }.forEach { z ->
                val scale = (1.18f - z.depthZ * 0.72f).coerceIn(0.30f, 1.2f)
                val cx = (0.5f + z.laneX * scale + headShiftX) * w
                val cy = (0.56f - (1f - z.depthZ) * 0.04f + headShiftY) * h + sin(z.walkPhase) * 6f * scale
                val bodyW = 46f * scale
                val bodyH = 74f * scale
                val headR = 20f * scale
                val skin = if (z.flashFrames > 0) Color.White else Color(0xFF4ADE80)
                val coat = if (z.maxHp >= 3) Color(0xFF7C3AED) else Color(0xFF334155)

                // Cartoon zombie torso + arms
                drawRect(color = coat, topLeft = Offset(cx - bodyW * 0.5f, cy - bodyH * 0.35f), size = Size(bodyW, bodyH * 0.7f))
                drawLine(color = skin, start = Offset(cx - bodyW * 0.5f, cy - bodyH * 0.2f), end = Offset(cx - bodyW * 0.85f, cy - bodyH * 0.32f), strokeWidth = 8f * scale, cap = StrokeCap.Round)
                drawLine(color = skin, start = Offset(cx + bodyW * 0.5f, cy - bodyH * 0.2f), end = Offset(cx + bodyW * 0.85f, cy - bodyH * 0.32f), strokeWidth = 8f * scale, cap = StrokeCap.Round)
                // Head + comic eyes
                drawCircle(color = skin, radius = headR, center = Offset(cx, cy - bodyH * 0.55f))
                drawCircle(color = Color(0xFF0F172A), radius = headR * 0.17f, center = Offset(cx - headR * 0.33f, cy - bodyH * 0.58f))
                drawCircle(color = Color(0xFF0F172A), radius = headR * 0.17f, center = Offset(cx + headR * 0.33f, cy - bodyH * 0.58f))

                // Mini HP bar above zombie
                val hpPct = (z.hp.toFloat() / z.maxHp.toFloat()).coerceIn(0f, 1f)
                drawRect(color = Color.Black.copy(alpha = 0.6f), topLeft = Offset(cx - 24f * scale, cy - bodyH * 0.9f), size = Size(48f * scale, 5f))
                drawRect(color = if (hpPct > 0.45f) NexSuccess else NexError, topLeft = Offset(cx - 24f * scale, cy - bodyH * 0.9f), size = Size(48f * scale * hpPct, 5f))
            }

            // Laser shots from virtual wrist blaster
            beams.forEach { b ->
                val beamColor = if (b.critical) NexWarning else if (b.hit) NexCyan else NexMagenta
                drawLine(
                    color = beamColor.copy(alpha = b.ttl / 5f),
                    start = Offset(w * 0.62f, h * 0.96f),
                    end = Offset(b.targetX * w, b.targetY * h),
                    strokeWidth = if (b.critical) 7f else 4.5f,
                    cap = StrokeCap.Round
                )
            }

            // Damage vignette
            if (hurtFlash > 0) {
                drawRect(color = NexError.copy(alpha = hurtFlash * 0.045f))
            }
        }

        // Top HUD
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
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Text("Score: $score", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NexCyan)
                Text("Wave $wave", fontSize = 10.sp, color = NexTextSecondary)
                Text("HP: $health%", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (health > 35) NexSuccess else NexError)
                Text(if (reloading) "Reload..." else "Ammo: $ammo/$maxAmmo", fontSize = 10.sp, color = NexWarning)
                if (statusTag.isNotBlank()) {
                    Text(statusTag, fontSize = 9.5.sp, color = NexPurple, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(onClick = { paused = !paused }, border = BorderStroke(1.dp, NexCyan)) {
                    Text(if (paused) "Resume" else "Pause", fontSize = 9.sp, color = NexCyan)
                }
                OutlinedButton(onClick = onBack, border = BorderStroke(1.dp, NexPurple)) {
                    Text("Exit", fontSize = 9.sp, color = NexPurple)
                }
            }
        }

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
                            if (gameOver) "Wave $wave Defense Over" else "Zombie Defense Paused",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (gameOver) NexError else NexCyan
                        )
                        Text("Score: $score  |  Best: ${maxOf(bestScore, score)}", fontSize = 12.sp, color = NexTextPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { if (gameOver) resetGame() else paused = false },
                                colors = ButtonDefaults.buttonColors(containerColor = NexCyan, contentColor = NexBlack)
                            ) {
                                Text(if (gameOver) "Play Again" else "Resume", fontWeight = FontWeight.Bold)
                            }
                            if (!gameOver) {
                                OutlinedButton(onClick = { resetGame() }) { Text("Restart") }
                            }
                            OutlinedButton(onClick = onBack) { Text("Library") }
                        }
                    }
                }
            }
        }
    }
}
