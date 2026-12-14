package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.*
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.ContinuousRoundedRectangle
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

/** Keep the library's menu-or-sheet decision in sync with the actual popup. */
internal object GlassMenuMetrics {
    val gap = 6.dp
    val icon = 18.dp
    val check = 20.dp
    val inset = 8.dp
    val start = 6.dp
    val end = 8.dp
    val textPad = 8.dp
    val screenMargin = 14.dp
    val font = 17.sp
    val line = 22.sp
    val selectionOverhead = inset * 2 + start + end + check + icon + gap * 2
}

/** The menu is measured once at its final size. Springs only transform its render layer. */
@Composable
internal fun RetainedGlassMenu(state: LiquidGlassMenuHostState, backdrop: Backdrop, modifier: Modifier, hostOrigin: Offset) {
    val textMeasurer = rememberTextMeasurer()
    val menuTextStyle = androidx.compose.material3.LocalTextStyle.current.copy(fontSize = GlassMenuMetrics.font, lineHeight = GlassMenuMetrics.line)
    val motion by rememberUpdatedState(LocalAppMotion.current)
    val active = state.currentRequest
    var retained by remember { mutableStateOf<LiquidGlassMenuRequest?>(null) }
    val x = remember { Animatable(0f) }
    val y = remember { Animatable(0f) }
    var hovered by remember { mutableStateOf<Int?>(null) }
    var drag by remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(state) {
        state.menuProgressProvider = { ((x.value + y.value) * 0.5f).coerceIn(0f, 1f) }
        onDispose { state.menuProgressProvider = null; state.onTriggerDrag = null }
    }
    SideEffect { if (active != null) retained = active }
    LaunchedEffect(active?.id) {
        if (active != null) {
            hovered = null
            drag = Offset.Zero
            retained = active
            state.morphingMenuId = active.id
            if (motion.reduced) {
                x.snapTo(1f)
                y.snapTo(1f)
            } else {
                // Expressive jelly droplet expansion (underdamped spring with volume-preserving overshoot)
                launch { x.animateTo(1f, motion.spring(0.55f, 430f)) }
                y.animateTo(1f, motion.spring(0.50f, 375f))
            }
        } else if (retained != null) {
            if (motion.reduced) {
                x.snapTo(0f)
                y.snapTo(0f)
            } else {
                kotlinx.coroutines.coroutineScope {
                    launch { x.animateTo(0f, motion.spring(0.84f, 740f)) }
                    y.animateTo(0f, motion.spring(0.84f, 740f))
                }
            }
            if (state.currentRequest == null) { retained = null; state.morphingMenuId = null }
        }
    }
    val request = active ?: retained ?: return
    if (request.items.isEmpty()) return
    val currentRequest by rememberUpdatedState(request)
    var triggerCandidate by remember(request.id, request.items) { mutableStateOf<Int?>(null) }
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val palette = LocalIOS27Theme.current
    val settings = LocalAppSettings.current
    val materials = LocalAppleMaterials.current
    val dark = LocalIsDarkTheme.current
    // Text-bearing menus need a regular material even over white/black artwork.
    // Keep the opacity preference within a contrast-safe range for this surface.
    val surfaceAlpha = if (settings.reduceTransparency) 1f else {
        val floor = maxOf(if (dark) 0.74f else 0.78f, request.minimumSurfaceAlpha).coerceAtMost(0.94f)
        ((if (dark) 0.80f else 0.86f) * settings.glassOpacity).coerceIn(floor, 0.94f)
    }
    var previousHovered by remember(request.id) { mutableStateOf<Int?>(null) }
    LaunchedEffect(hovered) {
        if (hovered != null && hovered != previousHovered && !motion.reduced) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        previousHovered = hovered
    }
    val firstItemFocus = remember(request.id) { FocusRequester() }
    val windowInfo = androidx.compose.ui.platform.LocalWindowInfo.current
    val focusIndex = if (request.selectionMenu) request.items.indexOfFirst { it.selected }.coerceAtLeast(0) else 0
    BackHandler(active != null) { state.dismissMenu() }
    fun choose(index: Int) {
        val live = state.currentRequest ?: return
        if (live.id != currentRequest.id || live.items !== currentRequest.items) return
        val item = live.items.getOrNull(index) ?: return
        state.dismissMenu(live.id, restoreFocus = live.selectionMenu)
        if (!live.selectionMenu || !item.selected) item.onClick()
    }
    BoxWithConstraints(modifier) {
        val hasIcons = remember(request.items) { request.items.any { it.icon != null } }
        val slotSpacing = GlassMenuMetrics.gap
        val iconWidth = GlassMenuMetrics.icon
        val checkWidth = GlassMenuMetrics.check
        val outerPadding = GlassMenuMetrics.inset
        val startPadding = GlassMenuMetrics.start
        val endPadding = GlassMenuMetrics.end
        val verticalTextPadding = GlassMenuMetrics.textPad
        val dividerHeight = .5.dp
        val widthWithoutText = outerPadding * 2 + startPadding + endPadding +
            (if (request.selectionMenu) checkWidth + slotSpacing else 0.dp) +
            (if (hasIcons) iconWidth + slotSpacing else 0.dp)
        val labelStyles = remember(request.items, request.selectionMenu, menuTextStyle) {
            request.items.map {
                menuTextStyle.copy(fontWeight = if (request.selectionMenu && it.selected) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
        val widest = remember(request.items, labelStyles, textMeasurer) {
            request.items.indices.maxOf { index ->
                textMeasurer.measure(AnnotatedString(request.items[index].label), labelStyles[index]).size.width
            }
        }
        val menuWidth = minOf(
            maxOf(with(density) { widest.toDp() } + widthWithoutText, with(density) { request.anchorBounds.width.toDp() }, 206.dp),
            maxWidth - GlassMenuMetrics.screenMargin * 2
        ).coerceAtLeast(1.dp)
        val width = with(density) { menuWidth.roundToPx() }
        val textWidth = with(density) {
            (width - 2 * outerPadding.roundToPx() - startPadding.roundToPx() - endPadding.roundToPx() -
                (if (request.selectionMenu) checkWidth.roundToPx() + slotSpacing.roundToPx() else 0) -
                (if (hasIcons) iconWidth.roundToPx() + slotSpacing.roundToPx() else 0)).coerceAtLeast(1)
        }
        val rowHeightsPx = remember(request.items, density, labelStyles, textMeasurer, textWidth) { with(density) {
            request.items.indices.map { index ->
                val labelHeight = textMeasurer.measure(
                    AnnotatedString(request.items[index].label), labelStyles[index],
                    constraints = Constraints(maxWidth = textWidth)
                ).size.height
                maxOf(48.dp.roundToPx(), labelHeight + 2 * verticalTextPadding.roundToPx())
            }
        } }
        val rowOffsetsPx = remember(request.items, density, rowHeightsPx) { with(density) {
            var position = outerPadding.roundToPx()
            request.items.mapIndexed { index, item ->
                val start = position
                position += rowHeightsPx[index]
                if (item.showDividerBelow && index < request.items.lastIndex) position += dividerHeight.roundToPx()
                start
            }
        } }
        val fullMenuHeight = with(density) {
            (rowOffsetsPx.last() + rowHeightsPx.last() + outerPadding.roundToPx()).toDp()
        }
        val menuHeight = minOf(fullMenuHeight, maxHeight - GlassMenuMetrics.screenMargin * 2).coerceAtLeast(1.dp)
        val scrollable = menuHeight < fullMenuHeight
        val height = with(density) { menuHeight.roundToPx() }
        val highlightY by animateFloatAsState(
            rowOffsetsPx[hovered?.coerceIn(rowOffsetsPx.indices) ?: 0].toFloat(),
            motion.spring(.62f, 560f), label = "menuHighlightPosition"
        )
        val margin = with(density) { GlassMenuMetrics.screenMargin.roundToPx() }
        val source = request.anchorBounds
        val anchor = IntRect(source.left - hostOrigin.x.roundToInt(), source.top - hostOrigin.y.roundToInt(),
            source.right - hostOrigin.x.roundToInt(), source.bottom - hostOrigin.y.roundToInt())
        val right = anchor.center.x > constraints.maxWidth / 2
        val below = constraints.maxHeight - anchor.top - margin
        val above = anchor.bottom - margin
        val down = below >= height || (above < height && below >= above)
        val left = (if (right) anchor.right - width else anchor.left).coerceIn(margin, (constraints.maxWidth - width - margin).coerceAtLeast(margin))
        val top = (if (down) anchor.top else anchor.bottom - height).coerceIn(margin, (constraints.maxHeight - height - margin).coerceAtLeast(margin))
        val menuScroll = rememberScrollState()
        SideEffect {
            state.onTriggerDrag = if (active == null) null else dragFromTrigger@{ point, released ->
                if (!point.isSpecified) {
                    hovered = null
                    triggerCandidate = null
                    drag = Offset.Zero
                    return@dragFromTrigger
                }
                val local = point - hostOrigin - Offset(left.toFloat(), top.toFloat())
                val contentY = local.y + menuScroll.value
                val hit = if (local.x in 0f..width.toFloat() && local.y in 0f..height.toFloat()) {
                    rowOffsetsPx.indices.firstOrNull { i -> contentY >= rowOffsetsPx[i] && contentY < rowOffsetsPx[i] + rowHeightsPx[i] }
                } else null
                if (hit != null) triggerCandidate = hit
                hovered = if (request.selectionMenu) triggerCandidate else hit
                if (!released) drag = point - Offset(source.center.x.toFloat(), source.center.y.toFloat())
                if (released) {
                    val chosen = if (request.selectionMenu) triggerCandidate else hit
                    triggerCandidate = null
                    if (chosen == null) state.dismissMenu(request.id) else choose(chosen)
                }
            }
        }
        if (active != null) Box(Modifier.fillMaxSize().pointerInput(active.id) {
            awaitEachGesture { awaitFirstDown(false).consume(); state.dismissMenu(active.id) }
        })
        val safeAnchorW = anchor.width.coerceAtLeast(with(density) { 36.dp.roundToPx() }).toFloat()
        val safeAnchorH = anchor.height.coerceAtLeast(with(density) { 36.dp.roundToPx() }).toFloat()
        val baseRatioX = (safeAnchorW / width.coerceAtLeast(1)).coerceIn(0.08f, 1f)
        val baseRatioY = (safeAnchorH / height.coerceAtLeast(1)).coerceIn(0.08f, 1f)
        val anchorCornerDp = with(density) { (minOf(safeAnchorW, safeAnchorH) * 0.5f).toDp() }
        Box(
            Modifier
                .offset { IntOffset(left, top) }
                .size(menuWidth, menuHeight)
                .testTag("retained_glass_menu")
                .then(
                    when {
                        active == null -> Modifier.clearAndSetSemantics { }
                        request.triggerLabel.isNotBlank() -> Modifier.semantics { paneTitle = request.triggerLabel }
                        else -> Modifier
                    }
                )
                .onPreviewKeyEvent {
                    if (active != null && it.key == Key.Escape) {
                        if (it.type == KeyEventType.KeyUp) state.dismissMenu(active.id)
                        true
                    } else false
                }
                .then(if (active != null) Modifier.pointerInput(request.id, scrollable, rowOffsetsPx, rowHeightsPx) {
                    awaitEachGesture {
                        val first = awaitFirstDown(pass = PointerEventPass.Initial)
                        val heldItems = state.currentRequest?.takeIf { it.id == request.id }?.items ?: return@awaitEachGesture
                        fun stillOwnsItems() = state.currentRequest?.let { it.id == request.id && it.items === heldItems } == true
                        // A quick vertical swipe scrolls a tall menu. Only a stationary
                        // hold takes ownership of an already-open, scrollable menu.
                        if (scrollable) {
                            val interrupted = withTimeoutOrNull(180L) {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.singleOrNull()
                                    if (change == null || change.id != first.id || !change.pressed ||
                                        change.isConsumed || (change.position - first.position).getDistance() > viewConfiguration.touchSlop
                                    ) return@withTimeoutOrNull true
                                }
                            }
                            if (interrupted != null) return@awaitEachGesture
                        }
                        fun row(position: Offset): Int? {
                            val edge = outerPadding.toPx()
                            if (position.x < edge || position.x >= size.width - edge) return null
                            if (position.y !in 0f..size.height.toFloat()) return null
                            val y = position.y + menuScroll.value
                            return rowOffsetsPx.indices.firstOrNull { index ->
                                y >= rowOffsetsPx[index] && y < rowOffsetsPx[index] + rowHeightsPx[index]
                            }
                        }
                        if (!stillOwnsItems()) return@awaitEachGesture
                        hovered = row(first.position)
                        var candidate = hovered
                        if (!scrollable) first.consume()
                        try {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == first.id } ?: break
                                if (!stillOwnsItems()) {
                                    change.consume()
                                    break
                                }
                                if (change.isConsumed || event.changes.any { it.id != first.id && it.pressed }) break
                                drag = change.position - first.position
                                val hit = row(change.position)
                                if (hit != null) candidate = hit
                                hovered = if (request.selectionMenu) candidate else hit
                                change.consume()
                                if (!change.pressed) {
                                    val next = if (request.selectionMenu) candidate else hovered
                                    if (next != null) choose(next) else state.dismissMenu(request.id)
                                    break
                                }
                            }
                        } finally { hovered = null; drag = Offset.Zero }
                    }
                } else Modifier)
        ) {
            // The shell morphs from the trigger into a 34.dp continuous rounded card
            // with volume-preserving jelly overshoot and tanh finger-drag elasticity (never squashing text glyphs).
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val xv = x.value
                        val yv = y.value
                        val clamped = ((xv + yv) * 0.5f).coerceIn(0f, 1f)
                        val overY = (yv - 1f).coerceAtLeast(0f)
                        val overX = (xv - 1f).coerceAtLeast(0f)
                        val dragStretchX = if (motion.reduced) 0f else (abs(drag.x) / 76.dp.toPx()).coerceAtMost(1f) * 0.045f
                        val dragStretchY = if (motion.reduced) 0f else (abs(drag.y) / 76.dp.toPx()).coerceAtMost(1f) * 0.045f
                        val rubberX = if (motion.reduced) 0f else 5.dp.toPx() * tanh(drag.x / 56.dp.toPx())
                        val rubberY = if (motion.reduced) 0f else 5.dp.toPx() * tanh(drag.y / 56.dp.toPx())

                        transformOrigin = TransformOrigin(if (right) 1f else 0f, if (down) 0f else 1f)
                        // Volume-conserving jelly deformation: vertical overshoot subtly narrows horizontal waist
                        scaleX = (baseRatioX + (1f - baseRatioX) * xv - overY * 0.14f + dragStretchX - dragStretchY * 0.30f).coerceAtLeast(0.06f)
                        scaleY = (baseRatioY + (1f - baseRatioY) * yv - overX * 0.10f + dragStretchY - dragStretchX * 0.30f).coerceAtLeast(0.06f)
                        translationX = (if (right) anchor.right - left - width else anchor.left - left) * (1f - clamped) + rubberX
                        translationY = (if (down) anchor.top - top else anchor.bottom - top - height) * (1f - clamped) + rubberY
                        alpha = if (motion.reduced) 1f else (clamped / .20f).coerceIn(0f, 1f)
                    }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = {
                            val clamped = ((x.value + y.value) * 0.5f).coerceIn(0f, 1f)
                            val radiusDp = androidx.compose.ui.unit.lerp(anchorCornerDp, 34.dp, clamped)
                            val scale = minOf(baseRatioX + (1f - baseRatioX) * clamped,
                                baseRatioY + (1f - baseRatioY) * clamped)
                            ContinuousRoundedRectangle(radiusDp / scale)
                        },
                        highlight = {
                            if (settings.reduceTransparency) null
                            else adaptiveGlassHighlight(
                                isLight = !dark,
                                alpha = if (dark) 0.58f else 0.78f
                            )
                        },
                        shadow = { Shadow(radius = 20.dp, alpha = 0.24f) },
                        innerShadow = {
                            if (settings.reduceTransparency) null else InnerShadow(radius = 5.dp, alpha = if (dark) 0.26f else 0.16f)
                        },
                        effects = {
                            if (!settings.reduceTransparency) {
                                appleGlassColorControls(
                                    isLight = !dark,
                                    isFrosted = settings.glassVariant == "frosted",
                                    reduceTransparency = settings.reduceTransparency
                                )
                                blur((8.5f * settings.glassBlurIntensity).coerceIn(4f, 22f).dp.toPx())
                            }
                            if (!settings.reduceTransparency &&
                                materials.edgeRefraction &&
                                settings.enableLensRefraction &&
                                this.size.isSpecified &&
                                this.size.width > 4f &&
                                this.size.height > 4f
                            ) {
                                val clamped = ((x.value + y.value) * 0.5f).coerceIn(0f, 1f)
                                val morphPulse = 1f + 0.28f * sin(clamped * Math.PI).toFloat()
                                val maxH = min(this.size.width, this.size.height) * 0.46f
                                val rHeight = (24f * settings.glassIntensity).dp.toPx().coerceAtMost(maxH)
                                val rAmount = (42f * settings.glassIntensity * morphPulse).dp.toPx()
                                if (rHeight >= 1f && rAmount >= 1f) {
                                    lens(
                                        refractionHeight = rHeight,
                                        refractionAmount = rAmount,
                                        depthEffect = true,
                                        chromaticAberration = settings.enableChromaticAberration
                                    )
                                }
                            }
                        },
                        onDrawSurface = {
                            val surface = if (dark) Color(0xFF16161D) else Color.White
                            if (settings.reduceTransparency || size.width < 2f) {
                                drawRect(surface.copy(alpha = surfaceAlpha))
                            } else {
                                // Let the refracted scene show around the rim while keeping the text column legible.
                                val rim = (12.dp.toPx() / size.width).coerceAtMost(.25f)
                                val edge = surface.copy(alpha = surfaceAlpha * .58f)
                                val inkSupport = surface.copy(alpha = surfaceAlpha)
                                drawRect(Brush.horizontalGradient(0f to edge, rim to inkSupport,
                                    (1f - rim) to inkSupport, 1f to edge))
                            }
                            if (request.readingColumnSupport && !settings.reduceTransparency) {
                                val sideFade = 22.dp.toPx().coerceAtMost(size.width / 3f)
                                val verticalInset = 7.dp.toPx().coerceAtMost(size.height / 4f)
                                if (sideFade > 0f && size.height > 0f) {
                                    val fade = sideFade / size.width
                                    drawRoundRect(
                                        brush = Brush.horizontalGradient(
                                            0f to surface.copy(alpha = 0f),
                                            fade to surface.copy(alpha = .92f),
                                            1f - fade to surface.copy(alpha = .92f),
                                            1f to surface.copy(alpha = 0f)
                                        ),
                                        topLeft = Offset(0f, verticalInset),
                                        size = Size(size.width, size.height - 2 * verticalInset),
                                        cornerRadius = CornerRadius(22.dp.toPx())
                                    )
                                }
                            }
                        }
                    )
            )

            // 2. Crisp Menu Content Layer: uniform aspect-preserving scale + progressive droplet clip (zero text distortion!)
            Box(
                Modifier
                    .matchParentSize()
                    .clip(ContinuousRoundedRectangle(24.dp))
                    .drawWithContent {
                        val xv = x.value.coerceIn(0f, 1.15f)
                        val yv = y.value.coerceIn(0f, 1.15f)
                        if (xv >= 0.99f && yv >= 0.99f) {
                            drawContent()
                        } else {
                            val wClip = (size.width * xv.coerceIn(0f, 1f))
                            val hClip = (size.height * yv.coerceIn(0f, 1f))
                            val cLeft = if (right) size.width - wClip else 0f
                            val cTop = if (down) 0f else size.height - hClip
                            clipRect(left = cLeft, top = cTop, right = cLeft + wClip, bottom = cTop + hClip) {
                                this@drawWithContent.drawContent()
                            }
                        }
                    }
                    .graphicsLayer {
                        val contentProgress = (((x.value + y.value) * 0.5f - 0.38f) / 0.62f).coerceIn(0f, 1f)
                        val uniformScale = if (motion.reduced) 1f else (0.94f + 0.06f * contentProgress)
                        val rubberX = if (motion.reduced) 0f else 5.dp.toPx() * tanh(drag.x / 56.dp.toPx())
                        val rubberY = if (motion.reduced) 0f else 5.dp.toPx() * tanh(drag.y / 56.dp.toPx())
                        transformOrigin = TransformOrigin(if (right) 1f else 0f, if (down) 0f else 1f)
                        scaleX = uniformScale
                        scaleY = uniformScale
                        translationX = rubberX
                        translationY = (if (motion.reduced) 0f else (if (down) -8.dp.toPx() else 8.dp.toPx()) * (1f - contentProgress)) + rubberY
                        alpha = if (motion.reduced) 1f else (contentProgress * 1.25f).coerceIn(0f, 1f)
                    }
            ) {
                val hoveredRow = hovered?.takeIf { it in rowHeightsPx.indices }
                if (hoveredRow != null) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(with(density) { rowHeightsPx[hoveredRow].toDp() })
                            // Preserve a 48 dp hit area around the 40 dp visual highlight.
                            .padding(horizontal = outerPadding, vertical = 4.dp)
                            .graphicsLayer { translationY = highlightY - menuScroll.value }
                            .background(
                                if (dark) Color.White.copy(alpha = .15f) else Color.Black.copy(alpha = .085f),
                                ContinuousRoundedRectangle(20.dp)
                            )
                    )
                }
                val scrollModifier = if (scrollable) Modifier.verticalScroll(menuScroll) else Modifier
                Column(
                    scrollModifier.padding(vertical = outerPadding)
                        .then(if (request.selectionMenu) Modifier.selectableGroup() else Modifier)
                ) {
                    request.items.forEachIndexed { index, item ->
                        val isSelected = request.selectionMenu && item.selected
                        Row(Modifier.fillMaxWidth().height(with(density) { rowHeightsPx[index].toDp() }).padding(horizontal = outerPadding)
                            .clip(ContinuousRoundedRectangle(20.dp))
                            .then(if (active != null && index == focusIndex) Modifier.focusRequester(firstItemFocus) else Modifier)
                            .semantics { if (request.selectionMenu) selected = item.selected }
                            .clickable(
                                enabled = active != null,
                                onClickLabel = if (request.selectionMenu) "Selecionar ${item.label}" else item.label,
                                role = if (request.selectionMenu) Role.RadioButton else Role.Button,
                                onClick = { choose(index) }
                            )
                            .padding(start = startPadding, end = endPadding), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(slotSpacing)) {
                            if (active != null && index == focusIndex) {
                                val targetId = active.id
                                LaunchedEffect(targetId, index, focusIndex) {
                                    // The menu rows are subcomposed during layout.
                                    snapshotFlow { windowInfo.isWindowFocused }.first { it }
                                    androidx.compose.runtime.withFrameNanos { }
                                    if (state.currentRequest?.id == targetId && focusIndex == index) {
                                        try {
                                            firstItemFocus.requestFocus()
                                        } catch (_: IllegalStateException) {
                                            // FocusTargetNode may detach mid-dismiss or during rapid reopen.
                                        }
                                    }
                                }
                            }
                            if (request.selectionMenu) Box(Modifier.width(checkWidth), contentAlignment = Alignment.CenterStart) {
                                if (isSelected) Icon(Icons.Default.Check, null, tint = palette.accent, modifier = Modifier.size(iconWidth))
                            }
                            val destructiveColor = higDestructiveRed(!dark)
                            val itemTextColor = when {
                                item.destructive -> destructiveColor
                                isSelected -> palette.accent
                                else -> palette.textPrimary
                            }
                            val itemIconTint = when {
                                item.destructive -> destructiveColor
                                isSelected -> palette.accent
                                else -> palette.textSecondary
                            }
                            if (hasIcons) Box(Modifier.width(iconWidth)) {
                                item.icon?.let { Icon(it, null, tint = itemIconTint, modifier = Modifier.size(iconWidth)) }
                            }
                            Text(item.label, modifier = Modifier.weight(1f), style = labelStyles[index], color = itemTextColor)
                        }
                        if (item.showDividerBelow && index < request.items.lastIndex) Box(Modifier.fillMaxWidth()
                            .padding(horizontal = outerPadding + endPadding)
                            .height(dividerHeight).testTag("menu-divider-$index")
                            .background(if (dark) Color.White.copy(alpha = .11f) else Color.Black.copy(alpha = .08f)))
                    }
                }
            }
        }
    }
}
