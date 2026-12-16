package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DanmakuMessage
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt

/**
 * Multi-lane scrolling Bilibili-style Danmaku overlay rendered over the video viewport.
 */
@Composable
fun DanmakuOverlay(
    messages: List<DanmakuMessage>,
    isPlaying: Boolean,
    opacity: Float,
    speedMultiplier: Float,
    modifier: Modifier = Modifier
) {
    if (messages.isEmpty()) return

    var clockMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(isPlaying, speedMultiplier) {
        var lastNanos = 0L
        while (isActive) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L && isPlaying) {
                    val deltaMs = ((frameNanos - lastNanos) / 1_000_000L).coerceIn(0L, 64L)
                    clockMs += (deltaMs * speedMultiplier).toLong()
                }
                lastNanos = frameNanos
            }
        }
    }

    val density = LocalDensity.current
    val laneCount = 5
    val travelDurationMs = 7_500L
    val cycleWindowMs = (messages.size.coerceAtLeast(6) * 1_650L).coerceAtLeast(12_000L)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val laneHeightPx = (heightPx * 0.72f / laneCount).coerceAtLeast(24f)

        messages.forEachIndexed { idx, msg ->
            val startAt = (idx * 1_550L) % cycleWindowMs
            val elapsed = ((clockMs - startAt) % cycleWindowMs + cycleWindowMs) % cycleWindowMs
            if (elapsed in 0L..travelDurationMs) {
                val frac = elapsed.toFloat() / travelDurationMs.toFloat()
                val estTextWidth = (msg.text.length * with(density) { 8.5.dp.toPx() }).coerceIn(120f, 520f)
                val xPx = widthPx - frac * (widthPx + estTextWidth + 60f)
                val lane = idx % laneCount
                val yPx = 18f + lane * laneHeightPx

                val textColor = Color(msg.colorArgb.toInt()).copy(alpha = opacity.coerceIn(0.3f, 1.0f))
                Text(
                    text = msg.text,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.5.sp,
                        fontWeight = if (msg.isUserSent) FontWeight.Bold else FontWeight.SemiBold,
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.85f),
                            blurRadius = 6f
                        )
                    ),
                    color = textColor,
                    modifier = Modifier
                        .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
                        .then(
                            if (msg.isUserSent) {
                                Modifier
                                    .background(
                                        Color.Black.copy(alpha = 0.45f),
                                        RoundedCornerShape(6.dp)
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            } else Modifier
                        )
                )
            }
        }
    }
}
