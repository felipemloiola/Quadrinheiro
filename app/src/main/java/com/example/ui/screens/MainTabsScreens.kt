package com.example.ui.screens

import com.example.ui.components.LoadingSpinner

import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.filled.FormatListNumbered

import androidx.compose.ui.platform.testTag

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.CuratedCatalog
import com.example.data.SeriesSequenceEngine
import com.example.model.AppSettings
import com.example.model.ComicEntry
import com.example.model.ComicMoment
import com.example.model.ReaderProfile
import com.example.model.ReadingStatus
import com.example.ui.components.AppleActivityRingsGauge
import com.example.ui.components.AppleCapsuleButton
import com.example.ui.components.AppleMenuPicker
import com.example.ui.components.AppleSegmentedPicker
import com.example.ui.components.AppleStepper
import com.example.ui.components.AppleTextField
import com.example.ui.components.AppleToggle
import com.example.ui.components.BookCover
import com.example.ui.components.LiquidGlassBackdropScope
import com.example.ui.components.LocalLiquidGlassAmbientBackdropLayer
import com.example.ui.components.LocalLiquidGlassBackdropLayer
import com.example.ui.components.LocalLiquidGlassBackdropOrigin
import com.example.ui.components.LocalLiquidGlassScrollTick
import com.example.ui.components.LucideIcons
import com.example.ui.components.SegmentOption
import com.example.ui.components.StarRating
import com.example.ui.components.UserAvatar
import com.example.ui.components.contentMaterialSurface
import com.example.ui.components.inputWellSurface
import com.example.ui.components.liquidGlass
import com.example.ui.components.liquidGlassNavSurface
import com.example.ui.components.pressScaleFeedback
import com.example.ui.theme.AppTheme
import com.example.ui.theme.LocalAppleMaterials
import com.example.ui.theme.LocalIOS27Theme
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.SpaceGroteskTabularFamily
import kotlin.math.roundToInt

@Composable
private fun TabScrollBackdropContainer(
    listState: LazyListState,
    hasComics: Boolean,
    showFloatingMenu: Boolean,
    onOpenSidebar: () -> Unit,
    onQuickRegister: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        content()
    }
}

/**
 * Top Floating Toolbar (Sidebar Button on left) com `Modifier.liquidGlass` conectado ao `realLiquidGlassBackdrop`.
 */
@Composable
fun TopFloatingToolbar(
    hasComics: Boolean,
    onOpenSidebar: () -> Unit,
    onQuickRegister: () -> Unit,
    visible: Boolean = true
) {
    if (!visible) return
    Row(
        modifier = Modifier.padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically
    ) {
        com.example.ui.components.LiquidMorphingIconButton(
            icon = LucideIcons.PanelLeft,
            contentDescription = "Abrir Menu Lateral",
            onClick = onOpenSidebar,
            size = 42.dp,
            slotIndex = 0
        )
    }
}

/**
 * ABA 1: LENDO AGORA (HOME / APPLE BOOKS READING NOW)
 */
@Composable
fun HomeReadingNowTab(
    comics: List<ComicEntry>,
    profile: ReaderProfile,
    appSettings: AppSettings,
    listState: LazyListState,
    onOpenSidebar: () -> Unit,
    onQuickRegister: () -> Unit,
    onOpenProfileSettings: () -> Unit,
    onGoToSearch: () -> Unit,
    onGoToShelf: () -> Unit,
    onSelectComic: (ComicEntry) -> Unit,
    onQuickUpdateReadingPage: (ComicEntry, Int) -> Unit,
    onToggleBottomAccessory: (Boolean) -> Unit = {},
    onOpenStatistics: () -> Unit = {},
    isLoading: Boolean = false,
    onSelectActiveReadingComic: (String) -> Unit = {},
    activeReadingId: String? = profile.activeReadingComicId
) {
    if (isLoading) {
        com.example.ui.components.HomeLoadingSkeleton(comics, profile, appSettings)
        return
    }
    val mat = LocalAppleMaterials.current
    val s = mat.scheme
    val themeColors = LocalIOS27Theme.current

    val readingNowList = remember(comics) { comics.filter { it.status == ReadingStatus.READING } }
    val activeReading = remember(readingNowList, activeReadingId) {
        com.example.model.activeReadingComic(readingNowList, activeReadingId)
    }
    val otherReadings = remember(readingNowList, activeReading?.id) { readingNowList.filterNot { it.id == activeReading?.id } }
    val openReading: (ComicEntry) -> Unit = { comic ->
        if (comic.id != activeReading?.id) onSelectActiveReadingComic(comic.id)
        onSelectComic(comic)
    }
    val readComicsList = remember(comics) { comics.filter { it.status == ReadingStatus.READ } }
    val totalPagesRead = remember(comics) {
        comics.sumOf {
            when (it.status) {
                ReadingStatus.READ -> it.pageCount
                ReadingStatus.READING -> it.currentPage
                ReadingStatus.WANT_TO_READ -> 0
            }
        }
    }

    val recentCols = appSettings.shelfColumns.coerceIn(2, 4)
    val recentRows = remember(comics, recentCols) { comics.take(6).chunked(recentCols) }

    TabScrollBackdropContainer(
        listState = listState,
        hasComics = true,
        showFloatingMenu = appSettings.showFloatingMenu,
        onOpenSidebar = onOpenSidebar,
        onQuickRegister = onQuickRegister
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().testTag("home_reading_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = if (appSettings.showFloatingMenu) 62.dp else 12.dp,
                bottom = 88.dp
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item(key = "home-header", contentType = "tab_header") {
                // Header (Apenas um botão de registrar no topo, sem duplicidade)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp).testTag("home_header"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    UserAvatar(
                        profile = profile,
                        sizeDp = 42,
                        modifier = Modifier.clickable { onOpenProfileSettings() }
                    )
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            com.example.ui.components.QuadrinheiroBrandText(
                                text = "Quadrinheiro",
                                fontSize = 13.sp,
                                color = s.textSecondary
                            )
                            com.example.ui.components.HomeSkeletonText(
                                text = "• ${profile.name}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = s.textSecondary
                            )
                        }
                        com.example.ui.components.HomeSkeletonText(
                            text = "Início",
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = s.textPrimary,
                            letterSpacing = (-0.5).sp
                        )
                    }
                }
            }
            HorizontalDivider(color = mat.dividerColor, thickness = 0.5.dp)
        }

        // Resumo da Meta de Leitura (Apple HIG Activity Rings + Gauge)
        if (profile.showGoalOnHome) {
            item(key = "home-goal-summary", contentType = "goal_summary_card") {
                val isDark = LocalIsDarkTheme.current
                val outerRingColor = themeColors.accent
                val innerRingColor = when (themeColors.appTheme) {
                    AppTheme.BLUE -> if (isDark) Color(0xFF30D5C8) else Color(0xFF00B4D8)   // Azul + Turquesa
                    AppTheme.RED -> if (isDark) Color(0xFFFF9F0A) else Color(0xFFF59E0B)    // Vermelho + Âmbar
                    AppTheme.GREEN -> if (isDark) Color(0xFF00C7BE) else Color(0xFF0D9488)  // Verde + Menta
                    AppTheme.PURPLE -> if (isDark) Color(0xFFFF375F) else Color(0xFFEC4899) // Roxo + Magenta
                    AppTheme.ORANGE -> if (isDark) Color(0xFFFF453A) else Color(0xFFEF4444) // Laranja + Coral
                    AppTheme.WHITE -> if (isDark) Color(0xFFA1A1AA) else Color(0xFF71717A)  // Branco/Grafite + Prata
                    AppTheme.BLACK -> if (isDark) Color(0xFF8E8E93) else Color(0xFF52525B)  // Titânio/Preto + Cinza Ardósia
                }
                val thirdRingColor = when (themeColors.appTheme) {
                    AppTheme.BLUE -> if (isDark) Color(0xFF64D2FF) else Color(0xFF3B82F6)
                    AppTheme.RED -> if (isDark) Color(0xFFFF6482) else Color(0xFFE11D48)
                    AppTheme.GREEN -> if (isDark) Color(0xFF66E080) else Color(0xFF16A34A)
                    AppTheme.PURPLE -> if (isDark) Color(0xFF9D7BFF) else Color(0xFF6366F1)
                    AppTheme.ORANGE -> if (isDark) Color(0xFFFFD60A) else Color(0xFFD97706)
                    AppTheme.WHITE -> if (isDark) Color(0xFF71717A) else Color(0xFFA1A1AA)
                    AppTheme.BLACK -> if (isDark) Color(0xFF636366) else Color(0xFF71717A)
                }

                val outerRatio = (readComicsList.size.toFloat() / profile.yearlyGoal.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                val targetPagesYear = (profile.dailyPagesGoal.coerceAtLeast(5) * 30).toFloat()
                val innerRatio = (totalPagesRead.toFloat() / targetPagesYear).coerceIn(0f, 1f)
                val activeReadsRatio = ((readComicsList.size + readingNowList.size).toFloat() / 12f).coerceIn(0f, 1f)
                val pct = (outerRatio * 100f).roundToInt().coerceIn(0, 100)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .contentMaterialSurface(RoundedCornerShape(26.dp)).testTag("home_goals")
                        .clickable { onOpenStatistics() }
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        com.example.ui.components.HomeSkeletonText(
                            text = "META DE 2026 • ${(profile.favoriteUniverse.ifBlank { "ACERVO" }).uppercase()}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = s.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp)
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(themeColors.accent.copy(alpha = 0.14f))
                                .clickable { onOpenStatistics() }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            com.example.ui.components.HomeSkeletonText(
                                text = "Estatísticas",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = themeColors.accent,
                                maxLines = 1,
                                softWrap = false
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Ver Estatísticas",
                                tint = themeColors.accent,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                com.example.ui.components.HomeSkeletonText(
                                    text = "${readComicsList.size}",
                                    fontSize = 24.sp,
                                    fontFamily = SpaceGroteskTabularFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = s.textPrimary
                                )
                                com.example.ui.components.HomeSkeletonText(
                                    text = "de ${profile.yearlyGoal} quadrinhos lidos",
                                    fontSize = 12.sp,
                                    color = s.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(bottom = 3.dp)
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(outerRingColor)
                                    )
                                    com.example.ui.components.HomeSkeletonText(
                                        text = "Obras ($pct%)",
                                        fontSize = 10.5.sp,
                                        color = s.textSecondary,
                                        maxLines = 1
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(innerRingColor)
                                    )
                                    com.example.ui.components.HomeSkeletonText(
                                        text = "$totalPagesRead págs",
                                        fontSize = 10.5.sp,
                                        color = s.textSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                com.example.ui.components.HomeSkeletonText(
                                    text = "Ver Detalhes ›",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = themeColors.accent,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.clickable { onOpenStatistics() }
                                )
                                com.example.ui.components.HomeSkeletonText(
                                    text = "Ajustar meta",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = s.textSecondary,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.clickable { onOpenProfileSettings() }
                                )
                            }
                        }

                        AppleActivityRingsGauge(
                            outerProgress = outerRatio,
                            innerProgress = innerRatio,
                            centerLabel = "$pct%",
                            sizeDp = 72.dp,
                            outerColor = outerRingColor,
                            innerColor = innerRingColor,
                            thirdProgress = activeReadsRatio,
                            thirdColor = thirdRingColor,
                            showCenterLabel = false,
                            modifier = Modifier.clickable { onOpenStatistics() }
                        )
                    }
                }
            }
        }

        if (activeReading != null) {
            item(key = "home-active-reading-header", contentType = "section_header") {
                com.example.ui.components.HomeSkeletonText(
                    text = "Continuar lendo", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = s.textPrimary
                )
            }
            item(key = "reading-${activeReading.id}", contentType = "reading_now_item") {
                HomeReadingNowComicCard(activeReading, appSettings, onSelectComic = openReading,
                    onQuickUpdateReadingPage = onQuickUpdateReadingPage)
            }
        }

        if (comics.isEmpty()) {
            item(key = "home-empty-state", contentType = "empty_state_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .contentMaterialSurface(RoundedCornerShape(28.dp))
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .liquidGlassNavSurface(CircleShape, elevation = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = null,
                            tint = s.textPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        com.example.ui.components.HomeSkeletonText(
                            text = "Sua estante está pronta",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = s.textPrimary
                        )
                        com.example.ui.components.HomeSkeletonText(
                            text = "Toque na lupa na barra inferior para pesquisar HQs e mangás online em tempo real ou cadastre manualmente.",
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = s.textSecondary
                        )
                    }

                    Row(
                        modifier = Modifier
                            .shadow(6.dp, RoundedCornerShape(999.dp))
                            .clip(RoundedCornerShape(999.dp))
                            .background(s.accentBg)
                            .clickable { onGoToSearch() }
                            .padding(horizontal = 24.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = s.accentText,
                            modifier = Modifier.size(16.dp)
                        )
                        com.example.ui.components.HomeSkeletonText(
                            text = "Buscar HQs Online",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = s.accentText
                        )
                    }
                }
            }
        } else {
            if (otherReadings.isNotEmpty()) {
                item(key = "home-reading-now-header", contentType = "section_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        com.example.ui.components.HomeSkeletonText(
                            text = "Outras leituras (${otherReadings.size})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = s.textSecondary
                        )
                    }
                }

                items(
                    items = otherReadings,
                    key = { "reading-${it.id}" },
                    contentType = { "reading_now_item" }
                ) { item ->
                    HomeReadingNowComicCard(
                        item = item,
                        appSettings = appSettings,
                        onSelectComic = openReading,
                        onQuickUpdateReadingPage = onQuickUpdateReadingPage
                    )
                }
            }

            // Seção: Recentes na Biblioteca
            item(key = "home-recent-header", contentType = "section_header") {
                HomeRecentHeader(comics.size, s.textSecondary, s.accentColor, onGoToShelf)
            }

            items(
                items = recentRows,
                key = { row -> "recent-row-${row.firstOrNull()?.id ?: row.hashCode()}" },
                contentType = { "recent_grid_row" }
            ) { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (recentCols >= 4) 8.dp else 12.dp)
                ) {
                    rowItems.forEach { comic ->
                        ComicGridCard(
                            comic = comic,
                            appSettings = appSettings,
                            onClick = { onSelectComic(comic) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(recentCols - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
    }
}

@Composable
internal fun HomeRecentHeader(count: Int, titleColor: Color, actionColor: Color, onGoToShelf: () -> Unit) {
    val title = "Recentes na Biblioteca"
    val action = "Ver todos ($count)"
    val measurer = rememberTextMeasurer()
    val style = androidx.compose.material3.LocalTextStyle.current.copy(fontWeight = FontWeight.SemiBold)
    val density = androidx.compose.ui.platform.LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 4.dp).testTag("home_recent_header")) {
        val minimumWidth = with(density) {
            val titleWidth = measurer.measure(title, style.copy(fontSize = 13.sp), softWrap = false).size.width.toDp()
            val actionWidth = measurer.measure(action, style.copy(fontSize = 12.sp), softWrap = false).size.width.toDp()
            titleWidth + maxOf(actionWidth, 48.dp) + 12.dp
        }
        val headingText: @Composable () -> Unit = {
            com.example.ui.components.HomeSkeletonText(title, Modifier.semantics { heading() }, titleColor,
                fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        val shelfAction: @Composable (Modifier) -> Unit = { actionModifier ->
            com.example.ui.components.HomeSkeletonText(action,
                Modifier.clickable(role = Role.Button, onClickLabel = "Abrir Estante", onClick = onGoToShelf).then(actionModifier),
                actionColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        if (minimumWidth <= maxWidth) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                headingText()
                shelfAction(Modifier)
            }
        } else {
            Column {
                headingText()
                shelfAction(Modifier.heightIn(min = 48.dp).wrapContentHeight())
            }
        }
    }
}

@Composable
private fun ComicGridCard(
    comic: ComicEntry,
    appSettings: AppSettings,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mat = LocalAppleMaterials.current
    val s = mat.scheme
    val isCompact4Col = appSettings.shelfColumns >= 4
    val cardCorner = if (isCompact4Col) 10.dp else 12.dp
    val pct = ((comic.currentPage.toFloat() / comic.pageCount.coerceAtLeast(1).toFloat()) * 100f)
        .roundToInt()
        .coerceIn(0, 100)

    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Column(
        modifier = modifier
            .pressScaleFeedback(interactionSource, targetScale = 0.965f)
            .clickable(interactionSource = interactionSource, indication = null) { onClick() },
        verticalArrangement = Arrangement.spacedBy(if (isCompact4Col) 4.dp else 6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(cardCorner))
        ) {
            BookCover(
                src = comic.coverUrl,
                title = comic.title,
                authors = comic.authors,
                publisher = comic.publisher,
                year = comic.releaseYear,
                spine3d = appSettings.spine3dEffect,
                modifier = Modifier.fillMaxSize()
            )

            if (comic.favorite) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(if (isCompact4Col) 4.dp else 6.dp)
                        .size(if (isCompact4Col) 20.dp else 24.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = null,
                        tint = Color(0xFFF43F5E),
                        modifier = Modifier.size(if (isCompact4Col) 10.dp else 12.dp)
                    )
                }
            }

            // COMIC_DERIVED_STATE_V17: Fast-path issue number inference without redundant regex when already present
            val issueNum = if (comic.issueNumber > 0) comic.issueNumber else remember(comic.id, comic.title) {
                SeriesSequenceEngine.inferIssueNumber(comic.title)
            }
            if (issueNum > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(if (isCompact4Col) 4.dp else 6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    com.example.ui.components.HomeSkeletonText(
                        text = "#$issueNum",
                        fontSize = if (isCompact4Col) 8.5.sp else 9.5.sp,
                        fontFamily = SpaceGroteskTabularFamily,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            if (appSettings.showProgressOnCovers && comic.status == ReadingStatus.READING) {
                DeferredLinearProgressBar(
                    progressProvider = {
                        (comic.currentPage.toFloat() / comic.pageCount.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                    },
                    trackColor = Color.Black.copy(alpha = 0.60f),
                    fillColor = s.accentColor,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = if (isCompact4Col) 6.dp else 8.dp, vertical = if (isCompact4Col) 6.dp else 8.dp)
                        .fillMaxWidth()
                        .height(if (isCompact4Col) 5.dp else 6.dp)
                )
            }
        }

        com.example.ui.components.HomeSkeletonText(
            text = comic.title,
            fontSize = if (isCompact4Col) 11.sp else 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = s.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (appSettings.showRatingsOnGrid) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(15.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (comic.status == ReadingStatus.READ) {
                    StarRating(
                        rating = comic.rating,
                        readOnly = true,
                        size = if (isCompact4Col) "2xs" else "xs",
                        starColor = s.starColor
                    )
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                com.example.ui.components.HomeSkeletonText(
                    text = comic.status.shortLabel,
                    fontSize = if (isCompact4Col) 9.sp else 10.sp,
                    color = s.textTertiary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

/**
 * ABA 2: BIBLIOTECA (COM SWIFTUI PICKER .segmented E .menu ANCORADO)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ShelfLayoutPicker(layout: String, onLayoutChange: (String) -> Unit) {
    val s = LocalAppleMaterials.current.scheme
    val capsule = RoundedCornerShape(999.dp)
    FlowRow(
        Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        listOf(
            Triple("grid", "Grade", Icons.Default.GridView),
            Triple("list", "Lista", Icons.AutoMirrored.Filled.FormatListBulleted),
            Triple("sequences", "Sequências", LucideIcons.Layers)
        ).forEach { (value, label, icon) ->
            val selected = layout == value
            Box(
                Modifier.widthIn(min = 48.dp).heightIn(min = 48.dp)
                    .selectable(selected, role = Role.RadioButton, onClick = { onLayoutChange(value) }),
                contentAlignment = Alignment.Center
            ) {
                val surface = if (selected) {
                    Modifier.clip(capsule).background(s.accentColor.copy(alpha = 0.16f))
                        .border(1.dp, s.accentColor.copy(alpha = 0.45f), capsule)
                } else {
                    Modifier.contentMaterialSurface(capsule, elevation = 2.dp)
                }
                Row(
                    surface.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(icon, null, Modifier.size(13.dp), tint = if (selected) s.accentColor else s.textSecondary)
                    Text(
                        label, fontSize = 11.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) s.accentColor else s.textPrimary, maxLines = 1, softWrap = false
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShelfLibraryTab(
    comics: List<ComicEntry>,
    profile: ReaderProfile = ReaderProfile(),
    appSettings: AppSettings,
    shelfSection: String = "shelf",
    shelfStatus: String,
    shelfGenre: String,
    shelfLayout: String,
    shelfSort: String,
    shelfFilterQuery: String,
    listState: LazyListState,
    onOpenSidebar: () -> Unit,
    onQuickRegister: () -> Unit,
    onChangeShelfSection: (String) -> Unit = {},
    onChangeShelfStatus: (String) -> Unit,
    onChangeShelfGenre: (String) -> Unit,
    onToggleShelfLayout: () -> Unit,
    onChangeShelfLayout: (String) -> Unit = {},
    onChangeShelfSort: (String) -> Unit,
    onChangeShelfFilterQuery: (String) -> Unit,
    onGoToSearch: () -> Unit,
    onSelectComic: (ComicEntry) -> Unit,
    hasMoreComics: Boolean = false,
    isLoadingMoreComics: Boolean = false,
    onLoadMoreComics: () -> Unit = {},
    onOpenStatistics: () -> Unit = {},
    onShareComicReview: (ComicEntry) -> Unit = {},
    onShareGoalSummary: (String) -> Unit = {},
    onBackToProfile: () -> Unit = {},
    curationViewModel: com.example.viewmodel.QuadrinheiroViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
    backLabel: String = "Perfil"
) {
    val headerMaterials = LocalAppleMaterials.current
    val backCollapsed by rememberScrollCollapsed(listState)
    val backFraction = rememberScrollEdgeFraction(listState)
    val navigationGlass = rememberNavigationGlass()
    val libraryHeader: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(top = 64.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val s = headerMaterials.scheme
            BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
                val titleWidth = 144.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale
                val inlineControls = shelfSection == "shelf" && maxWidth >= 212.dp + titleWidth
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    maxItemsInEachRow = if (inlineControls) 2 else 1
                ) {
                    Column(if (inlineControls) Modifier.weight(1f) else Modifier.fillMaxWidth()) {
                        Text(
                            text = when (shelfSection) {
                                "shelf" -> "Acervo catalogado"
                                "lists" -> "Suas coleções"
                                else -> "Registro cronológico"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = s.textSecondary
                        )
                        Text(
                            text = "Biblioteca",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = s.textPrimary,
                            letterSpacing = (-0.5).sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (shelfSection == "shelf") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppleMenuPicker(
                                modifier = Modifier.widthIn(max = 144.dp),
                                value = shelfSort,
                                onChange = onChangeShelfSort,
                                options = listOf(
                                    SegmentOption("RECENT", "Mais Recentes", Icons.Default.Schedule),
                                    SegmentOption("RATING", "Melhor Avaliação", Icons.Default.Star),
                                    SegmentOption("TITLE", "Título (A–Z)", Icons.AutoMirrored.Filled.MenuBook),
                                    SegmentOption("YEAR", "Ano de Lançamento", Icons.Default.CalendarMonth)
                                )
                            )

                            val (modeLabel, nextModeLabel) = when (shelfLayout) {
                                "grid" -> "Grade" to "Lista"
                                "list" -> "Lista" to "Sequências"
                                else -> "Sequências" to "Grade"
                            }
                            Box(
                                modifier = Modifier.size(48.dp)
                                    .semantics {
                                        contentDescription = "Apresentação da estante"
                                        stateDescription = modeLabel
                                    }
                                    .clickable(role = Role.Button, onClickLabel = "Mostrar $nextModeLabel", onClick = onToggleShelfLayout),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(Modifier.size(36.dp).liquidGlassNavSurface(CircleShape, elevation = 6.dp),
                                    contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = when (shelfLayout) {
                                            "grid" -> Icons.AutoMirrored.Filled.FormatListBulleted
                                            "list" -> LucideIcons.Layers
                                            else -> Icons.Default.GridView
                                        },
                                        contentDescription = null,
                                        tint = s.textPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = headerMaterials.dividerColor, thickness = 0.5.dp)

            AppleSegmentedPicker(
                value = shelfSection,
                onChange = onChangeShelfSection,
                options = listOf(
                    SegmentOption("shelf", "Estante", LucideIcons.Library),
                    SegmentOption("diary", "Diário", LucideIcons.Calendar),
                    SegmentOption("lists", "Listas", Icons.Default.FormatListNumbered)
                )
            )
        }
    }
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().then(navigationGlass.content)) {
    if (shelfSection == "lists") {
        val accountContext=LocalContext.current
        com.example.ui.components.PersonalListsScreen(
            comics, curationViewModel.curation, onChangeShelfSection, onBackToProfile, onSelectComic,
            onConnectAccount = { curationViewModel.loginWithGoogle(accountContext) },
            searchCatalog = curationViewModel::searchCatalogForList,
            showLibraryHeader = false, profile = profile, onShareComic = onShareComicReview,
            listState = listState, libraryHeader = libraryHeader
        )
        return@Column
    }
    val mat = LocalAppleMaterials.current
    val s = mat.scheme

    val revealedSpoilers = remember { mutableStateMapOf<String, Boolean>() }

    val diaryGroups = remember(comics, shelfSection) {
        if (shelfSection != "diary") {
            emptyList()
        } else {
            val logged = comics.filter { it.status != ReadingStatus.WANT_TO_READ }
                .sortedByDescending { it.readDate.ifBlank { it.addedAt.take(10) } }
            val map = LinkedHashMap<String, MutableList<Pair<ComicEntry, String>>>()
            val monthNames = listOf(
                "Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
                "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro"
            )
            logged.forEach { item ->
                val dateStr = item.readDate.ifBlank { item.addedAt.take(10) }
                val parts = dateStr.split("-")
                val y = parts.getOrNull(0) ?: "2026"
                val mIdx = ((parts.getOrNull(1)?.toIntOrNull() ?: 10) - 1).coerceIn(0, 11)
                val day = parts.getOrNull(2)?.take(2) ?: "—"
                val label = if (dateStr.isBlank()) "Sem data" else "${monthNames[mIdx]} de $y"
                map.getOrPut(label) { mutableListOf() }.add(item to day)
            }
            map.entries.toList()
        }
    }

    val statusCounts = remember(comics) {
        var read = 0
        var reading = 0
        var want = 0
        for (c in comics) {
            when (c.status) {
                ReadingStatus.READ -> read++
                ReadingStatus.READING -> reading++
                ReadingStatus.WANT_TO_READ -> want++
            }
        }
        Triple(read, reading, want)
    }

    val filteredShelf = remember(comics, shelfStatus, shelfGenre, shelfFilterQuery, shelfSort) {
        val q = shelfFilterQuery.trim().lowercase()
        comics.filter { c ->
            if (shelfStatus != "ALL" && c.status.key != shelfStatus) return@filter false
            if (shelfGenre != "Todos" && c.genre != shelfGenre) return@filter false
            if (q.isNotEmpty()) {
                val matchT = c.title.lowercase().contains(q)
                val matchA = c.authors.lowercase().contains(q)
                val matchP = c.publisher.lowercase().contains(q)
                if (!matchT && !matchA && !matchP) return@filter false
            }
            true
        }.let { list ->
            when (shelfSort) {
                "RATING" -> list.sortedByDescending { it.rating }
                "TITLE" -> list.sortedBy { it.title.lowercase() }
                "YEAR" -> list.sortedByDescending { it.releaseYear }
                else -> list.sortedByDescending { it.addedAt }
            }
        }
    }

    val gridCols = appSettings.shelfColumns.coerceIn(2, 4)
    val gridRows = remember(filteredShelf, gridCols) { filteredShelf.chunked(gridCols) }
    val isSequencesMode = shelfSection == "shelf" && shelfLayout == "sequences"
    val sequenceGroups by androidx.compose.runtime.produceState(
        initialValue = emptyList(),
        key1 = filteredShelf,
        key2 = isSequencesMode
    ) {
        value = if (isSequencesMode) {
            SeriesSequenceEngine.groupLibraryBySequencesAsync(
                userComics = filteredShelf,
                catalogComics = CuratedCatalog.curatedComicsCatalog
            )
        } else {
            emptyList()
        }
    }

    TabScrollBackdropContainer(
        listState = listState,
        hasComics = comics.isNotEmpty(),
        showFloatingMenu = appSettings.showFloatingMenu,
        onOpenSidebar = onOpenSidebar,
        onQuickRegister = onQuickRegister
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().testTag("shelf_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 88.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "library-header", contentType = "header") { libraryHeader() }
            if (shelfSection == "shelf") {
                // Segmented Picker + Filter TextField + Genre Pills
                item(key = "shelf-filter-controls", contentType = "shelf_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AppleSegmentedPicker(
                    value = shelfStatus,
                    onChange = onChangeShelfStatus,
                    options = listOf(
                        SegmentOption("ALL", "Todos (${comics.size})"),
                        SegmentOption("READ", "Lidos (${statusCounts.first})"),
                        SegmentOption("READING", "Lendo (${statusCounts.second})"),
                        SegmentOption("WANT_TO_READ", "Fila (${statusCounts.third})")
                    )
                )

                AppleTextField(
                    value = shelfFilterQuery,
                    onChange = onChangeShelfFilterQuery,
                    placeholder = "Filtrar na sua Biblioteca por título, autor ou editora...",
                    leadingIcon = Icons.Default.Search,
                    useContentMaterial = true
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CuratedCatalog.shelfGenres.forEach { g ->
                        val selected = shelfGenre == g
                        Box(
                            modifier = Modifier
                                .then(
                                    if (selected) {
                                        Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(s.accentBg)
                                    } else {
                                        Modifier.contentMaterialSurface(RoundedCornerShape(999.dp), elevation = 2.dp)
                                    }
                                )
                                .clickable { onChangeShelfGenre(g) }
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = g,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (selected) s.accentText else s.textPrimary
                            )
                        }
                    }
                }

                ShelfLayoutPicker(shelfLayout, onChangeShelfLayout)
            }
        }

        if (filteredShelf.isEmpty()) {
            item(key = "shelf-empty-state", contentType = "empty_state_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .contentMaterialSurface(RoundedCornerShape(26.dp))
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Nenhuma edição encontrada neste filtro",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = s.textPrimary
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(s.accentBg)
                            .clickable { onGoToSearch() }
                            .padding(horizontal = 20.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "+ Buscar e Adicionar HQs",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = s.accentText
                        )
                    }
                }
            }
        } else if (shelfLayout == "grid") {
            items(
                gridRows,
                key = { row -> row.joinToString(separator = "_") { it.id } },
                contentType = { "grid_row" }
            ) { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (gridCols >= 4) 8.dp else 12.dp)
                ) {
                    rowItems.forEach { comic ->
                        ComicGridCard(
                            comic = comic,
                            appSettings = appSettings,
                            onClick = { onSelectComic(comic) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(gridCols - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        } else if (shelfLayout == "sequences") {
            items(
                sequenceGroups,
                key = { group -> "seq-group-${group.sequenceKey}" },
                contentType = { "sequence_group_card" }
            ) { group ->
                val inShelfCount = group.savedCount
                val totalKnown = group.totalCount
                val seedComic = group.issues.firstOrNull { it.isSavedInLibrary }?.comic
                    ?: group.issues.firstOrNull()?.comic
                val publisherLabel = seedComic?.publisher.orEmpty()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .contentMaterialSurface(RoundedCornerShape(24.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                    imageVector = LucideIcons.Layers,
                                    contentDescription = null,
                                    tint = s.accentColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (totalKnown > 1) "SEQUÊNCIA DE HQS" else "OBRA ÚNICA",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp,
                                    color = s.accentColor
                                )
                            }
                            Text(
                                text = group.baseSeriesTitle,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = s.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${group.primaryAuthor} • $publisherLabel",
                                fontSize = 12.sp,
                                color = s.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(s.accentColor.copy(alpha = 0.14f))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "$inShelfCount/$totalKnown na estante",
                                fontSize = 11.sp,
                                fontFamily = SpaceGroteskTabularFamily,
                                fontWeight = FontWeight.Bold,
                                color = s.accentColor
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
                        group.issues.forEach { seqItem ->
                            val userStatus = seqItem.savedEntry?.status
                            val statusText = when (userStatus) {
                                ReadingStatus.READ -> "✓ Lido"
                                ReadingStatus.READING -> "Lendo"
                                ReadingStatus.WANT_TO_READ -> "Fila"
                                null -> "+ Registrar"
                            }
                            val statusBg = when (userStatus) {
                                ReadingStatus.READ -> Color(0xFF10B981).copy(alpha = 0.20f)
                                ReadingStatus.READING -> s.accentColor.copy(alpha = 0.20f)
                                ReadingStatus.WANT_TO_READ -> Color(0xFFF59E0B).copy(alpha = 0.20f)
                                null -> if (s.isLight) Color.Black.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.10f)
                            }
                            val statusColor = when (userStatus) {
                                ReadingStatus.READ -> if (s.isLight) Color(0xFF047857) else Color(0xFF34D399)
                                ReadingStatus.READING -> s.accentColor
                                ReadingStatus.WANT_TO_READ -> if (s.isLight) Color(0xFFB45309) else Color(0xFFFBBF24)
                                null -> s.textSecondary
                            }

                            Column(
                                modifier = Modifier
                                    .width(86.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (seqItem.isSavedInLibrary) {
                                            if (s.isLight) Color.White.copy(alpha = 0.72f)
                                            else Color.White.copy(alpha = 0.07f)
                                        } else {
                                            if (s.isLight) Color.Black.copy(alpha = 0.03f)
                                            else Color.White.copy(alpha = 0.03f)
                                        }
                                    )
                                    .border(
                                        width = if (seqItem.isSavedInLibrary) 1.dp else 0.6.dp,
                                        color = if (seqItem.isSavedInLibrary) s.accentColor.copy(alpha = 0.35f)
                                        else if (s.isLight) Color.Black.copy(alpha = 0.08f)
                                        else Color.White.copy(alpha = 0.08f),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { onSelectComic(seqItem.comic) }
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
                                        spine3d = appSettings.spine3dEffect,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (seqItem.issueNumber > 0) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(4.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(
                                                    if (seqItem.isSavedInLibrary) s.accentColor
                                                    else Color.Black.copy(alpha = 0.75f)
                                                )
                                                .padding(horizontal = 5.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "#${seqItem.issueNumber}",
                                                fontSize = 9.5.sp,
                                                fontFamily = SpaceGroteskTabularFamily,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = if (seqItem.issueNumber > 0) "Edição #${seqItem.issueNumber}" else seqItem.comic.title,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = s.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(statusBg)
                                        .padding(vertical = 2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = statusText,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = statusColor,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // Botão rápido para adicionar a próxima edição (#N+1)
                        if (seedComic != null) {
                            val nextNum = ((group.issues.maxOfOrNull { it.issueNumber } ?: 0) + 1).coerceAtLeast(1)
                            Column(
                                modifier = Modifier
                                    .width(86.dp)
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
                                            fromComic = seedComic,
                                            nextIssueNumber = nextNum
                                        )
                                        onSelectComic(nextTemplate)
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
                                            text = "+ #$nextNum",
                                            fontSize = 14.sp,
                                            fontFamily = SpaceGroteskTabularFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = s.accentColor
                                        )
                                        Text(
                                            text = "Próxima",
                                            fontSize = 9.5.sp,
                                            color = s.textSecondary
                                        )
                                    }
                                }

                                Text(
                                    text = "Edição #$nextNum",
                                    fontSize = 11.sp,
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
                                        text = "+ Adicionar",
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
        } else {
            items(
                filteredShelf,
                key = { "shelf-list-${it.id}" },
                contentType = { "shelf_list_item" }
            ) { comic ->
                ShelfListComicRow(
                    comic = comic,
                    onSelectComic = onSelectComic
                )
            }
        }

        if (hasMoreComics) {
            item(key = "shelf-pagination-footer", contentType = "pagination_footer") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isLoadingMoreComics) {
                        LoadingSpinner(
                            modifier = Modifier.size(24.dp),
                            color = s.accentColor,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(s.accentBg)
                                .clickable { onLoadMoreComics() }
                                .padding(horizontal = 18.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Carregar mais quadrinhos",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = s.accentText
                            )
                        }
                    }
                }
            }
        }
        } else {
            // Mini-resumo Liquid Glass expansível logo acima da lista cronológica do Diário


            // Diário items
            if (diaryGroups.isEmpty()) {
                item(key = "shelf-diary-empty-state", contentType = "empty_state_card") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .contentMaterialSurface(RoundedCornerShape(26.dp))
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Nenhuma leitura registrada no Diário",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = s.textPrimary
                        )
                        Text(
                            text = "Ao adicionar quadrinhos na aba Buscar, eles aparecem organizados por mês aqui.",
                            fontSize = 12.sp,
                            color = s.textSecondary
                        )
                    }
                }
            } else {
                item(key = "shelf-diary-analytics-card", contentType = "diary_analytics_card") {
                    DiaryAnalyticsSummaryCard(comics = comics)
                }

                diaryGroups.forEach { (monthLabel, entries) ->
                    item(key = "shelf-diary-month-$monthLabel", contentType = "diary_month_group") {
                        DiaryMonthGroupCard(
                            monthLabel = monthLabel,
                            entries = entries,
                            appSettings = appSettings,
                            revealedSpoilers = revealedSpoilers,
                            onSelectComic = onSelectComic,
                            onShareComicReview = onShareComicReview
                        )
                    }
                }
            }
        }
    }
    }
    }
        SettingsBackButton(
            onBackToProfile,
            modifier = Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = 12.dp),
            collapsed = backCollapsed, collapseFraction = { backFraction.value },
            backdrop = navigationGlass.backdrop, label = backLabel
        )
    }
}

/**
 * ABA 3: DIÁRIO CRONOLÓGICO DE LEITURA
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiaryChronologicalTab(
    comics: List<ComicEntry>,
    profile: ReaderProfile = ReaderProfile(),
    appSettings: AppSettings,
    listState: LazyListState,
    onOpenSidebar: () -> Unit,
    onQuickRegister: () -> Unit,
    onSelectComic: (ComicEntry) -> Unit,
    onOpenStatistics: () -> Unit = {},
    onShareComicReview: (ComicEntry) -> Unit = {},
    onShareGoalSummary: (String) -> Unit = {}
) {
    val mat = LocalAppleMaterials.current
    val s = mat.scheme
    val revealedSpoilers = remember { mutableStateMapOf<String, Boolean>() }

    // O Diário exibe apenas leituras reais (Lido ou Lendo), nunca itens de "Quero Ler"
    val diaryGroups = remember(comics) {
        val logged = comics.filter { it.status != ReadingStatus.WANT_TO_READ }
            .sortedByDescending { it.readDate.ifBlank { it.addedAt.take(10) } }
        val map = LinkedHashMap<String, MutableList<Pair<ComicEntry, String>>>()
        val monthNames = listOf(
            "Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
            "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro"
        )
        logged.forEach { item ->
            val dateStr = item.readDate.ifBlank { item.addedAt.take(10) }
            val parts = dateStr.split("-")
            val y = parts.getOrNull(0) ?: "2026"
            val mIdx = ((parts.getOrNull(1)?.toIntOrNull() ?: 10) - 1).coerceIn(0, 11)
            val day = parts.getOrNull(2)?.take(2) ?: "—"
            val label = if (dateStr.isBlank()) "Sem data" else "${monthNames[mIdx]} de $y"
            map.getOrPut(label) { mutableListOf() }.add(item to day)
        }
        map.entries.toList()
    }

    TabScrollBackdropContainer(
        listState = listState,
        hasComics = comics.isNotEmpty(),
        showFloatingMenu = appSettings.showFloatingMenu,
        onOpenSidebar = onOpenSidebar,
        onQuickRegister = onQuickRegister
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = if (appSettings.showFloatingMenu) 62.dp else 12.dp,
                bottom = 88.dp
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item(key = "diary-header", contentType = "tab_header") {
                Column(modifier = Modifier.padding(bottom = 14.dp)) {
                Text(
                    text = "Registro cronológico",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = s.textSecondary
                )
                Text(
                    text = "Diário",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = s.textPrimary,
                    letterSpacing = (-0.5).sp
                )
            }
            HorizontalDivider(color = mat.dividerColor, thickness = 0.5.dp)
        }



        if (diaryGroups.isEmpty()) {
            item(key = "diary-empty-state", contentType = "empty_state_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .contentMaterialSurface(RoundedCornerShape(26.dp))
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Nenhuma leitura registrada no Diário",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = s.textPrimary
                    )
                    Text(
                        text = "Ao adicionar quadrinhos na aba Buscar, eles aparecem organizados por mês aqui.",
                        fontSize = 12.sp,
                        color = s.textSecondary
                    )
                }
            }
        } else {
            // Apple HIG Charting Data & Rating Indicators Summary Card
            item(key = "diary-analytics-card", contentType = "diary_analytics_card") {
                DiaryAnalyticsSummaryCard(comics = comics)
            }

            diaryGroups.forEach { (monthLabel, entries) ->
                item(key = "diary-month-$monthLabel", contentType = "diary_month_group") {
                    DiaryMonthGroupCard(
                        monthLabel = monthLabel,
                        entries = entries,
                        appSettings = appSettings,
                        revealedSpoilers = revealedSpoilers,
                        onSelectComic = onSelectComic,
                        onShareComicReview = onShareComicReview
                    )
                }
            }
        }
    }
    }
}

/**
 * ABA 5: BUSCA INDEPENDENTE ONLINE MULTI-API (BOTÃO DA LUPA)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchMultiApiTab(
    comics: List<ComicEntry>,
    appSettings: AppSettings,
    searchQuery: String,
    remoteResults: List<ComicEntry>,
    isSearchingApi: Boolean,
    searchUnavailable: Boolean,
    searchSourceFilter: String,
    listState: LazyListState,
    searchFocusTrigger: Long = 0L,
    onOpenSidebar: () -> Unit,
    onQuickRegister: () -> Unit,
    onChangeSearchQuery: (String) -> Unit,
    onTriggerImmediateSearch: () -> Unit = {},
    onChangeSearchSourceFilter: (String) -> Unit,
    onOpenManualModal: (String) -> Unit,
    onOpenCatalogSheetForComic: (ComicEntry, ReadingStatus) -> Unit,
    onSelectSavedComic: (ComicEntry) -> Unit,
    onOpenComicInfoModal: (ComicEntry) -> Unit = {}
) {
    val mat = LocalAppleMaterials.current
    val s = mat.scheme
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val searchFocusRequester = remember { FocusRequester() }

    LaunchedEffect(searchFocusTrigger) {
        if (searchFocusTrigger > 0L) {
            runCatching {
                searchFocusRequester.requestFocus()
                keyboardController?.show()
            }
        }
    }

    val (savedExternalIds, savedIds, savedTitles) = remember(comics) {
        val extSet = HashSet<String>(comics.size * 2)
        val idSet = HashSet<String>(comics.size * 2)
        val titleSet = HashSet<String>(comics.size * 2)
        for (c in comics) {
            val ext = c.externalId.trim().lowercase()
            if (ext.isNotEmpty()) extSet.add(ext)
            val id = c.id.trim().lowercase()
            if (id.isNotEmpty()) idSet.add(id)
            val t = c.title.trim().lowercase()
            if (t.isNotEmpty()) titleSet.add(t)
        }
        Triple(extSet, idSet, titleSet)
    }

    val savedEntryByIdOrExternal = remember(comics) {
        val map = HashMap<String, ComicEntry>(comics.size * 2)
        for (c in comics) {
            if (c.externalId.isNotBlank() && !map.containsKey(c.externalId)) {
                map[c.externalId] = c
            }
            if (c.id.isNotBlank() && !map.containsKey(c.id)) {
                map[c.id] = c
            }
        }
        map
    }

    val instantCuratedMatches = remember(searchQuery, comics, savedExternalIds, savedIds, savedTitles) {
        val q = searchQuery.trim().lowercase()
        val base = comics + CuratedCatalog.curatedComicsCatalog
        if (q.isEmpty()) {
            emptyList()
        } else {
            base.filter {
                it.title.lowercase().contains(q) ||
                    it.authors.lowercase().contains(q) ||
                    it.publisher.lowercase().contains(q) ||
                    it.genre.lowercase().contains(q)
            }
        }
    }

    val combinedSearchResults = remember(searchQuery, instantCuratedMatches, remoteResults, searchSourceFilter) {
        if (searchQuery.isBlank()) return@remember emptyList<ComicEntry>()
        val seenKeys = HashSet<String>()
        val finalItems = mutableListOf<ComicEntry>()
        fun addUnique(item: ComicEntry) {
            if(!com.example.data.PortugueseSearchPolicy.accepts(item))return
            val normTitle = item.title.lowercase().trim()
            val canonicalKey = SeriesSequenceEngine.canonicalDeduplicationKey(item)
            val extId = item.externalId.trim().lowercase()
            if (normTitle.isEmpty() ||
                seenKeys.contains(canonicalKey) ||
                seenKeys.contains(normTitle) ||
                (extId.isNotEmpty() && seenKeys.contains(extId))
            ) return
            seenKeys.add(canonicalKey)
            seenKeys.add(normTitle)
            if (extId.isNotEmpty()) seenKeys.add(extId)
            finalItems.add(item)
        }
        when (searchSourceFilter) {
            "ONLINE" -> {
                instantCuratedMatches.forEach(::addUnique)
                remoteResults.forEach(::addUnique)
            }
            "LOCAL" -> instantCuratedMatches.forEach(::addUnique)
            else -> {
                instantCuratedMatches.forEach(::addUnique)
                remoteResults.forEach(::addUnique)
            }
        }
        finalItems
    }

    TabScrollBackdropContainer(
        listState = listState,
        hasComics = comics.isNotEmpty(),
        showFloatingMenu = appSettings.showFloatingMenu,
        onOpenSidebar = onOpenSidebar,
        onQuickRegister = onQuickRegister
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().imePadding(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 88.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "search-header", contentType = "tab_header") {
                Row(
                    modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = "Catálogo de Quadrinhos e Mangás",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = s.textSecondary
                    )
                    Text(
                        text = "Buscar",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = s.textPrimary,
                        letterSpacing = (-0.5).sp
                    )
                }

                Row(
                    modifier = Modifier
                        .liquidGlassNavSurface(RoundedCornerShape(999.dp), elevation = 6.dp)
                        .clickable { onOpenManualModal("") }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = s.textPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Manual",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = s.textPrimary
                    )
                }
            }
            HorizontalDivider(color = mat.dividerColor, thickness = 0.5.dp)
        }

        // Barra de Busca em Liquid Glass + Sugestões Rápidas
        item(key = "search-bar-controls", contentType = "search_bar") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassNavSurface(RoundedCornerShape(999.dp), elevation = 8.dp)
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null
                        ) {
                            runCatching {
                                searchFocusRequester.requestFocus()
                                keyboardController?.show()
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = LucideIcons.Search,
                        contentDescription = null,
                        tint = s.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )

                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Buscar quadrinhos, mangás, autores ou editoras...",
                                fontSize = 13.5.sp,
                                color = s.textTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onChangeSearchQuery,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    onTriggerImmediateSearch()
                                    focusManager.clearFocus()
                                }
                            ),
                            textStyle = TextStyle(
                                fontFamily = PlusJakartaSansFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = s.textPrimary
                            ),
                            cursorBrush = SolidColor(s.accentColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchFocusRequester)
                        )
                    }

                    if (isSearchingApi) {
                        LoadingSpinner(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = s.accentColor
                        )
                    }

                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Limpar",
                            tint = s.textSecondary,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { onChangeSearchQuery("") }
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (searchQuery.trim().isNotEmpty()) {
                            "Resultados para \"$searchQuery\" (${combinedSearchResults.size})"
                        } else {
                            ""
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = s.textSecondary
                    )
                    if (isSearchingApi) {
                        Text(
                            text = "Buscando edições...",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = s.accentColor
                        )
                    }
                }
            }
        }

        if (combinedSearchResults.isEmpty() && !isSearchingApi) {
            item(key = "search-empty-state", contentType = "empty_state_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (searchQuery.isBlank()) Modifier else Modifier.contentMaterialSurface(RoundedCornerShape(24.dp)))
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = when {
                            searchQuery.isBlank() -> "Qual será sua próxima leitura?"
                            searchUnavailable && searchSourceFilter != "LOCAL" -> "O catálogo está indisponível no momento"
                            else -> "Nenhum resultado encontrado para “$searchQuery”"
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = s.textPrimary
                    )
                    Text(
                        text = if (searchQuery.isBlank()) "Busque por título, autor ou editora." else "Você também pode cadastrar uma edição manualmente.",
                        fontSize = 12.sp,
                        color = s.textSecondary
                    )
                    if (searchUnavailable && searchSourceFilter != "LOCAL") {
                        androidx.compose.material3.TextButton(onClick = onTriggerImmediateSearch) { Text("Tentar novamente") }
                    }
                }
            }
        } else {
            items(
                items = combinedSearchResults,
                key = { item -> item.id.ifBlank { item.externalId.ifBlank { item.title } } },
                contentType = { "search_result_item" }
            ) { item ->
                val savedEntry = savedEntryByIdOrExternal[item.externalId]
                    ?: savedEntryByIdOrExternal[item.id]

                SearchResultComicCard(
                    item = item,
                    savedEntry = savedEntry,
                    appSettings = appSettings,
                    onOpenComicInfoModal = onOpenComicInfoModal,
                    onSelectSavedComic = onSelectSavedComic,
                    onOpenCatalogSheetForComic = onOpenCatalogSheetForComic
                )
            }
        }
    }
    }
}
