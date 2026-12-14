package com.example.ui.components

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import com.kyant.shapes.ContinuousCapsule
import com.example.ui.theme.LocalIOS27Theme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalAppleMaterials
import com.example.ui.theme.SpaceGroteskTabularFamily
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Decodifica um Bitmap a partir da Uri selecionada com proteção de memória (inSampleSize)
 */
fun decodeAvatarBitmapFromUri(
    context: Context,
    uri: Uri,
    maxDimension: Int = 1280
): Bitmap? {
    return try {
        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            com.example.data.SafeImageFormats.decodeStreamSafely(stream, boundsOptions)
        }
        val rawW = boundsOptions.outWidth
        val rawH = boundsOptions.outHeight
        if (rawW <= 0 || rawH <= 0) return null

        var sampleSize = 1
        while (rawW / sampleSize > maxDimension || rawH / sampleSize > maxDimension) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            com.example.data.SafeImageFormats.decodeStreamSafely(stream, decodeOptions)
        } ?: return null
        val orientation = try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: java.io.IOException) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val transform = Matrix().apply {
            when (orientation) {
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
                ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> setScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> {
                    setRotate(90f)
                    postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
                ExifInterface.ORIENTATION_TRANSVERSE -> {
                    setRotate(-90f)
                    postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(-90f)
            }
        }
        if (transform.isIdentity) decoded else {
            try {
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, transform, true)
            } finally {
                decoded.recycle()
            }
        }
    } catch (_: java.io.IOException) {
        null
    } catch (_: SecurityException) {
        null
    }
}

/**
 * Recorta a região circular/quadrada visível de acordo com o zoom e deslocamento (offset) definidos pelo usuário
 * e retorna a string Base64 ("data:image/jpeg;base64,...").
 */
fun renderCroppedAvatarBase64(
    source: Bitmap,
    viewportSizePx: Float,
    circleRadiusPx: Float,
    userZoom: Float,
    panOffset: Offset,
    outputSizePx: Int = 240
): String {
    val srcW = source.width.toFloat().coerceAtLeast(1f)
    val srcH = source.height.toFloat().coerceAtLeast(1f)
    val circleDiameterPx = (circleRadiusPx * 2f).coerceAtLeast(1f)

    // Escala base que faz o menor lado da imagem preencher o diâmetro do círculo de prévia em zoom = 1.0f
    val baseScale = max(circleDiameterPx / srcW, circleDiameterPx / srcH)
    val totalScale = baseScale * userZoom.coerceIn(1f, 4f)

    val outputBitmap = Bitmap.createBitmap(outputSizePx, outputSizePx, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(outputBitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    // Mapeia o quadrado inscrito na janela circular (centro da viewport, lado = circleDiameterPx)
    // para o bitmap de saída (0..outputSizePx)
    val viewportToOutputRatio = outputSizePx.toFloat() / circleDiameterPx

    val matrix = Matrix().apply {
        // 1. Centraliza a imagem na origem (0, 0)
        postTranslate(-srcW / 2f, -srcH / 2f)
        // 2. Aplica a escala total (baseScale * userZoom) na coordenada da viewport
        postScale(totalScale, totalScale)
        // 3. Aplica o deslocamento do usuário na viewport
        postTranslate(panOffset.x, panOffset.y)
        // 4. Converte da coordenada da janela circular centrada em (0,0) para o bitmap final (0..outputSizePx)
        postScale(viewportToOutputRatio, viewportToOutputRatio)
        postTranslate(outputSizePx / 2f, outputSizePx / 2f)
    }

    try {
        canvas.drawBitmap(source, matrix, paint)
        val baos = ByteArrayOutputStream()
        check(outputBitmap.compress(Bitmap.CompressFormat.JPEG, 86, baos))
        return "data:image/jpeg;base64," + Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
    } finally {
        outputBitmap.recycle()
    }
}

internal fun zoomAroundCentroid(
    offset: Offset, centroid: Offset, pan: Offset, oldZoom: Float, newZoom: Float
): Offset = centroid + (offset - centroid) * (newZoom / oldZoom) + pan

@Composable
fun ProfilePhotoCropModal(
    bitmap: Bitmap,
    onDismiss: () -> Unit,
    onConfirmCrop: (String) -> Unit,
    savingResult: Boolean = false,
    storageError: String? = null
) {
    val mat = LocalAppleMaterials.current
    val s = mat.scheme
    val motion by androidx.compose.runtime.rememberUpdatedState(com.example.ui.theme.LocalAppMotion.current)
    val scope = rememberCoroutineScope()
    var settleJob by remember { mutableStateOf<Job?>(null) }
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }

    val framing = rememberProfileCropFraming()
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var rendering by remember { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val busy = rendering || savingResult

    val viewportSide = min(viewportSize.width, viewportSize.height)
    val viewportSidePx = viewportSide.toFloat().coerceAtLeast(1f)
    // Raio do círculo de prévia ocupa 82% da área útil do visor
    val circleRadiusPx = viewportSidePx * 0.41f
    val circleDiameterPx = circleRadiusPx * 2f

    val srcW = bitmap.width.toFloat().coerceAtLeast(1f)
    val srcH = bitmap.height.toFloat().coerceAtLeast(1f)
    val baseScale = max(circleDiameterPx / srcW, circleDiameterPx / srcH)

    fun positionLimit(zoom: Float): Offset {
        val scaledW = srcW * baseScale * zoom
        val scaledH = srcH * baseScale * zoom
        val maxDx = max(0f, (scaledW - circleDiameterPx) / 2f)
        val maxDy = max(0f, (scaledH - circleDiameterPx) / 2f)
        return Offset(maxDx, maxDy)
    }
    fun clampOffset(candidate: Offset, zoom: Float): Offset = positionLimit(zoom).let {
        Offset(candidate.x.coerceIn(-it.x, it.x), candidate.y.coerceIn(-it.y, it.y))
    }

    val theme = LocalIOS27Theme.current
    CurationSheet("Ajustar foto do perfil", onDismiss, busy = busy, compact = true, glass = false, editorialHeader = true) {
        Column(
            modifier = Modifier.align(Alignment.CenterHorizontally).widthIn(max = 460.dp)
                .fillMaxWidth().weight(1f, fill = false).background(theme.bgPrimary)
                .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Visor interativo com gestos de pinça/arraste + máscara circular de prévia
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .curationPickerCard()
                    .onSizeChanged { viewportSize = it }
                    .pointerInput(bitmap, viewportSidePx, motion.reduced, busy) {
                        if (busy) return@pointerInput
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            settleJob?.cancel()
                            var totalPan = Offset.Zero
                            var totalZoom = 1f
                            var claimed = false
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.changes.none { it.pressed } || event.changes.any { it.isConsumed }) break
                                    val zoom = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = false)
                                    totalPan += pan
                                    totalZoom *= zoom
                                    if (!claimed) claimed = totalPan.getDistance() > viewConfiguration.touchSlop ||
                                        kotlin.math.abs(1f - totalZoom) * viewportSidePx > viewConfiguration.touchSlop
                                    if (claimed) {
                                        val nextZoom = (framing.zoom * zoom).coerceIn(1f, 4f)
                                        val center = Offset(viewportSidePx / 2f, viewportSidePx / 2f)
                                        val candidate = zoomAroundCentroid(framing.offset(viewportSide), centroid - center, pan, framing.zoom, nextZoom)
                                        val clamped = clampOffset(candidate, nextZoom)
                                        val excess = candidate - clamped
                                        val resistance = if (motion.reduced) Offset.Zero else Offset(
                                            sheetResistance(-kotlin.math.abs(excess.x), viewportSidePx) * -kotlin.math.sign(excess.x),
                                            sheetResistance(-kotlin.math.abs(excess.y), viewportSidePx) * -kotlin.math.sign(excess.y)
                                        )
                                        framing.move(clamped + resistance, viewportSide)
                                        framing.zoom = nextZoom
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            } finally {
                                val previous = framing.offset(viewportSide)
                                val target = clampOffset(previous, framing.zoom)
                                if (previous != target) {
                                    settleJob = scope.launch {
                                        val animation = Animatable(previous, Offset.VectorConverter)
                                        if (motion.reduced) framing.move(target, viewportSide)
                                        else animation.animateTo(target, motion.spring(dampingRatio = 1f, stiffness = 500f)) {
                                            framing.move(value, viewportSide)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    .testTag("avatar_crop_viewport"),
                contentAlignment = Alignment.Center
            ) {
                val fitScale = min(viewportSidePx / srcW, viewportSidePx / srcH).coerceAtLeast(0.0001f)

                Image(
                    bitmap = imageBitmap,
                    contentDescription = "Foto selecionada para recorte",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val relativeScale = (baseScale * framing.zoom) / fitScale
                            val panOffset = framing.offset(viewportSide)
                            scaleX = relativeScale
                            scaleY = relativeScale
                            translationX = panOffset.x
                            translationY = panOffset.y
                        }
                )

                // Máscara escura externa com recorte circular transparente (BlendMode.Clear) + anel de prévia
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                        }
                ) {
                    val canvasCenter = Offset(size.width / 2f, size.height / 2f)
                    val r = min(size.width, size.height) * 0.41f

                    // Escurece a área fora do círculo mantendo contexto visual
                    drawRect(color = Color.Black.copy(alpha = 0.62f))

                    // Abre o círculo de prévia transparente
                    drawCircle(
                        color = Color.Transparent,
                        radius = r,
                        center = canvasCenter,
                        blendMode = BlendMode.Clear
                    )

                    // Grades sutis de auxílio dentro do círculo
                    val gridColor = Color.White.copy(alpha = 0.16f)
                    val third = (r * 2f) / 3f
                    val left = canvasCenter.x - r
                    val top = canvasCenter.y - r
                    for (i in 1..2) {
                        val x = left + third * i
                        val y = top + third * i
                        drawLine(
                            color = gridColor,
                            start = Offset(x, canvasCenter.y - r * 0.86f),
                            end = Offset(x, canvasCenter.y + r * 0.86f),
                            strokeWidth = 1.dp.toPx()
                        )
                        drawLine(
                            color = gridColor,
                            start = Offset(canvasCenter.x - r * 0.86f, y),
                            end = Offset(canvasCenter.x + r * 0.86f, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    // Anel principal do círculo de prévia
                    drawCircle(
                        color = Color.White.copy(alpha = 0.90f),
                        radius = r,
                        center = canvasCenter,
                        style = Stroke(width = 2.2.dp.toPx())
                    )

                    // Anel tracejado interno sutil
                    drawCircle(
                        color = s.accentColor.copy(alpha = 0.55f),
                        radius = r - 4.dp.toPx(),
                        center = canvasCenter,
                        style = Stroke(
                            width = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                        )
                    )
                }

                // Selo informativo na base do visor
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp)
                        .clip(ContinuousCapsule)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .border(0.6.dp, Color.White.copy(alpha = 0.20f), ContinuousCapsule)
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "Círculo de prévia • ${(framing.zoom * 100).roundToInt()}%",
                        fontSize = 11.sp,
                        fontFamily = SpaceGroteskTabularFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                }
            }

            Text("Arraste e dê zoom para enquadrar no círculo", color = theme.textSecondary)

            // Controle deslizante de Zoom + Miniatura real da prévia circular
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .curationPickerCard()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Miniatura ao vivo do avatar circular final
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1A1B20))
                        .border(1.5.dp, s.accentColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    val miniSidePx = 52f
                    val ratio = if (circleDiameterPx > 0f) miniSidePx / circleDiameterPx else 1f
                    val fitScale = min(viewportSidePx / srcW, viewportSidePx / srcH).coerceAtLeast(0.0001f)
                    val viewportToCircleRatio = if (circleDiameterPx > 0f) viewportSidePx / circleDiameterPx else 1f

                    Image(
                        bitmap = imageBitmap,
                        contentDescription = "Mini prévia circular",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val relativeScale = (baseScale * framing.zoom) / fitScale
                                val panOffset = framing.offset(viewportSide)
                                scaleX = relativeScale * viewportToCircleRatio
                                scaleY = relativeScale * viewportToCircleRatio
                                translationX = panOffset.x * ratio * density
                                translationY = panOffset.y * ratio * density
                            }
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Zoom da foto",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = theme.textPrimary
                        )
                        Text(
                            text = String.format(java.util.Locale.US, "%.1fx", framing.zoom),
                            fontSize = 12.sp,
                            fontFamily = SpaceGroteskTabularFamily,
                            fontWeight = FontWeight.Bold,
                            color = s.accentColor
                        )
                    }
                    AppleSlider(
                        value = framing.zoom,
                        onValueChange = { nextZoom ->
                            settleJob?.cancel()
                            val clampedZoom = nextZoom.coerceIn(1f, 4f)
                            framing.zoom = clampedZoom
                            framing.move(clampOffset(framing.offset(viewportSide), clampedZoom), viewportSide)
                        },
                        valueRange = 1f..4f,
                        enabled = !busy,
                        activeTrackColor = s.accentColor,
                        controlModifier = Modifier
                            .semantics { contentDescription = "Zoom da foto" }
                            .testTag("avatar_zoom_slider")
                    )
                }
            }

            CropPositionControls(framing.offset(viewportSide), positionLimit(framing.zoom), {
                settleJob?.cancel()
                framing.move(it, viewportSide)
            }, theme.textPrimary, enabled = !busy)
        }
        Column(Modifier.fillMaxWidth().background(theme.bgPrimary).padding(horizontal = 16.dp)) {
            ProfileCropActions(
                label = "Usar foto",
                tag = "confirm_crop_avatar_button",
                canConfirm = viewportSide > 0,
                busy = busy,
                error = storageError ?: error,
                onReset = {
                    settleJob?.cancel()
                    framing.reset()
                },
                onCancel = onDismiss,
                resetTag = "reset_crop_avatar_button",
                cancelTag = "cancel_crop_avatar_button"
            ) {
                if (rendering || savingResult) return@ProfileCropActions
                settleJob?.cancel()
                val zoom = framing.zoom
                val pan = clampOffset(framing.offset(viewportSide), zoom)
                framing.move(pan, viewportSide)
                rendering = true
                error = null
                scope.launch {
                    try {
                        val cropped = withContext(Dispatchers.Default) {
                            renderCroppedAvatarBase64(bitmap, viewportSidePx, circleRadiusPx, zoom, pan)
                        }
                        onConfirmCrop(cropped)
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Exception) {
                        error = "Não foi possível preparar a foto. Tente novamente."
                    } catch (_: OutOfMemoryError) {
                        error = "Não foi possível preparar a foto. Escolha outra imagem."
                    } finally {
                        rendering = false
                    }
                }
            }
        }
    }
}
