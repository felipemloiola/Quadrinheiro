package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalAppMotion
import com.example.ui.theme.LocalIOS27Theme
import com.kyant.shapes.ContinuousCapsule

@Composable
fun LiquidProgressBar(
    progress: Float? = null,
    modifier: Modifier = Modifier,
    color: Color = LocalIOS27Theme.current.accent,
    trackColor: Color = LocalIOS27Theme.current.textPrimary.copy(alpha = 0.12f),
    height: Dp = 5.dp
) {
    val motion = LocalAppMotion.current
    val clamped = progress?.coerceIn(0f, 1f)
    val animatedDeterminate by animateFloatAsState(
        targetValue = clamped ?: 0f,
        animationSpec = if (motion.reduced) motion.tween(0) else motion.spring(dampingRatio = 0.92f, stiffness = 420f),
        label = "liquidProgressDeterminate"
    )
    val indeterminatePhase = if (clamped == null && !motion.reduced) {
        rememberInfiniteTransition(label = "liquidProgressIndeterminate").animateFloat(
            initialValue = -0.36f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(motion.tween(1150, easing = FastOutSlowInEasing)),
            label = "liquidProgressSweep"
        )
    } else {
        null
    }

    val semanticsModifier = if (clamped != null) {
        Modifier.semantics {
            progressBarRangeInfo = ProgressBarRangeInfo(clamped, 0f..1f)
        }
    } else {
        Modifier.progressSemantics()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(ContinuousCapsule)
            .background(trackColor, ContinuousCapsule)
            .then(semanticsModifier)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val radius = size.height / 2f
            val corner = CornerRadius(radius, radius)
            if (clamped != null) {
                val fraction = if (motion.reduced) clamped else animatedDeterminate.coerceIn(0f, 1f)
                val fillW = (size.width * fraction).coerceIn(0f, size.width)
                if (fillW > 0.5f) {
                    drawRoundRect(
                        color = color,
                        topLeft = Offset.Zero,
                        size = Size(fillW, size.height),
                        cornerRadius = corner
                    )
                }
            } else {
                val segWidth = (size.width * 0.36f).coerceAtLeast(size.height * 2f).coerceAtMost(size.width)
                val startX = if (indeterminatePhase == null) {
                    (size.width - segWidth) * 0.5f
                } else {
                    size.width * indeterminatePhase.value
                }
                val visibleStart = startX.coerceIn(0f, size.width)
                val visibleEnd = (startX + segWidth).coerceIn(0f, size.width)
                val visibleWidth = (visibleEnd - visibleStart).coerceAtLeast(0f)
                if (visibleWidth > 0.5f) {
                    drawRoundRect(
                        color = if (motion.reduced) color.copy(alpha = 0.72f) else color,
                        topLeft = Offset(visibleStart, 0f),
                        size = Size(visibleWidth, size.height),
                        cornerRadius = corner
                    )
                }
            }
        }
    }
}

@Composable
internal fun LoadingLine(modifier: Modifier = Modifier, color: Color = LocalIOS27Theme.current.accent) {
    val status = modifier.semantics { liveRegion = LiveRegionMode.Polite }
    if (LocalAppMotion.current.reduced) {
        Text("Carregando…", status.progressSemantics(), color = LocalIOS27Theme.current.textSecondary)
    } else {
        LiquidProgressBar(
            progress = null,
            modifier = status.semantics { stateDescription = "Carregando" },
            color = color
        )
    }
}

@Composable
internal fun LoadingSpinner(
    modifier: Modifier = Modifier,
    color: Color = LocalIOS27Theme.current.accent,
    strokeWidth: Dp = 4.dp
) {
    val status = modifier.semantics {
        liveRegion = LiveRegionMode.Polite
        stateDescription = "Carregando"
    }
    IOSLoadingIndicator(status, color, strokeWidth)
}

/** Compose approximation of a twelve-spoke activity indicator, not an Apple native control. */
@Composable
fun IOSLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = LocalIOS27Theme.current.textSecondary,
    strokeWidth: Dp = 2.dp
) {
    val motion by androidx.compose.runtime.rememberUpdatedState(com.example.ui.theme.LocalAppMotion.current)
    val phase = if (motion.reduced) null else rememberInfiniteTransition(label = "iosActivity").animateFloat(
        initialValue = 0f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(motion.tween(900, easing = LinearEasing)),
        label = "activityPhase"
    )
    Canvas(modifier.size(24.dp).progressSemantics()) {
        val radius = size.minDimension / 2f
        val rotationStep = phase?.value?.toInt() ?: 0
        repeat(12) { index ->
            val age = (index - rotationStep + 24) % 12
            val opacity = 0.18f + 0.82f * age / 11f
            rotate(index * 30f, pivot = center) {
                drawLine(
                    color = color.copy(alpha = color.alpha * opacity),
                    start = Offset(center.x, center.y - radius * 0.45f),
                    end = Offset(center.x, center.y - radius * 0.85f),
                    strokeWidth = strokeWidth.toPx().coerceAtMost(radius * 0.22f),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
