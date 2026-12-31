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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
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
import kotlin.random.Random

private enum class CricketBallPhase {
    BOWLER_RUNUP,
    DELIVERY,
    HIT_FLIGHT,
    BETWEEN_BALLS
}

@Composable
fun VrCricketGame(
    input: VrGameInputState,
    difficulty: VrDifficulty,
    bestScore: Int,
    soundEffects: VrSoundEffects,
    onChangeDifficulty: (VrDifficulty) -> Unit,
    onSaveBest: (Int) -> Unit,
    onBack: () -> Unit
) {
    var runs by remember { mutableIntStateOf(0) }
    var wickets by remember { mutableIntStateOf(0) }
    val maxWickets = 3
    var ballsBowled by remember { mutableIntStateOf(0) }
    val maxBalls = 18 // 3 Overs
    var paused by remember { mutableStateOf(false) }
    var inningsOver by remember { mutableStateOf(false) }
    var commentary by remember { mutableStateOf("Ready at the crease — swing hand or Pinch to hit!") }
    val recentBalls = remember { mutableStateListOf<String>() }

    var phase by remember { mutableStateOf(CricketBallPhase.BOWLER_RUNUP) }
    var ballX by remember { mutableFloatStateOf(0.50f) }
    var ballY by remember { mutableFloatStateOf(0.45f) }
    var ballDepthZ by remember { mutableFloatStateOf(1.0f) } // 1.0 (bowler) -> 0.04 (stumps)
    var deliveryTargetX by remember { mutableFloatStateOf(0.50f) }
    var deliverySwing by remember { mutableFloatStateOf(0f) }
    var deliveryBounceZ by remember { mutableFloatStateOf(0.45f) }
    var hitVx by remember { mutableFloatStateOf(0f) }
    var hitVy by remember { mutableFloatStateOf(0f) }
    var batSwungThisBall by remember { mutableStateOf(false) }
    var batAngleDeg by remember { mutableFloatStateOf(-18f) }

    var touchBatX by remember { mutableFloatStateOf(0.52f) }
    var touchBatY by remember { mutableFloatStateOf(0.72f) }
    var manualSwing by remember { mutableStateOf(false) }
    var lastTrigger by remember { mutableStateOf(false) }
    var lastTriggerMs by remember { mutableStateOf(0L) }
    var phaseTimerMs by remember { mutableIntStateOf(650) }
    var tick by remember { mutableIntStateOf(0) }

    val headShiftX = (-input.headYawDeg * 0.0045f).coerceIn(-0.16f, 0.16f)
    val headShiftY = (input.headPitchDeg * 0.0045f).coerceIn(-0.12f, 0.12f)
    val batX = (if (input.usingCameraHands) input.aimX else touchBatX).coerceIn(0.20f, 0.80f)
    val batY = (if (input.usingCameraHands) input.aimY else touchBatY).coerceIn(0.52f, 0.88f)

    fun resetInnings() {
        runs = 0
        wickets = 0
        ballsBowled = 0
        recentBalls.clear()
        paused = false
        inningsOver = false
        phase = CricketBallPhase.BOWLER_RUNUP
        phaseTimerMs = 650
        batSwungThisBall = false
        ballDepthZ = 1.0f
        commentary = "Fresh innings — watch the bowler's release!"
    }

    LaunchedEffect(paused, inningsOver, difficulty) {
        while (isActive && !paused && !inningsOver) {
            delay(28L)
            tick++

            val triggerNow = input.triggerJustPressed && !lastTrigger
            lastTrigger = input.triggerJustPressed
            if (triggerNow) lastTriggerMs = System.currentTimeMillis()
            val handSwing = (input.usingCameraHands && (input.swingSpeed >= 0.36f || triggerNow)) || manualSwing || triggerNow
            manualSwing = false

            when (phase) {
                CricketBallPhase.BOWLER_RUNUP -> {
                    phaseTimerMs -= 28
                    batAngleDeg = -18f + (input.swingVelocityX * 15f).coerceIn(-25f, 25f)
                    if (phaseTimerMs <= 0) {
                        ballDepthZ = 1.0f
                        ballX = 0.50f
                        ballY = 0.44f
                        deliveryTargetX = 0.50f + (Random.nextFloat() - 0.5f) * 0.22f
                        deliverySwing = (Random.nextFloat() - 0.5f) * 0.12f
                        deliveryBounceZ = 0.38f + Random.nextFloat() * 0.18f
                        batSwungThisBall = false
                        phase = CricketBallPhase.DELIVERY
                        commentary = "Here comes the delivery..."
                    }
                }
                CricketBallPhase.DELIVERY -> {
                    val speed = 0.036f * difficulty.speedMultiplier
                    ballDepthZ = (ballDepthZ - speed).coerceAtLeast(0.02f)
                    val progress = 1f - ballDepthZ
                    ballX = 0.50f + (deliveryTargetX - 0.50f) * progress + deliverySwing * sin(progress * 3.14f)
                    // Parabolic bounce on the pitch at deliveryBounceZ
                    val bounceArc = if (ballDepthZ > deliveryBounceZ) {
                        val preT = (1f - ballDepthZ) / (1f - deliveryBounceZ)
                        0.44f + preT * 0.22f
                    } else {
                        val postT = (deliveryBounceZ - ballDepthZ) / deliveryBounceZ
                        0.66f - sin(postT * 1.6f) * 0.14f
                    }
                    ballY = bounceArc

                    if (handSwing) {
                        batSwungThisBall = true
                        batAngleDeg = if (batX < 0.5f) -58f else 54f
                    } else if (!batSwungThisBall) {
                        batAngleDeg = -18f + (input.swingVelocityX * 12f).coerceIn(-20f, 20f)
                    }

                    // Bat-ball collision check inside the crease depth window
                    val inHitWindow = ballDepthZ in 0.08f..0.28f
                    val batHitDist = abs(batX - ballX)
                    if (inHitWindow && (handSwing || (batSwungThisBall && batHitDist < 0.11f)) && batHitDist < 0.14f) {
                        ballsBowled++
                        val timingError = abs(ballDepthZ - 0.17f)
                        val sweetSpot = timingError < 0.055f && batHitDist < 0.075f
                        val goodContact = timingError < 0.095f && batHitDist < 0.11f

                        val scoredRuns = when {
                            sweetSpot && Random.nextFloat() < 0.55f -> 6
                            sweetSpot -> 4
                            goodContact && Random.nextFloat() < 0.45f -> 3
                            goodContact -> 2
                            else -> 1
                        }
                        runs += scoredRuns
                        recentBalls.add(if (scoredRuns >= 4) "$scoredRuns!" else "$scoredRuns")
                        if (recentBalls.size > 6) recentBalls.removeAt(0)

                        soundEffects.playBatHit(boundary = scoredRuns >= 4)
                        commentary = when (scoredRuns) {
                            6 -> "MASSIVE SIX OVER LONG-ON! +6"
                            4 -> "CRACKING FOUR TO THE BOUNDARY! +4"
                            3 -> "Great placement, pushed for 3!"
                            2 -> "Nice timing, quick couple!"
                            else -> "Edged away for a single!"
                        }
                        hitVx = ((ballX - batX) * -4.2f + input.swingVelocityX * 0.45f).coerceIn(-0.9f, 0.9f)
                        hitVy = -(0.65f + scoredRuns * 0.08f)
                        phase = CricketBallPhase.HIT_FLIGHT
                        phaseTimerMs = 820
                    } else if (ballDepthZ <= 0.04f) {
                        ballsBowled++
                        val hitStumps = abs(ballX - 0.50f) < 0.068f
                        if (hitStumps) {
                            wickets++
                            recentBalls.add("W")
                            if (recentBalls.size > 6) recentBalls.removeAt(0)
                            soundEffects.playWicketFall()
                            commentary = "CLEAN BOWLED! Stumps shattered!"
                        } else {
                            recentBalls.add("0")
                            if (recentBalls.size > 6) recentBalls.removeAt(0)
                            soundEffects.playWhistle()
                            commentary = "Dot ball — beaten outside the stump."
                        }
                        phase = CricketBallPhase.BETWEEN_BALLS
                        phaseTimerMs = 750
                    }
                }
                CricketBallPhase.HIT_FLIGHT -> {
                    ballX = (ballX + hitVx * 0.028f).coerceIn(-0.2f, 1.2f)
                    ballY = (ballY + hitVy * 0.028f).coerceIn(-0.2f, 1.0f)
                    ballDepthZ = (ballDepthZ + 0.04f).coerceAtMost(1.3f)
                    phaseTimerMs -= 28
                    if (phaseTimerMs <= 0) {
                        phase = CricketBallPhase.BETWEEN_BALLS
                        phaseTimerMs = 300
                    }
                }
                CricketBallPhase.BETWEEN_BALLS -> {
                    phaseTimerMs -= 28
                    if (phaseTimerMs <= 0) {
                        if (wickets >= maxWickets || ballsBowled >= maxBalls) {
                            inningsOver = true
                            onSaveBest(runs)
                        } else {
                            phase = CricketBallPhase.BOWLER_RUNUP
                            phaseTimerMs = 520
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
                        touchBatX = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        touchBatY = (change.position.y / size.height.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        manualSwing = true
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { pos ->
                        if (System.currentTimeMillis() - lastTriggerMs > 180L) {
                            touchBatX = (pos.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                            touchBatY = (pos.y / size.height.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                            manualSwing = true
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            @Suppress("UNUSED_EXPRESSION")
            tick

            // 3D Cricket Stadium Sky, Turf Oval & 22-yard Pitch anchored to 3DoF head tracking
            val horizonY = h * (0.42f + headShiftY)
            drawRect(brush = Brush.verticalGradient(listOf(Color(0x550C4A6E), Color(0x441E3A8A))), size = Size(w, horizonY))
            drawRect(
                brush = Brush.verticalGradient(listOf(Color(0xAA15803D), Color(0xCC14532D))),
                topLeft = Offset(0f, horizonY),
                size = Size(w, h - horizonY)
            )
            // Sandy pitch trapezoid center
            val pitchPath = androidx.compose.ui.graphics.Path().apply {
                moveTo(w * (0.44f + headShiftX), horizonY)
                lineTo(w * (0.56f + headShiftX), horizonY)
                lineTo(w * (0.72f + headShiftX), h)
                lineTo(w * (0.28f + headShiftX), h)
                close()
            }
            drawPath(pitchPath, color = Color(0xFFD6B98C).copy(alpha = 0.72f))

            // Bowler End Stumps
            val farStumpX = (0.50f + headShiftX) * w
            val farStumpY = (0.44f + headShiftY) * h
            for (s in -1..1) {
                drawLine(Color(0xFFFEF08A), Offset(farStumpX + s * 6f, farStumpY), Offset(farStumpX + s * 6f, farStumpY - 22f), strokeWidth = 3f)
            }

            // Player Crease Stumps behind Bat
            val nearStumpX = (0.50f + headShiftX) * w
            val nearStumpY = (0.86f + headShiftY) * h
            for (s in -1..1) {
                drawLine(Color(0xFFFDE047), Offset(nearStumpX + s * 16f, nearStumpY), Offset(nearStumpX + s * 16f, nearStumpY - 52f), strokeWidth = 5.5f)
            }

            // Delivery Timing Ring
            if (phase == CricketBallPhase.DELIVERY) {
                val px = (ballX + headShiftX) * w
                val py = (ballY + headShiftY) * h
                val r = (24f - ballDepthZ * 15f).coerceIn(7f, 24f)
                if (ballDepthZ in 0.08f..0.28f) {
                    drawCircle(color = NexSuccess.copy(alpha = 0.4f), radius = r * 1.9f, center = Offset(px, py))
                }
                drawCircle(color = Color(0xFFDC2626), radius = r, center = Offset(px, py))
                drawLine(Color.White.copy(alpha = 0.8f), Offset(px - r * 0.6f, py), Offset(px + r * 0.6f, py), strokeWidth = 2f)
            } else if (phase == CricketBallPhase.HIT_FLIGHT) {
                val px = (ballX + headShiftX) * w
                val py = (ballY + headShiftY) * h
                val r = (20f - ballDepthZ * 11f).coerceIn(6f, 20f)
                drawCircle(color = Color(0xFFDC2626), radius = r, center = Offset(px, py))
            }

            // Virtual Willow Cricket Bat tracking player hand
            val bx = (batX + headShiftX * 0.35f) * w
            val by = (batY + headShiftY * 0.35f) * h
            rotate(degrees = batAngleDeg, pivot = Offset(bx, by)) {
                drawRoundRect(
                    color = Color(0xFFE5C185),
                    topLeft = Offset(bx - 16f, by - 58f),
                    size = Size(32f, 96f),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                drawRect(
                    color = NexCyan,
                    topLeft = Offset(bx - 6f, by - 94f),
                    size = Size(12f, 38f)
                )
            }
        }

        // Top Cricket Scoreboard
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
                val oversText = "${ballsBowled / 6}.${ballsBowled % 6}/3.0"
                Text("$runs/$wickets", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NexCyan)
                Text("Ov $oversText", fontSize = 10.sp, color = NexTextSecondary)
                if (recentBalls.isNotEmpty()) {
                    Text(recentBalls.joinToString(" "), fontSize = 9.5.sp, color = NexWarning, fontWeight = FontWeight.Bold)
                }
                Text(commentary, fontSize = 9.5.sp, color = NexTextPrimary)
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

        if (paused || inningsOver) {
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
                            if (inningsOver) "Innings Complete! $runs/$wickets" else "VR Cricket Paused",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = NexCyan
                        )
                        Text("Runs: $runs  |  High Score: ${maxOf(bestScore, runs)}", fontSize = 12.sp, color = NexTextPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { if (inningsOver) resetInnings() else paused = false },
                                colors = ButtonDefaults.buttonColors(containerColor = NexCyan, contentColor = NexBlack)
                            ) {
                                Text(if (inningsOver) "New Innings" else "Resume", fontWeight = FontWeight.Bold)
                            }
                            if (!inningsOver) {
                                OutlinedButton(onClick = { resetInnings() }) { Text("Restart") }
                            }
                            OutlinedButton(onClick = onBack) { Text("Library") }
                        }
                    }
                }
            }
        }
    }
}
