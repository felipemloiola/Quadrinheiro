package com.example.ui.components

import androidx.compose.ui.platform.testTag

import com.kyant.backdrop.catalog.components.LiquidBottomTab
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import com.kyant.backdrop.catalog.utils.inspectDragGestures

import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.heightIn

import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.rememberBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.catalog.legacy.DampedDragAnimation
import com.kyant.backdrop.catalog.utils.InteractiveHighlight
import androidx.compose.runtime.derivedStateOf
import androidx.compose.animation.core.EaseOut
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.util.fastCoerceAtMost
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.lerp
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.tanh
import com.kyant.shapes.Capsule
import com.kyant.shapes.ContinuousCapsule
import com.kyant.shapes.RoundedRectangle
import com.kyant.shapes.ContinuousRoundedRectangle
import kotlin.math.min

import android.graphics.BitmapFactory
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.util.Base64
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarHalf
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.highlight
import com.kyant.backdrop.shadow.Shadow
import com.kyant.backdrop.shadow.shadow
import com.kyant.backdrop.shadow.InnerShadow
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.model.AppleAvatarPreset
import com.example.model.ReaderProfile
import com.example.ui.theme.LocalAppleMaterials
import com.example.ui.theme.LocalIOS27Theme
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalThemeColors
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.SpaceGroteskTabularFamily
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * CompositionLocal que armazena o `Backdrop` principal da tela (`io.github.kyant0.backdrop.Backdrop`).
 */
val LocalLiquidGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/**
 * CompositionLocal que armazena a `GraphicsLayer` contendo o conteúdo de fundo (SculpturalWaveBackdrop + abas com capas de HQs).
 */
val LocalLiquidGlassBackdropLayer = staticCompositionLocalOf<GraphicsLayer?> { null }

/**
 * Posição global (Root) da origem da `LocalLiquidGlassBackdropLayer` ativa (padrão `Offset.Zero`).
 */
val LocalLiquidGlassBackdropOrigin = compositionLocalOf { Offset.Zero }

/**
 * Camada de iluminação ambiente opcional (mantida por compatibilidade).
 */
val LocalLiquidGlassAmbientBackdropLayer = staticCompositionLocalOf<GraphicsLayer?> { null }

/**
 * Estado de rolagem da lista ativa (`LazyListState`) lido EXCLUSIVAMENTE dentro da fase de Draw
 * para invalidar apenas a renderização na GPU (zero recomposições).
 */
val LocalLiquidGlassScrollState = compositionLocalOf<LazyListState?> { null }

/**
 * Contador opcional de invalidação (usa `compositionLocalOf` para nunca recompor a árvore inteira).
 */
val LocalLiquidGlassScrollTick = compositionLocalOf { 0 }

/**
 * Indica se a lista ativa está em inércia extrema de rolagem rápida (fling).
 * Quando ativo, congela o snapshot raster das camadas decorativas de fundo e desativa
 * temporariamente a refração em tempo real para manter 120 FPS cravados.
 */
val LocalLiquidGlassExtremeFling = compositionLocalOf { false }

/**
 * Guarda de escopo para impedir qualquer chamada aninhada a `GraphicsLayer.record` no mesmo frame,
 * prevenindo crashes nativos de RenderNode no HWUI do Android.
 */
object LiquidGlassBackdropScope {
    private val activeLayers = java.util.IdentityHashMap<GraphicsLayer, Int>()

    fun beginRecording(layer: GraphicsLayer) {
        synchronized(activeLayers) {
            activeLayers[layer] = (activeLayers[layer] ?: 0) + 1
        }
    }

    fun endRecording(layer: GraphicsLayer) {
        synchronized(activeLayers) {
            val next = (activeLayers[layer] ?: 0) - 1
            if (next <= 0) {
                activeLayers.remove(layer)
            } else {
                activeLayers[layer] = next
            }
        }
    }

    fun isRecording(layer: GraphicsLayer): Boolean =
        synchronized(activeLayers) {
            (activeLayers[layer] ?: 0) > 0
        }

    fun isRecordingAny(): Boolean =
        synchronized(activeLayers) {
            activeLayers.isNotEmpty()
        }
}

/**
 * Feedback tátil suave no pointer-down (fase Draw/Composite) para cards e slots secundários.
 * Não altera a área de toque, detector de gestos ou controles centrais (Tab Bar, Sliders, Toggles).
 */
@Composable
fun Modifier.pressScaleFeedback(
    interactionSource: MutableInteractionSource,
    targetScale: Float = 0.97f
): Modifier {
    val motion = com.example.ui.theme.LocalAppMotion.current
    val isPressed by interactionSource.collectIsPressedAsState()
    val animatedScale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isPressed && !motion.reduced) targetScale else 1f,
        animationSpec = motion.spring(dampingRatio = 1.0f, stiffness = 600f),
        label = "pressScaleFeedback"
    )
    return this.graphicsLayer {
        scaleX = animatedScale
        scaleY = animatedScale
    }
}


/**
 * Resolve o `Backdrop` ativo na árvore Compose (`LocalLiquidGlassBackdrop` ou fallback seguro `EmptyBackdrop`).
 */
@Composable
fun rememberCurrentBackdrop(): Backdrop {
    val explicitBackdrop = LocalLiquidGlassBackdrop.current
    return explicitBackdrop ?: emptyBackdrop()
}

/**
 * Cria o pipeline nativo de RenderEffect do Apple Liquid Glass para API 31+ seguindo estritamente:
 * 1. Color Filter (`vibrancy` / `colorControls`)
 * 2. Blur (`createBlurEffect`)
 * 3. Lens (`SdfShader` AGSL com `depthEffect` e `chromaticAberration`)
 */
@RequiresApi(Build.VERSION_CODES.S)
fun createAppleLiquidGlassRenderEffect(
    radiusX: Float,
    radiusY: Float,
    saturation: Float = 1.85f,
    width: Float = 0f,
    height: Float = 0f,
    cornerRadiusPx: Float = 0f,
    enableEdgeRefraction: Boolean = true
): AndroidRenderEffect {
    return SdfShader.createSdfLiquidGlassRenderEffect(
        radiusX = radiusX,
        radiusY = radiusY,
        saturation = saturation,
        width = width,
        height = height,
        cornerRadiusPx = cornerRadiusPx,
        refractionHeightPx = 20f,
        refractionAmountPx = 24f,
        chromaticAberration = 0.55f,
        lightAngleRad = (-Math.PI / 4.0).toFloat(),
        highlightStrength = 0.20f,
        enableEdgeRefraction = enableEdgeRefraction
    )
}

/**
 * Ponte `.realLiquidGlassBackdrop` que delega diretamente ao `.drawBackdrop` da biblioteca CMP Backdrop,
 * mantendo a sequência estrita: `vibrancy()` ⇒ `blur()` ⇒ `lens()`.
 */
@Composable
fun Modifier.realLiquidGlassBackdrop(
    shape: Shape = Capsule(),
    blurRadius: Float = 32f
): Modifier {
    return this.liquidGlass(
        radiusX = blurRadius,
        radiusY = blurRadius,
        shape = shape
    )
}

@Composable
fun Modifier.liquidGlass(
    radiusX: Float = 30f,
    radiusY: Float = 30f,
    shape: Shape = Capsule(),
    elevation: Dp = 0.dp,
    surfaceAlpha: Float? = null,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null
): Modifier {
    val backdrop = rememberCurrentBackdrop()
    val mat = LocalAppleMaterials.current
    val settings = com.example.ui.theme.LocalAppSettings.current
    val isExtremeFling = LocalLiquidGlassExtremeFling.current
    val isLight = mat.scheme.isLight
    val edgeRefraction = mat.edgeRefraction && !settings.reduceTransparency && settings.enableLensRefraction && !isExtremeFling
    val chromaticAberration = !settings.reduceTransparency && settings.enableChromaticAberration && !isExtremeFling
    val refractionMult = settings.glassIntensity.coerceIn(0.45f, 2.5f)
    val baseAlpha = surfaceAlpha ?: if (settings.reduceTransparency) {
        if (isLight) 0.78f else 0.80f
    } else {
        ((if (isLight) 0.22f else 0.28f) * settings.glassOpacity).coerceIn(0.08f, 0.72f)
    }
    val surfaceColor = if (isLight) {
        Color.White.copy(alpha = baseAlpha)
    } else {
        Color(0xFF141418).copy(alpha = baseAlpha)
    }

    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        highlight = {
            adaptiveGlassHighlight(
                isLight = isLight,
                alpha = if (isLight) 0.82f else 0.64f
            )
        },
        shadow = if (elevation > 0.dp) {
            {
                Shadow(
                    radius = elevation,
                    offset = DpOffset(0.dp, (elevation.value * 0.35f).dp),
                    color = Color.Black.copy(alpha = if (isLight) 0.14f else 0.32f)
                )
            }
        } else {
            null
        },
        innerShadow = {
            InnerShadow(
                radius = 5.dp,
                alpha = if (isLight) 0.18f else 0.30f
            )
        },
        effects = {
            appleGlassColorControls(
                isLight = isLight,
                isFrosted = settings.glassVariant == "frosted",
                reduceTransparency = settings.reduceTransparency
            )
            val blurPx = if (settings.reduceTransparency) {
                24f.dp.toPx()
            } else {
                ((radiusX * 0.16f) * settings.glassBlurIntensity).coerceIn(2f, 14f).dp.toPx()
            }
            if (blurPx >= 1f && !blurPx.isNaN()) {
                blur(blurPx)
            }
            if (edgeRefraction && size.isSpecified && size.width > 4f && size.height > 4f) {
                val maxAllowedHeight = min(size.width, size.height) * 0.46f
                val rHeight = ((16f * refractionMult).dp.toPx()).coerceAtMost(maxAllowedHeight)
                val rAmount = (32f * refractionMult).dp.toPx()
                if (rHeight >= 1f && rAmount >= 1f) {
                    lens(
                        refractionHeight = rHeight,
                        refractionAmount = rAmount,
                        depthEffect = true,
                        chromaticAberration = chromaticAberration
                    )
                }
            }
        },
        layerBlock = layerBlock,
        onDrawSurface = {
            drawRect(surfaceColor)
        }
    )
}

@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.liquidGlass(shape = shape, elevation = 6.dp),
        content = content
    )
}

@Composable
fun AppleIslandCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.liquidGlass(shape = shape, elevation = 6.dp),
        content = content
    )
}

@Composable
fun LiquidGlassChip(
    modifier: Modifier = Modifier,
    shape: Shape = Capsule(),
    content: @Composable BoxScope.() -> Unit
) {
    val motion by androidx.compose.runtime.rememberUpdatedState(com.example.ui.theme.LocalAppMotion.current)
    Box(
        modifier = modifier.liquidGlass(shape = shape, elevation = 4.dp),
        content = content
    )
}

/**
 * 2. COMPONENTE DA BARRA DE NAVEGAÇÃO INFERIOR INTERATIVA (`Interactive Glass Bottom Bar` do manual CMP Backdrop):
 * - Contêiner configurado com `.drawBackdrop` e a forma contínua `com.kyant.shapes.Capsule()`.
 * - Animação elástica ao toque ('Press to Scale') via `Animatable(0f)` controlada por `motion.spring(0.5f, 300f, 0.001f)`.
 * - Escala aplicada EXCLUSIVAMENTE dentro do `layerBlock` do `drawBackdrop` para impedir que o fundo mude de escala junto com o botão.
 * - Filtro de legibilidade: `onDrawSurface = { drawRect(Color.White.copy(alpha = 0.5f)) }`.
 */
@Composable
fun Modifier.interactiveGlassBottomBarSurface(
    backdrop: Backdrop = rememberCurrentBackdrop(),
    pressProgress: Float = 0f,
    maxScale: Float = 1.06f
): Modifier {
    val motion by androidx.compose.runtime.rememberUpdatedState(com.example.ui.theme.LocalAppMotion.current)
    val mat = LocalAppleMaterials.current
    val isLight = mat.scheme.isLight
    val edgeRefraction = mat.edgeRefraction

    return this
        .drawBackdrop(
            backdrop = backdrop,
            shape = { Capsule() },
            effects = {
                // ESTRITAMENTE: 1. vibrancy => 2. blur => 3. lens
                vibrancy()
                blur(12f.dp.toPx())
                lens(
                    refractionHeight = 16f.dp.toPx(),
                    refractionAmount = 32f.dp.toPx(),
                    depthEffect = true,
                    chromaticAberration = edgeRefraction
                )
            },
            layerBlock = {
                val scale = lerp(1f, maxScale, pressProgress)
                scaleX = scale
                scaleY = scale
            },
            onDrawSurface = {
                if (isLight) {
                    drawRect(Color.White.copy(alpha = 0.5f))
                } else {
                    drawRect(Color.White.copy(alpha = 0.5f), blendMode = BlendMode.Softlight)
                    drawRect(mat.liquidGlassNavFill.copy(alpha = 0.42f))
                }
                drawOpticalGlassMeniscus(
                    cornerRadiusPx = size.height * 0.5f,
                    isLight = isLight,
                    edgeRefraction = edgeRefraction,
                    cyanDispersionStrength = 0.45f
                )
            }
        )
}

/**
 * 3. BOTÃO DA LUPA AZUL MATIZADO (`Tinted Liquid Button` do manual CMP Backdrop):
 * - Usa `BlendMode.Hue` combinado com o preenchimento translúcido de azul `Color(0xFF0088FF)` no `onDrawSurface`
 *   para fundir o matiz do vidro organicamente ao conteúdo das capas de quadrinhos que passarem atrás.
 * - Escala elástica ('Press to Scale') aplicada EXCLUSIVAMENTE no `layerBlock` via `Animatable(0f)` com `motion.spring(0.5f, 300f, 0.001f)`.
 */
@Composable
fun Modifier.tintedLiquidBlueButton(
    backdrop: Backdrop = rememberCurrentBackdrop(),
    pressProgress: Float = 0f,
    isActive: Boolean = false
): Modifier {
    val settings = com.example.ui.theme.LocalAppSettings.current
    val chromatic = !settings.reduceTransparency && settings.enableChromaticAberration
    return this
        .drawBackdrop(
            backdrop = backdrop,
            shape = { Capsule() },
            effects = {
                // ESTRITAMENTE: 1. vibrancy => 2. blur => 3. lens
                vibrancy()
                blur(8f.dp.toPx())
                if (settings.enableLensRefraction && !settings.reduceTransparency) {
                    lens(
                        refractionHeight = 14f.dp.toPx(),
                        refractionAmount = 28f.dp.toPx(),
                        depthEffect = true,
                        chromaticAberration = chromatic
                    )
                }
            },
            layerBlock = {
                val scale = lerp(1f, 1.12f, pressProgress)
                scaleX = scale
                scaleY = scale
            },
            onDrawSurface = {
                drawRect(Color(0xFF0088FF), blendMode = BlendMode.Hue)
                drawRect(Color(0xFF0088FF).copy(alpha = if (isActive) 0.58f else 0.42f))
                drawOpticalGlassMeniscus(
                    cornerRadiusPx = size.height * 0.5f,
                    isLight = false,
                    edgeRefraction = true,
                    cyanDispersionStrength = 0.52f
                )
            }
        )
}

/**
 * 5. COMPONENTE DO MENU DE REGISTRO DE QUADRINHOS (`Glass Registration Sheet`):
 * - Aplica `.drawBackdrop` / `.liquidGlass` com formato contínuo G2 `com.kyant.shapes.RoundedRectangle(24f.dp)`.
 * - Configura `onDrawSurface` com opacidade mais densa (`drawRect(Color.White.copy(alpha = 0.65f))` no tema claro,
 *   ou a cor correspondente do tema escuro com `alpha = 0.65f`) para garantir contraste perfeito na digitação.
 * - Sem `.background()` opacos nem elevações redundantes.
 */
@Composable
fun Modifier.liquidGlassRegistrationSheet(
    backdrop: Backdrop = rememberCurrentBackdrop(),
    cornerRadiusDp: Float = 24f,
    edgeHighlight: Boolean = true
): Modifier {
    val mat = LocalAppleMaterials.current
    val settings = com.example.ui.theme.LocalAppSettings.current
    val s = mat.scheme
    val isLight = s.isLight
    val sheetShape = remember(cornerRadiusDp) { RoundedRectangle(cornerRadiusDp.dp) }
    val density = LocalDensity.current

    return this
        .drawBackdrop(
            backdrop = backdrop,
            shape = { sheetShape },
            highlight = { if (edgeHighlight) adaptiveGlassHighlight(isLight = isLight) else null },
            effects = {
                appleGlassColorControls(
                    isLight = isLight,
                    isFrosted = settings.glassVariant == "frosted",
                    reduceTransparency = settings.reduceTransparency
                )
                with(density) {
                    val blurPx = 16f.dp.toPx()
                    if (blurPx >= 1f && !blurPx.isNaN()) {
                        blur(blurPx)
                    }
                    if (size.isSpecified && size.width > 4f && size.height > 4f) {
                        val maxAllowedHeight = min(size.width, size.height) * 0.46f
                        val rHeight = 12f.dp.toPx().coerceAtMost(maxAllowedHeight)
                        val rAmount = 22f.dp.toPx()
                        if (rHeight >= 1f && rAmount >= 1f) {
                            lens(
                                refractionHeight = rHeight,
                                refractionAmount = rAmount,
                                depthEffect = true,
                                chromaticAberration = mat.edgeRefraction
                            )
                        }
                    }
                }
            },
            onDrawSurface = {
                if (isLight) {
                    drawRect(Color.White.copy(alpha = 0.58f))
                } else {
                    drawRect(Color(0xFF0E0F14).copy(alpha = 0.52f))
                }
            }
        )
}

/**
 * Camada de substrato de desfoque dinâmico e saturação cromática (Vibrancy ⇒ Blur ⇒ Lens)
 * na árvore de renderização usando `.drawBackdrop`.
 */
@Composable
fun Modifier.liquidGlassBackdropBlurLayer(
    shape: Shape = Capsule(),
    radiusX: Float = 30f,
    radiusY: Float = 30f
): Modifier {
    val backdrop = rememberCurrentBackdrop()
    val mat = LocalAppleMaterials.current
    val edgeRefraction = mat.edgeRefraction
    val density = LocalDensity.current

    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            val bRadius = radiusX.coerceAtLeast(4f)
            if (bRadius >= 1f) {
                blur(bRadius)
            }
            with(density) {
                val rHeight = 16f.dp.toPx()
                val rAmount = 28f.dp.toPx()
                if (rHeight >= 1f && rAmount >= 1f) {
                    lens(
                        refractionHeight = rHeight,
                        refractionAmount = rAmount,
                        depthEffect = true,
                        chromaticAberration = edgeRefraction
                    )
                }
            }
        }
    )
}

/**
 * Desenha o menisco óptico especular de Liquid Glass com bordas suaves e delicadas,
 * simulando refração prismática sutil, relevo 2.5D e iluminação especular Fresnel
 * concentrada próxima ao ponto de toque (`touchOffset`) quando `touchGlowAlpha > 0f`.
 */
fun DrawScope.drawOpticalGlassMeniscus(
    cornerRadiusPx: Float,
    isLight: Boolean,
    edgeRefraction: Boolean = true,
    cyanDispersionStrength: Float = 0.45f,
    leftCausticColor: Color = Color.Transparent,
    touchOffset: Offset = Offset.Zero,
    touchGlowAlpha: Float = 0f
) {
    val w = size.width
    val h = size.height
    if (w <= 2f || h <= 2f) return
    val cr = min(cornerRadiusPx, min(w, h) / 2f)

    val reflexLight = if (isLight) 0.72f else 0.28f
    val reflexDark = if (isLight) 0.85f else 1.45f

    // 1. Reflexo especular vertical suave (nunca estoura em branco forte)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = (0.14f * reflexLight).coerceIn(0f, 0.22f)),
                Color.Transparent,
                Color.Black.copy(alpha = (0.06f * reflexDark).coerceIn(0f, 0.14f)),
                Color.White.copy(alpha = (0.08f * reflexLight).coerceIn(0f, 0.14f))
            )
        ),
        topLeft = Offset.Zero,
        size = Size(w, h),
        cornerRadius = CornerRadius(cr, cr)
    )

    // 2. Cáustica lateral esquerda (para sliders e switches)
    if (leftCausticColor.alpha > 0.01f) {
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    leftCausticColor.copy(alpha = leftCausticColor.alpha * 0.44f),
                    leftCausticColor.copy(alpha = leftCausticColor.alpha * 0.12f),
                    Color.Transparent
                ),
                startX = 0f,
                endX = w * 0.48f
            ),
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(cr, cr)
        )
    }

    // 3. Profundidade de menisco côncavo interno e dispersão cromática suave ciano/azul
    if (edgeRefraction && cyanDispersionStrength > 0.01f) {
        val prismInset = 1.2.dp.toPx()
        val prismW = (w - prismInset * 2f).coerceAtLeast(1f)
        val prismH = (h - prismInset * 2f).coerceAtLeast(1f)
        val prismCr = (cr - prismInset).coerceAtLeast(1f)

        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = (0.24f * reflexLight).coerceIn(0.05f, 0.28f)),
                    Color(0xFF38BDF8).copy(alpha = (cyanDispersionStrength * 0.24f).coerceIn(0f, 0.28f)),
                    Color.Transparent,
                    Color(0xFF34D399).copy(alpha = (cyanDispersionStrength * 0.16f).coerceIn(0f, 0.20f)),
                    Color(0xFF64D2FF).copy(alpha = (cyanDispersionStrength * 0.26f).coerceIn(0f, 0.30f))
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            ),
            topLeft = Offset(prismInset, prismInset),
            size = Size(prismW, prismH),
            cornerRadius = CornerRadius(prismCr, prismCr),
            style = Stroke(width = 1.1.dp.toPx())
        )
    }

    // 4. Borda Especular Fresnel 2.5D diagonal (Top-Left Color.White.copy(alpha = 0.30f) -> Bottom-Right Color.Transparent)
    val outerStroke = 1.2.dp.toPx()
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isLight) 0.30f else 0.24f),
                Color.White.copy(alpha = if (isLight) 0.10f else 0.07f),
                Color.Transparent
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        ),
        topLeft = Offset(outerStroke / 2f, outerStroke / 2f),
        size = Size((w - outerStroke).coerceAtLeast(1f), (h - outerStroke).coerceAtLeast(1f)),
        cornerRadius = CornerRadius(cr, cr),
        style = Stroke(width = outerStroke)
    )

    // 5. Iluminação especular na borda Fresnel próxima ao ponto de toque (touchOffset)
    if (touchGlowAlpha > 0.005f) {
        val highlightRadius = (maxOf(w, h) * 0.55f).coerceAtLeast(36f)
        val clampedCenter = Offset(
            x = touchOffset.x.coerceIn(0f, w),
            y = touchOffset.y.coerceIn(0f, h)
        )
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = (touchGlowAlpha * 2.1f).coerceIn(0f, 0.62f)),
                    Color(0xFF64D2FF).copy(alpha = (touchGlowAlpha * 0.95f).coerceIn(0f, 0.28f)),
                    Color.Transparent
                ),
                center = clampedCenter,
                radius = highlightRadius
            ),
            topLeft = Offset(outerStroke / 2f, outerStroke / 2f),
            size = Size((w - outerStroke).coerceAtLeast(1f), (h - outerStroke).coerceAtLeast(1f)),
            cornerRadius = CornerRadius(cr, cr),
            style = Stroke(width = 1.5.dp.toPx())
        )
    }
}

/**
 * Superfície Liquid Glass para containers com conteúdo interno direto (botões de navegação, pílulas, drawers),
 * usando `.drawBackdrop` com pipeline `vibrancy() => blur() => lens()` e sem `.background()` opacos.
 */
@Composable
fun Modifier.liquidGlassNavSurface(
    shape: Shape = Capsule(),
    elevation: Dp = 0.dp
): Modifier {
    return this.liquidGlass(
        radiusX = 28f,
        radiusY = 28f,
        shape = shape,
        elevation = elevation
    )
}

/**
 * Content Layer Material modifier adaptado ao tema ativo (`LocalAppleMaterials.current`),
 * usando cantos suaves contínuos G2 (`com.kyant.shapes.RoundedRectangle`) e sem elevações redundantes.
 */
@Composable
fun Modifier.contentMaterialSurface(
    shape: Shape = RoundedRectangle(24.dp),
    elevation: Dp = 0.dp
): Modifier {
    val mat = LocalAppleMaterials.current
    val isLight = mat.scheme.isLight
    val baseFill = mat.contentMaterialFill

    return this
        .clip(shape)
        .background(baseFill, shape)
        .background(
            brush = Brush.verticalGradient(
                colors = if (isLight) {
                    listOf(
                        Color.White.copy(alpha = 0.10f),
                        Color.White.copy(alpha = 0.08f)
                    )
                } else {
                    listOf(
                        Color.White.copy(alpha = 0.025f),
                        Color.White.copy(alpha = 0.02f)
                    )
                }
            ),
            shape = shape
        )
        .border(
            width = 0.75.dp,
            brush = Brush.linearGradient(
                colors = if (isLight) {
                    listOf(
                        Color.Black.copy(alpha = 0.08f),
                        Color.Black.copy(alpha = 0.06f),
                        Color.White.copy(alpha = 0.25f)
                    )
                } else {
                    listOf(
                        Color.White.copy(alpha = 0.08f),
                        Color.White.copy(alpha = 0.06f),
                        Color.White.copy(alpha = 0.03f)
                    )
                }
            ),
            shape = shape
        )
}

/**
 * Input Well Material modifier adaptado ao tema ativo (translúcido estilo iOS para integrar a luz de fundo).
 */
@Composable
fun Modifier.inputWellSurface(
    shape: Shape = RoundedCornerShape(16.dp)
): Modifier {
    val mat = LocalAppleMaterials.current
    val isLight = mat.scheme.isLight
    return this
        .clip(shape)
        .background(
            if (isLight) Color.White.copy(alpha = 0.72f)
            else Color.White.copy(alpha = 0.08f),
            shape
        )
        .border(
            width = 0.6.dp,
            brush = Brush.linearGradient(
                colors = if (isLight) {
                    listOf(
                        Color.Black.copy(alpha = 0.12f),
                        Color.Black.copy(alpha = 0.05f)
                    )
                } else {
                    listOf(
                        Color.White.copy(alpha = 0.16f),
                        Color.White.copy(alpha = 0.05f)
                    )
                }
            ),
            shape = shape
        )
}

private val BookSpineGrooveBrush = Brush.horizontalGradient(
    0.00f to Color.White.copy(alpha = 0.42f),
    0.12f to Color.White.copy(alpha = 0.12f),
    0.13f to Color.White.copy(alpha = 0.08f),
    0.37f to Color.Black.copy(alpha = 0.18f),
    0.38f to Color.Black.copy(alpha = 0.48f),
    0.50f to Color.Black.copy(alpha = 0.28f),
    0.51f to Color.White.copy(alpha = 0.34f),
    0.70f to Color.White.copy(alpha = 0.05f),
    1.00f to Color.Transparent
)

private val BookCoverFallbackBackgroundBrush = Brush.linearGradient(
    colors = listOf(Color(0xFF262936), Color(0xFF15171F))
)

private val BookCoverFallbackSpineBrush = Brush.horizontalGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.14f),
        Color.Black.copy(alpha = 0.42f),
        Color.White.copy(alpha = 0.10f)
    )
)

private val BookCoverGlossBrush = Brush.linearGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.10f),
        Color.Transparent,
        Color.Black.copy(alpha = 0.20f)
    ),
    start = Offset(0f, 0f),
    end = Offset(300f, 450f)
)

/**
 * 5. BookCover (Capa Editorial 2:3 com fallback tipográfico #1A1B20 e lombada 3D Apple Books).
 */
@Composable
fun BookCover(
    src: String,
    title: String,
    authors: String = "",
    publisher: String = "",
    year: Int? = null,
    spine3d: Boolean = true,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    onImageRatio: ((Float) -> Unit)? = null,
    overlayContent: @Composable BoxScope.() -> Unit = {}
) {
    if (LocalHomeSkeleton.current != null) { HomeSkeletonBlock(modifier); return }

    val motion by androidx.compose.runtime.rememberUpdatedState(com.example.ui.theme.LocalAppMotion.current)
    val cleanSrc = remember(src, title) {
        val raw = src.trim().replace("http://", "https://")
        if (raw.isEmpty() || raw.contains("covers.openlibrary.org")) {
            com.example.data.CuratedCatalog.findCoverUrlByTitle(title) ?: raw
        } else {
            raw
        }
    }
    val coverCandidates = remember(cleanSrc) { com.example.data.CoverImagePolicy.candidates(cleanSrc) }
    var coverAttempt by remember(cleanSrc) { mutableIntStateOf(0) }
    var retried by remember(cleanSrc) { mutableStateOf(false) }
    var retryPending by remember(cleanSrc) { mutableStateOf(false) }
    val hasFailed = coverAttempt >= coverCandidates.size
    LaunchedEffect(retryPending) {
        if(retryPending) { kotlinx.coroutines.delay(1000);retried=true;coverAttempt=0;retryPending=false }
    }
    var isImageLoaded by remember(cleanSrc) { mutableStateOf(false) }

    Box(
        modifier = modifier
            .shadow(3.dp, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF1A1B20))
            .border(0.5.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
    ) {
        // Fallback editorial cover with authentic hardcover spine & typography (skipped once image covers the surface)
        if (!isImageLoaded || hasFailed || cleanSrc.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BookCoverFallbackBackgroundBrush)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(12.dp)
                        .background(BookCoverFallbackSpineBrush)
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 9.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = (publisher.ifBlank { "EDIÇÃO" }).uppercase(),
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.1.sp,
                        color = Color.White.copy(alpha = 0.48f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = title,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.92f),
                        lineHeight = 13.5.sp,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(16.dp)
                                .height(2.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(Color.White.copy(alpha = 0.32f))
                        )
                        if (authors.isNotBlank()) {
                            Text(
                                text = authors,
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.45f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            if (cleanSrc.isNotEmpty() && !hasFailed && !isImageLoaded) {
                CoverShimmerPlaceholder(modifier = Modifier.fillMaxSize())
            }
        }

        if (cleanSrc.isNotEmpty() && !hasFailed) {
            val context = LocalContext.current
            val diskPolicy = remember(cleanSrc) {
                com.example.data.LibraryDiskCacheRegistry.diskCachePolicyFor(cleanSrc)
            }
            val currentCover = coverCandidates[coverAttempt]
            val imageRequest = remember(currentCover, context, diskPolicy) {
                ImageRequest.Builder(context)
                    .data(currentCover)
                    .size(240, 360)
                    .precision(coil.size.Precision.INEXACT)
                    .crossfade(false)
                    .memoryCacheKey(cleanSrc)
                    .diskCacheKey(cleanSrc)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(diskPolicy)
                    .networkCachePolicy(CachePolicy.ENABLED)
                    .allowHardware(true)
                    .allowRgb565(true)
                    .build()
            }
            AsyncImage(
                model = imageRequest,
                contentDescription = title,
                contentScale = contentScale,
                onSuccess = { result ->
                    isImageLoaded = true
                    val image = result.result.drawable
                    if (image.intrinsicWidth > 0 && image.intrinsicHeight > 0) {
                        onImageRatio?.invoke(image.intrinsicWidth.toFloat() / image.intrinsicHeight)
                    }
                },
                onError = {
                    if(com.example.BuildConfig.DEBUG) android.util.Log.d("CoverLoad",
                        it.result.throwable.javaClass.simpleName + ":" + (it.result.throwable.cause?.javaClass?.simpleName ?: ""))
                    coverAttempt++
                    if(coverAttempt >= coverCandidates.size && !retried) retryPending=true
                },
                modifier = Modifier
                    .fillMaxSize()
            )
        }

        // Authentic Apple Books 3D Hardcover Spine Hinge & Groove (single-pass GPU cached brush)
        if (spine3d) {
            Canvas(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(13.dp)
            ) {
                drawRect(
                    brush = BookSpineGrooveBrush,
                    size = size
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BookCoverGlossBrush)
        )

        overlayContent()
    }
}

/**
 * Shimmer translúcido com gradiente derivado da paleta do tema ativo e saturação suave,
 * exibido enquanto as capas de alta resolução são baixadas pela rede.
 */
@Composable
private fun CoverShimmerPlaceholder(
    modifier: Modifier = Modifier
) {
    val motion by androidx.compose.runtime.rememberUpdatedState(com.example.ui.theme.LocalAppMotion.current)
    val themeColors = com.example.ui.theme.LocalIOS27Theme.current
    val phase = remember { androidx.compose.runtime.mutableFloatStateOf(-1f) }
    val startedAt = remember { android.os.SystemClock.uptimeMillis() }
    val animateShimmer = !motion.reduced && !LocalLiquidGlassExtremeFling.current
    LaunchedEffect(animateShimmer) {
        if (!animateShimmer) {
            phase.floatValue = .15f
            return@LaunchedEffect
        }
        while (android.os.SystemClock.uptimeMillis() - startedAt < 6000L) {
            androidx.compose.runtime.withFrameNanos {
                val elapsed = android.os.SystemClock.uptimeMillis() - startedAt
                phase.floatValue = -1f + (elapsed % 1350L) / 1350f * 3f
            }
        }
        phase.floatValue = .15f
    }

    // Cores derivadas do tema com saturação suavizada (blend translúcido com branco editorial)
    val softPrimaryTint = remember(themeColors.accent) {
        androidx.compose.ui.graphics.lerp(themeColors.accent, Color.White, 0.42f).copy(alpha = 0.16f)
    }
    val softSecondaryTint = remember(themeColors.accentSecondary) {
        androidx.compose.ui.graphics.lerp(themeColors.accentSecondary, Color.White, 0.50f).copy(alpha = 0.24f)
    }
    val ambientBaseTint = remember(themeColors.accent) {
        themeColors.accent.copy(alpha = 0.05f)
    }

    Canvas(modifier = modifier) {
        val w = size.width.coerceAtLeast(1f)
        val h = size.height.coerceAtLeast(1f)
        val bandWidth = w * 0.85f
        val startX = phase.floatValue * w

        // Camada base translúcida com saturação suave do tema
        drawRect(color = ambientBaseTint)

        // Feixe diagonal translúcido derivado da paleta do tema
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    softPrimaryTint,
                    softSecondaryTint,
                    softPrimaryTint,
                    Color.Transparent
                ),
                start = Offset(startX - bandWidth, h * 0.15f),
                end = Offset(startX + bandWidth, h * 0.85f)
            )
        )
    }
}

/**
 * UserAvatar (Supports custom Base64/URL photo or 6 Apple cromáticas spheres).
 */
@Composable
fun UserAvatar(
    profile: ReaderProfile,
    sizeDp: Int = 40,
    modifier: Modifier = Modifier
) {
    if (LocalHomeSkeleton.current != null) { HomeSkeletonBlock(modifier.size(sizeDp.dp).clip(CircleShape)); return }

    val themeColors = LocalIOS27Theme.current
    val initial = (profile.name.trim().firstOrNull()?.uppercaseChar() ?: 'F').toString()

    val trimmedAvatar = remember(profile.avatarUrl) { profile.avatarUrl.trim() }
    var decodedBitmap by remember(trimmedAvatar) {
        mutableStateOf(ProfileBitmapMemoryCache.getCached(trimmedAvatar))
    }
    LaunchedEffect(trimmedAvatar) {
        if (decodedBitmap == null && trimmedAvatar.startsWith("data:image")) {
            decodedBitmap = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                ProfileBitmapMemoryCache.decodeAndCache(trimmedAvatar)
            }
        }
    }

    val preset = AppleAvatarPreset.fromId(profile.avatarPreset)
    val startColor = if (preset == AppleAvatarPreset.THEME) themeColors.accent else preset.startColor
    val endColor = if (preset == AppleAvatarPreset.THEME) themeColors.accentSecondary else preset.endColor
    val avgLuminance = (
        (0.2126f * startColor.red + 0.7152f * startColor.green + 0.0722f * startColor.blue) +
            (0.2126f * endColor.red + 0.7152f * endColor.green + 0.0722f * endColor.blue)
        ) * 0.5f
    val isLightBadge = avgLuminance > 0.55f
    val letterColor = if (isLightBadge) {
        androidx.compose.ui.graphics.lerp(Color(0xFF0A0A0E), endColor, 0.22f)
    } else {
        androidx.compose.ui.graphics.lerp(Color.White, startColor, 0.14f)
    }
    val borderColor = Color.Black.copy(alpha = 0.85f)

    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .shadow(6.dp, CircleShape)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(startColor, endColor)
                )
            )
            .border(1.5.dp, borderColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        val avatarBmp = decodedBitmap
        if (avatarBmp != null) {
            Image(
                bitmap = avatarBmp,
                contentDescription = profile.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (profile.avatarUrl.startsWith("http")) {
            AsyncImage(
                model = profile.avatarUrl,
                contentDescription = profile.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initial,
                fontSize = (sizeDp * 0.42f).sp,
                fontWeight = FontWeight.Bold,
                color = letterColor
            )
        }
    }
}

/**
 * 5.1 AppleToggle (Integrado com `DampedDragAnimation` e `InteractiveHighlight` do AndroidLiquidGlass-kmp):
 * - Quando clica na parte vazia da trilha: desliza suavemente com amortecimento elástico.
 * - Quando clica ou arrasta o botão (thumb): expande na lente de Liquid Glass refrativa com deformação
 *   elástica anisotrópica (`dampedDrag.scaleX`, `dampedDrag.scaleY`) e brilho especular interativo (`InteractiveHighlight`).
 */
@Composable
fun AppleToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit = {},
    onChange: (Boolean) -> Unit = onCheckedChange,
    modifier: Modifier = Modifier,
    activeColor: Color = LocalIOS27Theme.current.accent,
    size: String = "md",
    forceLensPreview: Boolean = false
) {
    val backdrop = LocalLiquidGlassBackdrop.current ?: rememberLayerBackdrop()
    com.kyant.backdrop.catalog.components.LiquidToggle(
        selected = { checked },
        onSelect = { v ->
            onChange(v)
        },
        backdrop = backdrop,
        modifier = modifier,
    )
}

@Composable
fun AppleToggleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val backdrop = LocalLiquidGlassBackdrop.current ?: rememberLayerBackdrop()
    val themeColors = LocalIOS27Theme.current
    com.kyant.backdrop.catalog.components.LiquidToggle(
        selected = { checked },
        onSelect = onCheckedChange,
        backdrop = backdrop,
        accentColor = themeColors.accent,
        modifier = modifier
    )
}

@Composable
fun AppleLiquidGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    visibilityThreshold: Float = 0.005f
) {
    val backdrop = LocalLiquidGlassBackdrop.current ?: rememberLayerBackdrop()
    val themeColors = LocalIOS27Theme.current
    com.kyant.backdrop.catalog.components.LiquidSlider(
        value = { value },
        onValueChange = onValueChange,
        valueRange = valueRange,
        visibilityThreshold = visibilityThreshold,
        backdrop = backdrop,
        accentColor = themeColors.accent,
        modifier = modifier
    )
}

/**
 * 4. CONTROLE DE PROGRESSO EM VIDRO (GlassSlider com Lente Multi-Camada do AndroidLiquidGlass-kmp).
 */
@Composable
fun GlassSlider(
    backdrop: Backdrop = LocalLiquidGlassBackdrop.current ?: rememberLayerBackdrop(),
    modifier: Modifier = Modifier,
    value: Float = 0.5f,
    onValueChange: (Float) -> Unit = {},
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    activeTrackColor: Color = LocalThemeColors.current.accent
) {
    com.kyant.backdrop.catalog.components.LiquidSlider(
        value = { value },
        onValueChange = onValueChange,
        valueRange = valueRange,
        visibilityThreshold = (valueRange.endInclusive - valueRange.start) * 0.005f,
        backdrop = backdrop,
        modifier = modifier,
        accentColor = activeTrackColor
    )
}

/**
 * 5.2 AppleSlider (Delegado diretamente para o LiquidSlider oficial do AndroidLiquidGlass-kmp).
 */
@Composable
fun AppleSlider(
    value: Float,
    onValueChange: (Float) -> Unit = {},
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..100f,
    activeTrackColor: Color = LocalThemeColors.current.accent,
    min: Float = valueRange.start,
    max: Float = valueRange.endInclusive,
    step: Float = 1f,
    ticks: List<Float> = emptyList(),
    onChange: ((Float) -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    accentColor: Color = activeTrackColor,
    forceLensPreview: Boolean = false,
    lightSurface: Boolean = false,
    backdrop: Backdrop? = null,
    valueProvider: (() -> Float)? = null,
    commitOnRelease: Boolean = false,
    enabled: Boolean = true,
    controlModifier: Modifier = Modifier
) {
    val baseRange = if (min != 0f || max != 100f) min..max else valueRange
    val safeEnd = maxOf(baseRange.endInclusive, baseRange.start + 1f)
    val safeRange = baseRange.start..safeEnd
    val safeValue = value.coerceIn(safeRange)
    val threshold = 0.001f
    val actualAccent = if (accentColor != Color(0xFF0088FF)) accentColor else activeTrackColor
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnChange by rememberUpdatedState(onChange)
    val callback: (Float) -> Unit = remember(safeRange) {
        { v: Float ->
            val clamped = v.coerceIn(safeRange)
            currentOnValueChange(clamped)
            currentOnChange?.invoke(clamped)
        }
    }
    val effectiveBackdrop = backdrop ?: LocalLiquidGlassBackdrop.current ?: rememberLayerBackdrop()
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        leadingIcon?.invoke()
        com.kyant.backdrop.catalog.components.LiquidSlider(
            value = valueProvider ?: { safeValue },
            onValueChange = callback,
            valueRange = safeRange,
            visibilityThreshold = threshold,
            backdrop = effectiveBackdrop,
            modifier = Modifier.weight(1f),
            accentColor = actualAccent,
            commitOnRelease = commitOnRelease,
            valueStep = step.takeIf { commitOnRelease },
            enabled = enabled, controlModifier = controlModifier
        )
        trailingIcon?.invoke()
    }
}

/**
 * 5.3 AppleStepper (SwiftUI.Stepper com Auto-Repeat & Transient Glass Lens).
 */
@Composable
fun AppleStepper(
    value: Int,
    min: Int = 0,
    max: Int = 9999,
    step: Int = 1,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val mat = LocalAppleMaterials.current
    val decInteraction = remember { MutableInteractionSource() }
    val incInteraction = remember { MutableInteractionSource() }
    val decPressed by decInteraction.collectIsPressedAsState()
    val incPressed by incInteraction.collectIsPressedAsState()

    val currentValue by rememberUpdatedState(value)
    val currentOnChange by rememberUpdatedState(onChange)
    var decRepeated by remember { mutableStateOf(false) }
    var incRepeated by remember { mutableStateOf(false) }
    val canDec = value > min
    val canInc = value < max

    Row(
        modifier = modifier
            .height(48.dp)
            .drawBehind {
                val inset = 4.dp.toPx()
                val height = 32.dp.toPx()
                drawRoundRect(
                    color = if (mat.scheme.isLight) Color(120, 120, 128, 36) else Color(120, 120, 128, 61),
                    topLeft = Offset(inset, (size.height - height) / 2f),
                    size = androidx.compose.ui.geometry.Size(size.width - inset * 2f, height),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx())
                )
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(48.dp)
                .semantics { contentDescription = "Diminuir" }
                .fillMaxHeight()
                .repeatOnHold(
                    onPress = { decRepeated = false },
                    onRepeat = {
                        if (currentValue > min) {
                            decRepeated = true
                            currentOnChange((currentValue - step).coerceIn(min, max))
                            true
                        } else false
                    }
                )
                .scale(if (decPressed) 0.97f else 1f)
                .clip(RoundedCornerShape(999.dp))
                .then(
                    if (decPressed) {
                        Modifier.drawWithContent {
                            drawContent()
                            drawOpticalGlassMeniscus(
                                cornerRadiusPx = size.height / 2f,
                                isLight = mat.scheme.isLight,
                                edgeRefraction = true,
                                cyanDispersionStrength = 0.45f
                            )
                        }
                    } else Modifier
                )
                .clickable(
                    interactionSource = decInteraction,
                    indication = null,
                    enabled = canDec
                ) {
                    if (!decRepeated) currentOnChange((currentValue - step).coerceIn(min, max))
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "−",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = mat.scheme.textPrimary.copy(alpha = if (canDec) 1f else 0.3f)
            )
        }

        Box(
            modifier = Modifier
                .width(1.dp)
                .height(16.dp)
                .alpha(if (decPressed || incPressed) 0f else 1f)
                .background(
                    if (mat.scheme.isLight) Color.Black.copy(alpha = 0.14f)
                    else Color.White.copy(alpha = 0.18f)
                )
        )

        Box(
            modifier = Modifier
                .width(48.dp)
                .semantics { contentDescription = "Aumentar" }
                .fillMaxHeight()
                .repeatOnHold(
                    onPress = { incRepeated = false },
                    onRepeat = {
                        if (currentValue < max) {
                            incRepeated = true
                            currentOnChange((currentValue + step).coerceIn(min, max))
                            true
                        } else false
                    }
                )
                .scale(if (incPressed) 0.97f else 1f)
                .clip(RoundedCornerShape(999.dp))
                .then(
                    if (incPressed) {
                        Modifier.drawWithContent {
                            drawContent()
                            drawOpticalGlassMeniscus(
                                cornerRadiusPx = size.height / 2f,
                                isLight = mat.scheme.isLight,
                                edgeRefraction = true,
                                cyanDispersionStrength = 0.45f
                            )
                        }
                    } else Modifier
                )
                .clickable(
                    interactionSource = incInteraction,
                    indication = null,
                    enabled = canInc
                ) {
                    if (!incRepeated) currentOnChange((currentValue + step).coerceIn(min, max))
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "+",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = mat.scheme.textPrimary.copy(alpha = if (canInc) 1f else 0.3f)
            )
        }
    }
}

data class SegmentOption<T>(
    val value: T,
    val label: String,
    val icon: ImageVector? = null
)

internal object SegmentedControlGeometry {
    const val TRACK_HEIGHT_DP = 40f
    const val INDICATOR_REST_HEIGHT_DP = 36f
    const val MIN_TOUCH_HEIGHT_DP = 48f
    // Concentric iOS HIG inset: (TRACK_HEIGHT_DP - INDICATOR_REST_HEIGHT_DP) / 2 == 2.dp on all 4 sides
    const val TRACK_INSET_DP = (TRACK_HEIGHT_DP - INDICATOR_REST_HEIGHT_DP) / 2f // 2.dp
    const val TRACK_PRESS_EXPAND_DP = 2f
    const val OPTICAL_HORIZONTAL_SPACE_DP = 12f
    const val OPTICAL_VERTICAL_SPACE_DP = 8f
    const val LUPA_PRESS_EXPAND_WIDTH_DP = 24f // +12.dp per side -> 9.dp net overhang outside track
    const val LUPA_PRESS_EXPAND_HEIGHT_DP = 20f // 36.dp + 20.dp = 56.dp (+10.dp per side -> 7.dp net overhang)
    const val PRESSED_SCALE_TARGET =
        (INDICATOR_REST_HEIGHT_DP + LUPA_PRESS_EXPAND_HEIGHT_DP) / INDICATOR_REST_HEIGHT_DP // 56f / 36f

    fun fingerValue(x: Float, width: Float, inset: Float, count: Int, rtl: Boolean): Float {
        if (count <= 1 || width <= 2 * inset) return 0f
        // The pointer is measured in track coordinates even when the parent scrolls this control.
        val fromStart = if (rtl) width - x else x
        val cellWidth = (width - 2 * inset) / count
        return ((fromStart - inset) / cellWidth - .5f).coerceIn(0f, count - 1f)
    }

    fun isConcentricAtRest(): Boolean {
        val trackRadiusDp = TRACK_HEIGHT_DP / 2f
        val indicatorRadiusDp = INDICATOR_REST_HEIGHT_DP / 2f
        val verticalInsetDp = (TRACK_HEIGHT_DP - INDICATOR_REST_HEIGHT_DP) / 2f
        val horizontalInsetDp = TRACK_INSET_DP
        return verticalInsetDp == horizontalInsetDp &&
            (trackRadiusDp - indicatorRadiusDp) == horizontalInsetDp
    }

    fun computeTrackScaleX(trackWidthPx: Float, expandPx: Float, pressProgress: Float): Float {
        if (!trackWidthPx.isFinite() || trackWidthPx <= 0f) return 1f
        val p = pressProgress.fastCoerceIn(0f, 1f)
        return lerp(1f, 1f + expandPx / trackWidthPx.coerceAtLeast(1f), p)
    }

    fun computeTrackScaleY(trackHeightPx: Float, expandPx: Float, pressProgress: Float): Float {
        if (!trackHeightPx.isFinite() || trackHeightPx <= 0f) return 1f
        val p = pressProgress.fastCoerceIn(0f, 1f)
        return lerp(1f, 1f + expandPx / trackHeightPx.coerceAtLeast(1f), p)
    }

    fun computeLupaScaleX(
        indicatorWidthPx: Float,
        expandWidthPx: Float,
        dampedScaleX: Float,
        velocity: Float = 0f
    ): Float {
        if (!indicatorWidthPx.isFinite() || indicatorWidthPx <= 0f) return 1f
        val springFractionX = ((dampedScaleX - 1f) / (PRESSED_SCALE_TARGET - 1f)).coerceAtLeast(0f)
        val baseScaleX = 1f + (expandWidthPx / indicatorWidthPx.coerceAtLeast(1f)) * springFractionX
        val velocityDeform = ((velocity / 10f) * 0.75f).fastCoerceIn(-0.2f, 0.2f)
        return baseScaleX / (1f - velocityDeform)
    }

    fun computeLupaScaleY(
        indicatorHeightPx: Float,
        expandHeightPx: Float,
        dampedScaleY: Float,
        velocity: Float = 0f
    ): Float {
        if (!indicatorHeightPx.isFinite() || indicatorHeightPx <= 0f) return 1f
        val springFractionY = ((dampedScaleY - 1f) / (PRESSED_SCALE_TARGET - 1f)).coerceAtLeast(0f)
        val baseScaleY = 1f + (expandHeightPx / indicatorHeightPx.coerceAtLeast(1f)) * springFractionY
        val velocityDeform = ((velocity / 10f) * 0.25f).fastCoerceIn(-0.2f, 0.2f)
        return baseScaleY * (1f - velocityDeform)
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun LiquidGlassSegmentedControl(
    tabs: List<String>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    tabIcons: List<ImageVector?>? = null,
    scrollableLabels: Boolean = false,
    forceLensPreview: Boolean = false,
    optionIdentity: List<Any?> = tabs
) {
    if (tabs.isEmpty()) return
    val palette = LocalIOS27Theme.current
    val settings = com.example.ui.theme.LocalAppSettings.current
    val isLight = !LocalIsDarkTheme.current
    val trackColor = if (isLight) Color(0xFFEAEAEF) else Color(0xFF2B2B30)
    val glass = !settings.reduceTransparency
    val selectionColor = if (isLight) Color.Black else Color.White
    val selected = selectedIndex.coerceIn(tabs.indices)
    val latestSelection by rememberUpdatedState(selected)
    val latestOnSelect by rememberUpdatedState(onTabSelected)
    val reduced = com.example.ui.theme.rememberReducedMotion()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val geometry = SegmentedControlGeometry
    val inset = geometry.TRACK_INSET_DP.dp
    val sideSpace = geometry.OPTICAL_HORIZONTAL_SPACE_DP.dp
    val verticalSpace = geometry.OPTICAL_VERTICAL_SPACE_DP.dp
    val touchHeight = geometry.MIN_TOUCH_HEIGHT_DP.dp
    val touchToTrack = (geometry.MIN_TOUCH_HEIGHT_DP - geometry.TRACK_HEIGHT_DP).dp / 2
    val indicator = remember(scope, optionIdentity) {
        com.kyant.backdrop.catalog.utils.DampedDragAnimation(
            animationScope = scope,
            initialValue = selected.toFloat(),
            valueRange = 0f..tabs.lastIndex.toFloat(),
            visibilityThreshold = .001f,
            initialScale = 1f,
            pressedScale = geometry.PRESSED_SCALE_TARGET,
            onDragStarted = {},
            onDragStopped = {},
            onDrag = { _, _ -> },
            reduceMotion = reduced,
            directTracking = true
        )
    }
    var pointerValue by remember { mutableIntStateOf(-1) }
    var holding by remember { mutableStateOf(false) }
    var gestureVersion by remember { mutableIntStateOf(0) }
    val windowFocused = androidx.compose.ui.platform.LocalWindowInfo.current.isWindowFocused
    val staticFeedback = reduced() || !glass
    val currentIndicator by rememberUpdatedState(indicator)
    val currentOptions by rememberUpdatedState(optionIdentity)
    val currentRtl by rememberUpdatedState(rtl)
    val currentScrollable by rememberUpdatedState(scrollableLabels)
    val currentStatic by rememberUpdatedState(staticFeedback)
    androidx.activity.compose.BackHandler(enabled = holding) {
        gestureVersion++
        holding = false
    }
    LaunchedEffect(indicator, selected, gestureVersion) {
        if (pointerValue >= 0) {
            pointerValue = -1
            indicator.release()
        }
        if (indicator.targetValue != selected.toFloat()) {
            if (staticFeedback) indicator.prepareSnap(selected.toFloat())
            else indicator.animateToValue(selected.toFloat())
        }
    }
    val gesture = if (tabs.size < 2 || !windowFocused) Modifier else Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val dragIndicator = currentIndicator
            val options = currentOptions
            val directionIsRtl = currentRtl
            val originalSelection = latestSelection
            val version = gestureVersion
            val canScroll = currentScrollable
            val still = currentStatic
            fun invalidated() = currentOptions != options || currentRtl != directionIsRtl ||
                currentStatic != still || latestSelection != originalSelection || gestureVersion != version
            fun follow(x: Float, animate: Boolean = false) {
                val value = geometry.fingerValue(x, size.width.toFloat(), inset.toPx(), options.size, directionIsRtl)
                pointerValue = value.roundToInt()
                if (!still) {
                    if (animate) dragIndicator.animateToValue(value)
                    else dragIndicator.updateValue(value)
                }
            }
            var committed = false
            var x = down.position.x
            try {
                if (!canScroll) {
                    if (!still) dragIndicator.press()
                }
                // A quick swipe can still scroll. Once the hold is claimed, consume movement and up.
                val claim = withTimeoutOrNull(180L) {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val finger = event.changes.firstOrNull { it.id == down.id }
                        if (finger == null || finger.isConsumed ||
                            event.changes.any { it.id != down.id && it.pressed }) return@withTimeoutOrNull false
                        if (!finger.pressed) {
                            // A controlled selection can change before this press reaches the hold threshold.
                            if (invalidated()) finger.consume()
                            return@withTimeoutOrNull false
                        }
                        val movement = finger.position - down.position
                        x = finger.position.x
                        if (movement.getDistance() > viewConfiguration.touchSlop) {
                            val horizontal = !canScroll && kotlin.math.abs(movement.x) > kotlin.math.abs(movement.y)
                            if (horizontal) finger.consume()
                            return@withTimeoutOrNull horizontal
                        }
                    }
                    @Suppress("UNREACHABLE_CODE")
                    false
                }
                if (claim == false) return@awaitEachGesture
                var acceptsSelection = !invalidated()
                holding = acceptsSelection
                if (acceptsSelection) {
                    if (canScroll && !still) dragIndicator.press()
                    follow(x, animate = claim == null)
                }
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val finger = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (finger.isConsumed || event.changes.any { it.id != down.id && it.pressed }) break
                    acceptsSelection = acceptsSelection && !invalidated()
                    if (acceptsSelection && finger.position.x != x) {
                        x = finger.position.x
                        follow(x)
                    }
                    finger.consume()
                    if (!finger.pressed) {
                        if (acceptsSelection) {
                            val next = pointerValue
                            if (!still) dragIndicator.animateToValue(next.toFloat())
                            if (next != latestSelection) latestOnSelect(next)
                            committed = true
                        }
                        break
                    }
                }
            } finally {
                if (!still) {
                    if (!committed && (!canScroll || pointerValue >= 0) &&
                        dragIndicator.targetValue != latestSelection.toFloat()
                    ) {
                        dragIndicator.animateToValue(latestSelection.toFloat())
                    }
                    dragIndicator.release()
                }
                pointerValue = -1
                holding = false
            }
        }
    }

    Box(modifier.fillMaxWidth().selectableGroup().padding(horizontal = sideSpace, vertical = verticalSpace)) {
        val pressProgress = {
            if (staticFeedback) 0f else if (forceLensPreview && pointerValue < 0) 1f
            else indicator.pressProgress
        }
        // Export the track material alone. The pressed lens must never sample the labels.
        val trackMaterial = if (glass) rememberLayerBackdrop() else null
        val track = if (glass) Modifier.drawBackdrop(
            exportedBackdrop = trackMaterial,
            backdrop = backdrop,
            shape = { ContinuousCapsule },
            effects = { vibrancy(); blur(5.dp.toPx()) },
            layerBlock = if (staticFeedback) null else ({
                val press = pressProgress()
                val expansion = geometry.TRACK_PRESS_EXPAND_DP.dp.toPx()
                scaleX = geometry.computeTrackScaleX(size.width, expansion, press)
                scaleY = geometry.computeTrackScaleY(size.height, expansion, press)
            }),
            onDrawSurface = { drawRect(trackColor.copy(alpha = lerp(.45f, .24f, pressProgress()))) }
        ) else Modifier.background(trackColor, ContinuousCapsule)

        val lensBackdrop = if (trackMaterial != null) rememberCombinedBackdrop(backdrop, trackMaterial) else null
        Box(Modifier.fillMaxWidth().then(gesture)) {
            Box(Modifier.matchParentSize().padding(vertical = touchToTrack).then(track))
            Box(Modifier.matchParentSize().padding(horizontal = inset, vertical = touchToTrack + inset)) {
                val shape = ContinuousCapsule
                val thumb = if (lensBackdrop != null) Modifier.drawBackdrop(
                    backdrop = lensBackdrop,
                    shape = { shape },
                    effects = {
                        val press = pressProgress()
                        if (settings.enableLensRefraction && settings.edgeRefraction) lens(
                            lerp(5.dp.toPx(), 12.dp.toPx(), press) * settings.glassIntensity,
                            lerp(8.dp.toPx(), 20.dp.toPx(), press) * settings.glassIntensity,
                            depthEffect = true,
                            chromaticAberration = settings.enableChromaticAberration
                        )
                    },
                    highlight = { adaptiveGlassHighlight(isLight = isLight, alpha = lerp(.35f, 1f, pressProgress())) },
                    layerBlock = if (staticFeedback) null else ({
                        val index = indicator.value.coerceIn(0f, tabs.lastIndex.toFloat())
                        val preview = forceLensPreview && pointerValue < 0
                        val dampedX = if (preview) geometry.PRESSED_SCALE_TARGET else indicator.scaleX
                        val dampedY = if (preview) geometry.PRESSED_SCALE_TARGET else indicator.scaleY
                        val nearestEnd = minOf(index, tabs.lastIndex - index) * size.width
                        val allowedX = 1f + 2 * (nearestEnd + (sideSpace + inset).toPx()) / size.width.coerceAtLeast(1f)
                        val allowedY = 1f + 2 * (verticalSpace + touchToTrack + inset).toPx() / size.height.coerceAtLeast(1f)
                        scaleX = geometry.computeLupaScaleX(size.width, geometry.LUPA_PRESS_EXPAND_WIDTH_DP.dp.toPx(),
                            dampedX, indicator.velocity).coerceAtMost(allowedX)
                        scaleY = geometry.computeLupaScaleY(size.height, geometry.LUPA_PRESS_EXPAND_HEIGHT_DP.dp.toPx(),
                            dampedY, indicator.velocity).coerceAtMost(allowedY)
                    }),
                    onDrawSurface = {
                        drawRect(selectionColor.copy(alpha = lerp(.14f, .08f, pressProgress())))
                    }
                ) else Modifier.drawBehind {
                    drawRoundRect(selectionColor.copy(alpha = if (pointerValue >= 0) .23f else .14f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2f))
                }
                Box(Modifier.fillMaxHeight().fillMaxWidth(1f / tabs.size).graphicsLayer {
                    val index = if (staticFeedback) pointerValue.takeIf { it >= 0 }?.toFloat() ?: selected.toFloat()
                        else indicator.value.coerceIn(0f, tabs.lastIndex.toFloat())
                    translationX = index * size.width * if (rtl) -1f else 1f
                }.then(thumb))
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = inset), verticalAlignment = Alignment.CenterVertically) {
                tabs.forEachIndexed { index, label ->
                    val reveal = if (scrollableLabels) remember { BringIntoViewRequester() } else null
                    if (reveal != null && selected == index) LaunchedEffect(reveal) {
                        androidx.compose.runtime.withFrameNanos { }
                        reveal.bringIntoView()
                    }
                    Row(
                        Modifier.weight(1f).heightIn(min = touchHeight)
                            .then(if (reveal == null) Modifier else Modifier.bringIntoViewRequester(reveal)
                                .onFocusChanged { if (it.isFocused) scope.launch { reveal.bringIntoView() } })
                            .selectable(
                                selected = index == selected,
                                role = androidx.compose.ui.semantics.Role.Tab,
                                onClick = { if (index != latestSelection) latestOnSelect(index) }
                            )
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                    ) {
                        if (density.fontScale <= 1.2f && tabs.size < 4) {
                            tabIcons?.getOrNull(index)?.let {
                                Icon(it, null, tint = palette.textPrimary, modifier = Modifier.size(14.dp))
                            }
                        }
                        BasicText(
                            label,
                            style = TextStyle(
                                color = palette.textPrimary,
                                fontSize = if (tabs.size > 3) 12.sp else 13.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            ),
                            maxLines = if (scrollableLabels) 1 else Int.MAX_VALUE,
                            softWrap = !scrollableLabels,
                            overflow = TextOverflow.Clip
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AppleSegmentedPicker(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    icons: List<ImageVector?>? = null,
    backdrop: Backdrop? = null,
    forceLensPreview: Boolean = false
) {
    val effectiveBackdrop = backdrop ?: rememberCurrentBackdrop()
    LiquidGlassSegmentedControl(
        tabs = options,
        selectedIndex = selectedIndex,
        onTabSelected = onSelect,
        backdrop = effectiveBackdrop,
        modifier = modifier,
        tabIcons = icons,
        forceLensPreview = forceLensPreview
    )
}

@Composable
fun <T> AppleSegmentedPicker(
    options: List<SegmentOption<T>>,
    value: T,
    onChange: (T) -> Unit,
    modifier: Modifier = Modifier,
    forceLensPreview: Boolean = false,
    backdrop: Backdrop? = null
) {
    val labels = remember(options) { options.map { it.label } }
    val icons = remember(options) { options.map { it.icon } }
    val selectedIndex = remember(options, value) {
        options.indexOfFirst { it.value == value }.coerceAtLeast(0)
    }
    val effectiveBackdrop = backdrop ?: rememberCurrentBackdrop()
    LiquidGlassSegmentedControl(
        tabs = labels,
        selectedIndex = selectedIndex,
        onTabSelected = { idx ->
            options.getOrNull(idx)?.let { onChange(it.value) }
        },
        modifier = modifier,
        tabIcons = icons,
        backdrop = effectiveBackdrop,
        forceLensPreview = forceLensPreview,
        optionIdentity = options
    )
}

/**
 * 5.4b LiquidGlassModeSwitcher padronizado sobre o motor LiquidGlassSegmentedControl.
 */
@Composable
fun LiquidGlassModeSwitcher(
    isLightMode: Boolean,
    onSelectMode: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    AppleSegmentedPicker(
        options = listOf("Claro", "Escuro"),
        selectedIndex = if (isLightMode) 0 else 1,
        onSelect = { idx -> onSelectMode(idx == 0) },
        modifier = modifier.width(220.dp)
    )
}

internal fun higDestructiveRed(isLight: Boolean): Color =
    if (isLight) Color(0xFFFF3B30) else Color(0xFFFF453A)

/**
 * Modelo de item para o Menu Flutuante de Liquid Glass (iOS 26 / SwiftUI Menu).
 */
@androidx.compose.runtime.Stable
class LiquidGlassMenuItemData(
    val label: String,
    val icon: ImageVector? = null,
    val selected: Boolean = false,
    val showDividerBelow: Boolean = false,
    val destructive: Boolean = false,
    val onClick: () -> Unit
)

@androidx.compose.runtime.Stable
class LiquidGlassMenuRequest(
    val id: String,
    val anchorBounds: IntRect,
    val triggerLabel: String = "",
    val triggerIcon: ImageVector? = Icons.Default.UnfoldMore,
    val items: List<LiquidGlassMenuItemData>,
    val onDismiss: () -> Unit,
    val selectionMenu: Boolean = true,
    val minimumSurfaceAlpha: Float = 0f,
    val restoreTriggerFocus: (() -> Unit)? = null,
    val readingColumnSupport: Boolean = false
)

@androidx.compose.runtime.Stable
class LiquidGlassMenuHostState {
    var currentRequest by mutableStateOf<LiquidGlassMenuRequest?>(null)
        private set
    var morphingMenuId by mutableStateOf<String?>(null)
        internal set
    var activeMenuProgress by mutableFloatStateOf(0f)
        internal set

    fun isMenuVisibleOrMorphing(id: String): Boolean {
        return currentRequest?.id == id || morphingMenuId == id
    }

    // A held trigger owns the pointer stream even after the menu is drawn above it.
    internal var onTriggerDrag: ((Offset, Boolean) -> Unit)? = null
    internal var menuProgressProvider: (() -> Float)? = null

    fun progressForMenu(id: String): Float {
        return if (isMenuVisibleOrMorphing(id)) menuProgressProvider?.invoke() ?: activeMenuProgress else 0f
    }

    fun showMenu(request: LiquidGlassMenuRequest) {
        if (request.items.isEmpty()) {
            if (currentRequest?.id == request.id) dismissMenu(request.id) else request.onDismiss()
            return
        }
        if (currentRequest?.id != request.id) onTriggerDrag = null
        morphingMenuId = request.id
        currentRequest = request
    }

    fun updateTriggerLabel(id: String, newLabel: String) {
        val current = currentRequest
        if (current != null && current.id == id && current.triggerLabel != newLabel) {
            currentRequest = LiquidGlassMenuRequest(
                id = current.id,
                anchorBounds = current.anchorBounds,
                triggerLabel = newLabel,
                triggerIcon = current.triggerIcon,
                items = current.items,
                onDismiss = current.onDismiss,
                selectionMenu = current.selectionMenu,
                minimumSurfaceAlpha = current.minimumSurfaceAlpha,
                restoreTriggerFocus = current.restoreTriggerFocus,
                readingColumnSupport = current.readingColumnSupport
            )
        }
    }

    fun updateAnchorBounds(id: String, bounds: IntRect) {
        val current = currentRequest
        if (current != null && current.id == id && current.anchorBounds != bounds) {
            currentRequest = LiquidGlassMenuRequest(
                id = current.id,
                anchorBounds = bounds,
                triggerLabel = current.triggerLabel,
                triggerIcon = current.triggerIcon,
                items = current.items,
                onDismiss = current.onDismiss,
                selectionMenu = current.selectionMenu,
                minimumSurfaceAlpha = current.minimumSurfaceAlpha,
                restoreTriggerFocus = current.restoreTriggerFocus,
                readingColumnSupport = current.readingColumnSupport
            )
        }
    }

    fun dismissMenu(id: String? = null, restoreFocus: Boolean = true) {
        val current = currentRequest
        if (current != null && (id == null || current.id == id)) {
            onTriggerDrag = null
            currentRequest = null
            current.onDismiss()
            if (restoreFocus && currentRequest == null) current.restoreTriggerFocus?.invoke()
        }
    }
}

/** A long press starts on the trigger. Forward that same pointer to the menu until release. */
internal fun Modifier.trackMenuPress(host: LiquidGlassMenuHostState?, id: String?, onPosition: (Offset) -> Unit = {}): Modifier {
    if (host == null || id == null) return this
    return pointerInput(host, id) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            onPosition(down.position)
            var dragged = false
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val finger = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (event.changes.any { it.id != down.id && it.pressed }) break
                    onPosition(finger.position)
                    val request = host.currentRequest
                    if (request != null && request.id == id) {
                        if ((finger.position - down.position).getDistance() > viewConfiguration.touchSlop) dragged = true
                        if (dragged) {
                            val bounds = request.anchorBounds
                            host.onTriggerDrag?.invoke(Offset(bounds.left.toFloat(), bounds.top.toFloat()) + finger.position, !finger.pressed)
                        }
                    }
                } while (finger.pressed)
            } finally {
                if (host.currentRequest?.id == id) host.onTriggerDrag?.invoke(Offset.Unspecified, false)
            }
        }
    }
}

val LocalLiquidGlassMenuHost = staticCompositionLocalOf<LiquidGlassMenuHostState?> { null }

/** Root overlay; measures menu rows once and animates an interruptible render layer. */
@Composable
fun LiquidGlassMenuOverlayHost(state: LiquidGlassMenuHostState, backdrop: Backdrop, modifier: Modifier = Modifier) {
    var origin by remember { mutableStateOf(Offset.Unspecified) }
    Box(modifier.fillMaxSize().safeDrawingPadding()) {
        Box(Modifier.matchParentSize().onGloballyPositioned { origin = it.positionInRoot() }) {
            if (origin.isSpecified) RetainedGlassMenu(state, backdrop, Modifier.fillMaxSize(), origin)
        }
    }
}

/**
 * 5.4 AppleMenuPicker (Pop-up Menu Picker com efeito gelatinoso iOS 26 Liquid Glass real sobre o conteúdo da tela).
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun <T> AppleMenuPicker(
    options: List<SegmentOption<T>>,
    value: T,
    onChange: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val motion by androidx.compose.runtime.rememberUpdatedState(com.example.ui.theme.LocalAppMotion.current)
    val mat = LocalAppleMaterials.current
    val s = mat.scheme
    val isLight = s.isLight
    val settings = com.example.ui.theme.LocalAppSettings.current
    val density = LocalDensity.current
    val backdrop = rememberCurrentBackdrop()
    val externalMenuHost = LocalLiquidGlassMenuHost.current
    val localFallbackHost = remember { LiquidGlassMenuHostState() }
    val menuHost = externalMenuHost ?: localFallbackHost
    val menuId = remember { "apple_menu_${System.nanoTime()}" }
    val triggerFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val windowInfo = androidx.compose.ui.platform.LocalWindowInfo.current
    var restoreFocus by remember { mutableStateOf(false) }
    LaunchedEffect(restoreFocus) {
        if (restoreFocus) {
            snapshotFlow { windowInfo.isWindowFocused && menuHost.currentRequest == null }.first { it }
            triggerFocus.requestFocus()
            restoreFocus = false
        }
    }

    var open by remember { mutableStateOf(false) }
    var anchorBounds by remember { mutableStateOf(IntRect.Zero) }
    var popupAnchorBounds by remember { mutableStateOf(IntRect.Zero) }
    val currentOpt = options.firstOrNull { it.value == value } ?: options.firstOrNull() ?: return
    val currentOnChange by rememberUpdatedState(onChange)

    // GLASS_PRESS_FEEDBACK_V2: one touch handler for both click and press.
    // PICKER_PRESS_LIGHT_V6: observe finger position without consuming clicks.
    var pickerLightOrigin by remember { mutableStateOf(Offset.Zero) }
    val pickerInteractions = remember { MutableInteractionSource() }
    val pickerPressed by pickerInteractions.collectIsPressedAsState()
    val pickerPressProgress by animateFloatAsState(
        targetValue = if (pickerPressed && !motion.reduced) 1f else 0f,
        animationSpec = motion.spring(dampingRatio = 0.62f, stiffness = 420f),
        label = "pickerGlassPress"
    )
    // Progresso contínuo (0f..1f) da gota do menu para cross-morph suave sem nunca piscar ou sumir o botão
    val hostProgress = { menuHost.progressForMenu(menuId) }
    fun triggerMorphAlpha() = (1f - hostProgress() / 0.20f).coerceIn(0f, 1f)
    fun triggerMorphScale() = lerp(1f, 0.94f, (hostProgress() / 0.45f).coerceIn(0f, 1f))

    val menuItems = remember(options, value) {
        options.map { opt ->
            LiquidGlassMenuItemData(
                label = opt.label,
                icon = opt.icon,
                selected = opt.value == value,
                onClick = {
                    currentOnChange(opt.value)
                    open = false
                }
            )
        }
    }

    LaunchedEffect(open, anchorBounds, popupAnchorBounds, menuItems, currentOpt.label, externalMenuHost) {
        val effectiveBounds = if (externalMenuHost == null) {
            popupAnchorBounds.takeIf { it.width > 0 && it.height > 0 } ?: anchorBounds
        } else {
            anchorBounds
        }
        if (open && effectiveBounds.width > 0 && effectiveBounds.height > 0 &&
            (menuHost.currentRequest?.id != menuId || menuHost.currentRequest?.items !== menuItems)
        ) {
            menuHost.showMenu(
                LiquidGlassMenuRequest(
                    id = menuId,
                    anchorBounds = effectiveBounds,
                    triggerLabel = currentOpt.label,
                    triggerIcon = Icons.Default.UnfoldMore,
                    items = menuItems,
                    onDismiss = { open = false },
                    restoreTriggerFocus = { restoreFocus = true }
                )
            )
        } else if (!open && menuHost.currentRequest?.id == menuId) {
            menuHost.dismissMenu(menuId)
        }
    }

    androidx.compose.runtime.DisposableEffect(menuId, menuHost) {
        onDispose {
            menuHost.dismissMenu(menuId, restoreFocus = false)
        }
    }

    val effectiveBlurDp = if (settings.reduceTransparency) 20.dp else (4.5f * settings.glassBlurIntensity).coerceIn(2f, 14f).dp
    val refractionMult = if (!settings.reduceTransparency && settings.enableLensRefraction) settings.glassIntensity.coerceIn(0.7f, 2.2f) else 0f
    val chromaticAberration = !settings.reduceTransparency && settings.enableChromaticAberration
    val glassAlpha = ((if (isLight) 0.24f else 0.28f) * settings.glassOpacity).coerceIn(0.10f, 0.65f)
    val baseSurfaceColor = if (isLight) Color.White.copy(alpha = glassAlpha) else Color(0xFF16161C).copy(alpha = glassAlpha)
    val activeAccent = if (isLight && s.accentColor == Color.White) s.textPrimary else s.accentColor

    var triggerCoords by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    fun computeAnchorBounds(): IntRect {
        val coords = triggerCoords
        if (coords != null && coords.isAttached) {
            val pos = coords.positionInRoot()
            val sz = coords.size
            return IntRect(
                left = pos.x.roundToInt(),
                top = pos.y.roundToInt(),
                right = (pos.x + sz.width).roundToInt(),
                bottom = (pos.y + sz.height).roundToInt()
            )
        }
        return anchorBounds
    }

    fun computeWindowAnchorBounds(): IntRect {
        val coords = triggerCoords
        if (coords != null && coords.isAttached) {
            val pos = coords.positionInWindow()
            val sz = coords.size
            return IntRect(
                left = pos.x.roundToInt(),
                top = pos.y.roundToInt(),
                right = (pos.x + sz.width).roundToInt(),
                bottom = (pos.y + sz.height).roundToInt()
            )
        }
        return popupAnchorBounds
    }

    fun showPickerMenu() {
        val bounds = if (externalMenuHost == null) computeWindowAnchorBounds() else computeAnchorBounds()
        if (bounds.width <= 0 || bounds.height <= 0) return
        if (externalMenuHost == null) popupAnchorBounds = bounds else anchorBounds = bounds
        open = true
        menuHost.showMenu(LiquidGlassMenuRequest(
            id = menuId, anchorBounds = bounds, triggerLabel = currentOpt.label, items = menuItems,
            onDismiss = { open = false }, restoreTriggerFocus = { restoreFocus = true }
        ))
    }

    Box(
        modifier = modifier.onGloballyPositioned { coords ->
            triggerCoords = coords
            if (open && coords.isAttached) {
                val newBounds = computeAnchorBounds()
                if (anchorBounds != newBounds) {
                    anchorBounds = newBounds
                    externalMenuHost?.updateAnchorBounds(menuId, newBounds)
                }
            }
        }
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .then(if (open) Modifier.clearAndSetSemantics {} else Modifier)
                .trackMenuPress(menuHost, menuId) { pickerLightOrigin = it }
                .focusRequester(triggerFocus)
                .combinedClickable(
                    interactionSource = pickerInteractions,
                    indication = null,
                    role = androidx.compose.ui.semantics.Role.Button,
                    onLongClickLabel = "Mostrar opções",
                    onLongClick = ::showPickerMenu,
                    onClick = { if (open) menuHost.dismissMenu(menuId) else showPickerMenu() }
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.matchParentSize()
                .graphicsLayer { alpha = triggerMorphAlpha() }
                .then(if (settings.reduceTransparency) Modifier.background(LocalIOS27Theme.current.bgSecondary, ContinuousCapsule) else Modifier.drawBackdrop(
                    backdrop = backdrop,
                    shape = { ContinuousCapsule },
                    highlight = {
                        adaptiveGlassHighlight(
                            isLight = isLight,
                            alpha = (if (isLight) 0.80f else 0.64f) * triggerMorphAlpha()
                        )
                    },
                    shadow = {
                        Shadow(
                            radius = 8.dp,
                            offset = DpOffset(0.dp, 3.dp),
                            color = Color.Black.copy(alpha = (if (isLight) 0.12f else 0.28f) * triggerMorphAlpha())
                        )
                    },
                    innerShadow = {
                        InnerShadow(
                            radius = 5.dp,
                            alpha = lerp(if (isLight) 0.18f else 0.30f, 0.38f, pickerPressProgress) * triggerMorphAlpha()
                        )
                    },
                    effects = {
                        appleGlassColorControls(
                            isLight = isLight,
                            isFrosted = settings.glassVariant == "frosted",
                            reduceTransparency = settings.reduceTransparency
                        )
                        val blurPx = effectiveBlurDp.toPx()
                        if (blurPx >= 1f && !blurPx.isNaN()) {
                            blur(blurPx)
                        }
                        if (refractionMult > 0f && size.isSpecified && size.width > 4f && size.height > 4f) {
                            val boost = 1f + 0.30f * pickerPressProgress
                            val maxAllowedHeight = min(size.width, size.height) * 0.46f
                            lens(
                                refractionHeight = ((14f * refractionMult * boost).dp.toPx()).coerceAtMost(maxAllowedHeight),
                                refractionAmount = (28f * refractionMult * boost).dp.toPx(),
                                depthEffect = true,
                                chromaticAberration = chromaticAberration
                            )
                        }
                    },
                    layerBlock = {
                        if (size.isSpecified && size.width > 0f && size.height > 0f) {
                            val width = size.width
                            val height = size.height
                            val progress = pickerPressProgress
                            val scale = if (motion.reduced) 1f else lerp(1f, 1f + 5f.dp.toPx() / height, progress) * triggerMorphScale()

                            val maxOffset = size.minDimension
                            val initialDerivative = 0.055f
                            val offset = if (!motion.reduced && progress > 0f) pickerLightOrigin - Offset(width / 2f, height / 2f) else Offset.Zero
                            translationX = maxOffset * tanh(initialDerivative * offset.x / maxOffset)
                            translationY = maxOffset * tanh(initialDerivative * offset.y / maxOffset)

                            val maxDragScale = if (motion.reduced) 0f else 6f.dp.toPx() / height
                            val offsetAngle = atan2(offset.y, offset.x)
                            scaleX =
                                scale +
                                    maxDragScale * abs(cos(offsetAngle) * offset.x / size.maxDimension) *
                                    (width / height).fastCoerceAtMost(1f)
                            scaleY =
                                scale +
                                    maxDragScale * abs(sin(offsetAngle) * offset.y / size.maxDimension) *
                                    (height / width).fastCoerceAtMost(1f)
                        }
                    },
                    onDrawSurface = {
                        drawRect(baseSurfaceColor)
                    }
                ))
            )
            Row(
                Modifier.graphicsLayer { alpha = triggerMorphAlpha() }.padding(horizontal = 13.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = currentOpt.label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (open) activeAccent else s.textPrimary,
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.Default.UnfoldMore,
                    contentDescription = null,
                    tint = (if (open) activeAccent else s.textPrimary).copy(alpha = 0.85f),
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        // Self-hosted RetainedGlassMenu overlay inside a full-window transparent Popup when no ancestor host exists.
        if (externalMenuHost == null && (open || localFallbackHost.currentRequest != null || localFallbackHost.morphingMenuId != null)) {
            val fullWindowProvider = remember {
                object : PopupPositionProvider {
                    override fun calculatePosition(
                        anchorBounds: IntRect,
                        windowSize: IntSize,
                        layoutDirection: LayoutDirection,
                        popupContentSize: IntSize
                    ): IntOffset {
                        if (popupAnchorBounds != anchorBounds) {
                            popupAnchorBounds = anchorBounds
                            localFallbackHost.updateAnchorBounds(menuId, anchorBounds)
                        }
                        return IntOffset.Zero
                    }
                }
            }
            val fallbackBackdrop = rememberCanvasBackdrop {
                val wash = if (isLight) Color.White.copy(alpha = 0.14f) else Color(0xFF1E1E26).copy(alpha = 0.24f)
                drawRect(wash)
                drawRect(
                    Brush.verticalGradient(
                        listOf(
                            s.accentColor.copy(alpha = if (isLight) 0.05f else 0.08f),
                            Color.Transparent
                        )
                    )
                )
            }
            Popup(
                popupPositionProvider = fullWindowProvider,
                onDismissRequest = {
                    open = false
                    localFallbackHost.dismissMenu(menuId)
                },
                properties = PopupProperties(focusable = true, clippingEnabled = false)
            ) {
                Box(Modifier.fillMaxSize()) {
                    LiquidGlassMenuOverlayHost(
                        state = localFallbackHost,
                        backdrop = fallbackBackdrop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

/**
 * 5.5 AppleTextField (SwiftUI.TextField).
 */
@Composable
fun AppleTextField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector? = null,
    useContentMaterial: Boolean = false,
    modifier: Modifier = Modifier,
    usePlaceholderAsLabel: Boolean = false,
    capsuleSearch: Boolean = false,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 6,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailingContent: (@Composable () -> Unit)? = null,
    label: String? = null,
    fieldModifier: Modifier = Modifier
) {
    val mat = LocalAppleMaterials.current
    val theme = LocalIOS27Theme.current
    val opaque = com.example.ui.theme.LocalAppSettings.current.reduceTransparency
    var focused by remember { mutableStateOf(false) }
    val shape = if (capsuleSearch) com.kyant.shapes.ContinuousCapsule else RoundedCornerShape(12.dp)
    val contentAlpha = if (enabled) 1f else 0.55f

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (capsuleSearch) Modifier.background(
                    if (opaque) theme.bgSecondary else theme.textPrimary.copy(alpha = .09f),
                    shape
                )
                else if (useContentMaterial) Modifier.contentMaterialSurface(shape = shape, elevation = 4.dp)
                else Modifier.inputWellSurface(shape = shape)
            )
            .then(
                if (focused && enabled) Modifier.border(2.dp, mat.scheme.accentColor, shape)
                else Modifier
            )
            .heightIn(min = 48.dp)
            .padding(start = 14.dp, end = 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val fieldIcon = if (capsuleSearch) LucideIcons.Search else leadingIcon
        if (fieldIcon != null) {
            Icon(
                imageVector = fieldIcon,
                contentDescription = null,
                tint = (if (focused && enabled) mat.scheme.accentColor else mat.scheme.textSecondary).copy(alpha = contentAlpha),
                modifier = Modifier.size(16.dp)
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .then(if (label != null) Modifier.semantics(mergeDescendants = true) {} else Modifier)
                .then(if (label != null) Modifier.padding(top = 6.dp) else Modifier),
            verticalArrangement = Arrangement.Center
        ) {
            if (label != null) {
                Text(
                    text = label,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = (if (focused && enabled) mat.scheme.accentColor else mat.scheme.textSecondary).copy(alpha = contentAlpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        modifier = if (usePlaceholderAsLabel || label != null) Modifier.clearAndSetSemantics {} else Modifier,
                        fontSize = 13.sp,
                        color = (if (capsuleSearch) mat.scheme.textSecondary else mat.scheme.textTertiary).copy(alpha = contentAlpha),
                        maxLines = if (singleLine) 1 else maxLines,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onChange,
                    enabled = enabled,
                    singleLine = singleLine,
                    minLines = if (singleLine) 1 else minLines,
                    maxLines = if (singleLine) 1 else maxLines,
                    visualTransformation = visualTransformation,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    textStyle = TextStyle(
                        fontFamily = if (capsuleSearch) androidx.compose.ui.text.font.FontFamily.SansSerif else PlusJakartaSansFamily,
                        fontSize = if (capsuleSearch) 15.sp else 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = mat.scheme.textPrimary.copy(alpha = contentAlpha)
                    ),
                    cursorBrush = SolidColor(mat.scheme.accentColor),
                    modifier = fieldModifier
                        .fillMaxWidth()
                        .padding(top = if (label != null) 2.dp else 10.dp, bottom = 10.dp)
                        .onFocusChanged { focused = it.isFocused }
                        .then(if (usePlaceholderAsLabel || capsuleSearch) Modifier.semantics { contentDescription = placeholder } else Modifier)
                )
            }
        }

        if (trailingContent != null) {
            trailingContent()
        } else if (enabled && value.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = androidx.compose.ui.semantics.Role.Button) { onChange("") }
                    .padding(end = 12.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Limpar",
                    tint = mat.scheme.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * StarRating (Supports 2xs, xs, sm, md, lg, readOnly, half-star precision, AND continuous horizontal drag selection!).
 */
@Composable
fun StarRating(
    rating: Float = 0f,
    onChange: ((Float) -> Unit)? = null,
    readOnly: Boolean = false,
    size: String = "md",
    starColor: Color = Color(0xFFFFD60A),
    allowHalf: Boolean = true,
    modifier: Modifier = Modifier
) {
    val mat = LocalAppleMaterials.current
    val iconDp = when (size) {
        "2xs" -> 9.5.dp
        "xs" -> 11.5.dp
        "sm" -> 14.dp
        "lg" -> 28.dp
        else -> 16.dp
    }
    val spacingDp = when (size) {
        "2xs" -> 1.dp
        "xs" -> 1.5.dp
        "lg" -> 5.dp
        else -> 2.dp
    }

    var rowWidthPx by remember { mutableFloatStateOf(1f) }
    val currentRating by rememberUpdatedState(rating)
    val currentOnChange by rememberUpdatedState(onChange)

    fun computeRatingFromX(xPx: Float): Float {
        val ratio = (xPx / rowWidthPx).coerceIn(0f, 1f)
        if (ratio < 0.05f) return 0f
        val raw = ratio * 5f
        return if (allowHalf) {
            ((raw * 2f).roundToInt() / 2f).coerceIn(0.5f, 5f)
        } else {
            kotlin.math.ceil(raw.toDouble()).toFloat().coerceIn(1f, 5f)
        }
    }

    Row(
        modifier = modifier
            .onSizeChanged { rowWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .then(
                if (!readOnly && onChange != null) {
                    Modifier
                        .heightIn(min = 48.dp)
                        .semantics {
                            progressBarRangeInfo = androidx.compose.ui.semantics.ProgressBarRangeInfo(rating, 0f..5f, if (allowHalf) 9 else 4)
                            stateDescription = "$rating de 5 estrelas"
                            setProgress { requested ->
                                val next = if (allowHalf) (requested * 2f).roundToInt() / 2f else requested.roundToInt().toFloat()
                                currentOnChange?.invoke(next.coerceIn(0f, 5f))
                                true
                            }
                        }
                        .pointerInput(allowHalf) {
                            var startRating = 0f
                            var tapRating = 0f
                            var dragged = false
                            inspectDragGestures(
                                onDragStart = { down ->
                                    startRating = currentRating
                                    tapRating = computeRatingFromX(down.position.x)
                                    dragged = false
                                },
                                onDragEnd = {
                                    if (!dragged) currentOnChange?.invoke(
                                        if (abs(tapRating - startRating) < 0.01f) 0f else tapRating
                                    )
                                },
                                onDragCancel = { if (dragged) currentOnChange?.invoke(startRating) }
                            ) { change, _ ->
                                dragged = true
                                currentOnChange?.invoke(computeRatingFromX(change.position.x))
                            }
                        }
                } else Modifier
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacingDp)
    ) {
        for (idx in 1..5) {
            val fullVal = idx.toFloat()
            val halfVal = idx - 0.5f
            val icon = when {
                rating >= fullVal -> Icons.Default.Star
                rating >= halfVal -> Icons.Default.StarHalf
                else -> Icons.Outlined.StarOutline
            }
            val filled = rating >= halfVal

            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (filled) starColor else if (mat.scheme.isLight) Color(0xFF6E6E73).copy(alpha = 0.55f) else Color.White.copy(alpha = 0.35f),
                modifier = Modifier.size(iconDp)
            )
        }
    }
}

/**
 * SettingsSquircleIcon (30dp x 30dp rounded-10dp squircle with iOS 27 Theme-Tinted style).
 */
@Composable
fun SettingsSquircleIcon(
    colors: List<Color> = emptyList(),
    content: @Composable () -> Unit
) {
    val themeColors = LocalIOS27Theme.current
    val isDark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(10.dp)
    // O quadradinho segue a base neutra do tema do app (modo escuro/claro), enquanto apenas o ícone segue a cor de destaque (accent)
    val bgColor = if (isDark) {
        if (themeColors.isAllBlack) Color(0xFF1E1E22) else themeColors.bgTertiary.copy(alpha = 0.72f)
    } else {
        if (themeColors.isAllWhite) Color(0xFFE8E8EE) else themeColors.bgTertiary.copy(alpha = 0.85f)
    }
    val borderColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)

    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(shape)
            .background(bgColor)
            .border(0.5.dp, borderColor, shape),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/**
 * 6. IOS27LiquidGlassController (Compacto e adaptável ao tema selecionado, como na referência do iOS 27).
 */
@Composable
fun IOS27LiquidGlassController(glassLevel: Int, onChangeGlassLevel: (Int) -> Unit, edgeRefraction: Boolean, glassVariant: String) {
    GlassLevelPreview(glassLevel, onChangeGlassLevel, edgeRefraction)
}

/**
 * Sculptural Wave Wallpaper + SwiftUI `.backgroundExtensionEffect()` backdrop.
 */
@Composable
fun SculpturalWaveBackdrop(
    featuredCoverUrl: String?,
    backgroundExtensionEnabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val mat = LocalAppleMaterials.current
    val s = mat.scheme
    val hasActiveReadingCover = backgroundExtensionEnabled && !featuredCoverUrl.isNullOrBlank()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(s.baseBg)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(s.baseBg)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(s.gradLinearStart, s.gradLinearMid, s.gradLinearEnd),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height)
                    )
                )
                if (hasActiveReadingCover) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(s.gradTopRight, Color.Transparent),
                            center = Offset(size.width * 0.82f, size.height * 0.14f),
                            radius = size.width * 0.85f
                        ),
                        center = Offset(size.width * 0.82f, size.height * 0.14f),
                        radius = size.width * 0.85f
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(s.gradBottomLeft, Color.Transparent),
                            center = Offset(size.width * 0.15f, size.height * 0.82f),
                            radius = size.width * 0.85f
                        ),
                        center = Offset(size.width * 0.15f, size.height * 0.82f),
                        radius = size.width * 0.85f
                    )

                    val sx = size.width / 600f
                    val sy = size.height / 900f
                    val pathA = Path().apply {
                        moveTo(-80f * sx, 180f * sy)
                        cubicTo(180f * sx, 290f * sy, 340f * sx, 40f * sy, 680f * sx, 220f * sy)
                        lineTo(680f * sx, 950f * sy)
                        lineTo(-80f * sx, 950f * sy)
                        close()
                    }
                    drawPath(pathA, color = s.ribbonA.copy(alpha = s.ribbonA.alpha * 0.45f))

                    val pathB = Path().apply {
                        moveTo(-80f * sx, 520f * sy)
                        cubicTo(220f * sx, 380f * sy, 410f * sx, 690f * sy, 680f * sx, 470f * sy)
                        lineTo(680f * sx, 950f * sy)
                        lineTo(-80f * sx, 950f * sy)
                        close()
                    }
                    drawPath(pathB, color = s.ribbonB.copy(alpha = s.ribbonB.alpha * 0.45f))
                }
            }

            if (hasActiveReadingCover && featuredCoverUrl != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                        .alpha(0.32f)
                ) {
                    val context = LocalContext.current
                    val ambientScaffoldReq = remember(featuredCoverUrl, context) {
                        val clean = featuredCoverUrl.replace("http://", "https://")
                        val diskPolicy = com.example.data.LibraryDiskCacheRegistry.diskCachePolicyFor(clean)
                        ImageRequest.Builder(context)
                            .data(clean)
                            .size(28, 42)
                            .precision(coil.size.Precision.INEXACT)
                            .crossfade(false)
                            .allowHardware(true)
                            .allowRgb565(true)
                            .memoryCacheKey(clean + "_scaffold_amb")
                            .diskCacheKey(clean + "_scaffold_amb")
                            .memoryCachePolicy(CachePolicy.ENABLED)
                            .diskCachePolicy(diskPolicy)
                            .build()
                    }
                    AsyncImage(
                        model = ambientScaffoldReq,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .blur(16.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(s.baseBg.copy(alpha = 0.24f), s.baseBg)
                                )
                            )
                    )
                }
            }
        }

        content()
    }
}

/**
 * Apple HIG Activity Rings & Circular Gauge (`activity-rings` + `gauges`).
 * Suporta 2 ou 3 anéis concêntricos no estilo Apple Fitness (Movimento →, Exercício ↠, Constância ↑).
 */
@Composable
fun AppleActivityRingsGauge(
    outerProgress: Float,
    innerProgress: Float,
    centerLabel: String,
    sizeDp: Dp = 68.dp,
    modifier: Modifier = Modifier,
    outerColor: Color = LocalIOS27Theme.current.accent,
    innerColor: Color = LocalIOS27Theme.current.accentSecondary,
    thirdProgress: Float? = null,
    thirdColor: Color = LocalIOS27Theme.current.accentSecondary,
    showCenterLabel: Boolean = true
) {
    if (LocalHomeSkeleton.current != null) { HomeSkeletonBlock(modifier.size(sizeDp).clip(CircleShape)); return }

    val motion by androidx.compose.runtime.rememberUpdatedState(com.example.ui.theme.LocalAppMotion.current)
    val s = LocalAppleMaterials.current.scheme
    val isDark = LocalIsDarkTheme.current
    val animOuter by animateFloatAsState(
        targetValue = outerProgress.coerceIn(0f, 1.5f),
        animationSpec = motion.spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessLow),
        label = "outerRing"
    )
    val animInner by animateFloatAsState(
        targetValue = innerProgress.coerceIn(0f, 1.5f),
        animationSpec = motion.spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessLow),
        label = "innerRing"
    )
    val animThird by animateFloatAsState(
        targetValue = (thirdProgress ?: 0f).coerceIn(0f, 1.5f),
        animationSpec = motion.spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessLow),
        label = "thirdRing"
    )

    Box(
        modifier = modifier.size(sizeDp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val hasThree = thirdProgress != null
            val minDim = this.size.minDimension
            val strokeWidth = when {
                hasThree -> (minDim * 0.135f).coerceIn(3.dp.toPx(), 20.dp.toPx())
                else -> (minDim * 0.15f).coerceIn(4.dp.toPx(), 18.dp.toPx())
            }
            val gap = (strokeWidth * 0.11f).coerceAtLeast(1.2.dp.toPx())
            val trackAlpha = if (isDark) 0.22f else 0.16f

            fun drawFitnessRing(
                ringIndex: Int,
                progress: Float,
                baseColor: Color
            ) {
                val inset = strokeWidth / 2f + 1.dp.toPx() + ringIndex * (strokeWidth + gap)
                val diameter = (minDim - inset * 2f).coerceAtLeast(4f)
                val topLeft = Offset(inset, inset)
                val arcSize = Size(diameter, diameter)

                // Trilho translúcido colorido na cor do respectivo anel (1, 2 ou 3), sem contorno preto
                drawArc(
                    color = baseColor.copy(alpha = trackAlpha),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // Arco de progresso uniforme da mesma cor do anel (sem bolinha de outra cor na ponta)
                val clamped = progress.coerceIn(0f, 1f)
                if (clamped > 0.005f) {
                    val effectiveSweep = (clamped * 360f).coerceAtLeast(6f)
                    drawArc(
                        color = baseColor,
                        startAngle = -90f,
                        sweepAngle = effectiveSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
            }

            drawFitnessRing(0, animOuter, outerColor)
            drawFitnessRing(1, animInner, innerColor)
            if (hasThree) {
                drawFitnessRing(2, animThird, thirdColor)
            }
        }

        if (showCenterLabel && centerLabel.isNotBlank()) {
            Text(
                text = centerLabel,
                fontSize = if (thirdProgress != null) 11.sp else 11.5.sp,
                fontFamily = SpaceGroteskTabularFamily,
                fontWeight = FontWeight.Bold,
                color = s.textPrimary
            )
        }
    }
}

/**
 * Apple HIG Capsule Button (`LiquidButton.kt` com `InteractiveHighlight` e física elástica ao toque).
 */
@Composable
fun AppleCapsuleButton(
    label: String,
    prominent: Boolean = false,
    leadingIcon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppleMaterials.current.scheme
    com.kyant.backdrop.catalog.components.LiquidButton(
        onClick = onClick,
        backdrop = rememberCurrentBackdrop(),
        modifier = modifier,
        surfaceColor = if (prominent) s.accentBg else Color.Unspecified
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (prominent) s.accentText else s.textPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = label,
            fontSize = 15.sp,
            fontWeight = if (prominent) FontWeight.Bold else FontWeight.SemiBold,
            color = if (prominent) s.accentText else s.textPrimary,
            maxLines = 1
        )
    }
}

/**
 * Container de diálogo Apple Liquid Glass (`DialogContent` do Kyant0/AndroidLiquidGlass):
 * - Cantos contínuos G2 (`ContinuousRoundedRectangle(cornerRadius)`)
 * - Pipeline `appleGlassColorControls` -> `blur(Clamp)` -> `lens` + `Highlight.Plain`
 * - Material Regular legível para texto de alerta (`0.78f`–`0.80f`, ou `0.96f` em `reduceTransparency`).
 */
@Composable
fun LiquidGlassDialogContent(
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 32.dp,
    surface: Color = Color.Unspecified,
    content: @Composable ColumnScope.() -> Unit
) {
    val theme = LocalIOS27Theme.current
    val settings = com.example.ui.theme.LocalAppSettings.current
    val motion = com.example.ui.theme.LocalAppMotion.current
    val isLight = !LocalIsDarkTheme.current
    val dialogShape = remember(cornerRadius) { ContinuousRoundedRectangle(cornerRadius) }
    val surfaceColor = when {
        surface != Color.Unspecified -> surface.copy(
            alpha = if (settings.reduceTransparency) 1f else if (isLight) 0.78f else 0.80f
        )
        settings.reduceTransparency -> theme.bgSecondary.copy(alpha = 0.96f)
        isLight -> Color.White.copy(alpha = 0.78f)
        else -> Color(0xFF18181E).copy(alpha = 0.80f)
    }

    Column(
        modifier = modifier
            .then(
                if (settings.reduceTransparency) {
                    Modifier
                        .clip(dialogShape)
                        .background(surfaceColor, dialogShape)
                } else {
                    Modifier.drawBackdrop(
                        backdrop = backdrop,
                        shape = { dialogShape },
                        highlight = {
                            com.kyant.backdrop.highlight.Highlight(
                                width = 0.75.dp,
                                alpha = if (isLight) 0.55f else 0.42f,
                                style = com.kyant.backdrop.highlight.HighlightStyle.Plain(
                                    color = if (isLight) Color.Black.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.36f),
                                    blendMode = if (isLight) BlendMode.SrcOver else BlendMode.Plus
                                )
                            )
                        },
                        shadow = {
                            Shadow(
                                radius = 28.dp,
                                offset = DpOffset(0.dp, 12.dp),
                                color = Color.Black.copy(alpha = if (isLight) 0.18f else 0.40f)
                            )
                        },
                        innerShadow = {
                            InnerShadow(
                                radius = 6.dp,
                                alpha = if (isLight) 0.12f else 0.22f
                            )
                        },
                        effects = {
                            appleGlassColorControls(
                                isLight = isLight,
                                isFrosted = settings.glassVariant == "frosted",
                                reduceTransparency = settings.reduceTransparency
                            )
                            val blurPx = (14f * settings.glassBlurIntensity).coerceIn(8f, 24f).dp.toPx()
                            if (blurPx >= 1f && !blurPx.isNaN()) {
                                blur(blurPx, androidx.compose.ui.graphics.TileMode.Clamp)
                            }
                            if (settings.enableLensRefraction &&
                                !motion.reduced &&
                                size.isSpecified &&
                                size.width > 4f &&
                                size.height > 4f
                            ) {
                                val maxH = min(size.width, size.height) * 0.40f
                                val rHeight = 16.dp.toPx().coerceAtMost(maxH)
                                val rAmount = 28.dp.toPx()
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
                            drawRect(surfaceColor)
                        }
                    )
                }
            )
            .padding(24.dp),
        content = content
    )
}

/**
 * Botão de ação padrão HIG para [LiquidGlassDialog] (pílula `>= 44.dp`, destaque ou destrutivo vermelho iOS).
 */
@Composable
fun LiquidGlassDialogAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    prominent: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true
) {
    val theme = LocalIOS27Theme.current
    val isLight = !LocalIsDarkTheme.current
    val destructiveRed = higDestructiveRed(isLight)
    val baseFill = when {
        destructive -> destructiveRed.copy(alpha = 0.94f)
        prominent -> theme.accent.copy(alpha = 0.94f)
        isLight -> Color.Black.copy(alpha = 0.06f)
        else -> Color.White.copy(alpha = 0.12f)
    }
    val fillColor = baseFill.copy(alpha = baseFill.alpha * (if (enabled) 1f else 0.45f))

    val textColor = when {
        destructive -> Color.White
        prominent -> if (theme.accent.luminance() > 0.58f) Color(0xFF141418) else Color.White
        else -> theme.textPrimary
    }.copy(alpha = if (enabled) 1f else 0.50f)

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 88.dp, minHeight = 44.dp)
            .clip(ContinuousCapsule)
            .background(fillColor, ContinuousCapsule)
            .clickable(
                enabled = enabled,
                role = androidx.compose.ui.semantics.Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 15.sp,
            fontWeight = if (prominent || destructive) FontWeight.SemiBold else FontWeight.Medium,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Drop-in Apple Liquid Glass Dialog (`alerts.md` + `DialogContent` pattern):
 * - Usa `rememberCanvasBackdrop` atmosférico em janelas `Dialog` separadas (já que `LayerBackdrop`
 *   ignora raízes de janela distintas) e respeita `LocalDensity`, `ReduceTransparency` e `ReduceMotion`.
 * - Ordem HIG de botões: cancelar à esquerda e confirmar à direita (ou empilhados em `fontScale > 1.25f`).
 */
@Composable
fun LiquidGlassDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    backdrop: Backdrop? = LocalLiquidGlassBackdrop.current,
    cornerRadius: Dp = 32.dp,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    val parentDensity = LocalDensity.current
    val theme = LocalIOS27Theme.current
    val isLight = !LocalIsDarkTheme.current
    val motion = com.example.ui.theme.LocalAppMotion.current

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = dismissOnClickOutside
        )
    ) {
        CompositionLocalProvider(LocalDensity provides parentDensity) {
            FullScreenDialogWindow(lightStatusBar = isLight)
            var appeared by remember { mutableStateOf(motion.reduced) }
            LaunchedEffect(Unit) { appeared = true }
            val progress by animateFloatAsState(
                targetValue = if (appeared) 1f else 0f,
                animationSpec = if (motion.reduced) motion.tween(0) else motion.spring(dampingRatio = 0.86f, stiffness = 520f),
                label = "liquidGlassDialogEnter"
            )
            val ambientBackdrop = rememberCanvasBackdrop {
                val topColor = if (isLight) theme.bgPrimary else theme.bgSecondary
                val bottomColor = if (isLight) theme.bgSecondary else theme.bgPrimary
                drawRect(Brush.verticalGradient(listOf(topColor, bottomColor)))
                drawCircle(
                    color = theme.accent.copy(alpha = if (isLight) 0.14f else 0.18f),
                    radius = size.maxDimension * 0.55f,
                    center = Offset(size.width * 0.28f, size.height * 0.22f)
                )
                drawCircle(
                    color = theme.accentSecondary.copy(alpha = if (isLight) 0.10f else 0.14f),
                    radius = size.maxDimension * 0.45f,
                    center = Offset(size.width * 0.78f, size.height * 0.78f)
                )
            }
            val effectiveBackdrop = if (backdrop == null || backdrop === emptyBackdrop() || backdrop.isCoordinatesDependent) {
                ambientBackdrop
            } else {
                backdrop
            }

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color.Black.copy(alpha = (if (isLight) 0.28f else 0.44f) * progress))
                        .then(
                            if (dismissOnClickOutside) {
                                Modifier.clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onDismissRequest
                                )
                            } else {
                                Modifier
                            }
                        )
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding(),
                    contentAlignment = Alignment.Center
                ) {
                    LiquidGlassDialogContent(
                        backdrop = effectiveBackdrop,
                        cornerRadius = cornerRadius,
                        modifier = modifier
                            .padding(horizontal = 24.dp)
                            .widthIn(min = 280.dp, max = 420.dp)
                            .graphicsLayer {
                                val s = lerp(0.92f, 1f, progress)
                                scaleX = s
                                scaleY = s
                                alpha = progress.coerceIn(0f, 1f)
                            }
                            .pointerInput(Unit) {
                                detectTapGestures { }
                            }
                    ) {
                    if (icon != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            androidx.compose.runtime.CompositionLocalProvider(
                                androidx.compose.material3.LocalContentColor provides theme.accent
                            ) {
                                icon()
                            }
                        }
                    }
                    androidx.compose.material3.ProvideTextStyle(
                        value = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(
                            color = theme.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            title()
                        }
                    }
                    if (text != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        androidx.compose.material3.ProvideTextStyle(
                            value = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(
                                color = theme.textSecondary,
                                fontSize = 14.5.sp
                            )
                        ) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                text()
                            }
                        }
                    }
                    if (content != null) {
                        Spacer(modifier = Modifier.height(14.dp))
                        content()
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    if (parentDensity.fontScale > 1.25f && dismissButton != null) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            confirmButton()
                            dismissButton()
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            dismissButton?.invoke()
                            confirmButton()
                        }
                    }
                    }
                }
            }
        }
    }
}
