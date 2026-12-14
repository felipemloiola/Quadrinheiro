package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.os.SystemClock
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatorMutex
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.drawPlainBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.runtimeShaderEffect
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.isRenderEffectSupported
import com.kyant.backdrop.isRuntimeShaderSupported
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * ============================================================================================
 * KYANT ANDROID-LIQUID-GLASS-KMP ENGINE (HIGH-PERFORMANCE / ZERO-ALLOCATION PER FRAME)
 * Adaptado dos arquivos do projeto AndroidLiquidGlass-kmp (por Kyant):
 * - SdfShader.android.kt (AGSL Signed Distance Field Meniscus & Refraction com cache de RenderEffect)
 * - DampedDragAnimation.kt (MutatorMutex Elastic Spring Physics & Velocity Deformation)
 * - InteractiveHighlight.kt (Pointer-Following Specular Highlight sem flood de corrotinas)
 * - ProgressiveBlurContent.kt (Desfoque e máscara progressiva inferior para a Dock Bar)
 * ============================================================================================
 */

/**
 * Unificação da espessura óptica e teto geométrico de refração para o Liquid Glass.
 * Teto unificado: 0.40 * minDim.
 */
object LiquidGlassOptics {
    const val MAX_THICKNESS_RATIO = 0.40f
    const val MIN_REFRACTION_PX = 1.0f

    /**
     * Calcula a espessura refrativa efetiva em pixels baseada na fórmula unificada de 0,40 * minDim.
     * Aplica o compactScale uma única vez por caminho de renderização.
     * Trata dimensões inválidas, NaN, Infinity e tamanhos diminutos sem violar o teto geométrico.
     */
    fun computeEffectiveRefractionHeightPx(
        requestedHeightPx: Float,
        widthPx: Float,
        heightPx: Float,
        compactScale: Float = 1.0f
    ): Float {
        if (widthPx.isNaN() || heightPx.isNaN() || widthPx <= 0f || heightPx <= 0f) {
            return 0f
        }
        val minDim = minOf(widthPx, heightPx)
        if (minDim <= 0f || minDim.isNaN() || minDim.isInfinite()) return 0f
        val geometricCeiling = minDim * MAX_THICKNESS_RATIO
        val scale = if (compactScale.isNaN() || compactScale.isInfinite() || compactScale <= 0f) 1.0f else compactScale
        val scaled = if (requestedHeightPx.isNaN() || requestedHeightPx.isInfinite() || requestedHeightPx <= 0f) {
            minOf(MIN_REFRACTION_PX, geometricCeiling)
        } else {
            requestedHeightPx * scale
        }
        val safeMin = minOf(MIN_REFRACTION_PX, geometricCeiling)
        return scaled.coerceAtMost(geometricCeiling).coerceAtLeast(safeMin)
    }
}

object SdfShader {
    /**
     * Shader AGSL baseado em `SdfShader.android.kt` (AndroidLiquidGlass-kmp por Kyant).
     * Calcula o SDF exato da caixa arredondada (`sdRoundedBox`) e seu vetor normal (`gradSdRoundedBox`),
     * aplicando refração de lente esférica (`circleMap`), aberração cromática e bisel especular.
     */
    const val AGSL_SDF_LIQUID_GLASS_SOURCE = """
        uniform shader content;
        uniform float2 size;
        uniform float4 cornerRadii;
        uniform float refractionHeight;
        uniform float refractionAmount;
        uniform float eccentricFactor;
        uniform float chromaticAberration;
        uniform float lightAngle;
        uniform float highlightStrength;

        float sdRoundedBox(float2 p, float2 b, float4 r) {
            float2 rSelected = (p.x > 0.0) ? r.zw : r.xy;
            float radius = (p.y > 0.0) ? rSelected.y : rSelected.x;
            float2 q = abs(p) - b + radius;
            return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - radius;
        }

        float2 gradSdRoundedBox(float2 p, float2 b, float4 r) {
            float2 rSelected = (p.x > 0.0) ? r.zw : r.xy;
            float radius = (p.y > 0.0) ? rSelected.y : rSelected.x;
            float2 q = abs(p) - b + radius;
            float2 s = sign(p);
            if (q.x > 0.0 && q.y > 0.0) {
                return s * normalize(q);
            }
            return s * ((q.x > q.y) ? float2(1.0, 0.0) : float2(0.0, 1.0));
        }

        float circleMap(float x) {
            float clamped = clamp(x, 0.0, 1.0);
            return 1.0 - sqrt(max(0.0, 1.0 - clamped * clamped));
        }

        half4 main(float2 fragCoord) {
            float2 safeSize = max(size, float2(2.0, 2.0));
            float2 halfSize = safeSize * 0.5;
            float2 centeredCoord = fragCoord - halfSize;

            float minHalf = min(halfSize.x, halfSize.y);
            float4 safeRadii = clamp(cornerRadii, float4(1.0), float4(minHalf));

            float sd = sdRoundedBox(centeredCoord, halfSize, safeRadii);
            if (sd > 0.5) {
                return half4(0.0);
            }

            float maxRefraction = min(safeSize.x, safeSize.y) * 0.40;
            float safeRefractionH = clamp(refractionHeight, 1.0, max(1.0, maxRefraction));
            float normalizedDepth = clamp(1.0 + sd / safeRefractionH, 0.0, 1.0);
            float meniscusFactor = circleMap(normalizedDepth);

            float2 grad = gradSdRoundedBox(centeredCoord, halfSize, safeRadii);
            float2 normCenter = centeredCoord / max(halfSize, float2(1.0));
            float2 combinedNormal = normalize(grad + normCenter * eccentricFactor + float2(0.0001, 0.0001));

            float2 displaceVec = combinedNormal * (meniscusFactor * (-refractionAmount));
            float2 chromaShift = combinedNormal * (meniscusFactor * chromaticAberration * 1.6);

            float2 posG = clamp(fragCoord + displaceVec, float2(0.0), safeSize);
            half4 refracted;
            // Single texture lookup when the user disables chromatic aberration.
            // This is also the cheaper optical path for the frosted material.
            if (abs(chromaticAberration) < 0.001) {
                refracted = content.eval(posG);
            } else {
                float2 posR = clamp(fragCoord + displaceVec * 0.95 - chromaShift, float2(0.0), safeSize);
                float2 posB = clamp(fragCoord + displaceVec * 1.05 + chromaShift, float2(0.0), safeSize);
                half4 colorR = content.eval(posR);
                half4 colorG = content.eval(posG);
                half4 colorB = content.eval(posB);
                refracted = half4(
                    colorR.r,
                    mix(colorG.g, colorB.g, half(meniscusFactor * 0.12)),
                    colorB.b,
                    colorG.a
                );
            }

            float2 lightDir = float2(cos(lightAngle), sin(lightAngle));
            float dirAlignment = max(0.0, dot(grad, lightDir));
            float oppositeAlignment = max(0.0, dot(grad, -lightDir)) * 0.45;
            float rimEdgeMask = smoothstep(-safeRefractionH * 0.65, 0.0, sd);
            // Prismal-inspired Fresnel contribution, implemented in the existing
            // Compose/AGSL pipeline instead of adding another View capture layer.
            float fresnel = pow(clamp(meniscusFactor, 0.0, 1.0), 5.0);
            float bevelSpec = (dirAlignment * dirAlignment + oppositeAlignment * oppositeAlignment + 0.18 * fresnel) * rimEdgeMask * highlightStrength;

            half totalHighlight = half(clamp(bevelSpec, 0.0, 0.42));
            refracted.rgb = clamp(refracted.rgb + half3(totalHighlight), half3(0.0), half3(1.0));

            return refracted;
        }
    """

    const val AGSL_PROGRESSIVE_ALPHA_MASK_SOURCE = """
        uniform shader content;
        uniform float2 size;
        uniform float direction;
        uniform float fadeStart;
        uniform float fadeEnd;
        layout(color) uniform half4 tint;
        uniform float tintAlpha;

        half4 main(float2 coord) {
            float safeH = max(size.y, 1.0);
            float ny = clamp(coord.y / safeH, 0.0, 1.0);
            float t = (direction < 0.5) ? (1.0 - ny) : ny;
            float mask = smoothstep(fadeStart, fadeEnd, t);
            half4 blurred = content.eval(coord);
            half3 rgb = mix(blurred.rgb, tint.rgb * blurred.a, half(clamp(tintAlpha, 0.0, 0.85)));
            return half4(rgb, blurred.a) * half(mask);
        }
    """

    @RequiresApi(Build.VERSION_CODES.S)
    fun createSdfLiquidGlassRenderEffect(
        radiusX: Float,
        radiusY: Float,
        saturation: Float = 1.85f,
        width: Float = 0f,
        height: Float = 0f,
        cornerRadiusPx: Float = 0f,
        refractionHeightPx: Float = 20f,
        refractionAmountPx: Float = 24f,
        chromaticAberration: Float = 0.55f,
        lightAngleRad: Float = (-PI / 4.0).toFloat(),
        highlightStrength: Float = 0.20f,
        enableEdgeRefraction: Boolean = true
    ): AndroidRenderEffect {
        val safeRx = radiusX
        val safeRy = radiusY
        val blurEffect = if (safeRx >= 0.5f && safeRy >= 0.5f && !safeRx.isNaN() && !safeRy.isNaN() && !safeRx.isInfinite() && !safeRy.isInfinite()) {
            runCatching {
                AndroidRenderEffect.createBlurEffect(
                    safeRx,
                    safeRy,
                    Shader.TileMode.CLAMP
                )
            }.getOrNull()
        } else null
        val vibrancyMatrix = ColorMatrix().apply {
            setSaturation(saturation)
        }
        val vibrancyEffect = AndroidRenderEffect.createColorFilterEffect(
            ColorMatrixColorFilter(vibrancyMatrix)
        )
        val vibrancyBlurChain = if (blurEffect != null) {
            AndroidRenderEffect.createChainEffect(
                vibrancyEffect,
                blurEffect
            )
        } else {
            vibrancyEffect
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && enableEdgeRefraction && width > 4f && height > 4f) {
            return runCatching {
                val maxCorner = max(1f, min(width, height) * 0.5f)
                val cr = if (cornerRadiusPx > 1f) cornerRadiusPx.coerceIn(1f, maxCorner) else maxCorner
                val safeH = LiquidGlassOptics.computeEffectiveRefractionHeightPx(
                    requestedHeightPx = refractionHeightPx,
                    widthPx = width,
                    heightPx = height,
                    compactScale = 1.0f
                )
                val shader = com.kyant.backdrop.LiquidGlassShaderPrewarmer.obtain(AGSL_SDF_LIQUID_GLASS_SOURCE).apply {
                    setFloatUniform("size", width, height)
                    setFloatUniform("cornerRadii", cr, cr, cr, cr)
                    setFloatUniform("refractionHeight", safeH)
                    setFloatUniform("refractionAmount", refractionAmountPx)
                    setFloatUniform("eccentricFactor", 0.16f)
                    setFloatUniform("chromaticAberration", chromaticAberration)
                    setFloatUniform("lightAngle", lightAngleRad)
                    setFloatUniform("highlightStrength", highlightStrength)
                }
                val sdfEffect = AndroidRenderEffect.createRuntimeShaderEffect(shader, "content")
                AndroidRenderEffect.createChainEffect(sdfEffect, vibrancyBlurChain)
            }.getOrDefault(vibrancyBlurChain)
        }

        return vibrancyBlurChain
    }
}

/**
 * Cache de `RenderEffect` por instância de componente para NUNCA recompilar `RuntimeShader`
 * nem realocar `RenderEffect` durante os frames de rolagem.
 */
@Stable
internal class CachedLiquidGlassEffectHolder {
    private var lastW: Int = -1
    private var lastH: Int = -1
    private var lastBlur: Float = -1f
    private var lastRefraction: Boolean = false
    private var cachedEffect: RenderEffect? = null
    private var appliedToLayerEffect: RenderEffect? = null

    fun applyToLayer(
        layer: GraphicsLayer,
        width: Int,
        height: Int,
        blurRadius: Float,
        enableEdgeRefraction: Boolean
    ) {
        layer.clip = true
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || blurRadius < 0.5f || blurRadius.isNaN() || blurRadius.isInfinite() || width <= 1 || height <= 1) {
            if (appliedToLayerEffect != null) {
                layer.renderEffect = null
                appliedToLayerEffect = null
            }
            return
        }
        val effect = getOrCreate(width, height, blurRadius, enableEdgeRefraction)
        if (effect !== appliedToLayerEffect) {
            layer.renderEffect = effect
            appliedToLayerEffect = effect
        }
    }

    fun getOrCreate(
        width: Int,
        height: Int,
        blurRadius: Float,
        enableEdgeRefraction: Boolean
    ): RenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || blurRadius < 0.5f || blurRadius.isNaN() || blurRadius.isInfinite() || width <= 1 || height <= 1) {
            return null
        }
        if (cachedEffect != null &&
            lastW == width &&
            lastH == height &&
            abs(lastBlur - blurRadius) < 0.1f &&
            lastRefraction == enableEdgeRefraction
        ) {
            return cachedEffect
        }
        lastW = width
        lastH = height
        lastBlur = blurRadius
        lastRefraction = enableEdgeRefraction
        val wf = width.toFloat()
        val hf = height.toFloat()
        cachedEffect = SdfShader.createSdfLiquidGlassRenderEffect(
            radiusX = blurRadius,
            radiusY = blurRadius,
            saturation = 1.85f,
            width = wf,
            height = hf,
            cornerRadiusPx = min(wf, hf) * 0.5f,
            enableEdgeRefraction = enableEdgeRefraction
        ).asComposeRenderEffect()
        return cachedEffect
    }
}

/**
 * Controlador de Física Elástica Amortecida (`DampedDragAnimation.kt` do AndroidLiquidGlass-kmp por Kyant).
 * Usa `MutatorMutex` e física de mola amortecida sem criar corrotinas concorrentes por frame de gesto.
 */
@Stable
class DampedDragAnimation(
    private val animationScope: CoroutineScope,
    initialValue: Float,
    val valueRange: ClosedFloatingPointRange<Float> = 0f..1f
) {
    private val valueAnimationSpec = spring(1f, 1000f, 0.0001f)
    private val velocityAnimationSpec = spring(0.5f, 300f, 0.001f)
    private val pressProgressAnimationSpec = spring(1f, 1000f, 0.001f)

    private val valueAnimatable = Animatable(initialValue.coerceIn(valueRange), 0.0001f)
    private val velocityAnimatable = Animatable(0f, 0.001f)
    private val pressProgressAnimatable = Animatable(0f, 0.001f)

    private val mutatorMutex = MutatorMutex()
    private var lastDragTimestampMs: Long = 0L

    val value: Float
        get() = valueAnimatable.value

    val progress: Float
        get() {
            val span = valueRange.endInclusive - valueRange.start
            if (span <= 0.0001f || span.isNaN()) return 0f
            val p = (value - valueRange.start) / span
            return if (p.isNaN() || p.isInfinite()) 0f else p.coerceIn(0f, 1f)
        }

    val targetValue: Float
        get() = valueAnimatable.targetValue

    val pressProgress: Float
        get() = pressProgressAnimatable.value

    val velocity: Float
        get() = velocityAnimatable.value

    val scaleX: Float
        get() {
            val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1f)
            val normVel = (abs(velocity) / span).coerceIn(0f, 1.8f)
            return 1f + pressProgress * 0.10f + normVel * 0.08f
        }

    val scaleY: Float
        get() {
            val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1f)
            val normVel = (abs(velocity) / span).coerceIn(0f, 1.8f)
            return (1f + pressProgress * 0.14f - normVel * 0.04f).coerceAtLeast(0.92f)
        }

    fun press() {
        lastDragTimestampMs = System.currentTimeMillis()
        animationScope.launch {
            pressProgressAnimatable.animateTo(1f, pressProgressAnimationSpec)
        }
    }

    fun release() {
        animationScope.launch {
            pressProgressAnimatable.animateTo(0f, pressProgressAnimationSpec)
        }
        animationScope.launch {
            velocityAnimatable.animateTo(0f, velocityAnimationSpec)
        }
    }

    fun updateValue(value: Float, stiffness: Float = 1400f) {
        if (value.isNaN() || value.isInfinite()) return
        val targetValue = value.coerceIn(valueRange)
        val delta = targetValue - this.value
        if (abs(delta) < 0.0005f) return

        val now = System.currentTimeMillis()
        val dtSec = ((now - lastDragTimestampMs).coerceIn(8L, 100L)) / 1000f
        lastDragTimestampMs = now
        val rawInstVel = delta / dtSec
        val instVel = if (rawInstVel.isNaN() || rawInstVel.isInfinite()) 0f else rawInstVel.coerceIn(-6f, 6f)

        animationScope.launch {
            mutatorMutex.mutate {
                valueAnimatable.snapTo(targetValue)
                velocityAnimatable.snapTo(instVel * 0.35f)
            }
        }
    }

    fun animateToValue(value: Float) {
        if (value.isNaN() || value.isInfinite()) return
        val targetValue = value.coerceIn(valueRange)
        animationScope.launch {
            mutatorMutex.mutate {
                val rawVelocity = (targetValue - this@DampedDragAnimation.value) * 1.4f
                val velocity = if (rawVelocity.isNaN() || rawVelocity.isInfinite()) 0f else rawVelocity
                coroutineScope {
                    launch {
                        valueAnimatable.animateTo(targetValue, valueAnimationSpec)
                    }
                    launch {
                        velocityAnimatable.animateTo(velocity, velocityAnimationSpec)
                    }
                }
            }
        }
    }
}

@Composable
fun rememberDampedDragAnimation(
    initialValue: Float,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f
): DampedDragAnimation {
    val motion by androidx.compose.runtime.rememberUpdatedState(com.example.ui.theme.LocalAppMotion.current)
    val scope = rememberCoroutineScope()
    return remember(valueRange) {
        DampedDragAnimation(
            animationScope = scope,
            initialValue = initialValue,
            valueRange = valueRange
        )
    }
}

/**
 * Destaque Especular Interativo (`InteractiveHighlight.kt` do AndroidLiquidGlass-kmp por Kyant).
 * Segue a posição do toque com zero alocação de corrotina durante os eventos de movimento.
 */
@Stable
class InteractiveHighlight(
    val animationScope: CoroutineScope,
    val positionProvider: (size: Size, offset: Offset) -> Offset = { _, offset -> offset },
    val reduceMotion: () -> Boolean = { false }
) {
    private val pressProgressAnimationSpec = spring(0.5f, 300f, 0.001f)
    private val pressProgressAnimatable = Animatable(0f, 0.001f)

    private var startPosition = Offset.Zero
    var touchPosition by mutableStateOf(Offset.Zero)
        private set

    val pressProgress: Float
        get() = if (reduceMotion()) 0f else pressProgressAnimatable.value

    val offset: Offset
        get() = if (reduceMotion()) Offset.Zero else touchPosition - startPosition

    val gestureModifier: Modifier = Modifier.pointerInput(animationScope) {
        awaitEachGesture {
            val down = awaitFirstDown(
                requireUnconsumed = false,
                pass = PointerEventPass.Initial
            )
            val canvasSize = Size(size.width.toFloat(), size.height.toFloat())
            startPosition = positionProvider(canvasSize, down.position)
            touchPosition = startPosition

            animationScope.launch {
                pressProgressAnimatable.animateTo(1f, pressProgressAnimationSpec)
            }

            try {
                do {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val currentChange = event.changes.firstOrNull { it.pressed } ?: event.changes.firstOrNull()
                    if (currentChange != null) {
                        touchPosition = positionProvider(canvasSize, currentChange.position)
                    }
                } while (event.changes.any { it.pressed })
            } finally {
                animationScope.launch {
                    pressProgressAnimatable.animateTo(0f, pressProgressAnimationSpec)
                }
            }
        }
    }

    val modifier: Modifier = Modifier.drawWithContent {
        drawContent()
        val progress = pressProgressAnimatable.value
        if (progress > 0.005f) {
            val clampedCenter = Offset(
                x = touchPosition.x.coerceIn(0f, size.width),
                y = touchPosition.y.coerceIn(0f, size.height)
            )
            val radius = (size.maxDimension * 0.72f).coerceAtLeast(48f)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (0.18f * progress).coerceIn(0f, 0.28f)),
                        Color.Transparent
                    ),
                    center = clampedCenter,
                    radius = radius
                ),
                topLeft = Offset.Zero,
                size = size,
                blendMode = BlendMode.Plus
            )
        }
    }
}

@Composable
fun rememberInteractiveHighlight(
    positionProvider: (size: Size, offset: Offset) -> Offset = { _, offset -> offset }
): InteractiveHighlight {
    val scope = rememberCoroutineScope()
    val reduced = com.example.ui.theme.rememberReducedMotion()
    return remember {
        InteractiveHighlight(
            animationScope = scope,
            reduceMotion = reduced,
            positionProvider = positionProvider
        )
    }
}

enum class ProgressiveBlurDirection {
    TopToBottom,
    BottomToTop
}

/**
 * Scroll Edge Effect progressivo real (iOS 26 / `ProgressiveBlurContent.kt` do Kyant0/AndroidLiquidGlass):
 * - API 33+: `drawPlainBackdrop` -> `blur(Clamp)` -> AGSL `AlphaMask`
 * - API 31–32: `drawPlainBackdrop` -> `blur(Clamp)` + `CompositingStrategy.Offscreen` + `BlendMode.DstIn`
 * - API 24–30 / `reduceTransparency` / sem backdrop gravado: gradiente vertical limpo
 */
@Composable
fun ProgressiveBlurContent(
    backdrop: Backdrop = rememberCurrentBackdrop(),
    direction: ProgressiveBlurDirection = ProgressiveBlurDirection.BottomToTop,
    blurRadius: Dp = 18.dp,
    tintColor: Color = Color.Transparent,
    fadeStartFraction: Float = 0.0f,
    fadeEndFraction: Float = 0.78f,
    modifier: Modifier = Modifier
) {
    val settings = com.example.ui.theme.LocalAppSettings.current
    val theme = com.example.ui.theme.LocalIOS27Theme.current
    val safeStart = fadeStartFraction.coerceIn(0f, 0.95f)
    val safeEnd = fadeEndFraction.coerceIn(safeStart + 0.05f, 1f)
    val resolvedTint = if (tintColor == Color.Transparent && settings.reduceTransparency) {
        theme.bgPrimary.copy(alpha = 0.82f)
    } else {
        tintColor
    }
    val unrecordedLayer = backdrop is LayerBackdrop && (backdrop.isRecording || !backdrop.hasRecorded || backdrop.graphicsLayer.isReleased)
    val useFallbackGradient =
        settings.reduceTransparency ||
            backdrop === emptyBackdrop() ||
            (backdrop is LayerBackdrop && LiquidGlassBackdropScope.isRecording(backdrop.graphicsLayer)) ||
            unrecordedLayer ||
            !isRenderEffectSupported() ||
            blurRadius.value < 0.5f

    if (useFallbackGradient) {
        val baseTint = if (resolvedTint.alpha > 0.01f) resolvedTint else theme.bgPrimary.copy(alpha = 0.72f)
        val gradientColors = if (direction == ProgressiveBlurDirection.TopToBottom) {
            listOf(
                baseTint.copy(alpha = baseTint.alpha.coerceIn(0f, 0.78f)),
                baseTint.copy(alpha = (baseTint.alpha * 0.42f).coerceIn(0f, 0.38f)),
                Color.Transparent
            )
        } else {
            listOf(
                Color.Transparent,
                baseTint.copy(alpha = (baseTint.alpha * 0.45f).coerceIn(0f, 0.36f)),
                baseTint.copy(alpha = baseTint.alpha.coerceIn(0f, 0.68f))
            )
        }
        Box(modifier = modifier.background(Brush.verticalGradient(colors = gradientColors)))
        return
    }

    val effectiveBlurDp = (blurRadius.value * settings.glassBlurIntensity).coerceIn(4f, 28f).dp
    if (isRuntimeShaderSupported()) {
        Box(
            modifier = modifier.drawPlainBackdrop(
                backdrop = backdrop,
                shape = { RectangleShape },
                effects = {
                    val blurPx = effectiveBlurDp.toPx()
                    if (blurPx >= 1f && !blurPx.isNaN()) {
                        blur(blurPx, TileMode.Clamp)
                    }
                    if (size.isSpecified && size.width > 1f && size.height > 1f) {
                        runtimeShaderEffect(
                            key = "ProgressiveAlphaMask",
                            shaderString = SdfShader.AGSL_PROGRESSIVE_ALPHA_MASK_SOURCE,
                            uniformShaderName = "content"
                        ) {
                            setFloatUniform("size", size.width, size.height)
                            setFloatUniform(
                                "direction",
                                if (direction == ProgressiveBlurDirection.TopToBottom) 0f else 1f
                            )
                            setFloatUniform("fadeStart", safeStart)
                            setFloatUniform("fadeEnd", safeEnd)
                            setColorUniform("tint", resolvedTint.copy(alpha = 1f))
                            setFloatUniform("tintAlpha", resolvedTint.alpha.coerceIn(0f, 0.65f))
                        }
                    }
                }
            )
        )
    } else {
        val maskBrush = remember(direction, safeStart, safeEnd) {
            val stops = buildList {
                fun smoothstepMask(t: Float): Float {
                    val u = ((t - safeStart) / (safeEnd - safeStart)).coerceIn(0f, 1f)
                    return u * u * (3f - 2f * u)
                }
                if (direction == ProgressiveBlurDirection.TopToBottom) {
                    val nyStart = 1f - safeEnd
                    val nyEnd = 1f - safeStart
                    if (nyStart > 0.001f) {
                        add(0f to Color.Black)
                    }
                    for (step in 0..4) {
                        val ny = nyStart + (nyEnd - nyStart) * (step / 4f)
                        val maskAlpha = smoothstepMask(1f - ny).coerceIn(0f, 1f)
                        add(ny to Color.Black.copy(alpha = maskAlpha))
                    }
                    if (nyEnd < 0.999f) {
                        add(1f to Color.Transparent)
                    }
                } else {
                    val nyStart = safeStart
                    val nyEnd = safeEnd
                    if (nyStart > 0.001f) {
                        add(0f to Color.Transparent)
                    }
                    for (step in 0..4) {
                        val ny = nyStart + (nyEnd - nyStart) * (step / 4f)
                        val maskAlpha = smoothstepMask(ny).coerceIn(0f, 1f)
                        add(ny to Color.Black.copy(alpha = maskAlpha))
                    }
                    if (nyEnd < 0.999f) {
                        add(1f to Color.Black)
                    }
                }
            }
            Brush.verticalGradient(*stops.toTypedArray())
        }
        Box(
            modifier = modifier.drawPlainBackdrop(
                backdrop = backdrop,
                shape = { RectangleShape },
                layerBlock = {
                    compositingStrategy = CompositingStrategy.Offscreen
                },
                effects = {
                    val blurPx = effectiveBlurDp.toPx()
                    if (blurPx >= 1f && !blurPx.isNaN()) {
                        blur(blurPx, TileMode.Clamp)
                    }
                },
                onDrawSurface = if (resolvedTint.alpha > 0.005f) {
                    { drawRect(resolvedTint.copy(alpha = resolvedTint.alpha.coerceIn(0f, 0.65f))) }
                } else {
                    null
                },
                onDrawFront = {
                    drawRect(brush = maskBrush, blendMode = BlendMode.DstIn)
                }
            )
        )
    }
}

/**
 * Camada de transição progressiva na borda (`ProgressiveBlurContent.kt` do AndroidLiquidGlass-kmp por Kyant).
 * Mantém assinatura compatível com chamadas legadas e delega para [ProgressiveBlurContent].
 */
@Composable
fun ProgressiveBlurBackdrop(
    blurRadius: Float = 20f,
    tintColor: Color = Color.Transparent,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = rememberCurrentBackdrop(),
    direction: ProgressiveBlurDirection = ProgressiveBlurDirection.BottomToTop
) {
    ProgressiveBlurContent(
        backdrop = backdrop,
        direction = direction,
        blurRadius = blurRadius.coerceAtLeast(0f).dp,
        tintColor = tintColor,
        modifier = modifier
    )
}

/**
 * Color controls calibrados para Apple Liquid Glass (`ColorFilter.kt` -> `colorControls`).
 * Em modo Claro aplica elevação sutil de brilho e saturação viva; em modo Escuro preserva contraste profundo.
 */
fun BackdropEffectScope.appleGlassColorControls(
    isLight: Boolean,
    isFrosted: Boolean = false,
    reduceTransparency: Boolean = false
) {
    if (reduceTransparency || !isRenderEffectSupported()) return
    val brightness = when {
        isFrosted && isLight -> 0.18f
        isFrosted -> -0.02f
        isLight -> 0.12f
        else -> -0.04f
    }
    val contrast = if (isLight) 1.02f else 1.06f
    val saturation = if (isFrosted) 1.25f else 1.48f
    colorControls(
        brightness = brightness,
        contrast = contrast,
        saturation = saturation
    )
}

/**
 * Seleciona `HighlightStyle.Ambient` no modo Claro (API 33+, onde `BlendMode.Plus` branco sobre branco
 * ficaria invisível), `Highlight.Default` no modo Escuro (API 33+) e `HighlightStyle.Plain` em API 24–32.
 */
fun adaptiveGlassHighlight(
    isLight: Boolean,
    alpha: Float = if (isLight) 0.72f else 0.64f,
    ambientIntensity: Float = 0.42f,
    width: Dp = 0.75.dp
): Highlight {
    return if (isRuntimeShaderSupported()) {
        if (isLight) {
            Highlight(
                width = width,
                alpha = alpha,
                style = HighlightStyle.Ambient(intensity = ambientIntensity)
            )
        } else {
            Highlight.Default.copy(width = width, alpha = alpha)
        }
    } else {
        Highlight(
            width = width,
            alpha = if (isLight) alpha * 0.48f else alpha * 0.60f,
            style = HighlightStyle.Plain(
                color = if (isLight) Color.Black.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.38f),
                blendMode = if (isLight) BlendMode.SrcOver else BlendMode.Plus
            )
        )
    }
}

/**
 * Combina múltiplos backdrops de forma segura (`CombinedBackdrop`), filtrando nulos, `emptyBackdrop()` e duplicatas.
 */
@Composable
fun rememberSafeBackdropStack(
    vararg backdrops: Backdrop?
): Backdrop {
    val empty = emptyBackdrop()
    val filtered = remember(*backdrops) {
        val unique = ArrayList<Backdrop>(backdrops.size)
        for (b in backdrops) {
            if (b != null && b !== empty && unique.none { it === b }) {
                unique.add(b)
            }
        }
        unique
    }
    return when (filtered.size) {
        0 -> empty
        1 -> filtered[0]
        2 -> rememberCombinedBackdrop(filtered[0], filtered[1])
        3 -> rememberCombinedBackdrop(filtered[0], filtered[1], filtered[2])
        else -> rememberCombinedBackdrop(*filtered.toTypedArray())
    }
}

@Immutable
data class AdaptiveLiquidGlassInk(
    val color: Color,
    val isLightBackground: Boolean,
    val luminance: Float? = null
)

@Stable
class AdaptiveLiquidGlassInkState internal constructor(
    colorState: State<Color>,
    isLightState: State<Boolean>,
    luminanceState: State<Float?>,
    val samplingModifier: Modifier
) {
    val color: Color by colorState
    val isLightBackground: Boolean by isLightState
    val luminance: Float? by luminanceState
}

private data class AdaptiveSampleTriggerKey(
    val pos: Offset,
    val size: IntSize,
    val layerReady: Boolean,
    val scrollIndex: Int,
    val scrollOffset: Int,
    val scrollTick: Int
)

/**
 * Amostragem de luminância ITU-R BT.709 (`0.2126R + 0.7152G + 0.0722B`) em camada `5x5` (`100` bytes),
 * com throttle (`180ms`), leitura fora da UI thread (`Dispatchers.Default`), histerese (`0.44..0.56`),
 * suporte seguro a `HARDWARE` bitmaps (API 26+) e fallback determinístico em `reduceTransparency`.
 */
@Composable
fun rememberAdaptiveLiquidGlassInk(
    backdrop: Backdrop = rememberCurrentBackdrop(),
    enabled: Boolean = true,
    fallbackColor: Color = com.example.ui.theme.LocalIOS27Theme.current.textPrimary,
    fallbackIsLightBackground: Boolean = !com.example.ui.theme.LocalIsDarkTheme.current,
    lightBackgroundInk: Color = Color(0xFF141418),
    darkBackgroundInk: Color = Color(0xFFF5F5F7),
    sampleIntervalMs: Long = 180L
): AdaptiveLiquidGlassInkState {
    val settings = com.example.ui.theme.LocalAppSettings.current
    val motion = com.example.ui.theme.LocalAppMotion.current
    val theme = com.example.ui.theme.LocalIOS27Theme.current
    val isExtremeFling = LocalLiquidGlassExtremeFling.current
    val scrollState = LocalLiquidGlassScrollState.current
    val scrollTick = LocalLiquidGlassScrollTick.current

    val sampleLayer = rememberGraphicsLayer()
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var sampleTrigger by remember { mutableIntStateOf(0) }
    var pendingSample by remember { mutableStateOf(false) }
    var sampleSeq by remember { mutableIntStateOf(0) }
    var lastSampleTimeMs by remember { mutableStateOf(0L) }

    val isLightState = remember { mutableStateOf(fallbackIsLightBackground) }
    val luminanceState = remember { mutableStateOf<Float?>(null) }

    val fallbackBgLuminance = remember(theme.bgPrimary) {
        theme.bgPrimary.luminance().coerceIn(0f, 1f)
    }

    val empty = emptyBackdrop()
    val backdropActive = enabled && !settings.reduceTransparency && backdrop !== empty

    LaunchedEffect(backdropActive, fallbackIsLightBackground) {
        if (!backdropActive) {
            isLightState.value = fallbackIsLightBackground
            luminanceState.value = null
            pendingSample = false
        } else if (luminanceState.value == null) {
            isLightState.value = fallbackIsLightBackground
        }
    }

    LaunchedEffect(backdropActive, isExtremeFling, backdrop, scrollState, scrollTick, sampleIntervalMs) {
        if (!backdropActive || isExtremeFling) return@LaunchedEffect
        snapshotFlow {
            val c = coords
            val pos = if (c != null && c.isAttached) c.positionInRoot() else Offset.Unspecified
            val sz = if (c != null && c.isAttached) c.size else IntSize.Zero
            val layerReady = if (backdrop is LayerBackdrop) {
                backdrop.hasRecorded && !backdrop.graphicsLayer.isReleased
            } else {
                true
            }
            val idx = scrollState?.firstVisibleItemIndex ?: -1
            val off = scrollState?.firstVisibleItemScrollOffset ?: -1
            AdaptiveSampleTriggerKey(pos, sz, layerReady, idx, off, scrollTick)
        }.collect { key ->
            if (!key.layerReady || !key.pos.isSpecified || key.size.width <= 2 || key.size.height <= 2) {
                return@collect
            }
            val now = SystemClock.uptimeMillis()
            val elapsed = now - lastSampleTimeMs
            if (lastSampleTimeMs > 0L && elapsed < sampleIntervalMs) {
                delay(sampleIntervalMs - elapsed)
            }
            lastSampleTimeMs = SystemClock.uptimeMillis()
            pendingSample = true
            sampleTrigger++
        }
    }

    LaunchedEffect(sampleSeq) {
        if (sampleSeq == 0 || !backdropActive || sampleLayer.isReleased) return@LaunchedEffect
        val img = try {
            sampleLayer.toImageBitmap()
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        } ?: return@LaunchedEffect

        val avgLum = withContext(Dispatchers.Default) {
            val src = img.asAndroidBitmap()
            val swBitmap = if (
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && src.config == Bitmap.Config.HARDWARE) ||
                src.config != Bitmap.Config.ARGB_8888
            ) {
                src.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                src
            } ?: return@withContext null

            try {
                val w = swBitmap.width
                val h = swBitmap.height
                if (w <= 0 || h <= 0) return@withContext null
                val pixels = IntArray(w * h)
                swBitmap.getPixels(pixels, 0, w, 0, 0, w, h)
                var sum = 0f
                var count = 0
                for (px in pixels) {
                    val aInt = (px ushr 24) and 0xFF
                    if (aInt > 8) {
                        val a = aInt / 255f
                        val r = ((px ushr 16) and 0xFF) / 255f
                        val g = ((px ushr 8) and 0xFF) / 255f
                        val b = (px and 0xFF) / 255f
                        val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b
                        sum += lum * a + fallbackBgLuminance * (1f - a)
                        count++
                    }
                }
                if (count == 0) null else (sum / count).coerceIn(0f, 1f)
            } finally {
                if (swBitmap !== src) {
                    swBitmap.recycle()
                }
            }
        }

        if (avgLum != null) {
            luminanceState.value = avgLum
            if (!isLightState.value && avgLum > 0.56f) {
                isLightState.value = true
            } else if (isLightState.value && avgLum < 0.44f) {
                isLightState.value = false
            }
        }
    }

    val targetColor = when {
        !backdropActive || luminanceState.value == null -> fallbackColor
        isLightState.value -> lightBackgroundInk
        else -> darkBackgroundInk
    }

    val colorState = animateColorAsState(
        targetValue = targetColor,
        animationSpec = motion.tween(180),
        label = "adaptiveLiquidGlassInk"
    )

    val samplingModifier = Modifier
        .onGloballyPositioned { if (it.isAttached) coords = it }
        .drawWithContent {
            drawContent()
            val trigger = sampleTrigger
            val c = coords
            val layerBlocked = backdrop is LayerBackdrop &&
                (backdrop.isRecording || !backdrop.hasRecorded || backdrop.graphicsLayer.isReleased)
            if (trigger > 0 &&
                pendingSample &&
                backdropActive &&
                !isExtremeFling &&
                !(backdrop is LayerBackdrop && LiquidGlassBackdropScope.isRecording(backdrop.graphicsLayer)) &&
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q || !LiquidGlassBackdropScope.isRecordingAny()) &&
                !layerBlocked &&
                !sampleLayer.isReleased &&
                c != null &&
                c.isAttached &&
                size.width > 2f &&
                size.height > 2f
            ) {
                val targetW = this@drawWithContent.size.width
                val targetH = this@drawWithContent.size.height
                pendingSample = false
                LiquidGlassBackdropScope.beginRecording(sampleLayer)
                try {
                    sampleLayer.record(IntSize(5, 5)) {
                        scale(
                            scaleX = 5f / targetW,
                            scaleY = 5f / targetH,
                            pivot = Offset.Zero
                        ) {
                            with(backdrop) {
                                drawBackdrop(
                                    density = this@drawWithContent,
                                    coordinates = c,
                                    layerBlock = null
                                )
                            }
                        }
                    }
                    sampleSeq++
                } catch (_: Throwable) {
                } finally {
                    LiquidGlassBackdropScope.endRecording(sampleLayer)
                }
            }
        }

    return remember(colorState, isLightState, luminanceState, samplingModifier) {
        AdaptiveLiquidGlassInkState(
            colorState = colorState,
            isLightState = isLightState,
            luminanceState = luminanceState,
            samplingModifier = samplingModifier
        )
    }
}

@Composable
fun AdaptiveLuminanceGlassContent(
    backdrop: Backdrop = rememberCurrentBackdrop(),
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    lightBackgroundInk: Color = Color(0xFF141418),
    darkBackgroundInk: Color = Color(0xFFF5F5F7),
    content: @Composable BoxScope.(contentColor: Color, isLightBackground: Boolean) -> Unit
) {
    val inkState = rememberAdaptiveLiquidGlassInk(
        backdrop = backdrop,
        enabled = enabled,
        lightBackgroundInk = lightBackgroundInk,
        darkBackgroundInk = darkBackgroundInk
    )
    Box(modifier = modifier.then(inkState.samplingModifier)) {
        content(inkState.color, inkState.isLightBackground)
    }
}
