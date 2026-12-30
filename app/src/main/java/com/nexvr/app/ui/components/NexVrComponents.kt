package com.nexvr.app.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexvr.app.data.media.VideoThumbnailCache
import com.nexvr.app.data.model.StereoMode
import com.nexvr.app.data.model.VideoItem
import com.nexvr.app.data.model.VrProjectionMode
import com.nexvr.app.ui.theme.NexBlack
import com.nexvr.app.ui.theme.NexBorder
import com.nexvr.app.ui.theme.NexCyan
import com.nexvr.app.ui.theme.NexPurple
import com.nexvr.app.ui.theme.NexSurface
import com.nexvr.app.ui.theme.NexSurfaceElevated
import com.nexvr.app.ui.theme.NexTextMuted
import com.nexvr.app.ui.theme.NexTextPrimary
import com.nexvr.app.ui.theme.NexTextSecondary
import com.nexvr.app.ui.theme.NexVioletGlow
import java.util.Locale

@Composable
fun NexVrLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.065f

        // Subtle outer glow ring
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(NexCyan.copy(alpha = 0.22f), Color.Transparent)
            ),
            radius = w * 0.56f
        )

        // Visor outline
        val visorPath = Path().apply {
            moveTo(w * 0.16f, h * 0.30f)
            lineTo(w * 0.84f, h * 0.30f)
            quadraticTo(w * 0.94f, h * 0.30f, w * 0.94f, h * 0.42f)
            lineTo(w * 0.94f, h * 0.64f)
            quadraticTo(w * 0.94f, h * 0.76f, w * 0.82f, h * 0.76f)
            lineTo(w * 0.63f, h * 0.76f)
            lineTo(w * 0.55f, h * 0.64f)
            quadraticTo(w * 0.50f, h * 0.59f, w * 0.45f, h * 0.64f)
            lineTo(w * 0.37f, h * 0.76f)
            lineTo(w * 0.18f, h * 0.76f)
            quadraticTo(w * 0.06f, h * 0.76f, w * 0.06f, h * 0.64f)
            lineTo(w * 0.06f, h * 0.42f)
            quadraticTo(w * 0.06f, h * 0.30f, w * 0.16f, h * 0.30f)
            close()
        }

        drawPath(
            path = visorPath,
            color = Color(0xFF10162B)
        )
        drawPath(
            path = visorPath,
            brush = Brush.linearGradient(listOf(NexCyan, NexPurple)),
            style = Stroke(width = stroke, join = StrokeJoin.Round)
        )

        // Left & right lens rings
        val lensRadius = w * 0.125f
        drawCircle(
            color = NexCyan,
            radius = lensRadius,
            center = Offset(w * 0.30f, h * 0.52f),
            style = Stroke(width = stroke * 0.72f)
        )
        drawCircle(
            color = NexVioletGlow,
            radius = lensRadius,
            center = Offset(w * 0.70f, h * 0.52f),
            style = Stroke(width = stroke * 0.72f)
        )

        // N / X geometric bridge inside lenses
        val glyphStroke = stroke * 0.70f
        drawLine(
            color = NexTextPrimary,
            start = Offset(w * 0.24f, h * 0.59f),
            end = Offset(w * 0.24f, h * 0.45f),
            strokeWidth = glyphStroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = NexTextPrimary,
            start = Offset(w * 0.24f, h * 0.45f),
            end = Offset(w * 0.36f, h * 0.59f),
            strokeWidth = glyphStroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = NexTextPrimary,
            start = Offset(w * 0.36f, h * 0.59f),
            end = Offset(w * 0.36f, h * 0.45f),
            strokeWidth = glyphStroke,
            cap = StrokeCap.Round
        )

        drawLine(
            color = NexTextPrimary,
            start = Offset(w * 0.64f, h * 0.45f),
            end = Offset(w * 0.76f, h * 0.59f),
            strokeWidth = glyphStroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = NexTextPrimary,
            start = Offset(w * 0.76f, h * 0.45f),
            end = Offset(w * 0.64f, h * 0.59f),
            strokeWidth = glyphStroke,
            cap = StrokeCap.Round
        )

        // Top sensor diamond
        val beacon = Path().apply {
            moveTo(w * 0.50f, h * 0.14f)
            lineTo(w * 0.56f, h * 0.22f)
            lineTo(w * 0.50f, h * 0.25f)
            lineTo(w * 0.44f, h * 0.22f)
            close()
        }
        drawPath(beacon, color = NexCyan)
    }
}

@Composable
fun NexVrWordmark(
    modifier: Modifier = Modifier,
    fontSizeSp: Float = 24f
) {
    Text(
        text = buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = NexTextPrimary,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 3.sp
                )
            ) {
                append("NEX")
            }
            withStyle(
                SpanStyle(
                    brush = Brush.linearGradient(listOf(NexCyan, NexPurple)),
                    fontWeight = FontWeight.Black,
                    letterSpacing = 3.sp
                )
            ) {
                append("VR")
            }
        },
        fontSize = fontSizeSp.sp,
        modifier = modifier
    )
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = NexTextPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = NexTextMuted
                )
            }
        }
        if (actionLabel != null && onActionClick != null) {
            TextButton(onClick = onActionClick) {
                Text(
                    text = actionLabel,
                    color = NexCyan,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun VideoThumbnailImage(
    uriString: String,
    thumbnailCache: VideoThumbnailCache,
    modifier: Modifier = Modifier
) {
    var bitmap by remember(uriString) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(uriString) {
        bitmap = thumbnailCache.loadThumbnail(uriString)
    }

    Box(
        modifier = modifier.background(
            Brush.linearGradient(listOf(Color(0xFF0E1426), Color(0xFF1A1236)))
        ),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Videocam,
                contentDescription = null,
                tint = NexCyan.copy(alpha = 0.45f),
                modifier = Modifier.size(34.dp)
            )
        }
    }
}

@Composable
fun VideoCard(
    video: VideoItem,
    thumbnailCache: VideoThumbnailCache,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(targetValue = if (isPressed) 0.97f else 1f, label = "cardScale")

    Surface(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(18.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        color = NexSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, NexBorder)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            ) {
                VideoThumbnailImage(
                    uriString = video.uri,
                    thumbnailCache = thumbnailCache,
                    modifier = Modifier.fillMaxSize()
                )

                // Dark bottom vignette for legibility
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, NexBlack.copy(alpha = 0.72f))
                            )
                        )
                )

                // Format badges top-left
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (video.projectionMode == VrProjectionMode.VR_360 ||
                        video.projectionMode == VrProjectionMode.VR_180
                    ) {
                        FormatPill(
                            text = video.projectionMode.shortLabel,
                            accent = NexCyan
                        )
                    }
                    if (video.stereoMode != StereoMode.MONO) {
                        FormatPill(
                            text = video.stereoMode.shortLabel,
                            accent = NexPurple
                        )
                    }
                }

                // Play icon center
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(NexBlack.copy(alpha = 0.65f))
                        .border(1.dp, NexCyan.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Play",
                        tint = NexTextPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Duration pill bottom-right
                if (video.durationMs > 0L) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp),
                        color = NexBlack.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = formatDuration(video.durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = NexTextPrimary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                if (video.progressFraction > 0.01f) {
                    LinearProgressIndicator(
                        progress = { video.progressFraction },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(3.dp),
                        color = NexCyan,
                        trackColor = NexSurfaceElevated
                    )
                }
            }

            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = video.resolutionLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = NexCyan
                    )
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexTextMuted
                    )
                    Text(
                        text = video.projectionMode.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = NexTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (video.sizeBytes > 0L) {
                        Text(
                            text = "• ${formatFileSize(video.sizeBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexTextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FormatPill(text: String, accent: Color) {
    Surface(
        color = NexBlack.copy(alpha = 0.78f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = accent,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(Locale.US, "%.1f GB", mb / 1024.0)
    } else {
        String.format(Locale.US, "%.0f MB", mb)
    }
}
