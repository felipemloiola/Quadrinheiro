package com.example.ui.screens

import androidx.compose.runtime.getValue

import androidx.compose.animation.animateContentSize

import androidx.compose.animation.core.tween

import androidx.compose.animation.core.spring

import androidx.compose.animation.shrinkVertically

import androidx.compose.animation.expandVertically

import androidx.compose.animation.fadeOut

import androidx.compose.animation.fadeIn

import androidx.compose.animation.AnimatedVisibility

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.AutofillNode
import androidx.compose.ui.autofill.AutofillType
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalAutofill
import androidx.compose.ui.platform.LocalAutofillTree
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.sp
import com.example.ui.components.QuadrinheiroBrandText
import androidx.compose.ui.unit.dp
import com.example.model.AuthFeedbackBanner
import com.example.model.AuthFormState
import com.example.model.AuthMode
import com.example.ui.components.LucideIcons
import com.example.ui.components.IOSLoadingIndicator
import com.example.ui.components.LiquidGlassPillButton
import com.example.ui.components.contentMaterialSurface
import com.example.ui.theme.LocalAppSettings
import com.kyant.shapes.ContinuousRoundedRectangle
import com.example.ui.components.QuadrinheiroLogo
import com.example.ui.components.QuadrinheiroLogoVariant
import com.example.ui.theme.LocalIOS27Theme
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import androidx.compose.ui.graphics.Brush
import com.example.ui.components.liquidGlass

@Suppress("UNUSED_PARAMETER")
@Composable
fun AuthBackdropLayer(backdrop: Backdrop, reduceTransparency: Boolean, isLight: Boolean) {
    // GLASS_AUTH_STYLE_V2: static theme gradient recorded for the glass surfaces.
    val theme = LocalIOS27Theme.current
    val layerModifier = if (backdrop is LayerBackdrop) Modifier.layerBackdrop(backdrop) else Modifier
    Box(layerModifier.fillMaxSize().background(
        Brush.verticalGradient(listOf(
            theme.bgPrimary,
            androidx.compose.ui.graphics.lerp(theme.bgPrimary, theme.accent, if (reduceTransparency) 0.03f else 0.12f),
            theme.bgPrimary
        ))
    ))
}

fun Modifier.authGlassCardSurface(): Modifier = composed {
    val shape = ContinuousRoundedRectangle(26.dp)
    if (LocalAppSettings.current.reduceTransparency) contentMaterialSurface(shape)
    else liquidGlass(shape = shape, surfaceAlpha = .52f)
}

@Composable
fun AuthBrandHeader(isLinkingFromGuest: Boolean) {
    val theme = LocalIOS27Theme.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        QuadrinheiroLogo(variant = QuadrinheiroLogoVariant.Primary, titleVisible = false, modifier = Modifier.size(76.dp))
        QuadrinheiroBrandText(text = "Quadrinheiro", fontSize = 28.sp, color = theme.textPrimary,
            modifier = Modifier.semantics { heading() })
        Text(
            if (isLinkingFromGuest) "Conecte sua conta" else "Seu universo de quadrinhos, organizado.",
            style = MaterialTheme.typography.bodySmall,
            color = theme.textSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun AuthModeSegmentedToggle(selectedMode: AuthMode, onSelectMode: (AuthMode) -> Unit) {
    // AUTH_CIRCULAR_ACTIONS_V3: use the app's existing glass segmented picker.
    com.example.ui.components.AppleSegmentedPicker(
        options = AuthMode.values().map {
            com.example.ui.components.SegmentOption(it, if (it == AuthMode.LOGIN) "Entrar" else "Criar conta")
        },
        value = selectedMode,
        onChange = onSelectMode,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
fun AuthFeedbackBannerCard(banner: AuthFeedbackBanner?) {
    if (banner == null) return
    val theme = LocalIOS27Theme.current
    Text(
        text = banner.message,
        color = if (banner.isError) MaterialTheme.colorScheme.error else theme.textPrimary,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }
    )
}

enum class AuthCredentialField { Name, Email, Password, ConfirmPassword }

@OptIn(ExperimentalComposeUiApi::class)
private fun Modifier.authAutofill(type: AutofillType, onFill: (String) -> Unit): Modifier = composed {
    val autofill = LocalAutofill.current ?: return@composed this
    val tree = LocalAutofillTree.current
    val update by rememberUpdatedState(onFill)
    val node = remember(type) { AutofillNode(autofillTypes = listOf(type), onFill = { update(it) }) }
    DisposableEffect(tree, autofill, node) {
        tree += node
        onDispose {
            autofill.cancelAutofillForNode(node)
            tree.children.remove(node.id)
        }
    }
    onGloballyPositioned { node.boundingBox = it.boundsInWindow() }
        .onFocusChanged { focus ->
            if (focus.isFocused) {
                if (node.boundingBox != null) autofill.requestAutofillForNode(node)
            } else {
                autofill.cancelAutofillForNode(node)
            }
        }
}

@Composable
private fun AuthFieldMessage(message: String) {
    Text(message, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
fun AuthCredentialsFieldsSection(
    form: AuthFormState,
    onNameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onTogglePasswordVisible: () -> Unit,
    onToggleConfirmPasswordVisible: () -> Unit,
    onForgotPassword: () -> Unit,
    onSubmit: () -> Unit,
    resetEnabled: Boolean,
    resetLoading: Boolean,
    errorFor: (AuthCredentialField) -> String? = { null }
) {
    val motion by androidx.compose.runtime.rememberUpdatedState(com.example.ui.theme.LocalAppMotion.current)
    val theme = LocalIOS27Theme.current
    val emailFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }
    val confirmFocus = remember { FocusRequester() }
    val nameError = errorFor(AuthCredentialField.Name)
    val emailError = errorFor(AuthCredentialField.Email)
    val passwordError = errorFor(AuthCredentialField.Password)
    val confirmError = errorFor(AuthCredentialField.ConfirmPassword)
    val nameBringIntoView = remember { BringIntoViewRequester() }
    val emailBringIntoView = remember { BringIntoViewRequester() }
    val passwordBringIntoView = remember { BringIntoViewRequester() }
    val confirmBringIntoView = remember { BringIntoViewRequester() }
    LaunchedEffect(nameError, emailError, passwordError, confirmError) {
        when {
            nameError != null -> nameBringIntoView.bringIntoView()
            emailError != null -> emailBringIntoView.bringIntoView()
            passwordError != null -> passwordBringIntoView.bringIntoView()
            confirmError != null -> confirmBringIntoView.bringIntoView()
            else -> Unit
        }
    }
    val registering = form.mode != AuthMode.LOGIN
    val opaque = LocalAppSettings.current.reduceTransparency
    val inputShape = ContinuousRoundedRectangle(18.dp)
    val inputColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = theme.textPrimary,
        unfocusedTextColor = theme.textPrimary,
        focusedContainerColor = if (opaque) theme.bgSecondary else theme.textPrimary.copy(alpha = .10f),
        unfocusedContainerColor = if (opaque) theme.bgSecondary else theme.textPrimary.copy(alpha = .06f),
        focusedBorderColor = theme.accent,
        unfocusedBorderColor = if (opaque) theme.divider else Color.Transparent,
        focusedLabelColor = theme.accent,
        unfocusedLabelColor = theme.textSecondary,
        cursorColor = theme.accent
    )
    // AUTH_UNIFIED_HEIGHT_V5: a single size animation, not two competing field springs.
    Column(
        modifier = Modifier.fillMaxWidth().animateContentSize(
            animationSpec = motion.tween(220, easing = com.example.ui.theme.AppMotion.EaseOutStrong)
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (registering) {
            OutlinedTextField(
            shape = inputShape, colors = inputColors,
            value = form.name, onValueChange = onNameChange,
            label = { Text("Nome") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("auth_name_field")
                .bringIntoViewRequester(nameBringIntoView).authAutofill(AutofillType.PersonFullName, onNameChange),
            isError = nameError != null,
            supportingText = if (nameError != null) ({ AuthFieldMessage(nameError) }) else null,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { emailFocus.requestFocus() })
        )
        }
        OutlinedTextField(
            shape = inputShape, colors = inputColors,
            value = form.email, onValueChange = onEmailChange,
            label = { Text("E-mail") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("auth_email_field").focusRequester(emailFocus)
                .bringIntoViewRequester(emailBringIntoView)
                .authAutofill(if (registering) AutofillType.EmailAddress else AutofillType.Username, onEmailChange),
            isError = emailError != null,
            supportingText = if (emailError != null) ({ AuthFieldMessage(emailError) }) else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { passwordFocus.requestFocus() })
        )
        OutlinedTextField(
            shape = inputShape, colors = inputColors,
            value = form.password, onValueChange = onPasswordChange,
            label = { Text("Senha") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("auth_password_field").focusRequester(passwordFocus)
                .bringIntoViewRequester(passwordBringIntoView)
                .authAutofill(if (registering) AutofillType.NewPassword else AutofillType.Password, onPasswordChange),
            isError = passwordError != null,
            supportingText = if (passwordError != null) ({ AuthFieldMessage(passwordError) }) else null,
            visualTransformation = if (form.isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(
                    onClick = onTogglePasswordVisible,
                    modifier = Modifier.size(48.dp).testTag("auth_toggle_password_visibility").semantics {
                        stateDescription = if (form.isPasswordVisible) "Senha visível" else "Senha oculta"
                    }
                ) {
                    Icon(
                        imageVector = if (form.isPasswordVisible) LucideIcons.EyeOff else LucideIcons.Eye,
                        contentDescription = if (form.isPasswordVisible) "Ocultar senha" else "Mostrar senha",
                        tint = theme.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = if (registering) ImeAction.Next else ImeAction.Done),
            keyboardActions = KeyboardActions(onNext = { if (registering) confirmFocus.requestFocus() }, onDone = { onSubmit() })
        )
        if (registering) {
            OutlinedTextField(
                shape = inputShape, colors = inputColors,
            value = form.confirmPassword, onValueChange = onConfirmPasswordChange,
            label = { Text("Confirmar senha") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("auth_confirm_password_field").focusRequester(confirmFocus)
                .bringIntoViewRequester(confirmBringIntoView).authAutofill(AutofillType.NewPassword, onConfirmPasswordChange),
            isError = confirmError != null,
            supportingText = if (confirmError != null) ({ AuthFieldMessage(confirmError) }) else null,
            visualTransformation = if (form.isConfirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(
                    onClick = onToggleConfirmPasswordVisible,
                    modifier = Modifier.size(48.dp).testTag("auth_toggle_confirm_password_visibility").semantics {
                        stateDescription = if (form.isConfirmPasswordVisible) "Confirmação visível" else "Confirmação oculta"
                    }
                ) {
                    Icon(
                        imageVector = if (form.isConfirmPasswordVisible) LucideIcons.EyeOff else LucideIcons.Eye,
                        contentDescription = if (form.isConfirmPasswordVisible) "Ocultar senha" else "Mostrar senha",
                        tint = theme.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSubmit() })
        )
        }
        if (!registering) TextButton(
            onClick = onForgotPassword,
            enabled = resetEnabled,
            modifier = Modifier.align(Alignment.End)
        ) {
            if (resetLoading) {
                IOSLoadingIndicator(Modifier.size(16.dp), theme.accent)
                Spacer(Modifier.width(8.dp))
            }
            Text(
                if (resetLoading) "Enviando link…" else "Esqueci minha senha",
                color = theme.accent.copy(alpha = if (resetEnabled || resetLoading) 1f else 0.48f)
            )
        }
    }
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun AuthPrimaryActionsSection(
    authMode: AuthMode,
    isLoading: Boolean,
    primaryLoading: Boolean,
    googleLoading: Boolean,
    isLinkingFromGuest: Boolean,
    backdrop: Backdrop,
    onSubmitPrimary: () -> Unit,
    onLoginWithGoogle: () -> Unit,
    onContinueAsGuest: () -> Unit
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LiquidGlassPillButton(
            label = when {
                primaryLoading -> "Aguarde…"
                authMode == AuthMode.LOGIN -> "Entrar na coleção"
                else -> "Criar conta"
            },
            onClick = onSubmitPrimary, enabled = !isLoading,
            modifier = Modifier.fillMaxWidth().testTag("auth_primary_button"),
            prominent = true,
            busy = primaryLoading
        )
        Spacer(Modifier.height(6.dp))
        AuthAlternativeActions(
            enabled = !isLoading,
            googleLoading = googleLoading,
            showGuest = !isLinkingFromGuest,
            onGoogle = onLoginWithGoogle,
            onGuest = onContinueAsGuest
        )
    }
}

// AUTH_FORM_MOTION_V4
