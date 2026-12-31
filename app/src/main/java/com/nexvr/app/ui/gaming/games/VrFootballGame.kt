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
import kotlin.math.abs
import kotlin.math.sin

private enum class ShotFlightPhase {
    AIMING,
    FLYING,
    RESULT_PAUSE
}

@Composable
fun VrFootballGame(
    input: VrGameInputState,
    difficulty: VrDifficulty,
    bestScore: Int,
    soundEffects: VrSoundEffects,
    onChangeDifficulty: (VrDifficulty) -> Unit,
    onSaveBest: (Int) -> Unit,
    onBack: () -> Unit
) {
    var score by remember { mutableIntStateOf(0) }
    var goals by remember { mutableIntStateOf(0) }
    var shotsTaken by remember { mutableIntStateOf(0) }
    val totalShots = 10
    var streak by remember { mutableIntStateOf(0) }
    var phase by remember { mutableStateOf(ShotFlightPhase.AIMING) }
    var resultBanner by remember { mutableStateOf("Aim & Pinch (or flick hand up) to shoot!") }
    var paused by remember { mutableStateOf(false) }
    var matchComplete by remember { mutableStateOf(false) }

    // 3D normalized coordinates inside stadium goal frame:
    // Goalpost spans x: [0.22..0.78], y: [0.24..0.60]
    var keeperX by remember { mutableFloatStateOf(0.50f) }
    var keeperTargetX by remember { mutableFloatStateOf(0.50f) }
    var keeperDiveDir by remember { mutableFloatStateOf(0f) }

    var ballX by remember { mutableFloatStateOf(0.50f) }
    var ballY by remember { mutableFloatStateOf(0.84f) }
    var ballDepthZ by remember { mutableFloatStateOf(0.0f) } // 0 (tee) -> 1.0 (goal line)
    var shotStartX by remember { mutableFloatStateOf(0.50f) }
    var shotTargetX by remember { mutableFloatStateOf(0.50f) }
    var shotTargetY by remember { mutableFloatStateOf(0.42f) }
    var shotCurve by remember { mutableFloatStateOf(0f) }

    var touchAimX by remember { mutableFloatStateOf(0.50f) }
    var touchAimY by remember { mutableFloatStateOf(0.42f) }
    var manualKick by remember { mutableStateOf(false) }
    var lastTrigger by remember { mutableStateOf(false) }
    var lastTriggerMs by remember { mutableStateOf(0L) }
    var phaseTimerMs by remember { mutableIntStateOf(0) }
    var tick by remember { mutableIntStateOf(0) }

    val headShiftX = (-input.headYawDeg * 0.0045f).coerceIn(-0.16f, 0.16f)
    val headShiftY = (input.headPitchDeg * 0.0045f).coerceIn(-0.12f, 0.12f)
    val aimX = (if (input.usingCameraHands) input.aimX else touchAimX).coerceIn(0.14f, 0.86f)
    val aimY = (if (input.usingCameraHands) input.aimY else touchAimY).coerceIn(0.18f, 0.68f)

    fun resetMatch() {
        score = 0
        goals = 0
        shotsTaken = 0
        streak = 0
        phase = ShotFlightPhase.AIMING
        ballX = 0.50f
        ballY = 0.84f
        ballDepthZ = 0f
        keeperX = 0.50f
        keeperTargetX = 0.50f
        keeperDiveDir = 0f
        resultBanner = "Aim inside goal & Pinch or Flick up to shoot!"
        paused = false
        matchComplete = false
    }

    fun launchShot() {
        if (phase != ShotFlightPhase.AIMING || paused || matchComplete) return
        shotsTaken++
        shotStartX = 0.50f
        shotTargetX = aimX
        shotTargetY = aimY
        shotCurve = (input.swingVelocityX * 0.06f).coerceIn(-0.08f, 0.08f)
        ballX = 0.50f
        ballY = 0.84f
        ballDepthZ = 0f
        phase = ShotFlightPhase.FLYING
        // Keeper anticipates slightly faster at higher difficulty
        val reactionOffset = when (difficulty) {
            VrDifficulty.EASY -> if (shotTargetX < 0.5f) 0.58f else 0.42f
            VrDifficulty.MEDIUM -> 0.5f + (shotTargetX - 0.5f) * 0.55f
            VrDifficulty.HARD -> 0.5f + (shotTargetX - 0.5f) * 0.82f
        }
        keeperTargetX = reactionOffset.coerceIn(0.27f, 0.73f)
        keeperDiveDir = (keeperTargetX - keeperX)
        soundEffects.playKick()
        resultBanner = ""
    }

    LaunchedEffect(paused, matchComplete, difficulty) {
        var animPhase = 0f
        while (isActive && !paused && !matchComplete) {
            delay(30L)
            tick++
            animPhase += 0.07f * difficulty.speedMultiplier

            val triggerNow = input.triggerJustPressed && !lastTrigger
            lastTrigger = input.triggerJustPressed
            val flickKick = input.usingCameraHands && input.swingVelocityY < -0.75f && aimY < 0.65f

            when (phase) {
                ShotFlightPhase.AIMING -> {
                    // Keeper paces cleanly in front of goal line
                    val patrolSpan = when (difficulty) {
                        VrDifficulty.EASY -> 0.14f
                        VrDifficulty.MEDIUM -> 0.19f
                        VrDifficulty.HARD -> 0.23f
                    }
                    keeperX = 0.50f + sin(animPhase) * patrolSpan
                    if (triggerNow || flickKick || manualKick) {
                        if (triggerNow || flickKick) lastTriggerMs = System.currentTimeMillis()
                        manualKick = false
                        launchShot()
                    }
                }
                ShotFlightPhase.FLYING -> {
                    ballDepthZ = (ballDepthZ + 0.068f).coerceAtMost(1f)
                    val t = ballDepthZ
                    val arcLift = -sin(t * kotlin.math.PI.toFloat()) * 0.11f
                    ballX = shotStartX + (shotTargetX - shotStartX) * t + shotCurve * sin(t * kotlin.math.PI.toFloat())
                    ballY = 0.84f + (shotTargetY - 0.84f) * t + arcLift

                    val kStep = 0.042f * difficulty.speedMultiplier
                    keeperX += ((keeperTargetX - keeperX).coerceIn(-kStep, kStep))

                    if (ballDepthZ >= 1.0f) {
                        val goalLeft = 0.22f
                        val goalRight = 0.78f
                        val goalTop = 0.24f
                        val goalBottom = 0.60f

                        val hitPost = (abs(ballX - goalLeft) < 0.025f || abs(ballX - goalRight) < 0.025f) &&
                            ballY in (goalTop - 0.02f)..goalBottom
                        val hitCrossbar = abs(ballY - goalTop) < 0.025f && ballX in goalLeft..goalRight
                        val inBounds = ballX in goalLeft..goalRight && ballY in goalTop..goalBottom
                        val reachX = when (difficulty) {
                            VrDifficulty.EASY -> 0.085f
                            VrDifficulty.MEDIUM -> 0.105f
                            VrDifficulty.HARD -> 0.125f
                        }
                        val saved = inBounds && abs(ballX - keeperX) <= reachX && ballY >= 0.29f

                        when {
                            hitPost || hitCrossbar -> {
                                streak = 0
                                resultBanner = "OFF THE WOODWORK!"
                                soundEffects.playWhistle()
                            }
                            !inBounds -> {
                                streak = 0
                                resultBanner = "WIDE OF GOAL!"
                                soundEffects.playWhistle()
                            }
                            saved -> {
                                streak = 0
                                resultBanner = "SAVED BY KEEPER!"
                                soundEffects.playWhistle()
                            }
                            else -> {
                                goals++
                                streak++
                                val topCorner = ballY < 0.34f && (ballX < 0.32f || ballX > 0.68f)
                                val pts = (if (topCorner) 150 else 100) + (streak - 1) * 25
                                score += pts
                                resultBanner = if (topCorner) "TOP CORNER GOAL! +$pts" else "GOAL! +$pts"
                                soundEffects.playGoalCheer()
                            }
                        }
                        phase = ShotFlightPhase.RESULT_PAUSE
                        phaseTimerMs = 950
                    }
                }
                ShotFlightPhase.RESULT_PAUSE -> {
                    phaseTimerMs -= 30
                    if (phaseTimerMs <= 0) {
                        if (shotsTaken >= totalShots) {
                            matchComplete = true
                            onSaveBest(score)
                        } else {
                            ballX = 0.50f
                            ballY = 0.84f
                            ballDepthZ = 0f
                            phase = ShotFlightPhase.AIMING
                            resultBanner = "Shot ${shotsTaken + 1}/$totalShots — Aim & Strike!"
                        }
                    }
                }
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
                            manualKick = true
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            @Suppress("UNUSED_EXPRESSION")
            tick

            // Stadium Night Sky + Emerald Striped Pitch
            drawRect(brush = Brush.verticalGradient(listOf(Color(0x5509122C), Color(0x550F2B1A))), size = Size(w, h))
            val fieldTopY = h * (0.52f + headShiftY)
            drawRect(
                brush = Brush.verticalGradient(listOf(Color(0x9915803D), Color(0xBB166534))),
                topLeft = Offset(0f, fieldTopY),
                size = Size(w, h - fieldTopY)
            )

            // Penalty Box Lines
            val gxLeft = (0.22f + headShiftX) * w
            val gxRight = (0.78f + headShiftX) * w
            val gyTop = (0.24f + headShiftY) * h
            val gyBot = (0.60f + headShiftY) * h
            val gWidth = gxRight - gxLeft
            val gHeight = gyBot - gyTop

            // Goal Net Lattice
            for (c in 1..10) {
                val nx = gxLeft + (gWidth * c / 11f)
                drawLine(Color.White.copy(alpha = 0.28f), Offset(nx, gyTop), Offset(nx, gyBot), strokeWidth = 1.3f)
            }
            for (r in 1..5) {
                val ny = gyTop + (gHeight * r / 6f)
                drawLine(Color.White.copy(alpha = 0.28f), Offset(gxLeft, ny), Offset(gxRight, ny), strokeWidth = 1.3f)
            }
            // Goalpost Frame
            drawLine(Color.White, Offset(gxLeft, gyBot), Offset(gxLeft, gyTop), strokeWidth = 7f, cap = StrokeCap.Round)
            drawLine(Color.White, Offset(gxLeft, gyTop), Offset(gxRight, gyTop), strokeWidth = 7f, cap = StrokeCap.Round)
            drawLine(Color.White, Offset(gxRight, gyTop), Offset(gxRight, gyBot), strokeWidth = 7f, cap = StrokeCap.Round)

            // Goalkeeper Figure
            val kx = (keeperX + headShiftX) * w
            val ky = (0.48f + headShiftY) * h
            val diveOffset = if (phase != ShotFlightPhase.AIMING) (keeperDiveDir * 35f).coerceIn(-25f, 25f) else 0f
            drawRect(color = Color(0xFFFACC15), topLeft = Offset(kx - 16f, ky - 22f), size = Size(32f, 44f))
            drawCircle(color = Color(0xFFFDE68A), radius = 12f, center = Offset(kx + diveOffset * 0.2f, ky - 34f))
            // Keeper gloves
            drawCircle(color = NexCyan, radius = 9f, center = Offset(kx - 28f + diveOffset, ky - 14f))
            drawCircle(color = NexCyan, radius = 9f, center = Offset(kx + 28f + diveOffset, ky - 14f))

            // Aiming Target Ring while Ready
            if (phase == ShotFlightPhase.AIMING) {
                val tx = (aimX + headShiftX) * w
                val ty = (aimY + headShiftY) * h
                drawCircle(color = NexCyan.copy(alpha = 0.28f), radius = 20f, center = Offset(tx, ty))
                drawCircle(color = NexCyan, radius = 14f, center = Offset(tx, ty), style = Stroke(width = 3f))
            }

            // 3D Football with Perspective Scale
            val bx = (ballX + headShiftX * (1f - ballDepthZ * 0.3f)) * w
            val by = (ballY + headShiftY * (1f - ballDepthZ * 0.3f)) * h
            val bRad = (28f - ballDepthZ * 15f).coerceIn(11f, 28f)
            drawCircle(color = Color.Black.copy(alpha = 0.32f), radius = bRad * 0.9f, center = Offset(bx, (by + bRad * 0.95f).coerceAtMost(h * 0.95f)))
            drawCircle(color = Color.White, radius = bRad, center = Offset(bx, by))
            drawCircle(color = Color(0xFF1F2937), radius = bRad * 0.42f, center = Offset(bx, by))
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
                Text("Goals: $goals/$shotsTaken ($totalShots)", fontSize = 10.sp, color = NexSuccess)
                if (resultBanner.isNotBlank()) {
                    Text(resultBanner, fontSize = 9.5.sp, color = NexWarning, fontWeight = FontWeight.SemiBold)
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

        if (paused || matchComplete) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(NexBlack.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = NexSurfaceElevated,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, NexCyan),
                    modifier = Modifier.fillMaxWidth(0.62f)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            if (matchComplete) "Full Time! $goals / $totalShots Goals" else "VR Football Paused",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = NexCyan
                        )
                        Text("Match Score: $score  |  Best: ${maxOf(bestScore, score)}", fontSize = 12.sp, color = NexTextPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { if (matchComplete) resetMatch() else paused = false },
                                colors = ButtonDefaults.buttonColors(containerColor = NexCyan, contentColor = NexBlack)
                            ) {
                                Text(if (matchComplete) "New Match" else "Resume", fontWeight = FontWeight.Bold)
                            }
                            if (!matchComplete) {
                                OutlinedButton(onClick = { resetMatch() }) { Text("Restart") }
                            }
                            OutlinedButton(onClick = onBack) { Text("Library") }
                        }
                    }
                }
            }
        }
    }
}
