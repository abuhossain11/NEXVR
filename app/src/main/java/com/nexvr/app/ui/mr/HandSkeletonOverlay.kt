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
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        if (showSkeleton) {
            snapshot.leftHand?.let { hand ->
                drawTrackedHand(hand, NexCyan, w, h)
            }
            snapshot.rightHand?.let { hand ->
                drawTrackedHand(hand, NexPurple, w, h)
            }
        }

        // Open-palm menu dwell progress ring
        if (gesture.openPalmProgress > 0.02f) {
            val activeHand = if (gesture.dominantSide == HandSide.LEFT) {
                snapshot.leftHand
            } else {
                snapshot.rightHand
            }
            val cx = (activeHand?.palmCenter?.x ?: gesture.pointerX) * w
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
            val lPos = Offset(snapshot.leftHand.indexTip.x * w, snapshot.leftHand.indexTip.y * h)
            val rPos = Offset(snapshot.rightHand.indexTip.x * w, snapshot.rightHand.indexTip.y * h)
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

        // Crisp holographic ring cursor following stabilized fingertip
        if (showPointer && gesture.pointerActive) {
            val px = gesture.pointerX * w
            val py = gesture.pointerY * h
            val ringRadius = if (gesture.isPinching) 10f else 14f
            val accent = when (gesture.activeGesture) {
                HandGestureType.PINCHING -> NexSuccess
                HandGestureType.TWO_HAND_RESIZE -> NexMagenta
                else -> NexCyan
            }
            // Outer dark halo for contrast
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
                style = Stroke(width = 3.5f)
            )
            // Colored inner dot
            drawCircle(
                color = accent,
                radius = if (gesture.isPinching) 5.5f else 4f,
                center = Offset(px, py)
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTrackedHand(
    hand: TrackedHand,
    accent: Color,
    w: Float,
    h: Float
) {
    val pts = hand.landmarks
    if (pts.size < 21) return

    // Translucent filled palm polygon so the user clearly sees their virtual palm
    val palmPath = Path().apply {
        moveTo(pts[0].x * w, pts[0].y * h)
        lineTo(pts[1].x * w, pts[1].y * h)
        lineTo(pts[5].x * w, pts[5].y * h)
        lineTo(pts[9].x * w, pts[9].y * h)
        lineTo(pts[13].x * w, pts[13].y * h)
        lineTo(pts[17].x * w, pts[17].y * h)
        close()
    }
    drawPath(palmPath, color = accent.copy(alpha = 0.16f))

    // Draw bones
    HandConnections.BONES.forEach { (startIdx, endIdx) ->
        val a = pts[startIdx]
        val b = pts[endIdx]
        drawLine(
            color = accent.copy(alpha = 0.88f),
            start = Offset(a.x * w, a.y * h),
            end = Offset(b.x * w, b.y * h),
            strokeWidth = 3.2f,
            cap = StrokeCap.Round
        )
    }

    // Draw articulated joints
    val tipIndices = setOf(4, 8, 12, 16, 20)
    pts.forEachIndexed { idx, lm ->
        val center = Offset(lm.x * w, lm.y * h)
        if (idx in tipIndices) {
            drawCircle(color = accent.copy(alpha = 0.35f), radius = 11f, center = center)
            drawCircle(color = NexTextPrimary, radius = 5.5f, center = center)
        } else {
            drawCircle(color = accent, radius = 3.4f, center = center)
        }
    }

    // Pinch feedback link between thumb tip (4) and index tip (8)
    val thumb = Offset(hand.thumbTip.x * w, hand.thumbTip.y * h)
    val index = Offset(hand.indexTip.x * w, hand.indexTip.y * h)
    val pinchColor = if (hand.isPinching) NexSuccess else accent.copy(alpha = 0.50f)
    drawLine(
        color = pinchColor,
        start = thumb,
        end = index,
        strokeWidth = if (hand.isPinching) 5f else 2f,
        cap = StrokeCap.Round
    )
}
