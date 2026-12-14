package com.example.ui.components

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas as AndroidCanvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.Coil
import coil.request.ImageRequest
import com.example.MainActivity
import com.example.R
import com.example.model.AppSettings
import com.example.model.AppleAvatarPreset
import com.example.model.AuthUiState
import com.example.model.ComicEntry
import com.example.model.ComicMoment
import com.example.model.ReaderProfile
import com.example.model.ReadingStatus
import com.example.model.UserProfile
import com.example.ui.screens.rememberAppleFitnessPalette
import com.example.ui.theme.AppTheme
import com.example.ui.theme.LocalAppleMaterials
import com.example.ui.theme.LocalIOS27Theme
import com.example.viewmodel.QuadrinheiroViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin

/**
 * Modelos de Cards de Exportação e Compartilhamento Social (Estilo Apple Music Replay / Apple Books / Letterboxd):
 * - A. COMPLETED_READING: Card "Leitura Concluída" (Padrão 9:16 para Stories / Status ou 1:1 para Feed)
 * - B. EPIC_MOMENT: Card "Citação / Momento Épico" (ComicMoments com tag, página e miniatura da capa)
 * - C. GOAL_SUMMARY: Card "Resumo da Meta Anual / Mensal" (Anéis de Atividade, % no ano e páginas lidas)
 */
enum class SocialShareCardType(val id: String, val label: String) {
    COMIC("comic", "HQ"),
    COMPLETED_READING("completed", "Concluída"),
    EPIC_MOMENT("moment", "Momento"),
    GOAL_SUMMARY("goals", "Metas")
}

/**
 * Proporções de exportação offscreen em alta definição:
 * - STORIES_9_16: 1080x1920 (Padrão para Instagram Stories, WhatsApp Status, TikTok)
 * - FEED_1_1: 1080x1080 (Quadrado para Feed, Twitter/X, Threads)
 */
enum class SocialShareAspectRatio(
    val id: String,
    val label: String,
    val widthPx: Int,
    val heightPx: Int,
    val aspectRatio: Float
) {
    STORIES_9_16("stories", "Stories 9:16", 1080, 1920, 9f / 16f),
    FEED_1_1("feed", "Feed 1:1", 1080, 1080, 1f)
}

@Immutable
data class SocialShareRequest(
    val initialCardType: SocialShareCardType = SocialShareCardType.COMPLETED_READING,
    val comic: ComicEntry? = null,
    val initialMomentId: String? = null,
    val initialGoalPeriod: String = "ANNUAL",
    val sessionOwner: String? = null
) {
    // Goal entry points provide ambient context. They do not request a particular edition.
    internal val targetComic: ComicEntry? get() = comic.takeUnless { initialCardType == SocialShareCardType.GOAL_SUMMARY }
}

/**
 * Tags editoriais predefinidas para os Momentos Épicos & Citações.
 */
val PREDEFINED_MOMENT_TAGS = listOf(
    "⚡ Momento Épico",
    "🔥 Batalha Histórica",
    "💬 Diálogo Marcante",
    "🎨 Arte Inesquecível",
    "🤯 Plot Twist"
)

/**
 * Resolve a cor atmosférica profunda derivada da capa da HQ (ex.: Batman: Ano Um -> Vermelho-Carmim profundo).
 */
fun resolveAtmosphericAuraForComic(comic: ComicEntry?, sampledColor: Color?, fallbackAccent: Color): Color {
    if (sampledColor != null) return sampledColor
    if (comic == null) return fallbackAccent
    val t = comic.displayTitle
    return when {
        t.contains("Ano Um", ignoreCase = true) ||
            t.contains("Year One", ignoreCase = true) ||
            t.contains("Vitória Sombria", ignoreCase = true) ||
            t.contains("Dark Victory", ignoreCase = true) ||
            t.contains("Batman", ignoreCase = true) -> Color(0xFFE11D48) // Aura vermelho-carmim profunda
        t.contains("Watchmen", ignoreCase = true) -> Color(0xFFF59E0B)
        t.contains("Sandman", ignoreCase = true) -> Color(0xFF8B5CF6)
        t.contains("Berserk", ignoreCase = true) -> Color(0xFFDC2626)
        t.contains("Akira", ignoreCase = true) ||
            t.contains("Demolidor", ignoreCase = true) ||
            t.contains("Daredevil", ignoreCase = true) -> Color(0xFFEF4444)
        t.contains("Saga", ignoreCase = true) ||
            t.contains("X-Men", ignoreCase = true) -> Color(0xFFF97316)
        t.contains("Monstro do Pântano", ignoreCase = true) ||
            t.contains("Swamp Thing", ignoreCase = true) -> Color(0xFF10B981)
        comic.publisher.contains("DC", ignoreCase = true) ||
            comic.publisher.contains("Vertigo", ignoreCase = true) -> Color(0xFFE11D48)
        comic.publisher.contains("Marvel", ignoreCase = true) -> Color(0xFFEF4444)
        comic.genre.contains("Mangá", ignoreCase = true) ||
            comic.genre.contains("Manga", ignoreCase = true) -> Color(0xFFEC4899)
        else -> fallbackAccent
    }
}

internal object SocialCardExporter {

    private const val SHARED_CARDS_SUBDIR = "shared_cards"

    fun renderHighResolutionCardBitmap(
        facts: ShareCardFacts,
        aspectRatio: SocialShareAspectRatio,
        profile: ReaderProfile,
        auraColor: Color,
        starColor: Color,
        coverBitmap: Bitmap? = null,
        avatarBitmap: Bitmap? = null,
        customBoldTypeface: Typeface? = null
    ): Bitmap {
        val w = aspectRatio.widthPx
        val h = aspectRatio.heightPx
        val isStories = aspectRatio == SocialShareAspectRatio.STORIES_9_16
        val output = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(output)
        val boldTypeface = customBoldTypeface ?: Typeface.create("sans-serif", Typeface.BOLD)
        val gradient = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                intArrayOf(
                    mixColors(Color(0xFF4A5868), auraColor, 0.36f).toArgb(),
                    mixColors(Color(0xFF252D36), auraColor, 0.20f).toArgb(),
                    Color(0xFF0A0C0F).toArgb(), android.graphics.Color.BLACK
                ),
                floatArrayOf(0f, 0.50f, 0.86f, 1f), Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), gradient)
        val goals = facts.goals
        if (goals != null) {
            drawGoalSummaryCanvas(canvas, w, isStories, facts.title, goals, profile, auraColor, avatarBitmap, boldTypeface)
        } else {
            drawComicCanvas(canvas, w, isStories, facts, profile, auraColor, starColor, coverBitmap, avatarBitmap, boldTypeface)
        }
        return output
    }

    private fun drawComicCanvas(
        canvas: AndroidCanvas,
        w: Int,
        isStories: Boolean,
        facts: ShareCardFacts,
        profile: ReaderProfile,
        auraColor: Color,
        starColor: Color,
        coverBitmap: Bitmap?,
        avatarBitmap: Bitmap?,
        boldTypeface: Typeface
    ) {
        val cx = w / 2f
        val isMoment = facts.type == SocialShareCardType.EPIC_MOMENT
        val coverW = when {
            isMoment && isStories -> 510f
            isMoment -> 312f
            isStories -> 655f
            else -> 374f
        }
        val coverTop = if (isStories) 290f else 112f
        val coverRect = RectF(cx - coverW / 2f, coverTop, cx + coverW / 2f, coverTop + coverW * 1.5f)
        drawLetterboxdPosterCoverOnCanvas(canvas, coverRect, coverBitmap, facts.title, auraColor)

        if (facts.type != SocialShareCardType.COMIC) {
            val avatarRadius = if (isStories) 60f else 37f
            drawOverlappingCircularAvatarOnCanvas(
                canvas, cx, coverTop - avatarRadius / 2f, avatarRadius, profile, avatarBitmap, auraColor, boldTypeface
            )
        }

        val contentWidth = w - 160
        var y = coverRect.bottom + if (isStories) 42f else 26f
        if (facts.type == SocialShareCardType.COMPLETED_READING) {
            y += drawCardText(canvas, "Concluída", y, w, contentWidth, if (isStories) 28f else 22f, boldTypeface, secondary = true)
            y += if (isStories) 14f else 8f
        }
        y += drawCardText(canvas, facts.title, y, w, contentWidth, if (isStories) 55f else 38f, boldTypeface, lines = 2)
        listOfNotNull(facts.detail, facts.progress).forEach {
            y += if (isStories) 14f else 8f
            y += drawCardText(canvas, it, y, w, contentWidth, if (isStories) 32f else 24f, boldTypeface, secondary = true, lines = 2)
        }
        facts.quote?.let {
            y += if (isStories) 30f else 20f
            y += drawCardText(
                canvas, "“$it”", y, w, contentWidth, if (isStories) 38f else 26f,
                Typeface.create(Typeface.SERIF, Typeface.ITALIC), lines = if (isStories) 4 else 3
            )
        }
        facts.rating?.let {
            y += if (isStories) 46f else 31f
            drawLetterboxdStarRowOnCanvas(
                canvas, cx, y, it, starColor, if (isStories) 14.5f else 10.5f, if (isStories) 32.25f else 24f
            )
            y += if (isStories) 21f else 15f
        }
        drawLetterboxdBrandLockupOnCanvas(canvas, cx, y + if (isStories) 61f else 44f, isStories, boldTypeface)
    }

    private fun drawGoalSummaryCanvas(
        canvas: AndroidCanvas,
        w: Int,
        isStories: Boolean,
        title: String,
        goals: ShareGoalFacts,
        profile: ReaderProfile,
        auraColor: Color,
        avatarBitmap: Bitmap?,
        boldTypeface: Typeface
    ) {
        val cx = w / 2f
        val contentWidth = w - 160
        val avatarY = if (isStories) 368f else 207f
        val ringY = if (isStories) 854f else 484f
        drawOverlappingCircularAvatarOnCanvas(
            canvas, cx, avatarY, if (isStories) 63f else 44f, profile, avatarBitmap, auraColor, boldTypeface
        )
        drawCardText(canvas, title, avatarY + if (isStories) 117f else 85f, w, contentWidth, if (isStories) 56f else 40f, boldTypeface)

        val pct = goals.progressPercent
        val y = if (pct != null) {
            val radius = if (isStories) 224f else 136f
            val ring = RectF(cx - radius, ringY - radius, cx + radius, ringY + radius)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = if (isStories) 52f else 35f
                strokeCap = Paint.Cap.ROUND
                color = auraColor.copy(alpha = 0.30f).toArgb()
            }
            canvas.drawOval(ring, paint)
            paint.color = auraColor.toArgb()
            if (pct > 0) canvas.drawArc(ring, -90f, pct.coerceAtMost(100) * 3.6f, false, paint)
            drawCardText(canvas, "$pct%", ringY - if (isStories) 45f else 30f, w, contentWidth, if (isStories) 85f else 56f, boldTypeface)
            ringY + radius + if (isStories) 115f else 74f
        } else {
            ringY - if (isStories) 30f else 22f
        }
        drawCardText(canvas, goals.pageSummary, y, w, contentWidth, if (isStories) 52f else 36f, boldTypeface)
        val subY = y + if (isStories) 88f else 56f
        drawCardText(canvas, goals.workSummary, subY, w, contentWidth, if (isStories) 32f else 28f, boldTypeface, secondary = true)
        drawLetterboxdBrandLockupOnCanvas(canvas, cx, subY + if (isStories) 138f else 92f, isStories, boldTypeface)
    }

    private fun drawCardText(
        canvas: AndroidCanvas,
        text: String,
        top: Float,
        canvasWidth: Int,
        width: Int,
        size: Float,
        boldTypeface: Typeface,
        secondary: Boolean = false,
        lines: Int = 1
    ): Int {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (secondary) android.graphics.Color.argb(215, 232, 236, 244) else android.graphics.Color.WHITE
            textSize = size
            typeface = boldTypeface
        }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(lines)
            .setEllipsize(android.text.TextUtils.TruncateAt.END)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate((canvasWidth - width) / 2f, top)
        layout.draw(canvas)
        canvas.restore()
        return layout.height
    }

    /**
     * Desenha o pôster / capa no estilo Letterboxd (cantos arredondados de 22f em 1080p, sombra difusa natural e sem borda branca).
     */
    private fun drawLetterboxdPosterCoverOnCanvas(
        canvas: AndroidCanvas,
        rect: RectF,
        coverBitmap: Bitmap?,
        title: String,
        auraColor: Color,
        cornerRadius: Float = 22f
    ) {
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(125, 0, 0, 0)
            maskFilter = BlurMaskFilter(32f, BlurMaskFilter.Blur.NORMAL)
        }
        val shadowRect = RectF(rect.left - 4f, rect.top + 6f, rect.right + 4f, rect.bottom + 14f)
        canvas.drawRoundRect(shadowRect, cornerRadius, cornerRadius, shadowPaint)

        val clipPath = AndroidPath().apply {
            addRoundRect(rect, cornerRadius, cornerRadius, AndroidPath.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        if (coverBitmap != null && !coverBitmap.isRecycled) {
            val srcRatio = coverBitmap.width.toFloat() / coverBitmap.height.coerceAtLeast(1).toFloat()
            val dstRatio = rect.width() / rect.height()
            val srcRect = if (srcRatio > dstRatio) {
                val cropW = (coverBitmap.height * dstRatio).toInt()
                val left = (coverBitmap.width - cropW) / 2
                Rect(left, 0, left + cropW, coverBitmap.height)
            } else {
                val cropH = (coverBitmap.width / dstRatio).toInt()
                val top = (coverBitmap.height - cropH) / 2
                Rect(0, top, coverBitmap.width, top + cropH)
            }
            val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(coverBitmap, srcRect, rect, bmpPaint)
        } else {
            val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    intArrayOf(
                        auraColor.toArgb(),
                        mixColors(Color(0xFF14141D), auraColor, 0.35f).toArgb()
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(rect, fallbackPaint)

            val tPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textSize = rect.width() * 0.10f
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(title.take(18), rect.centerX(), rect.centerY(), tPaint)
        }
        canvas.restore()
    }

    /**
     * Desenha o avatar circular do usuário sobreposto na borda superior central do pôster (estilo Letterboxd).
     * SEM BORDA / CONTORNO ao redor da foto, 100% idêntico ao original Letterboxd!
     */
    private fun drawOverlappingCircularAvatarOnCanvas(
        canvas: AndroidCanvas,
        cx: Float,
        cy: Float,
        radius: Float,
        profile: ReaderProfile,
        avatarBitmap: Bitmap?,
        accentColor: Color,
        boldTypeface: Typeface = Typeface.create("sans-serif", Typeface.BOLD)
    ) {
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(115, 0, 0, 0)
            maskFilter = BlurMaskFilter(16f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawCircle(cx, cy + 3f, radius, shadowPaint)

        val clipPath = AndroidPath().apply {
            addCircle(cx, cy, radius, AndroidPath.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        val dstRect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        if (avatarBitmap != null && !avatarBitmap.isRecycled) {
            val minDim = minOf(avatarBitmap.width, avatarBitmap.height).coerceAtLeast(1)
            val left = (avatarBitmap.width - minDim) / 2
            val top = (avatarBitmap.height - minDim) / 2
            val srcRect = Rect(left, top, left + minDim, top + minDim)
            val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(avatarBitmap, srcRect, dstRect, bmpPaint)
        } else {
            val preset = AppleAvatarPreset.fromId(profile.avatarPreset)
            val startC = if (preset == AppleAvatarPreset.THEME) accentColor else preset.startColor
            val endC = if (preset == AppleAvatarPreset.THEME) mixColors(accentColor, Color(0xFF1E293B), 0.45f) else preset.endColor
            val gradPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    dstRect.left, dstRect.top, dstRect.right, dstRect.bottom,
                    intArrayOf(startC.toArgb(), endC.toArgb()),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(dstRect, gradPaint)

            val initial = (profile.name.trim().firstOrNull()?.uppercaseChar() ?: '•').toString()
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textSize = radius * 0.90f
                typeface = boldTypeface
                textAlign = Paint.Align.CENTER
            }
            val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(initial, cx, textY, textPaint)
        }
        canvas.restore()
    }

    /**
     * Desenha a fileira de estrelas na cor selecionada pelo usuário no app.
     */
    private fun drawLetterboxdStarRowOnCanvas(
        canvas: AndroidCanvas,
        cx: Float,
        cy: Float,
        rating: Float,
        starColor: Color,
        starRadius: Float,
        starSpacing: Float
    ) {
        val count = kotlin.math.ceil(rating).toInt()
        val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = starColor.toArgb()
        }

        val totalWidth = (count - 1) * starSpacing
        val startX = cx - totalWidth / 2f

        for (i in 0 until count) {
            val starCx = startX + i * starSpacing
            val fill = (rating - i).coerceIn(0f, 1f)
            val path = createFivePointStarPath(starCx, cy, starRadius, starRadius * 0.42f)
            if (fill < 1f) {
                canvas.save()
                canvas.clipRect(starCx - starRadius, cy - starRadius, starCx - starRadius + 2f * starRadius * fill, cy + starRadius)
                canvas.drawPath(path, starPaint)
                canvas.restore()
            } else {
                canvas.drawPath(path, starPaint)
            }
        }
    }

    private fun createFivePointStarPath(
        cx: Float,
        cy: Float,
        outerRadius: Float,
        innerRadius: Float
    ): AndroidPath {
        val path = AndroidPath()
        val startAngle = -Math.PI / 2.0
        val step = Math.PI / 5.0
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) outerRadius else innerRadius
            val angle = startAngle + i * step
            val x = (cx + cos(angle) * r).toFloat()
            val y = (cy + sin(angle) * r).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }

    /**
     * Desenha a marca/logo do Quadrinheiro em vetor diretamente no Canvas:
     * As 3 facetas geométricas originais com seus gradientes característicos,
     * SEM nenhum fundo quadrado (transparente, exatamente como a logo do Letterboxd).
     */
    private fun drawQuadrinheiroLogoMarkOnCanvas(
        canvas: AndroidCanvas,
        left: Float,
        top: Float,
        size: Float
    ) {
        val glyphW = 60.7f
        val glyphH = 57.4f
        val scale = (size / maxOf(glyphW, glyphH)) * 0.96f
        val offsetX = left - 25.0f * scale + (size - glyphW * scale) / 2f
        val offsetY = top - 26.3f * scale + (size - glyphH * scale) / 2f

        // Faceta 1: Rosa Carmim
        val p1 = AndroidPath().apply {
            moveTo(offsetX + 44.8f * scale, offsetY + 26.3f * scale)
            lineTo(offsetX + 28.9f * scale, offsetY + 32.9f * scale)
            lineTo(offsetX + 25.0f * scale, offsetY + 54.0f * scale)
            lineTo(offsetX + 31.6f * scale, offsetY + 75.1f * scale)
            lineTo(offsetX + 39.5f * scale, offsetY + 69.8f * scale)
            lineTo(offsetX + 42.8f * scale, offsetY + 60.6f * scale)
            lineTo(offsetX + 40.1f * scale, offsetY + 52.7f * scale)
            lineTo(offsetX + 43.4f * scale, offsetY + 39.5f * scale)
            close()
        }
        val paint1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                offsetX + 25f * scale, offsetY + 26.3f * scale,
                offsetX + 44.8f * scale, offsetY + 75.1f * scale,
                intArrayOf(Color(0xFFFF1493).toArgb(), Color(0xFFE11D48).toArgb(), Color(0xFF881337).toArgb()),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(p1, paint1)

        // Faceta 2: Ouro/Laranja Solar
        val p2 = AndroidPath().apply {
            moveTo(offsetX + 49.4f * scale, offsetY + 26.3f * scale)
            lineTo(offsetX + 67.2f * scale, offsetY + 26.3f * scale)
            lineTo(offsetX + 80.4f * scale, offsetY + 35.5f * scale)
            lineTo(offsetX + 80.4f * scale, offsetY + 50.7f * scale)
            lineTo(offsetX + 63.9f * scale, offsetY + 50.7f * scale)
            lineTo(offsetX + 61.9f * scale, offsetY + 44.8f * scale)
            lineTo(offsetX + 53.3f * scale, offsetY + 38.8f * scale)
            lineTo(offsetX + 48.1f * scale, offsetY + 39.5f * scale)
            close()
        }
        val paint2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                offsetX + 49.4f * scale, offsetY + 26.3f * scale,
                offsetX + 80.4f * scale, offsetY + 50.7f * scale,
                intArrayOf(Color(0xFFFFD000).toArgb(), Color(0xFFFF9100).toArgb(), Color(0xFFFF3D00).toArgb()),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(p2, paint2)

        // Faceta 3: Safira/Ciano
        val p3 = AndroidPath().apply {
            moveTo(offsetX + 63.9f * scale, offsetY + 55.3f * scale)
            lineTo(offsetX + 79.1f * scale, offsetY + 55.3f * scale)
            lineTo(offsetX + 76.4f * scale, offsetY + 63.9f * scale)
            lineTo(offsetX + 85.7f * scale, offsetY + 77.8f * scale)
            lineTo(offsetX + 83.7f * scale, offsetY + 83.7f * scale)
            lineTo(offsetX + 69.2f * scale, offsetY + 78.4f * scale)
            lineTo(offsetX + 55.3f * scale, offsetY + 80.4f * scale)
            lineTo(offsetX + 40.1f * scale, offsetY + 77.1f * scale)
            lineTo(offsetX + 46.1f * scale, offsetY + 65.9f * scale)
            lineTo(offsetX + 54.0f * scale, offsetY + 63.2f * scale)
            close()
        }
        val paint3 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                offsetX + 40.1f * scale, offsetY + 63.2f * scale,
                offsetX + 85.7f * scale, offsetY + 83.7f * scale,
                intArrayOf(Color(0xFF1E3A8A).toArgb(), Color(0xFF2563EB).toArgb(), Color(0xFF00B4D8).toArgb(), Color(0xFF00F5FF).toArgb()),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(p3, paint3)
    }

    /**
     * Desenha a assinatura inferior idêntica ao Letterboxd:
     * Linha 1: ────── ON ────── (alinhada exatamente à largura total da assinatura abaixo)
     * Linha 2: [Logo Quadrinheiro sem fundo] Quadrinheiro
     */
    private fun drawLetterboxdBrandLockupOnCanvas(
        canvas: AndroidCanvas,
        cx: Float,
        topY: Float,
        isStories: Boolean,
        boldTypeface: Typeface = Typeface.create("sans-serif", Typeface.BOLD)
    ) {
        // Primeiro mede a Linha 2 para que as linhas de "────── ON ──────" tenham exatamente a mesma largura total!
        val brandTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = if (isStories) 44f else 30f
            typeface = boldTypeface
            style = Paint.Style.FILL_AND_STROKE
            strokeWidth = if (isStories) 0.9f else 0.6f
            textAlign = Paint.Align.LEFT
            letterSpacing = -0.03f
        }
        val brandName = "Quadrinheiro"
        val brandTextW = brandTextPaint.measureText(brandName)

        val logoSize = if (isStories) 38f else 26f
        val logoToTextGap = if (isStories) 12f else 8f
        val totalLockupW = logoSize + logoToTextGap + brandTextW
        val startX = cx - totalLockupW / 2f
        val endX = cx + totalLockupW / 2f

        // Linha 1: ────── ON ──────
        val onTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(165, 255, 255, 255)
            textSize = if (isStories) 24f else 17f
            typeface = boldTypeface
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        val onTextY = topY - (onTextPaint.descent() + onTextPaint.ascent()) / 2f
        canvas.drawText("ON", cx, onTextY, onTextPaint)

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(115, 255, 255, 255)
            strokeWidth = if (isStories) 2.4f else 1.8f
            style = Paint.Style.STROKE
        }
        val gapFromText = if (isStories) 30f else 22f
        canvas.drawLine(startX, topY, cx - gapFromText, topY, linePaint)
        canvas.drawLine(cx + gapFromText, topY, endX, topY, linePaint)

        // Linha 2: Logo da marca (apenas a logo sem fundo quadrado) + "Quadrinheiro"
        val brandRowCy = topY + (if (isStories) 50f else 34f)
        val brandTextY = brandRowCy - (brandTextPaint.descent() + brandTextPaint.ascent()) / 2f
        val textBounds = android.graphics.Rect()
        brandTextPaint.getTextBounds(brandName, 0, brandName.length, textBounds)
        val textVisualCenterY = brandTextY + (textBounds.top + textBounds.bottom) / 2f + (if (isStories) 2.5f else 1.8f)

        drawQuadrinheiroLogoMarkOnCanvas(
            canvas = canvas,
            left = startX,
            top = textVisualCenterY - logoSize / 2f,
            size = logoSize
        )

        canvas.drawText(brandName, startX + logoSize + logoToTextGap, brandTextY, brandTextPaint)
    }

    internal fun mixColors(base: Color, overlay: Color, ratio: Float): Color {
        val r = ratio.coerceIn(0f, 1f)
        return Color(
            red = base.red * (1f - r) + overlay.red * r,
            green = base.green * (1f - r) + overlay.green * r,
            blue = base.blue * (1f - r) + overlay.blue * r,
            alpha = 1f
        )
    }

    fun saveBitmapToSharedCacheFile(context: Context, bitmap: Bitmap): File {
        com.example.data.CacheMaintenance.pruneSharedCards(context)
        val directory = File(context.cacheDir, SHARED_CARDS_SUBDIR).apply { mkdirs() }
        val file = File.createTempFile("quadrinheiro_card_", ".png", directory)
        try {
            file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            return file
        } catch (error: Exception) {
            file.delete()
            throw error
        }
    }

    fun createShareChooser(fileContext: Context, file: File, caption: String): Intent {
        val uri = FileProvider.getUriForFile(fileContext, "${fileContext.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, caption)
            clipData = ClipData.newRawUri("Cartão do Quadrinheiro", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(intent, "Compartilhar cartão").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    suspend fun saveBitmapToDeviceGallery(context: Context, bitmap: Bitmap, fileName: String, stillCurrent: () -> Boolean): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || !stillCurrent()) return false
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Quadrinheiro")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        var saved = false
        try {
            resolver.openOutputStream(uri)?.use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                ?: return false
            currentCoroutineContext().ensureActive()
            if (stillCurrent()) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                saved = resolver.update(uri, values, null, null) > 0
            }
            return saved
        } finally {
            if (!saved) runCatching { resolver.delete(uri, null, null) }
        }
    }
}

@Composable
fun SocialShareCardSheetModal(
    request: SocialShareRequest,
    allComics: List<ComicEntry>,
    profile: ReaderProfile,
    appSettings: AppSettings,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val model = if (LocalViewModelStoreOwner.current is MainActivity) viewModel<QuadrinheiroViewModel>() else null
    val owner = if (model == null) {
        "isolated"
    } else {
        val auth by model.authUiState.collectAsStateWithLifecycle()
        val user by model.currentUserProfile.collectAsStateWithLifecycle()
        val cloud by model.cloudUser.collectAsStateWithLifecycle()
        shareSessionOwner(auth, user, cloud?.uid)
    }
    val openingOwner = remember(request) { request.sessionOwner ?: owner }
    if (owner == null || owner != openingOwner) {
        val dismiss by rememberUpdatedState(onDismiss)
        LaunchedEffect(request, owner) { dismiss() }
        return
    }
    val target = request.targetComic
    val reading = remember(target, allComics) { findShareReading(target, allComics) }
    // Restore only choices made in this edition and this revision of the reading.
    key(openingOwner, target?.id, target?.externalId, request.initialMomentId, reading) {
        SocialShareSheetContent(request, allComics, reading, profile, appSettings, owner, {
            model == null || shareSessionOwner(model.authUiState.value, model.currentUserProfile.value, model.cloudUser.value?.uid) == owner
        }, onShowToast, onDismiss)
    }
}
private fun shareSessionOwner(auth: AuthUiState, user: UserProfile?, cloudUid: String?): String? = when (auth) {
    AuthUiState.Guest -> "guest_local"
    AuthUiState.Authenticated -> user?.uid?.takeIf { it.isNotBlank() } ?: cloudUid ?: "local_default"
    AuthUiState.Unauthenticated -> null
}

private data class ShareArtworkAssets(val cover: Bitmap?, val avatar: Bitmap?, val coverColor: Color?)
private data class SharePreview(val bitmap: Bitmap, val description: String)

@OptIn(ExperimentalCoroutinesApi::class)
private val shareRenderingDispatcher = Dispatchers.Default.limitedParallelism(1)

@Composable
private fun SocialShareSheetContent(
    request: SocialShareRequest,
    allComics: List<ComicEntry>,
    reading: ComicEntry?,
    profile: ReaderProfile,
    appSettings: AppSettings,
    owner: String,
    isCurrentOwner: () -> Boolean,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val scheme = LocalAppleMaterials.current.scheme
    val theme = LocalIOS27Theme.current
    val fitnessPalette = rememberAppleFitnessPalette()
    val target = request.targetComic
    val requestedMoment = request.initialMomentId?.let { id ->
        reading?.moments?.firstOrNull { it.id == id } ?: target?.moments?.firstOrNull { it.id == id }
    }
    val moments = (listOfNotNull(requestedMoment) + reading?.moments.orEmpty()).distinctBy { it.id }
    val types = shareCardTypes(target, reading, requestedMoment != null)
    var cardType by remember(request.initialCardType) { mutableStateOf(request.initialCardType.takeIf { it in types } ?: types.first()) }
    var aspect by remember { mutableStateOf(SocialShareAspectRatio.STORIES_9_16) }
    var period by remember(request.initialGoalPeriod) { mutableStateOf(ShareGoalPeriod.fromRequest(request.initialGoalPeriod)) }
    var moment by remember { mutableStateOf(requestedMoment ?: moments.firstOrNull().takeUnless { reading?.status == ReadingStatus.READING }) }
    var editedMoment by remember(moment) { mutableStateOf(moment) }
    val calendar = remember { Calendar.getInstance() }
    val facts = remember(request, allComics, profile.yearlyGoal, owner, cardType, period, editedMoment) {
        resolveShareCardFacts(
            request, owner, allComics, profile.yearlyGoal, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH) + 1,
            cardType, period, editedMoment, showReadingProgress = moment == null
        )
    } ?: return

    val comic = target.takeUnless { facts.type == SocialShareCardType.GOAL_SUMMARY }
    // Keep the URL tied to this edition. A matching title can refer to another edition's cover.
    val coverUrl = comic?.coverUrl?.trim()?.replace("http://", "https://")?.ifBlank {
        reading?.coverUrl?.trim()?.replace("http://", "https://").orEmpty()
    }.orEmpty()
    val avatarUrl = profile.avatarUrl.trim().takeUnless { facts.type == SocialShareCardType.COMIC }.orEmpty()
    var assets by remember(coverUrl, avatarUrl) { mutableStateOf<ShareArtworkAssets?>(null) }
    LaunchedEffect(coverUrl, avatarUrl) {
        val cover = loadShareBitmap(appContext, coverUrl, 720, 1080)
        val avatar = loadShareBitmap(appContext, avatarUrl, 240, 240)
        val color = cover?.let { AmbientImageProcessor.calculateAverageCoverColor(it) }
        assets = ShareArtworkAssets(cover, avatar, color)
    }

    val aura = resolveAtmosphericAuraForComic(comic, assets?.coverColor, fitnessPalette.moveRingColor)
    val starColor = if (!appSettings.shareStarsMatchTheme) {
        Color(0xFFFFD60A)
    } else {
        when (val appTheme = AppTheme.fromId(appSettings.themeId)) {
            AppTheme.WHITE -> Color.White
            AppTheme.BLACK -> if (appSettings.themeId == "SYSTEM_MONO" && theme.isDark) Color.White else Color(0xFFD4D4D8)
            else -> appTheme.swatchDark
        }
    }

    var closing by remember { mutableStateOf(false) }
    var preview by remember(facts, aspect, assets, aura, starColor, profile) { mutableStateOf<SharePreview?>(null) }
    var renderFailed by remember(facts, aspect, assets, aura, starColor, profile) { mutableStateOf(false) }
    LaunchedEffect(facts, aspect, assets, aura, starColor, profile, closing) {
        val loaded = assets ?: return@LaunchedEffect
        if (closing) return@LaunchedEffect
        try {
            val bitmap = withContext(shareRenderingDispatcher) {
                ensureActive()
                val font = ResourcesCompat.getFont(appContext, R.font.sf_pro_display_bold)
                SocialCardExporter.renderHighResolutionCardBitmap(facts, aspect, profile, aura, starColor, loaded.cover, loaded.avatar, font)
            }
            preview = SharePreview(bitmap, facts.description)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            renderFailed = true
        }
    }

    val latestPreview by rememberUpdatedState(preview)
    val latestOwnerCheck by rememberUpdatedState(isCurrentOwner)
    val showNotice by rememberUpdatedState(onShowToast)
    var isExporting by remember { mutableStateOf(false) }
    var pickedDocumentPreview by remember { mutableStateOf<SharePreview?>(null) }
    fun stillCurrent(value: SharePreview) = !closing && latestOwnerCheck() && latestPreview === value

    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val picked = pickedDocumentPreview
        pickedDocumentPreview = null
        if (uri == null || picked == null || !stillCurrent(picked)) {
            isExporting = false
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            try {
                val saved = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri)?.use {
                        picked.bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                    } == true
                }
                if (stillCurrent(picked)) showNotice(if (saved) "Imagem salva." else "Não foi possível salvar a imagem.")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (stillCurrent(picked)) showNotice("Não foi possível salvar a imagem.")
            } finally {
                isExporting = false
            }
        }
    }

    fun export(save: Boolean) {
        val current = preview ?: return
        if (isExporting || !stillCurrent(current)) return
        isExporting = true
        val filename = "Quadrinheiro_${System.currentTimeMillis()}.png"
        if (save && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            pickedDocumentPreview = current
            try {
                documentPicker.launch(filename)
            } catch (_: Exception) {
                pickedDocumentPreview = null
                isExporting = false
                showNotice("Não foi possível abrir o seletor de arquivos.")
            }
            return
        }
        scope.launch {
            var temporaryFile: File? = null
            var launched = false
            try {
                if (save) {
                    val saved = withContext(Dispatchers.IO) {
                        SocialCardExporter.saveBitmapToDeviceGallery(appContext, current.bitmap, filename) { stillCurrent(current) }
                    }
                    if (stillCurrent(current)) showNotice(if (saved) "Cartão salvo na galeria." else "Não foi possível salvar o cartão.")
                } else {
                    val file = withContext(Dispatchers.IO) {
                        SocialCardExporter.saveBitmapToSharedCacheFile(appContext, current.bitmap).also { temporaryFile = it }
                    }
                    if (stillCurrent(current)) {
                        context.startActivity(SocialCardExporter.createShareChooser(context, file, current.description))
                        launched = true
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (stillCurrent(current)) showNotice(if (save) "Não foi possível salvar o cartão." else "Não foi possível compartilhar o cartão.")
            } finally {
                if (!launched && temporaryFile != null) withContext(NonCancellable + Dispatchers.IO) { temporaryFile?.delete() }
                isExporting = false
            }
        }
    }

    val closeRequest = remember { mutableStateOf<() -> Unit>({}) }
    Dialog(
        onDismissRequest = { closeRequest.value() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        // This dialog owns an opaque sheet. Don't sample the underlying activity across windows.
        CompositionLocalProvider(LocalDensity provides density, LocalLiquidGlassBackdrop provides null) {
            FullScreenDialogWindow()
            val sheet = rememberFluidSheet(
                initialHeightFraction = 1f,
                onDismiss = onDismiss,
                backEnabled = false,
                onDragDismissRequest = { closing = true; true }
            )
            val dismissSheet: () -> Unit = { if (!closing) { closing = true; sheet.dismiss() } }
            androidx.compose.runtime.SideEffect { closeRequest.value = dismissSheet }
            var scrollDrag by remember { mutableFloatStateOf(0f) }
            val dismissThreshold = with(density) { 95.dp.toPx() }
            val pullToDismiss = remember(sheet, dismissThreshold) {
                object : NestedScrollConnection {
                    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                        if (source != NestedScrollSource.UserInput || available.y >= 0f || scrollDrag == 0f) return Offset.Zero
                        val consumed = available.y.coerceAtLeast(-scrollDrag)
                        scrollDrag += consumed
                        return Offset(0f, consumed)
                    }

                    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                        if (source != NestedScrollSource.UserInput || available.y <= 0f || closing) return Offset.Zero
                        scrollDrag += available.y
                        return Offset(0f, available.y)
                    }

                    override suspend fun onPreFling(available: Velocity): Velocity {
                        if (scrollDrag == 0f) return Velocity.Zero
                        if (scrollDrag >= dismissThreshold) dismissSheet() else scrollDrag = 0f
                        return Velocity(0f, available.y)
                    }
                }
            }

            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier.matchParentSize()
                        .drawBehind { drawRect(Color.Black.copy(alpha = .36f * sheet.scrimFraction)) }
                        .pointerInput(sheet) { detectTapGestures { dismissSheet() } }
                )
                Column(
                    Modifier.align(Alignment.BottomCenter).statusBarsPadding().imePadding()
                        .padding(horizontal = 6.dp).widthIn(max = 560.dp).fillMaxWidth().fillMaxHeight(.94f)
                        .graphicsLayer { translationY = maxOf(sheet.offset, scrollDrag) }
                        .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                        .background(theme.bgSecondary)
                        .pointerInput(Unit) {
                            // Hit-test the sheet above the scrim without giving blank space an accessibility action.
                            awaitPointerEventScope { while (true) awaitPointerEvent() }
                        }
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .testTag("social_share_sheet")
                        .semantics { paneTitle = "Compartilhar" },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier.fillMaxWidth().height(48.dp).then(sheet.grabberModifier)
                            .testTag("social_share_grabber"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(Modifier.width(60.dp).height(4.dp).background(scheme.textSecondary.copy(alpha = .60f), RoundedCornerShape(50)))
                    }
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidMorphingIconButton(
                            LucideIcons.X, "Fechar", dismissSheet,
                            Modifier.size(48.dp).testTag("social_share_close_button"),
                            size = 36.dp, iconTint = scheme.textPrimary
                        )
                        Text(
                            "Compartilhar", Modifier.weight(1f).semantics { heading() },
                            color = scheme.textPrimary, textAlign = TextAlign.Center,
                            fontSize = 17.sp, fontWeight = FontWeight.SemiBold
                        )
                        Box(Modifier.width(48.dp))
                    }

                    val scroll = rememberScrollState()
                    Column(
                        Modifier.weight(1f, fill = false).fillMaxWidth().testTag("social_share_scroll_content").nestedScroll(pullToDismiss)
                            .verticalScroll(scroll).padding(horizontal = 18.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (types.size > 1) {
                            ShareChoices(types, facts.type, { it.label }) { cardType = it }
                        }
                        ShareChoices(SocialShareAspectRatio.entries, aspect, { it.label }) { aspect = it }
                        if (facts.type == SocialShareCardType.GOAL_SUMMARY) {
                            ShareChoices(ShareGoalPeriod.entries, period, { it.label }) { period = it }
                        }
                        Box(
                            Modifier.widthIn(max = if (aspect == SocialShareAspectRatio.STORIES_9_16) 300.dp else 360.dp)
                                .fillMaxWidth(if (aspect == SocialShareAspectRatio.STORIES_9_16) .74f else .90f)
                                .aspectRatio(aspect.aspectRatio).clip(RoundedCornerShape(20.dp))
                                .background(scheme.textPrimary.copy(alpha = .08f))
                                .testTag("social_share_card_preview_canvas"),
                            contentAlignment = Alignment.Center
                        ) {
                            val ready = preview
                            if (ready != null) {
                                Image(ready.bitmap.asImageBitmap(), ready.description, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                            } else {
                                Text(
                                    if (renderFailed) "Não foi possível gerar a prévia." else "Preparando prévia…",
                                    Modifier.padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                                    color = scheme.textPrimary, textAlign = TextAlign.Center
                                )
                            }
                        }
                        if (preview != null && coverUrl.isNotBlank() && assets?.cover == null) {
                            Text("Capa indisponível. O cartão usa uma arte padrão.", color = scheme.textSecondary)
                        }
                        if (facts.type == SocialShareCardType.EPIC_MOMENT && moments.isNotEmpty()) {
                            if (moments.size > 1 || reading?.status == ReadingStatus.READING) {
                                val options: List<ComicMoment?> = if (reading?.status == ReadingStatus.READING) listOf(null) + moments else moments
                                ShareChoices(options, moment, { value ->
                                    when {
                                        value == null -> "Progresso atual"
                                        value.page > 0 -> "Momento ${moments.indexOf(value) + 1} · pág. ${value.page}"
                                        else -> "Momento ${moments.indexOf(value) + 1}"
                                    }
                                }) { moment = it }
                            }
                            editedMoment?.let { editing ->
                                OutlinedTextField(
                                    value = editing.page.takeIf { it > 0 }?.toString().orEmpty(),
                                    onValueChange = { raw ->
                                        editedMoment = editing.copy(page = raw.filter(Char::isDigit).take(6).toIntOrNull() ?: 0)
                                    },
                                    label = { Text("Página do momento") },
                                    modifier = Modifier.fillMaxWidth(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = editing.note,
                                    onValueChange = { editedMoment = editing.copy(note = it.take(2000)) },
                                    label = { Text("Citação do cartão") },
                                    modifier = Modifier.fillMaxWidth(),
                                    maxLines = 3
                                )
                            }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val enabled = preview != null && !closing && !isExporting
                        OutlinedButton(
                            { export(save = true) }, Modifier.weight(1f).heightIn(min = 48.dp).testTag("social_share_save_gallery_button"),
                            enabled = enabled
                        ) { Text(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) "Salvar na galeria" else "Salvar imagem", textAlign = TextAlign.Center) }
                        Button(
                            { export(save = false) }, Modifier.weight(1f).heightIn(min = 48.dp).testTag("social_share_dispatch_button"),
                            enabled = enabled
                        ) { Text(if (isExporting) "Preparando…" else "Compartilhar", textAlign = TextAlign.Center) }
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> ShareChoices(options: List<T>, selected: T, label: (T) -> String, onChange: (T) -> Unit) {
    com.example.ui.screens.AdaptiveSectionPicker(
        labels = options.map(label),
        selected = options.indexOf(selected).coerceAtLeast(0),
        onSelect = { onChange(options[it]) },
        pickerLabel = "Opções de compartilhamento",
        inlineWhenNarrow = true
    )
}

private suspend fun loadShareBitmap(context: Context, url: String, width: Int, height: Int): Bitmap? {
    if (url.isBlank()) return null
    return try {
        withContext(Dispatchers.IO) {
            if (url.startsWith("data:image")) {
                val encoded = url.substringAfter("base64,", "")
                if (encoded.length > 8 * 1024 * 1024) return@withContext null
                val bytes = Base64.decode(encoded, Base64.DEFAULT)
                val dimensions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, dimensions)
                val options = BitmapFactory.Options().apply {
                    inSampleSize = maxOf(dimensions.outWidth / width, dimensions.outHeight / height, 1)
                }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            } else {
                val request = ImageRequest.Builder(context).data(url).size(width, height).allowHardware(false).build()
                (Coil.imageLoader(context).execute(request).drawable as? BitmapDrawable)?.bitmap
            }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}
