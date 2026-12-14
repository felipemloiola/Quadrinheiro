package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalIOS27Theme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

internal fun renderBannerCrop(bitmap: Bitmap, viewport: IntSize, zoom: Float, offset: Offset): String {
    val base = max(viewport.width.toFloat()/bitmap.width, viewport.height.toFloat()/bitmap.height)
    val output = Bitmap.createBitmap(1200,400,Bitmap.Config.ARGB_8888)
    val ratio=1200f/viewport.width
    val matrix=Matrix().apply {
        postTranslate(-bitmap.width/2f,-bitmap.height/2f);postScale(base*zoom,base*zoom)
        postTranslate(viewport.width/2f+offset.x,viewport.height/2f+offset.y);postScale(ratio,ratio)
    }
    try {
        Canvas(output).drawBitmap(bitmap,matrix,Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        val bytes = ByteArrayOutputStream()
        var quality = 88
        do {
            bytes.reset()
            check(output.compress(Bitmap.CompressFormat.JPEG, quality, bytes))
            quality -= 8
        } while (bytes.size() > 149_000 && quality >= 0)
        check(bytes.size() <= 149_000)
        return "data:image/jpeg;base64," + Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
    } finally {
        output.recycle()
    }
}

@Composable
fun BannerCropModal(
    bitmap: Bitmap,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    savingResult: Boolean = false,
    storageError: String? = null
) {
    val t=LocalIOS27Theme.current;val scope=rememberCoroutineScope()
    val framing = rememberProfileCropFraming()
    val preview = remember(bitmap) { bitmap.asImageBitmap() }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var rendering by remember { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val busy = rendering || savingResult
    fun positionLimit(z: Float): Offset {
        val base=max(viewport.width.toFloat()/bitmap.width,viewport.height.toFloat()/bitmap.height)
        val dx=max(0f,(bitmap.width*base*z-viewport.width)/2f);val dy=max(0f,(bitmap.height*base*z-viewport.height)/2f)
        return Offset(dx, dy)
    }
    fun clamp(candidate: Offset, z: Float): Offset = positionLimit(z).let {
        Offset(candidate.x.coerceIn(-it.x, it.x), candidate.y.coerceIn(-it.y, it.y))
    }
    CurationSheet("Ajustar banner", onDismiss, busy = busy, compact = true, glass = false, editorialHeader = true) {
        Column(Modifier.fillMaxWidth().weight(1f, fill = false).background(t.bgPrimary)
            .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).testTag("banner_crop"),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.fillMaxWidth().aspectRatio(3f).curationPickerCard().onSizeChanged { viewport=it }.pointerInput(bitmap, busy) {
                if (busy) return@pointerInput
                detectTransformGestures { centroid,pan,change,_ ->
                    if (viewport.width == 0) return@detectTransformGestures
                    val next = (framing.zoom * change).coerceIn(1f, 4f)
                    val center = Offset(viewport.width / 2f, viewport.height / 2f)
                    val offset = zoomAroundCentroid(framing.offset(viewport.width), centroid - center, pan, framing.zoom, next)
                    framing.move(clamp(offset, next), viewport.width)
                    framing.zoom = next
                }
            }) {
                Image(preview, "Prévia do banner", Modifier.fillMaxSize().graphicsLayer {
                    val offset = framing.offset(viewport.width)
                    scaleX = framing.zoom
                    scaleY = framing.zoom
                    translationX = offset.x
                    translationY = offset.y
                }, contentScale = ContentScale.Crop)
            }
            Text("Arraste para enquadrar. Use dois dedos para ampliar.",style=MaterialTheme.typography.bodySmall,color=t.textSecondary)
            val zoomLabel = Modifier.semantics { contentDescription = "Zoom do banner" }
            AppleSlider(
                value = framing.zoom,
                onValueChange = {
                    framing.zoom = it
                    framing.move(clamp(framing.offset(viewport.width), it), viewport.width)
                },
                valueRange = 1f..4f,
                controlModifier = zoomLabel,
                enabled = !busy
            )
            CropPositionControls(framing.offset(viewport.width), positionLimit(framing.zoom),
                { framing.move(it, viewport.width) }, t.textPrimary, enabled = !busy)
            ProfileCropActions(
                label = "Usar banner",
                tag = "confirm_crop_banner_button",
                canConfirm = viewport.width > 0,
                busy = busy,
                error = storageError ?: error,
                onReset = framing::reset,
                onCancel = onDismiss
            ) {
                if (rendering || savingResult) return@ProfileCropActions
                rendering = true
                error = null
                val cropViewport = viewport
                val cropZoom = framing.zoom
                val cropOffset = clamp(framing.offset(viewport.width), cropZoom)
                scope.launch {
                    try {
                        val result = withContext(Dispatchers.Default) {
                            renderBannerCrop(bitmap, cropViewport, cropZoom, cropOffset)
                        }
                        onConfirm(result)
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Exception) {
                        error = "Não foi possível preparar o banner. Tente novamente."
                    } catch (_: OutOfMemoryError) {
                        error = "Não foi possível preparar o banner. Escolha outra imagem."
                    } finally {
                        rendering = false
                    }
                }
            }
        }
    }
}

@Stable
internal class ProfileCropFraming(zoom: Float = 1f, x: Float = 0f, y: Float = 0f) {
    var zoom by mutableFloatStateOf(zoom)
    private var relativeX by mutableFloatStateOf(x)
    private var relativeY by mutableFloatStateOf(y)

    fun offset(width: Int) = Offset(relativeX * width, relativeY * width)

    fun move(offset: Offset, width: Int) {
        if (width > 0) {
            relativeX = offset.x / width
            relativeY = offset.y / width
        }
    }

    fun reset() {
        zoom = 1f
        relativeX = 0f
        relativeY = 0f
    }

    companion object {
        val Saver = listSaver<ProfileCropFraming, Float>(
            save = { listOf(it.zoom, it.relativeX, it.relativeY) },
            restore = { ProfileCropFraming(it[0], it[1], it[2]) }
        )
    }
}

@Composable
internal fun rememberProfileCropFraming(): ProfileCropFraming = rememberSaveable(saver = ProfileCropFraming.Saver) {
    ProfileCropFraming()
}

@Composable
internal fun ProfileCropActions(
    label: String,
    tag: String,
    canConfirm: Boolean,
    busy: Boolean,
    error: String?,
    onReset: () -> Unit,
    onCancel: () -> Unit,
    resetTag: String = "reset_crop_banner_button",
    cancelTag: String = "cancel_crop_banner_button",
    onConfirm: () -> Unit
) {
    val theme = LocalIOS27Theme.current
    Column(Modifier.fillMaxWidth()) {
        if (error != null || busy) Text(
            error ?: "Preparando imagem…",
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = theme.textSecondary
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onCancel, modifier = Modifier.testTag(cancelTag), enabled = !busy) {
                Text("Cancelar", color = theme.textSecondary)
            }
            TextButton(onReset, modifier = Modifier.testTag(resetTag), enabled = !busy) {
                Text("Redefinir", color = theme.textPrimary)
            }
            // Keep the full action available when large type leaves no room for the label.
            val enabled = !busy && canConfirm
            if (LocalDensity.current.fontScale >= 1.25f) {
                FilledIconButton(onConfirm, modifier = Modifier.size(48.dp).testTag(tag), enabled = enabled) {
                    Icon(Icons.Default.Check, label)
                }
            } else {
                Button(onConfirm, modifier = Modifier.testTag(tag), enabled = enabled) { Text(label) }
            }
        }
    }
}
