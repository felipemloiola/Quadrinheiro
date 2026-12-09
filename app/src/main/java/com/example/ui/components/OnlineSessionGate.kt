package com.example.ui.components

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.OnlineSession
import com.example.ui.theme.LocalAppSettings
import com.example.ui.theme.LocalIOS27Theme
import com.example.ui.theme.QuadrinheiroTheme
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.shapes.ContinuousRoundedRectangle

@Composable
internal fun OnlineSessionGate(content: @Composable () -> Unit) {
    val context = LocalContext.current.applicationContext
    var connected by remember { mutableStateOf(OnlineSession.isConnected(context)) }
    var started by remember { mutableStateOf(connected) }
    DisposableEffect(context) {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                connected = OnlineSession.isConnected(context)
            }
            override fun onLost(network: Network) { connected = OnlineSession.isConnected(context) }
        }
        manager.registerDefaultNetworkCallback(callback)
        connected = OnlineSession.isConnected(context)
        onDispose { manager.unregisterNetworkCallback(callback) }
    }
    val focus = LocalFocusManager.current
    LaunchedEffect(connected) {
        if(connected) started=true else focus.clearFocus(force=true)
    }
    Box(Modifier.fillMaxSize()) {
      if(started) Box(if(connected) Modifier else Modifier.clearAndSetSemantics {}) { content() }
      if (!connected) {
        val systemDark = isSystemInDarkTheme()
        val parentSettings = LocalAppSettings.current
        val resolvedScheme = if (parentSettings.colorScheme == "system") {
            if (systemDark) "dark" else "light"
        } else {
            parentSettings.colorScheme
        }
        QuadrinheiroTheme(settings = parentSettings.copy(colorScheme = resolvedScheme)) {
            val theme = LocalIOS27Theme.current
            val dark = com.example.ui.theme.LocalIsDarkTheme.current
            val opaque = LocalAppSettings.current.reduceTransparency
            val insetShape = ContinuousRoundedRectangle(26.dp)
            val gateBackdrop = rememberLayerBackdrop()
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }
            ) {
                Box(
                    Modifier
                        .matchParentSize()
                        .layerBackdrop(gateBackdrop, reuseRecordedContent = true)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    if (dark) Color(0xFF0A0A0E) else Color(0xFFF2F2F7),
                                    if (dark) Color(0xFF14141C) else Color(0xFFE6E9F2)
                                )
                            )
                        )
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawCircle(
                            color = theme.accent.copy(alpha = if (dark) 0.18f else 0.12f),
                            radius = size.maxDimension * 0.52f,
                            center = Offset(size.width * 0.28f, size.height * 0.24f)
                        )
                        drawCircle(
                            color = theme.accentSecondary.copy(alpha = if (dark) 0.14f else 0.10f),
                            radius = size.maxDimension * 0.45f,
                            center = Offset(size.width * 0.78f, size.height * 0.74f)
                        )
                    }
                }
                CompositionLocalProvider(LocalLiquidGlassBackdrop provides gateBackdrop) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .safeDrawingPadding()
                            .padding(28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            Modifier
                                .widthIn(max = 420.dp)
                                .fillMaxWidth()
                                .then(
                                    if (opaque) Modifier.contentMaterialSurface(insetShape)
                                    else Modifier.liquidGlass(shape = insetShape, surfaceAlpha = if (dark) 0.78f else 0.74f)
                                )
                                .semantics { liveRegion = LiveRegionMode.Polite }
                                .padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Sem conexão", color = theme.textPrimary, fontSize = 24.sp)
                            Text("Conecte-se à internet para usar o Quadrinheiro.", color = theme.textSecondary)
                        }
                    }
                }
            }
        }
    }
    }
}
