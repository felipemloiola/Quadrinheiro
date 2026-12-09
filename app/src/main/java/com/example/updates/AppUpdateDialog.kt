package com.example.updates

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.components.LiquidGlassDialogContent
import com.example.ui.components.LocalLiquidGlassBackdrop
import com.example.ui.components.liquidGlass
import com.example.ui.theme.*
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.shapes.ContinuousCapsule

private val LocalUpdatePrimary = staticCompositionLocalOf { false }

@Composable
internal fun AppUpdateDialog(onDismissRequest: () -> Unit, containerColor: Color,
    title: @Composable () -> Unit, text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit, dismissButton: @Composable () -> Unit) {
    val parentDensity = LocalDensity.current
    val theme = LocalIOS27Theme.current
    val isDark = LocalIsDarkTheme.current
    val base = if (containerColor == Color.Unspecified) theme.bgSecondary else containerColor
    val scrollState = rememberScrollState()
    Dialog(onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // Recreate the window's recorded material when changing theme polarity.
        CompositionLocalProvider(LocalDensity provides parentDensity, LocalIsDarkTheme provides isDark) {
            val ambientBackdrop = rememberCanvasBackdrop {
                drawRect(Brush.verticalGradient(listOf(base, theme.bgPrimary)))
                drawCircle(
                    color = theme.accent.copy(alpha = if (isDark) 0.18f else 0.14f),
                    radius = size.maxDimension * 0.55f,
                    center = Offset(size.width * 0.25f, size.height * 0.20f)
                )
            }
            Box(
                modifier = Modifier
                    .padding(24.dp)
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
            ) {
                key(isDark) {
                    CompositionLocalProvider(LocalLiquidGlassBackdrop provides ambientBackdrop) {
                        LiquidGlassDialogContent(
                            backdrop = ambientBackdrop,
                            cornerRadius = 28.dp,
                            surface = theme.bgSecondary,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(scrollState),
                                verticalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(42.dp))
                                    Text("QUADRINHEIRO", style = MaterialTheme.typography.labelMedium, color = theme.textSecondary)
                                }
                                CompositionLocalProvider(
                                    LocalTextStyle provides MaterialTheme.typography.headlineMedium.copy(color = theme.textPrimary)
                                ) { title() }
                                CompositionLocalProvider(
                                    LocalContentColor provides theme.textSecondary,
                                    LocalTextStyle provides MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 21.sp)
                                ) { text() }
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    CompositionLocalProvider(LocalUpdatePrimary provides true) { confirmButton() }
                                    dismissButton()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun UpdateDialogAction(onClick: () -> Unit, enabled: Boolean = true, content: @Composable () -> Unit) {
    val theme = LocalIOS27Theme.current
    val motion = LocalAppMotion.current
    val reducedTransparency = LocalAppSettings.current.reduceTransparency
    val primary = LocalUpdatePrimary.current
    val isLight = !LocalIsDarkTheme.current
    val background = if (primary) theme.accent else if (isLight) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.12f)
    val foreground = if (primary) {
        if (contrastRatio(Color.White, background) >= contrastRatio(Color.Black, background)) Color.White else Color.Black
    } else readableForeground(theme.textPrimary, theme.bgSecondary)
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val material = if (primary || reducedTransparency) Modifier.background(background, ContinuousCapsule)
        else Modifier.liquidGlass(shape = ContinuousCapsule, surfaceAlpha = .55f)
    Box(Modifier.fillMaxWidth().defaultMinSize(minWidth = 88.dp, minHeight = 44.dp).heightIn(min = 48.dp).graphicsLayer {
        scaleX = if (pressed && !motion.reduced) 0.98f else 1f
        scaleY = scaleX
        alpha = if (enabled) 1f else 0.45f
    }.clip(ContinuousCapsule).then(material)
        .clickable(interactions, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
        .padding(horizontal = 18.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
        CompositionLocalProvider(LocalContentColor provides foreground,
            LocalTextStyle provides MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)) { content() }
    }
}
