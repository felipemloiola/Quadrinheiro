package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.IOSLoadingIndicator
import com.example.ui.components.liquidGlass
import com.example.ui.theme.LocalIOS27Theme

/** Uses the app's Kyant Backdrop pipeline; a single clickable drives the spring. */
@Composable
private fun AuthProviderAction(
    label: String,
    tag: String,
    enabled: Boolean,
    onClick: () -> Unit,
    busy: Boolean = false,
    content: @Composable () -> Unit
) {
    val motion by androidx.compose.runtime.rememberUpdatedState(com.example.ui.theme.LocalAppMotion.current)
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !motion.reduced) 1.025f else 1f,
        animationSpec = motion.spring(dampingRatio = 0.68f, stiffness = 420f),
        label = "authCirclePress"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth().heightIn(min = 48.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (enabled || busy) 1f else 0.45f }
            .liquidGlass(shape = RoundedCornerShape(24.dp), elevation = 4.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(enabled = enabled, interactionSource = interactions, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp).clearAndSetSemantics { },
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            content()
            Text(label, color = LocalIOS27Theme.current.textPrimary, fontSize = 14.sp)
        }
    }
}

@Composable
internal fun AuthAlternativeActions(
    enabled: Boolean,
    googleLoading: Boolean,
    showGuest: Boolean,
    onGoogle: () -> Unit,
    onGuest: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AuthProviderAction(
            if (googleLoading) "Conectando com Google" else "Continuar com Google",
            "auth_google_button", enabled, onGoogle, busy = googleLoading
        ) {
            if (googleLoading) IOSLoadingIndicator()
            else Image(painterResource(R.drawable.ic_google_g), contentDescription = null, modifier = Modifier.size(24.dp))
        }
        if (showGuest) AuthProviderAction("Continuar como convidado", "auth_guest_button", enabled, onGuest) {
            Icon(Icons.Outlined.PersonOutline, contentDescription = null, tint = LocalIOS27Theme.current.textPrimary, modifier = Modifier.size(25.dp))
        }
    }
}

@Composable
internal fun AuthGlassEntrance(content: @Composable () -> Unit) {
    val motion by androidx.compose.runtime.rememberUpdatedState(com.example.ui.theme.LocalAppMotion.current)
    if (motion.reduced) {
        content()
        return
    }
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = visible,
        enter = fadeIn(motion.tween(180), initialAlpha = 0.35f) + scaleIn(initialScale = 0.965f, animationSpec = motion.spring(dampingRatio = 0.88f, stiffness = 300f))
    ) { content() }
}
