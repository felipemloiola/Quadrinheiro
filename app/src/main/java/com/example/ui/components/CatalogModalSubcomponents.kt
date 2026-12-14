package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.roundToInt
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.data.CuratedCatalog
import com.example.data.SeriesSequenceEngine
import com.example.data.SeriesSequenceGroup
import com.example.model.AppSettings
import com.example.model.ComicEntry
import com.example.model.ComicMoment
import com.example.model.ReadingStatus
import com.example.ui.theme.LocalAppleMaterials
import com.example.ui.theme.LocalAppSettings
import com.example.ui.theme.LocalIOS27Theme
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.SpaceGroteskTabularFamily
import com.example.ui.theme.readableForeground
import com.kyant.shapes.RoundedRectangle
import java.util.Calendar
import java.util.Locale

private val CalendarMonthNames = listOf(
    "Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
    "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro"
)
private val CalendarWeekDays = listOf("D", "S", "T", "Q", "Q", "S", "S")
private val CalendarWeekDayNames = listOf("Domingo", "Segunda-feira", "Terça-feira", "Quarta-feira", "Quinta-feira", "Sexta-feira", "Sábado")

/**
 * Interactive Apple iOS Mini Calendar Picker for selecting `readDate` (`YYYY-MM-DD`).
 */
@Composable
fun AppleMiniCalendarPicker(
    selectedDateStr: String,
    onSelectDate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val mat = LocalAppleMaterials.current
    val s = mat.scheme
    val reduceTransparency = LocalAppSettings.current.reduceTransparency
    val selectedDayInk = remember(s.accentColor) { readableForeground(Color.White, s.accentColor) }

    val selectedMonth = remember(selectedDateStr) {
        val parts = selectedDateStr.trim().split("-")
        val now = Calendar.getInstance()
        val y = parts.getOrNull(0)?.toIntOrNull() ?: now.get(Calendar.YEAR)
        val m = (parts.getOrNull(1)?.toIntOrNull() ?: (now.get(Calendar.MONTH) + 1)).coerceIn(1, 12)
        y to m
    }

    var viewYear by remember(selectedMonth.first) { mutableIntStateOf(selectedMonth.first) }
    var viewMonth by remember(selectedMonth.second) { mutableIntStateOf(selectedMonth.second) }

    val monthNames = CalendarMonthNames
    val weekDays = CalendarWeekDays

    val cal = remember(viewYear, viewMonth) {
        Calendar.getInstance().apply { set(viewYear, viewMonth - 1, 1) }
    }
    val firstDayOfWeekOffset = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (reduceTransparency) LocalIOS27Theme.current.bgSecondary
                else if (s.isLight) Color.White.copy(alpha = 0.65f)
                else Color.Black.copy(alpha = 0.28f)
            )
            .border(
                0.5.dp,
                if (s.isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.10f),
                RoundedCornerShape(18.dp)
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "${monthNames[(viewMonth - 1).coerceIn(0, 11)]} $viewYear",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = s.textPrimary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(s.accentColor.copy(alpha = 0.16f))
                        .clickable(role = Role.Button) {
                            val today = Calendar.getInstance()
                            val ty = today.get(Calendar.YEAR)
                            val tm = today.get(Calendar.MONTH) + 1
                            val td = today.get(Calendar.DAY_OF_MONTH)
                            viewYear = ty
                            viewMonth = tm
                            onSelectDate(String.format(Locale.US, "%04d-%02d-%02d", ty, tm, td))
                        }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Hoje",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = s.accentColor
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (s.isLight) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.10f))
                        .clickable(role = Role.Button) {
                            if (viewMonth == 1) {
                                viewMonth = 12
                                viewYear -= 1
                            } else {
                                viewMonth -= 1
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Mês anterior",
                        tint = s.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (s.isLight) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.10f))
                        .clickable(role = Role.Button) {
                            if (viewMonth == 12) {
                                viewMonth = 1
                                viewYear += 1
                            } else {
                                viewMonth += 1
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Próximo mês",
                        tint = s.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            weekDays.forEachIndexed { index, wd ->
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = wd,
                        modifier = Modifier.semantics { contentDescription = CalendarWeekDayNames[index] },
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = s.textTertiary
                    )
                }
            }
        }

        val totalSlots = firstDayOfWeekOffset + daysInMonth
        val rows = (totalSlots + 6) / 7
        for (r in 0 until rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (c in 0 until 7) {
                    val slotIdx = r * 7 + c
                    val dayNum = slotIdx - firstDayOfWeekOffset + 1
                    if (dayNum in 1..daysInMonth) {
                        val formatted = String.format(Locale.US, "%04d-%02d-%02d", viewYear, viewMonth, dayNum)
                        val isSelected = selectedDateStr.trim() == formatted

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .semantics { contentDescription = "$dayNum de ${monthNames[viewMonth - 1]} de $viewYear" }
                                .selectable(selected = isSelected, role = Role.Button) { onSelectDate(formatted) },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) s.accentColor else Color.Transparent),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = dayNum.toString(),
                                    fontSize = 12.sp,
                                    fontFamily = SpaceGroteskTabularFamily,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) selectedDayInk else s.textPrimary
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f).height(48.dp))
                    }
                }
            }
        }
    }
}

/**
 * Camada de fundo Liquid Glass na GPU para o Menu de Registro da HQ.
 * Usa Leitura Diferida de Estado (`scrollOffsetProvider` / `dragOffsetYProvider` como lambdas `() -> Float`)
 * lida exclusivamente na fase de draw (`Modifier.graphicsLayer { ... }`), evitando recomposições em cascata
 * sobre os shaders do `com.kyant.backdrop`.
 */
@Composable
fun LiquidGlassSheetRefractiveLayer(
    coverUrl: String,
    scrollOffsetProvider: () -> Float = { 0f },
    dragOffsetYProvider: () -> Float = { 0f },
    cornerRadiusDp: Float = 24f,
    sheetShape: Shape = RoundedRectangle(cornerRadiusDp.dp),
    modifier: Modifier = Modifier
) {
    val background=com.example.ui.theme.LocalIOS27Theme.current.bgSecondary
    Box(modifier.fillMaxSize().background(background)) {
        if(coverUrl.isNotBlank())ReadingCoverAtmosphere(coverUrl,background,fraction=.25f)
    }
}

private val ReadingStatusSegmentOptions = listOf(
    SegmentOption(ReadingStatus.READ, "Lido"),
    SegmentOption(ReadingStatus.READING, "Lendo"),
    SegmentOption(ReadingStatus.WANT_TO_READ, "Quero Ler")
)

/**
 * Seletor de Status de Leitura (Lido / Lendo / Quero Ler).
 */
@Composable
internal fun CatalogStatusSegmentedBar(
    value: ReadingStatus,
    onChange: (ReadingStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    AppleSegmentedPicker(
        options = ReadingStatusSegmentOptions,
        value = value,
        onChange = onChange,
        modifier = modifier.fillMaxWidth()
    )
}

/**
 * Card horizontal interativo para visualizar e navegar pelas edições da mesma sequência.
 */
@Composable
fun ComicSequenceCarouselCard(
    currentComic: ComicEntry,
    allUserComics: List<ComicEntry>,
    onlineSequencePool: List<ComicEntry>,
    spine3d: Boolean,
    onSelectSequenceIssue: (ComicEntry) -> Unit,
    onAddNextIssue: ((ComicEntry) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val mat = LocalAppleMaterials.current
    val s = mat.scheme

    val cacheKey = remember(
        currentComic.id,
        currentComic.externalId,
        currentComic.title,
        currentComic.seriesName,
        currentComic.issueNumber,
        allUserComics,
        onlineSequencePool
    ) {
        SeriesSequenceEngine.buildCacheKey(currentComic, allUserComics.size, onlineSequencePool.size)
    }

    var sequenceGroupState by remember(currentComic, allUserComics, onlineSequencePool) {
        mutableStateOf(
            SeriesSequenceEngine.getCachedSequenceForComic(
                target = currentComic,
                userComics = allUserComics,
                extraOnlineComics = onlineSequencePool
            )
        )
    }

    LaunchedEffect(cacheKey, currentComic, allUserComics, onlineSequencePool) {
        sequenceGroupState = SeriesSequenceEngine.findSequenceForComicAsync(
            target = currentComic,
            userComics = allUserComics,
            catalogComics = CuratedCatalog.curatedComicsCatalog,
            extraOnlineComics = onlineSequencePool
        )
    }

    val sequenceGroup = sequenceGroupState ?: return

    val isRecomMode = sequenceGroup.isRecommendationMode
    val sequenceItems = sequenceGroup.issues
    val baseSeriesTitle = sequenceGroup.baseSeriesTitle
    val primaryAuthor = sequenceGroup.primaryAuthor
    val currentIssueNum = remember(currentComic) {
        SeriesSequenceEngine.inferIssueNumber(currentComic)
    }
    val inShelfCount = sequenceGroup.savedCount
    val nextIssueNumber = sequenceGroup.nextIssueNumber

    if (!isRecomMode && sequenceItems.size <= 1 && currentIssueNum <= 0 && currentComic.seriesName.isBlank()) return
    if (isRecomMode && sequenceGroup.recommendations.none { it.savedEntry == null }) return
    if (!isRecomMode && sequenceItems.none { it.savedEntry == null }) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .inputWellSurface(RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isRecomMode) LucideIcons.Sparkles else LucideIcons.Layers,
                        contentDescription = null,
                        tint = s.accentColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isRecomMode) "TÍTULOS RELACIONADOS" else "SEQUÊNCIA DA SÉRIE",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        color = s.accentColor
                    )
                }
                Text(
                    text = if (isRecomMode) {
                        sequenceGroup.recommendationSubtitle.ifBlank { "Quem leu esta Graphic Novel também curtiu" }
                    } else {
                        buildString {
                            append(baseSeriesTitle)
                            if (primaryAuthor.isNotBlank()) {
                                append(" • ")
                                append(primaryAuthor)
                            }
                        }
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = s.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }


        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            if (isRecomMode) {
                sequenceGroup.recommendations.filter { it.savedEntry == null }.forEach { recomItem ->
                    val userStatus = recomItem.savedEntry?.status
                    val statusBadgeText = when (userStatus) {
                        ReadingStatus.READ -> "✓ Lido"
                        ReadingStatus.READING -> "Lendo"
                        ReadingStatus.WANT_TO_READ -> "Fila"
                        null -> "+ Ver"
                    }
                    val statusBadgeBg = when (userStatus) {
                        ReadingStatus.READ -> Color(0xFF10B981).copy(alpha = 0.20f)
                        ReadingStatus.READING -> s.accentColor.copy(alpha = 0.20f)
                        ReadingStatus.WANT_TO_READ -> Color(0xFFF59E0B).copy(alpha = 0.20f)
                        null -> s.accentColor.copy(alpha = 0.12f)
                    }
                    val statusBadgeColor = when (userStatus) {
                        ReadingStatus.READ -> if (s.isLight) Color(0xFF047857) else Color(0xFF34D399)
                        ReadingStatus.READING -> s.accentColor
                        ReadingStatus.WANT_TO_READ -> if (s.isLight) Color(0xFFB45309) else Color(0xFFFBBF24)
                        null -> s.accentColor
                    }

                    Column(
                        modifier = Modifier
                            .width(84.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (s.isLight) Color.White.copy(alpha = 0.65f)
                                else Color.White.copy(alpha = 0.05f)
                            )
                            .border(
                                width = 0.6.dp,
                                color = if (s.isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onSelectSequenceIssue(recomItem.comic) }
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(8.dp))
                        ) {
                            BookCover(
                                src = recomItem.comic.coverUrl,
                                title = recomItem.comic.title,
                                authors = recomItem.comic.authors,
                                publisher = recomItem.comic.publisher,
                                year = recomItem.comic.releaseYear,
                                spine3d = spine3d,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Text(
                            text = recomItem.comic.title,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = s.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            text = SeriesSequenceEngine.extractPrimaryAuthor(recomItem.comic.authors).ifBlank { recomItem.comic.publisher },
                            fontSize = 9.sp,
                            color = s.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(999.dp))
                                .background(statusBadgeBg)
                                .padding(vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = statusBadgeText,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = statusBadgeColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            } else {
                sequenceItems.filter { it.savedEntry == null }.forEach { seqItem ->
                val isCurrent = seqItem.comic.id == currentComic.id ||
                    (currentComic.externalId.isNotBlank() && seqItem.comic.externalId == currentComic.externalId) ||
                    (currentIssueNum > 0 && seqItem.issueNumber == currentIssueNum)

                val userStatus = seqItem.savedEntry?.status
                val statusBadgeText = when (userStatus) {
                    ReadingStatus.READ -> "✓ Lido"
                    ReadingStatus.READING -> "Lendo"
                    ReadingStatus.WANT_TO_READ -> "Fila"
                    null -> "+ Ver"
                }
                val statusBadgeBg = when (userStatus) {
                    ReadingStatus.READ -> Color(0xFF10B981).copy(alpha = 0.20f)
                    ReadingStatus.READING -> s.accentColor.copy(alpha = 0.20f)
                    ReadingStatus.WANT_TO_READ -> Color(0xFFF59E0B).copy(alpha = 0.20f)
                    null -> if (s.isLight) Color.Black.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.10f)
                }
                val statusBadgeColor = when (userStatus) {
                    ReadingStatus.READ -> if (s.isLight) Color(0xFF047857) else Color(0xFF34D399)
                    ReadingStatus.READING -> s.accentColor
                    ReadingStatus.WANT_TO_READ -> if (s.isLight) Color(0xFFB45309) else Color(0xFFFBBF24)
                    null -> s.textSecondary
                }

                Column(
                    modifier = Modifier
                        .width(78.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isCurrent) s.accentColor.copy(alpha = if (s.isLight) 0.14f else 0.22f)
                            else if (s.isLight) Color.White.copy(alpha = 0.65f)
                            else Color.White.copy(alpha = 0.05f)
                        )
                        .border(
                            width = if (isCurrent) 1.5.dp else 0.6.dp,
                            color = if (isCurrent) s.accentColor
                            else if (s.isLight) Color.Black.copy(alpha = 0.08f)
                            else Color.White.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onSelectSequenceIssue(seqItem.comic) }
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(8.dp))
                    ) {
                        BookCover(
                            src = seqItem.comic.coverUrl,
                            title = seqItem.comic.title,
                            authors = seqItem.comic.authors,
                            publisher = seqItem.comic.publisher,
                            year = seqItem.comic.releaseYear,
                            spine3d = spine3d,
                            modifier = Modifier.fillMaxSize()
                        )

                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(4.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (isCurrent) s.accentColor
                                    else Color.Black.copy(alpha = 0.75f)
                                )
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (seqItem.issueNumber > 0) "#${seqItem.issueNumber}" else "${seqItem.comic.releaseYear}",
                                fontSize = 9.5.sp,
                                fontFamily = SpaceGroteskTabularFamily,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Text(
                        text = if (seqItem.issueNumber > 0) "Edição #${seqItem.issueNumber}" else seqItem.comic.title,
                        fontSize = 10.5.sp,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isCurrent) s.accentColor else s.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(999.dp))
                            .background(statusBadgeBg)
                            .padding(vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = statusBadgeText,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusBadgeColor,
                            maxLines = 1
                        )
                    }
                }
            }

            if (onAddNextIssue != null) {
                Column(
                    modifier = Modifier
                        .width(78.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (s.isLight) Color.White.copy(alpha = 0.50f)
                            else Color.White.copy(alpha = 0.04f)
                        )
                        .border(
                            width = 1.dp,
                            color = s.accentColor.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable {
                            val nextTemplate = SeriesSequenceEngine.createNextIssueTemplate(
                                fromComic = currentComic,
                                nextIssueNumber = nextIssueNumber
                            )
                            onAddNextIssue(nextTemplate)
                        }
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(s.accentColor.copy(alpha = 0.10f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "+ #$nextIssueNumber",
                                fontSize = 14.sp,
                                fontFamily = SpaceGroteskTabularFamily,
                                fontWeight = FontWeight.Bold,
                                color = s.accentColor
                            )
                            Text(
                                text = "Próxima",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = s.textSecondary
                            )
                        }
                    }

                    Text(
                        text = "Edição #$nextIssueNumber",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = s.accentColor,
                        maxLines = 1
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(999.dp))
                            .background(s.accentBg)
                            .padding(vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+ Criar",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = s.accentText
                        )
                    }
                }
            }
        }
    }
}
}


/**
 * Cabeçalho da Capa, Título Editável, Autor e Metadados no Modal de Catalogação.
 * Parametrizado com campos primitivos para pular recomposição quando estrelas, páginas, resenha ou tags mudam.
 */
@Composable
internal fun CatalogWorkSummaryHeader(
    coverUrl: String,
    title: String,
    authors: String,
    publisher: String,
    releaseYear: Int,
    pageCount: Int,
    onChangeTitle: (String) -> Unit,
    onChangeAuthors: (String) -> Unit
) {
    val mat = LocalAppleMaterials.current
    val s = mat.scheme
    val metadataLine = remember(publisher, releaseYear, pageCount) {
        listOfNotNull(
            publisher.takeIf { it.isNotBlank() },
            releaseYear.toString(),
            pageCount.takeIf { it > 1 }?.let { "$it págs" }
        ).joinToString(" • ")
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BookCover(
            src = coverUrl,
            title = title,
            publisher = publisher,
            year = releaseYear,
            modifier = Modifier
                .width(64.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(8.dp))
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            BasicTextField(
                value = title,
                onValueChange = onChangeTitle,
                textStyle = TextStyle(
                    fontFamily = PlusJakartaSansFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = s.textPrimary
                ),
                cursorBrush = SolidColor(s.accentColor),
                modifier = Modifier.fillMaxWidth()
            )
            BasicTextField(
                value = authors,
                onValueChange = onChangeAuthors,
                textStyle = TextStyle(
                    fontFamily = PlusJakartaSansFamily,
                    fontSize = 12.sp,
                    color = s.textSecondary
                ),
                cursorBrush = SolidColor(s.accentColor),
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = metadataLine,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = s.textSecondary
            )
        }
    }
}

/**
 * Seção de Data da Leitura (com Mini Calendário) e Releituras.
 */
@Composable
internal fun CatalogReadingDateAndRereadsSection(
    readDate: String,
    rereadCount: Int,
    allowRereads: Boolean,
    showMiniCalendar: Boolean,
    onToggleMiniCalendar: () -> Unit,
    onChangeReadDate: (String) -> Unit,
    onChangeRereadCount: (Int) -> Unit
) {
    val mat = LocalAppleMaterials.current
    val s = mat.scheme

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .inputWellSurface(RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .semantics { stateDescription = if (showMiniCalendar) "Expandido" else "Recolhido" }
                .clickable(role = Role.Button) { onToggleMiniCalendar() }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = s.accentColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Data da leitura",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = s.textPrimary
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (showMiniCalendar) s.accentColor.copy(alpha = 0.18f)
                        else s.accentColor.copy(alpha = 0.10f)
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = readDate.ifBlank { "Selecionar data" },
                    fontFamily = SpaceGroteskTabularFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = s.accentColor
                )
            }
        }

        val calendarMotion = com.example.ui.theme.LocalAppMotion.current
        AnimatedVisibility(
            visible = showMiniCalendar,
            enter = expandVertically(calendarMotion.tween(220)) + fadeIn(calendarMotion.tween(180)),
            exit = shrinkVertically(calendarMotion.tween(160)) + fadeOut(calendarMotion.tween(120))
        ) {
            AppleMiniCalendarPicker(
                selectedDateStr = readDate,
                onSelectDate = onChangeReadDate
            )
        }

        if (allowRereads) {
            HorizontalDivider(color = mat.dividerColor, thickness = 0.5.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Já havia lido esta obra antes",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = s.textPrimary
                    )
                    Text(
                        text = if (rereadCount > 0) {
                            "Registrado como releitura (${rereadCount}x)"
                        } else {
                            "Primeira leitura"
                        },
                        fontSize = 11.sp,
                        color = s.textSecondary
                    )
                }
                AppleStepper(
                    value = rereadCount,
                    min = 0,
                    max = 50,
                    step = 1,
                    onChange = onChangeRereadCount
                )
            }
        }
    }
}

/**
 * Seção de Avaliação com Estrelas e Favorito (Gostei).
 */
@Composable
internal fun CatalogRatingAndFavoriteSection(
    rating: Float,
    favorite: Boolean,
    halfStarRatings: Boolean,
    onChangeRating: (Float) -> Unit,
    onToggleFavorite: () -> Unit
) {
    val mat = LocalAppleMaterials.current
    val s = mat.scheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .inputWellSurface(RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "AVALIAÇÃO",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                    softWrap = false,
                    color = s.textPrimary.copy(alpha = 0.85f)
                )
                if (rating > 0f) {
                    val formattedRating = remember(rating) {
                        "${String.format(Locale.US, "%.1f", rating)} ★ (Limpar)"
                    }
                    Text(
                        text = formattedRating,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = s.accentColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.clickable {
                            onChangeRating(0f)
                        }
                    )
                } else {
                    Text(
                        text = "Toque para avaliar",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = s.textSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            StarRating(
                rating = rating,
                onChange = onChangeRating,
                size = "lg",
                starColor = s.starColor,
                allowHalf = halfStarRatings
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(42.dp)
                    .background(mat.dividerColor)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "GOSTEI",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                    softWrap = false,
                    color = s.textPrimary.copy(alpha = 0.85f)
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (favorite) Color(0xFFF43F5E).copy(alpha = 0.18f)
                            else Color.Transparent
                        )
                        .clickable {
                            onToggleFavorite()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Gostei",
                        tint = if (favorite) Color(0xFFF43F5E) else s.textSecondary.copy(alpha = 0.65f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

/**
 * Seção de Resenha ou Comentários.
 */
@Composable
internal fun CatalogReviewCommentsSection(
    reviewText: String,
    isExpanded: Boolean,
    onChangeReview: (String) -> Unit
) {
    val mat = LocalAppleMaterials.current
    val s = mat.scheme

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "RESENHA OU COMENTÁRIOS",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
            color = s.textPrimary.copy(alpha = 0.85f),
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isExpanded) 110.dp else 84.dp)
                .inputWellSurface(RoundedCornerShape(16.dp))
                .padding(12.dp)
        ) {
            if (reviewText.isEmpty()) {
                Text(
                    text = "Adicionar resenha...",
                    fontSize = 12.5.sp,
                    color = s.textSecondary.copy(alpha = 0.70f)
                )
            }
            BasicTextField(
                value = reviewText,
                onValueChange = onChangeReview,
                textStyle = TextStyle(
                    fontFamily = PlusJakartaSansFamily,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    color = s.textPrimary
                ),
                cursorBrush = SolidColor(s.accentColor),
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * Seção de Tags Personalizadas e Sugestões Rápidas.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CatalogTagsSection(
    tags: List<String>,
    quickReviewTags: List<String>,
    comicTagInput: String,
    onChangeComicTagInput: (String) -> Unit,
    onUpdateTags: (List<String>) -> Unit
) {
    val mat = LocalAppleMaterials.current
    val s = mat.scheme

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .inputWellSurface(RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.LocalOffer,
                    contentDescription = null,
                    tint = s.accentColor,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "TAGS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    color = s.textPrimary.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "${tags.size} ${if (tags.size == 1) "selecionada" else "selecionadas"}",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = s.textSecondary,
                maxLines = 1,
                softWrap = false
            )
        }

        if (tags.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                tags.forEach { tag ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(s.accentBg)
                            .clickable {
                                onUpdateTags(tags - tag)
                            }
                            .padding(horizontal = 11.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = tag,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = s.accentText
                        )
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            tint = s.accentText.copy(alpha = 0.85f),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (s.isLight) Color.White.copy(alpha = 0.88f)
                        else Color.Black.copy(alpha = 0.35f)
                    )
                    .border(
                        width = 0.6.dp,
                        color = if (s.isLight) Color.Black.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                if (comicTagInput.isEmpty()) {
                    Text(
                        text = "Adicionar tag (ex: edição de luxo, favorito)...",
                        fontSize = 12.sp,
                        color = s.textSecondary.copy(alpha = 0.70f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = comicTagInput,
                    onValueChange = onChangeComicTagInput,
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = PlusJakartaSansFamily,
                        fontSize = 12.sp,
                        color = s.textPrimary
                    ),
                    cursorBrush = SolidColor(s.accentColor),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (comicTagInput.trim().isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(s.accentBg)
                        .clickable {
                            val clean = comicTagInput.trim().replace(",", "")
                            if (clean.isNotEmpty() && !tags.contains(clean)) {
                                onUpdateTags(tags + clean)
                            }
                            onChangeComicTagInput("")
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "+ Tag",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = s.accentText
                    )
                }
            }
        }

        if (quickReviewTags.isNotEmpty()) {
            Text(
                text = "Sugestões rápidas (toque para marcar/desmarcar):",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = s.textSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickReviewTags.forEach { tag ->
                    val isSelected = tags.contains(tag)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (isSelected) s.accentBg
                                else if (s.isLight) Color.White.copy(alpha = 0.90f)
                                else Color.White.copy(alpha = 0.14f)
                            )
                            .border(
                                width = 0.5.dp,
                                color = if (isSelected) Color.Transparent
                                else if (s.isLight) Color.Black.copy(alpha = 0.16f)
                                else Color.White.copy(alpha = 0.20f),
                                shape = RoundedCornerShape(999.dp)
                            )
                            .clickable {
                                val next = if (isSelected) tags - tag else tags + tag
                                onUpdateTags(next)
                            }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (isSelected) "✓ $tag" else "+ $tag",
                            fontSize = 11.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (isSelected) s.accentText else s.textPrimary
                        )
                    }
                }
            }
        }
    }
}

/**
 * Seção de Momentos Marcantes e Notas Rápidas do Diário.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CatalogMomentsSection(
    moments: List<ComicMoment>,
    momentPageInput: String,
    momentNoteInput: String,
    onChangeMomentPage: (String) -> Unit,
    onChangeMomentNote: (String) -> Unit,
    onAddMoment: () -> Unit,
    onRemoveMoment: (String) -> Unit,
    onShareMoment: (ComicMoment) -> Unit = {}
) {
    val mat = LocalAppleMaterials.current
    val s = mat.scheme

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .inputWellSurface(RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Bookmark,
                    contentDescription = null,
                    tint = s.accentColor,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "MOMENTOS DA LEITURA",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    color = s.textPrimary.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(s.accentColor.copy(alpha = 0.12f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "${moments.size} ${if (moments.size == 1) "adicionado" else "adicionados"}",
                    fontSize = 10.5.sp,
                    fontFamily = SpaceGroteskTabularFamily,
                    fontWeight = FontWeight.Bold,
                    color = s.accentColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        if (moments.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                moments.forEach { moment ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(s.accentBg.copy(alpha = 0.14f))
                            .border(
                                width = 0.5.dp,
                                color = s.accentColor.copy(alpha = 0.30f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 11.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (moment.page > 0) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(s.accentBg)
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "Pág. ${moment.page}",
                                        fontSize = 10.sp,
                                        fontFamily = SpaceGroteskTabularFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = s.accentText,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            Text(
                                text = "“${moment.note}”",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = s.textPrimary,
                                lineHeight = 16.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(s.accentColor.copy(alpha = 0.16f))
                                    .clickable { onShareMoment(moment) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = LucideIcons.ShareIos,
                                    contentDescription = "Compartilhar Momento",
                                    tint = s.accentColor,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(if (s.isLight) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.08f))
                                    .clickable { onRemoveMoment(moment.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remover momento",
                                    tint = s.textSecondary.copy(alpha = 0.85f),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (s.isLight) Color.White.copy(alpha = 0.88f)
                        else Color.Black.copy(alpha = 0.35f)
                    )
                    .border(
                        width = 0.6.dp,
                        color = if (s.isLight) Color.Black.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 9.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (momentPageInput.isEmpty()) {
                    Text(
                        text = "Pág.",
                        fontSize = 11.sp,
                        color = s.textSecondary.copy(alpha = 0.70f),
                        maxLines = 1,
                        softWrap = false
                    )
                }
                BasicTextField(
                    value = momentPageInput,
                    onValueChange = { input ->
                        if (input.all { it.isDigit() } && input.length <= 5) {
                            onChangeMomentPage(input)
                        }
                    },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = SpaceGroteskTabularFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = s.textPrimary
                    ),
                    cursorBrush = SolidColor(s.accentColor),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (s.isLight) Color.White.copy(alpha = 0.88f)
                        else Color.Black.copy(alpha = 0.35f)
                    )
                    .border(
                        width = 0.6.dp,
                        color = if (s.isLight) Color.Black.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 9.dp)
            ) {
                if (momentNoteInput.isEmpty()) {
                    Text(
                        text = "Adicionar momento ou citação...",
                        fontSize = 12.sp,
                        color = s.textSecondary.copy(alpha = 0.70f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = momentNoteInput,
                    onValueChange = onChangeMomentNote,
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        imeAction = androidx.compose.ui.text.input.ImeAction.Done
                    ),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                        onDone = { onAddMoment() }
                    ),
                    textStyle = TextStyle(
                        fontFamily = PlusJakartaSansFamily,
                        fontSize = 12.sp,
                        color = s.textPrimary
                    ),
                    cursorBrush = SolidColor(s.accentColor),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            val canAddMoment = momentNoteInput.trim().isNotEmpty()
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (canAddMoment) s.accentBg
                        else s.accentColor.copy(alpha = 0.14f)
                    )
                    .clickable(enabled = canAddMoment) {
                        onAddMoment()
                    }
                    .padding(horizontal = 11.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+ Adicionar",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (canAddMoment) s.accentText else s.accentColor.copy(alpha = 0.65f),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Seção isolada de Progresso de Páginas no modal de catalogação com Leitura Diferida de Estado:
 * Recebe `currentPageProvider: () -> Int` e `progressFractionProvider: () -> Float` como lambdas
 * para que a atualização contínua do `LiquidSlider` isole a recomposição apenas neste bloco e
 * desenhe a barra na fase de draw (`Modifier.drawWithCache`).
 */
@Composable
internal fun CatalogReadingProgressSection(
    currentPageProvider: () -> Int,
    pageCount: Int,
    accentColor: Color,
    onChangePage: (Int) -> Unit
) {
    val mat = LocalAppleMaterials.current
    val s = mat.scheme
    val safeTotal = pageCount.coerceAtLeast(1)
    val currentPage = currentPageProvider().coerceIn(0, safeTotal)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .inputWellSurface(RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Página atual ($currentPage de $safeTotal)",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = s.textPrimary
            )
            AppleStepper(
                value = currentPage,
                min = 0,
                max = safeTotal,
                step = 1,
                onChange = { next ->
                    val clamped = next.coerceIn(0, safeTotal)
                    if (clamped != currentPageProvider()) {
                        onChangePage(clamped)
                    }
                }
            )
        }

        // Indicador visual desenhado inteiramente na fase de draw com leitura diferida de estado
        // SINGLE_PAGE_PROGRESS_CONTROL_V9: keep only the interactive page slider.

        AppleSlider(
            controlModifier = Modifier.testTag("reading_page_slider").semantics { contentDescription = "Páginas lidas" },
            value = currentPage.toFloat(),
            valueProvider = { currentPageProvider().coerceIn(0, safeTotal).toFloat() },
            min = 0f,
            max = safeTotal.toFloat(),
            step = 1f,
            accentColor = accentColor,
            onChange = { v ->
                val next = v.roundToInt().coerceIn(0, safeTotal)
                if (next != currentPageProvider()) {
                    onChangePage(next)
                }
            }
        )
    }
}

@Composable
internal fun CatalogReadingPagesUnavailable(loading: Boolean, onRetry: () -> Unit) {
    val s = LocalAppleMaterials.current.scheme
    Column(Modifier.fillMaxWidth().inputWellSurface(RoundedCornerShape(16.dp)).padding(14.dp)
        .testTag("reading_pages_unavailable"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Progresso da leitura", color = s.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
        Text(if (loading) "Buscando o total de páginas na API…" else "A API não informou o total de páginas desta edição.",
            color = s.textSecondary, fontSize = 12.sp)
        if (!loading) {
            Text("O controle de páginas aparecerá quando esse dado estiver disponível.", color = s.textSecondary, fontSize = 12.sp)
            AppleTextAction(
                label = "Buscar páginas novamente",
                onClick = onRetry,
                color = s.accentColor,
                modifier = Modifier.testTag("retry_reading_pages")
            )
        }
    }
}

