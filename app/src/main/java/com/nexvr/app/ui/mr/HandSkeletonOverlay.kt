package com.nexvr.app.ui.mr

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.nexvr.app.mr.hand.GestureState
import com.nexvr.app.mr.hand.HandConnections
import com.nexvr.app.mr.hand.HandGestureType
import com.nexvr.app.mr.hand.HandSide
import com.nexvr.app.mr.hand.HandTrackingSnapshot
import com.nexvr.app.mr.hand.TrackedHand
import com.nexvr.app.ui.theme.NexCyan
import com.nexvr.app.ui.theme.NexMagenta
import com.nexvr.app.ui.theme.NexPurple
import com.nexvr.app.ui.theme.NexSuccess
import com.nexvr.app.ui.theme.NexTextPrimary

@Composable
fun HandSkeletonOverlay(
    snapshot: HandTrackingSnapshot,
    gesture: GestureState,
    showSkeleton: Boolean,
    showPointer: Boolean,
    stereoConvergencePx: Float = 0f,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        if (showSkeleton) {
            snapshot.leftHand?.let { hand ->
                drawTrackedHand(hand, NexCyan, w, h, stereoConvergencePx)
            }
            snapshot.rightHand?.let { hand ->
                drawTrackedHand(hand, NexPurple, w, h, stereoConvergencePx)
            }
        }

        // Open-palm menu dwell progress ring (only when opted in)
        if (gesture.openPalmProgress > 0.02f) {
            val activeHand = if (gesture.dominantSide == HandSide.LEFT) {
                snapshot.leftHand
            } else {
                snapshot.rightHand
            }
            val cx = (activeHand?.palmCenter?.x ?: gesture.pointerX) * w + stereoConvergencePx
            val cy = (activeHand?.palmCenter?.y ?: gesture.pointerY) * h
            val radius = 32f
            drawArc(
                color = NexCyan,
                startAngle = -90f,
                sweepAngle = 360f * gesture.openPalmProgress,
                useCenter = false,
                topLeft = Offset(cx - radius, cy - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = 5f, cap = StrokeCap.Round)
            )
        }

        // Two-hand resize bridge line
        if (showPointer && gesture.twoHandActive && snapshot.leftHand != null && snapshot.rightHand != null) {
            val lPos = Offset(snapshot.leftHand.indexTip.x * w + stereoConvergencePx, snapshot.leftHand.indexTip.y * h)
            val rPos = Offset(snapshot.rightHand.indexTip.x * w + stereoConvergencePx, snapshot.rightHand.indexTip.y * h)
            drawLine(
                color = NexMagenta,
                start = lPos,
                end = rPos,
                strokeWidth = 3.5f,
                cap = StrokeCap.Round
            )
            drawCircle(color = NexMagenta, radius = 10f, center = lPos)
            drawCircle(color = NexMagenta, radius = 10f, center = rPos)
        }

        // Crisp pointer ring + middle dot (aligned symmetrically across both eyes so it never double-visions)
        if (showPointer && gesture.pointerActive) {
            val px = gesture.pointerX * w + stereoConvergencePx
            val py = gesture.pointerY * h
            val ringRadius = when {
                gesture.isPinching -> 8.5f
                gesture.gazeActive -> 15f
                else -> 13.5f
            }
            val accent = when {
                gesture.isPinching -> NexSuccess
                gesture.activeGesture == HandGestureType.TWO_HAND_RESIZE -> NexMagenta
                gesture.gazeActive -> Color(0xFF38BDF8)
                else -> NexCyan
            }

            // Extra glow aura during active thumb-index pinch click
            if (gesture.isPinching) {
                drawCircle(
                    color = NexSuccess.copy(alpha = 0.32f),
                    radius = ringRadius + 10f,
                    center = Offset(px, py)
                )
            }

            // Outer dark halo for high contrast on bright passthrough scenes
            drawCircle(
                color = Color(0xAA05060A),
                radius = ringRadius + 3f,
                center = Offset(px, py)
            )
            // White primary ring
            drawCircle(
                color = NexTextPrimary,
                radius = ringRadius,
                center = Offset(px, py),
                style = Stroke(width = if (gesture.gazeActive) 2.5f else if (gesture.isPinching) 4f else 3f)
            )
            // Gaze dwell progress arc when using sensor/gaze fallback
            if (gesture.gazeActive && gesture.gazeDwellProgress > 0.02f) {
                drawArc(
                    color = NexSuccess,
                    startAngle = -90f,
                    sweepAngle = 360f * gesture.gazeDwellProgress,
                    useCenter = false,
                    topLeft = Offset(px - (ringRadius + 5f), py - (ringRadius + 5f)),
                    size = Size((ringRadius + 5f) * 2f, (ringRadius + 5f) * 2f),
                    style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                )
            }
            // Colored center dot (grows slightly on pinch click confirmation)
            drawCircle(
                color = accent,
                radius = if (gesture.isPinching) 6.0f else 3.8f,
                center = Offset(px, py)
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTrackedHand(
    hand: TrackedHand,
    accent: Color,
    w: Float,
    h: Float,
    stereoShiftPx: Float
) {
    val pts = hand.landmarks
    if (pts.size < 21) return

    val palmPath = Path().apply {
        moveTo(pts[0].x * w + stereoShiftPx, pts[0].y * h)
        lineTo(pts[1].x * w + stereoShiftPx, pts[1].y * h)
        lineTo(pts[2].x * w + stereoShiftPx, pts[2].y * h)
        lineTo(pts[5].x * w + stereoShiftPx, pts[5].y * h)
        lineTo(pts[9].x * w + stereoShiftPx, pts[9].y * h)
        lineTo(pts[13].x * w + stereoShiftPx, pts[13].y * h)
        lineTo(pts[17].x * w + stereoShiftPx, pts[17].y * h)
        close()
    }
    // Translucent 3D volumetric glass palm fill + bright rim highlight
    drawPath(palmPath, color = accent.copy(alpha = 0.24f))
    drawPath(palmPath, color = NexTextPrimary.copy(alpha = 0.35f), style = Stroke(width = 2.2f))

    // Volumetric 3D capsule joints (outer translucent finger thickness + inner bright core)
    HandConnections.BONES.forEach { (startIdx, endIdx) ->
        val a = pts[startIdx]
        val b = pts[endIdx]
        val p1 = Offset(a.x * w + stereoShiftPx, a.y * h)
        val p2 = Offset(b.x * w + stereoShiftPx, b.y * h)
        drawLine(
            color = accent.copy(alpha = 0.26f),
            start = p1,
            end = p2,
            strokeWidth = 14f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White.copy(alpha = 0.72f),
            start = p1,
            end = p2,
            strokeWidth = 3.2f,
            cap = StrokeCap.Round
        )
    }

    val tipIndices = setOf(4, 8, 12, 16, 20)
    pts.forEachIndexed { idx, lm ->
        val center = Offset(lm.x * w + stereoShiftPx, lm.y * h)
        if (idx in tipIndices) {
            drawCircle(color = accent.copy(alpha = 0.36f), radius = 13f, center = center)
            drawCircle(color = NexTextPrimary, radius = 5.5f, center = center)
        } else {
            drawCircle(color = accent.copy(alpha = 0.85f), radius = 4.2f, center = center)
        }
    }

    val thumb = Offset(hand.thumbTip.x * w + stereoShiftPx, hand.thumbTip.y * h)
    val index = Offset(hand.indexTip.x * w + stereoShiftPx, hand.indexTip.y * h)
    val pinchColor = if (hand.isPinching) NexSuccess else accent.copy(alpha = 0.65f)
    drawLine(
        color = pinchColor,
        start = thumb,
        end = index,
        strokeWidth = if (hand.isPinching) 5.5f else 2.2f,
        cap = StrokeCap.Round
    )
}
