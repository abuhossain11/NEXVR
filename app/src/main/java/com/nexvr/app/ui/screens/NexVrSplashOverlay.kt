package com.nexvr.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexvr.app.ui.components.NexVrLogoMark
import com.nexvr.app.ui.components.NexVrWordmark
import com.nexvr.app.ui.theme.NexBlack
import com.nexvr.app.ui.theme.NexCyan
import com.nexvr.app.ui.theme.NexSurfaceElevated
import com.nexvr.app.ui.theme.NexTextSecondary
import kotlinx.coroutines.delay

@Composable
fun NexVrSplashOverlay(
    visible: Boolean,
    vrModeEnabled: Boolean = true,
    onSplashFinished: () -> Unit
) {
    var started by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (started) 1f else 0.82f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "splashScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 550),
        label = "splashAlpha"
    )

    LaunchedEffect(Unit) {
        started = true
        delay(1050L)
        onSplashFinished()
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(350))
    ) {
        if (vrModeEnabled) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(NexBlack)
            ) {
                SplashEyeContent(scale, alpha, Modifier.weight(1f).fillMaxHeight())
                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(Color.Black))
                SplashEyeContent(scale, alpha, Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            SplashEyeContent(scale, alpha, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun SplashEyeContent(
    scale: Float,
    alpha: Float,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF121836), NexBlack)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .scale(scale)
                .alpha(alpha)
        ) {
            NexVrLogoMark(size = 78.dp)
            Spacer(modifier = Modifier.height(14.dp))
            NexVrWordmark(fontSizeSp = 28f)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "SPATIAL CINEMA & IMMERSIVE VR",
                style = MaterialTheme.typography.labelMedium,
                color = NexTextSecondary,
                letterSpacing = 2.0.sp
            )
            Spacer(modifier = Modifier.height(20.dp))
            LinearProgressIndicator(
                modifier = Modifier
                    .width(130.dp)
                    .height(3.dp),
                color = NexCyan,
                trackColor = NexSurfaceElevated
            )
        }
    }
}
