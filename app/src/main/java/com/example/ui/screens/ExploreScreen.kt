package com.example.ui.screens

import com.example.data.MultiApiSearchEngine.SearchCoverage
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.EditorialDiscovery
import com.example.data.EditorialPageResult
import com.example.data.EditorialShelfStatus
import com.example.data.ExploreEditorialSource
import com.example.data.PersonalizedDiscovery
import com.example.data.RecommendedComic
import com.example.model.ComicEntry
import com.example.model.ReaderProfile
import com.example.ui.components.AppleSegmentedPicker
import com.example.ui.components.BookCover
import com.example.ui.components.HomeSkeletonBlock
import com.example.ui.components.LiquidMorphingIconButton
import com.example.ui.components.LocalHomeSkeleton
import com.example.ui.theme.LocalIOS27Theme
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import com.example.ui.components.LocalLiquidGlassBackdrop
import com.example.ui.theme.LocalAppMotion
import com.example.ui.theme.LocalAppSettings
import com.example.viewmodel.QuadrinheiroViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal object ExploreShowcaseBuilder {
    @Volatile
    private var memoCatalogStamp: String = ""
    @Volatile
    var memoStarter: List<ComicEntry> = emptyList()
        private set
    @Volatile
    var memoDc: List<ComicEntry> = emptyList()
        private set
    @Volatile
    var memoMarvel: List<ComicEntry> = emptyList()
        private set
    @Volatile
    var memoRecommendations: List<RecommendedComic> = emptyList()
        private set

    fun catalogStamp(catalog: List<ComicEntry>): String =
        if (catalog.isEmpty()) "empty" else "${catalog.size}:${catalog.first().id}:${catalog.last().id}"

    fun filterStarter(catalog: List<ComicEntry>): List<ComicEntry> {
        if (catalog.isEmpty()) return emptyList()
        val matches = catalog.filter {
            it.displayTitle.contains("Ano Um", true) ||
                it.displayTitle.contains("Watchmen", true) ||
                it.displayTitle.contains("Maus", true) ||
                it.displayTitle.contains("Sandman", true)
        }
        return matches.ifEmpty { catalog.take(12) }
    }

    fun filterDc(catalog: List<ComicEntry>): List<ComicEntry> {
        if (catalog.isEmpty()) return emptyList()
        return catalog.filter {
            it.publisher.contains("DC", true) ||
                it.publisher.contains("Vertigo", true) ||
                it.displayTitle.contains("Batman", true)
        }
    }

    fun filterMarvel(catalog: List<ComicEntry>): List<ComicEntry> {
        if (catalog.isEmpty()) return emptyList()
        return catalog.filter {
            it.publisher.contains("Marvel", true) ||
                it.displayTitle.contains("Aranha", true) ||
                it.displayTitle.contains("Demolidor", true)
        }
    }

    fun hasSameComicIds(current: List<ComicEntry>, next: List<ComicEntry>): Boolean {
        if (current.size != next.size) return false
        for (i in current.indices) {
            if (current[i].id != next[i].id || current[i].coverUrl != next[i].coverUrl) return false
        }
        return true
    }

    fun hasSameRecommendations(current: List<RecommendedComic>, next: List<RecommendedComic>): Boolean {
        if (current.size != next.size) return false
        for (i in current.indices) {
            if (current[i].comic.id != next[i].comic.id ||
                current[i].reasonLabel != next[i].reasonLabel ||
                current[i].comic.coverUrl != next[i].comic.coverUrl
            ) return false
        }
        return true
    }

    @Synchronized
    fun updateMemoizedSlices(
        stamp: String,
        starter: List<ComicEntry>,
        dc: List<ComicEntry>,
        marvel: List<ComicEntry>
    ) {
        memoCatalogStamp = stamp
        memoStarter = starter
        memoDc = dc
        memoMarvel = marvel
    }

    @Synchronized
    fun updateMemoizedRecommendations(recs: List<RecommendedComic>) {
        memoRecommendations = recs
    }

    @Synchronized
    fun resetMemoForTests() {
        memoCatalogStamp = ""
        memoStarter = emptyList()
        memoDc = emptyList()
        memoMarvel = emptyList()
        memoRecommendations = emptyList()
    }
}

@Composable
internal fun ExploreScreen(
    comics: List<ComicEntry>,
    listState: LazyListState,
    onComic: (ComicEntry) -> Unit,
    onSearch: (String) -> Unit,
    profile: ReaderProfile = ReaderProfile(),
    viewModel: QuadrinheiroViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
    onLogin: () -> Unit = {},
    onRecommendedComic: (RecommendedComic) -> Unit = { onComic(it.comic) },
    editorialSource: ExploreEditorialSource = EditorialDiscovery
) {
    val theme = LocalIOS27Theme.current
    val appContext = LocalContext.current.applicationContext
    var collection by rememberSaveable { mutableStateOf<String?>(null) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val communityState = rememberLazyListState()
    val isBackPreview = com.example.ui.components.LocalBackPreview.current
    val exploreRecommendationState by viewModel.exploreRecommendationState.collectAsStateWithLifecycle()
    val recommendations = exploreRecommendationState.recommendations
    val localRestoreComplete by viewModel.isLocalRestoreComplete.collectAsStateWithLifecycle()
    val recommendationsLoading = exploreRecommendationState.isRefreshing || !localRestoreComplete
    val retryRecommendations: (() -> Unit)? = when {
        recommendationsLoading || isBackPreview -> null
        exploreRecommendationState.coverage == SearchCoverage.PARTIAL ||
            exploreRecommendationState.coverage == SearchCoverage.UNAVAILABLE ->
            { { viewModel.triggerRecommendationRefreshIfNeeded(forceRefresh = true) } }
        else -> null
    }
    val editorial by editorialSource.shelves.collectAsStateWithLifecycle()
    val statuses by editorialSource.shelfStatuses.collectAsStateWithLifecycle()
    val editorialExtraPages = remember { mutableStateMapOf<String, Int>() }
    val pageResults = remember { mutableStateMapOf<String, EditorialPageResult>() }
    var pageRequest by remember { mutableStateOf<String?>(null) }
    val retrying = remember { mutableStateMapOf<String, Boolean>() }
    val editorialScope = rememberCoroutineScope()
    if (!isBackPreview) {
        LaunchedEffect(viewModel) {
            viewModel.curation.load()
            viewModel.exploreReselectEvents.collect { collection=null;tab=0 }
        }
        LaunchedEffect(appContext, editorialSource) {
            withContext(Dispatchers.IO) { editorialSource.load(appContext) }
        }
        LaunchedEffect(collection, pageRequest, editorialSource) {
            val title = pageRequest ?: return@LaunchedEffect
            if (collection != title) {
                pageRequest = null
                return@LaunchedEffect
            }
            val page = maxOf(editorialExtraPages.getOrDefault(title, 0), editorialSource.currentPage(title))
            try {
                val result = withContext(Dispatchers.IO) { editorialSource.loadMoreForShelf(appContext, title, page) }
                if (collection == title && pageRequest == title) {
                    pageResults[title] = result
                    if (result == EditorialPageResult.Advanced) editorialExtraPages[title] = page + 1
                }
            } finally {
                if (pageRequest == title) pageRequest = null
            }
        }
    }
    fun editorialStatus(title: String) = if (retrying[title] == true) EditorialShelfStatus.Loading
        else statuses[title] ?: EditorialShelfStatus.Loading
    fun retryEditorial(title: String) {
        if (retrying[title] == true) return
        retrying[title] = true
        editorialScope.launch {
            try {
                withContext(Dispatchers.IO) { editorialSource.load(appContext, retryShelf = title) }
            } finally {
                retrying.remove(title)
            }
        }
    }
    com.example.ui.components.AppPageTransition(
        page = com.example.ui.components.AppPage("explore", collection, null, false),
        backEnabled = collection != null,
        backPage = com.example.ui.components.AppPage("explore", null, null, false),
        onBack = { collection = null }
    ) { destination ->
        val selected = destination.settings
        val glass = rememberNavigationGlass()
        val density = LocalDensity.current
        val reduceTransparency = LocalAppSettings.current.reduceTransparency
        val reduceMotion = LocalAppMotion.current.reduced
        val rootScroll = rememberScrollEdgeFraction(if (tab == 0) listState else communityState, fadeDistanceDp = 64.dp)
        val titleVisible by remember(rootScroll, reduceMotion) {
            derivedStateOf { rootScroll.value < if (reduceMotion) .72f else .5f }
        }
        val labels = remember { listOf("Descobrir", "Comunidade") }
        val textMeasurer = rememberTextMeasurer()
        val minimumPickerWidth = with(density) {
            (labels.maxOf { textMeasurer.measure(it, style = TextStyle(fontSize = 15.sp)).size.width } * 2).toDp() + 48.dp
        }
        val titleHeight = with(density) {
            textMeasurer.measure("Explorar", style = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Bold)).size.height.toDp()
        }
        val headerHeight = maxOf(48.dp, titleHeight) + maxOf(48.dp, 34.dp * density.fontScale) + 36.dp
        Box(Modifier.fillMaxSize()) {
            if (selected == null && tab == 1) {
                CommunityScreen(comics, profile, onLogin, listState = communityState,
                    feedModifier = glass.content, topPadding = headerHeight + 16.dp)
            } else {
                val expandedState = rememberLazyListState()
                val collapseProgress = rememberScrollEdgeFraction(expandedState)
                val backCollapsed by remember(collapseProgress) {
                    derivedStateOf { collapseProgress.value >= 0.5f }
                }
                val visibleKeys by remember(listState) {
                    derivedStateOf { listState.layoutInfo.visibleItemsInfo.mapNotNull { it.key as? String }.toSet() }
                }
                val rootHasVisibleSkeleton = if (selected == null && !isBackPreview) {
                    visibleKeys.any { title ->
                        if (title == "Para você") recommendations.isEmpty() && recommendationsLoading
                        else title in editorialSource.titles && editorial[title].isNullOrEmpty() &&
                            editorialStatus(title) == EditorialShelfStatus.Loading
                    }
                } else false
                val expandedLoading = selected != null && when {
                    pageRequest == selected -> true
                    selected == "Para você" -> recommendations.isEmpty() && recommendationsLoading
                    else -> editorial[selected].isNullOrEmpty() && editorialStatus(selected) == EditorialShelfStatus.Loading
                }
                val pulse = rememberExploreSkeletonPulse((rootHasVisibleSkeleton || expandedLoading) && !isBackPreview)
                Box(Modifier.fillMaxSize()) {
                    CompositionLocalProvider(LocalExplorePlaceholderPulse provides pulse) {
                    LazyColumn(
                        state = if (selected == null) listState else expandedState,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(glass.content)
                            .testTag(if (selected == null) "explore_page" else "explore_collection"),
                        contentPadding = PaddingValues(
                            start = 20.dp,
                            end = 20.dp,
                            top = if (selected == null) headerHeight + 16.dp else 64.dp,
                            bottom = 208.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(26.dp)
                    ) {
                        if (selected != null) {
                            item(key = "selected_header", contentType = "explore_header") {
                                Text(
                                    selected,
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).semantics { heading() },
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 32.sp
                                )
                            }
                            val personal = selected == "Para você"
                            val entries = if (personal) recommendations.map { it.comic } else editorial[selected].orEmpty()
                            val recommendationsById = if (personal) recommendations.associateBy { it.comic.id } else emptyMap()
                            items(
                                items = entries.chunked(3),
                                key = { it.first().id },
                                contentType = { "explore_grid_row" }
                            ) { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    row.forEach { comic ->
                                        val recommendation = recommendationsById[comic.id]
                                        Column(Modifier.weight(1f)) {
                                            ExplorePoster(
                                                comic = comic,
                                                modifier = Modifier.fillMaxWidth(),
                                                onComic = { selectedComic ->
                                                    if (recommendation != null) onRecommendedComic(recommendation)
                                                    else onComic(selectedComic)
                                                },
                                                reasonLabel = recommendation?.reasonLabel
                                            )
                                        }
                                    }
                                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                            if (entries.isEmpty()) {
                                val status = if (personal) {
                                    if (recommendationsLoading) EditorialShelfStatus.Loading else EditorialShelfStatus.Empty
                                } else editorialStatus(selected)
                                if (status == EditorialShelfStatus.Loading) {
                                    items(2, key = { "selected-loading-$it" }) { index ->
                                        ExplorePlaceholderRow(personal, loadingTitle = selected.takeIf { index == 0 })
                                    }
                                } else item(key = "selected_empty", contentType = "explore_empty") {
                                    if (personal) RecommendationEmptyState(retryRecommendations)
                                    else EditorialEmptyState(status) { retryEditorial(selected) }
                                }
                            } else if (personal && retryRecommendations != null) {
                                item(key = "selected_retry") { RecommendationRetry(retryRecommendations) }
                            } else if (!personal && entries.size < 48 && !editorialSource.isExhausted(selected) &&
                                pageResults[selected] != EditorialPageResult.Exhausted) {
                                val isLoadingMore = pageRequest == selected
                                if (isLoadingMore) {
                                    item(key = "selected_paging_placeholders") { ExplorePlaceholderRow(false, loadingTitle = "mais edições") }
                                }
                                if (!isLoadingMore) item(key = "selected_load_more", contentType = "explore_load_more") {
                                    Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
                                        TextButton(
                                            onClick = { if (pageRequest != selected) pageRequest = selected },
                                            modifier = Modifier.heightIn(min = 48.dp).semantics { liveRegion = LiveRegionMode.Polite }
                                        ) {
                                            Text(
                                                when {
                                                    pageResults[selected] == EditorialPageResult.Retry -> "Tentar carregar mais edições"
                                                    else -> "Carregar mais edições"
                                                },
                                                color = theme.accent,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.sp
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            item(key = "Para você", contentType = "explore_for_you_section") {
                                ExploreForYouSection(
                                    recommendations = recommendations,
                                    loading = recommendationsLoading,
                                    onRetry = retryRecommendations,
                                    onExpand = { collection = "Para você" },
                                    onRecommendedComic = onRecommendedComic
                                )
                            }
                            items(editorialSource.titles, key = { it }, contentType = { "explore_shelf_section" }) { title ->
                                ExploreCatalogSection(
                                    title = title, entries = editorial[title].orEmpty(), status = editorialStatus(title),
                                    onExpand = { collection = title }, onRetry = { retryEditorial(title) },
                                    onComic = onComic
                                )
                            }
                        }
                    }
                    }
                    if (selected != null) {
                        SettingsBackButton(
                            onBack = { collection = null },
                            collapsed = backCollapsed,
                            label = "Explorar",
                            backdrop = glass.backdrop,
                            collapseFraction = { collapseProgress.value },
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 16.dp, top = 8.dp)
                        )
                        CompositionLocalProvider(LocalLiquidGlassBackdrop provides glass.backdrop) {
                            LiquidMorphingIconButton(Icons.Default.Search, "Buscar quadrinhos", { onSearch("") },
                                adaptiveLuminance = true,
                                modifier = Modifier.align(Alignment.TopEnd).padding(end = 16.dp, top = 8.dp).size(48.dp))
                        }
                    }
                }
            }
            if (selected == null) {
                CompositionLocalProvider(LocalLiquidGlassBackdrop provides glass.backdrop) {
                    Layout(
                        modifier = Modifier.fillMaxWidth()
                            .semantics { paneTitle = "Explorar" }
                            .drawWithCache {
                                val scrim = Brush.verticalGradient(
                                    listOf(theme.bgPrimary, theme.bgPrimary.copy(alpha = .82f), theme.bgPrimary.copy(alpha = 0f))
                                )
                                onDrawBehind {
                                    if (reduceTransparency) drawRect(theme.bgPrimary)
                                    else drawRect(scrim, alpha = rootScroll.value)
                                }
                            },
                        content = {
                            Text(
                                "Explorar",
                                Modifier.then(if (titleVisible) Modifier.semantics { heading() }
                                    else Modifier.clearAndSetSemantics { }).graphicsLayer {
                                    alpha = if (reduceMotion) {
                                        if (titleVisible) 1f else 0f
                                    } else (1f - 2f * rootScroll.value).coerceAtLeast(0f)
                                },
                                color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 32.sp
                            )
                            AppleSegmentedPicker(labels, tab, { tab = it }, Modifier.fillMaxWidth())
                            LiquidMorphingIconButton(
                                icon = Icons.Default.Search,
                                contentDescription = "Buscar quadrinhos",
                                onClick = { onSearch("") },
                                adaptiveLuminance = true,
                                modifier = Modifier.size(48.dp)
                            )
                        }
                    ) { children, constraints ->
                        val progress = if (reduceMotion) {
                            if (titleVisible) 0f else 1f
                        } else rootScroll.value
                        val side = 16.dp.roundToPx()
                        val gap = 8.dp.roundToPx()
                        val width = (constraints.maxWidth - 2 * side).coerceAtLeast(0)
                        val unconstrained = constraints.copy(minWidth = 0, minHeight = 0, maxWidth = width)
                        val search = children[2].measure(unconstrained)
                        val fits = width >= minimumPickerWidth.roundToPx() + search.width + gap
                        val textWidth = (width - search.width - gap).coerceAtLeast(0)
                        val title = children[0].measure(unconstrained.copy(maxWidth = textWidth))
                        val rowHeight = maxOf(search.height, title.height)
                        fun interpolate(start: Int, end: Int) = (start + (end - start) * progress).roundToInt()
                        val squeeze = (progress * 2f).coerceAtMost(1f)
                        val pickerWidth = if (fits) (width + (textWidth - width) * squeeze).roundToInt() else width
                        val picker = children[1].measure(unconstrained.copy(minWidth = pickerWidth, maxWidth = pickerWidth))
                        val top = interpolate(12.dp.roundToPx(), 4.dp.roundToPx())
                        val titleY = top + (rowHeight - title.height) / 2
                        val pickerY = interpolate(rowHeight + 12.dp.roundToPx(),
                            if (fits) (search.height - picker.height).coerceAtLeast(0) / 2
                            else search.height + 4.dp.roundToPx())
                        val searchY = if (fits) (pickerY + (picker.height - search.height) / 2)
                            .let { target -> interpolate((rowHeight - search.height) / 2, target) }
                        else interpolate((rowHeight - search.height) / 2, 0)
                        val height = top + maxOf(searchY + search.height, pickerY + picker.height) + top
                        layout(constraints.maxWidth, height.coerceIn(constraints.minHeight, constraints.maxHeight)) {
                            title.placeRelative(side, titleY)
                            picker.placeRelative(side, top + pickerY)
                            search.placeRelative(side + width - search.width, top + searchY)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreForYouSection(
    recommendations: List<RecommendedComic>,
    loading: Boolean,
    onRetry: (() -> Unit)?,
    onExpand: () -> Unit,
    onRecommendedComic: (RecommendedComic) -> Unit
) {
    val theme = LocalIOS27Theme.current
    val carousel = remember(recommendations) { PersonalizedDiscovery.carousel(recommendations) }
    if (carousel.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onExpand),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeading("Para você")
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Ver seleção Para você", tint = theme.textSecondary)
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(
                    items = carousel,
                    key = { it.comic.id },
                    contentType = { "explore_poster" }
                ) { recommendation ->
                    Column(Modifier.width(124.dp)) {
                        ExplorePoster(
                            comic = recommendation.comic,
                            modifier = Modifier.fillMaxWidth(),
                            onComic = { onRecommendedComic(recommendation) },
                            reasonLabel = recommendation.reasonLabel
                        )
                    }
                }
            }
            if (onRetry != null) RecommendationRetry(onRetry, partial = true)
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) { SectionHeading("Para você") }
            if (loading) ExploreLoadingShelf("Para você", personal = true) else RecommendationEmptyState(onRetry)
        }
    }
}

@Composable
private fun ExploreCatalogSection(
    title: String,
    entries: List<ComicEntry>,
    status: EditorialShelfStatus,
    onExpand: () -> Unit,
    onRetry: () -> Unit,
    onComic: (ComicEntry) -> Unit
) {
    val theme = LocalIOS27Theme.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(enabled = entries.isNotEmpty(), onClick = onExpand),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionHeading(title)
            if (entries.isNotEmpty()) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Ver seleção $title", tint = theme.textSecondary)
        }
        if (entries.isEmpty() && status == EditorialShelfStatus.Loading) ExploreLoadingShelf(title, personal = false)
        else if (entries.isEmpty()) EditorialEmptyState(status, onRetry)
        else LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(
                items = entries.take(10),
                key = { it.id },
                contentType = { "explore_poster" }
            ) { comic ->
                ExplorePoster(comic, Modifier.width(112.dp), onComic, null)
            }
        }
        if (status == EditorialShelfStatus.Partial) {
            TextButton(onClick = onRetry) { Text("Tentar novamente", color = theme.accent) }
        }
    }
}

@Composable
private fun RecommendationRetry(onRetry: () -> Unit, partial: Boolean = false) {
    if (partial) {
        Text(
            "Algumas sugestões não foram atualizadas.",
            color = LocalIOS27Theme.current.textSecondary, fontSize = 14.sp
        )
    }
    TextButton(onClick = onRetry, modifier = Modifier.testTag("recommendations_retry")) {
        Text("Tentar novamente", color = LocalIOS27Theme.current.accent)
    }
}

@Composable
private fun RecommendationEmptyState(onRetry: (() -> Unit)?) {
    if (onRetry != null) {
        RecommendationRetry(onRetry)
        return
    }
    Text(
        "Suas sugestões aparecem aqui com base nas leituras e nos favoritos.",
        color = LocalIOS27Theme.current.textSecondary, fontSize = 13.sp
    )
}

@Composable
private fun EditorialEmptyState(status: EditorialShelfStatus, onRetry: () -> Unit) {
    val theme = LocalIOS27Theme.current
    Column {
        Text(if (status == EditorialShelfStatus.Failed) "Não foi possível carregar esta seleção."
            else "Nenhuma edição disponível nesta seleção.", color = theme.textSecondary, fontSize = 13.sp)
        if (status == EditorialShelfStatus.Failed) TextButton(onClick = onRetry) { Text("Tentar novamente", color = theme.accent) }
    }
}

@Composable
private fun rememberExploreSkeletonPulse(active: Boolean): State<Float> {
    val still = remember { mutableFloatStateOf(.7f) }
    if (!active || LocalAppMotion.current.reduced) return still
    return rememberInfiniteTransition(label = "exploreLoading").animateFloat(
        initialValue = .45f, targetValue = .9f,
        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "explorePlaceholder"
    )
}

@Composable
private fun ExploreLoadingShelf(title: String, personal: Boolean) {
    LazyRow(
        Modifier.testTag("explore_loading_$title").exploreLoadingSemantics(title),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        userScrollEnabled = false) {
        items(8, key = { "explore-placeholder-$it" }) {
            ExplorePlaceholder(Modifier.width(if (personal) 124.dp else 112.dp), personal)
        }
    }
}

@Composable
private fun ExplorePlaceholderRow(personal: Boolean, loadingTitle: String? = null) {
    val status = if (loadingTitle == null) Modifier else Modifier.exploreLoadingSemantics(loadingTitle)
    Row(Modifier.fillMaxWidth().then(status), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(3) { ExplorePlaceholder(Modifier.weight(1f), personal) }
    }
}

private fun Modifier.exploreLoadingSemantics(title: String) = semantics {
    contentDescription = "Preparando $title"
    liveRegion = LiveRegionMode.Polite
}

@Composable
private fun ExplorePlaceholder(modifier: Modifier, personal: Boolean) {
    CompositionLocalProvider(LocalHomeSkeleton provides LocalExplorePlaceholderPulse.current) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            HomeSkeletonBlock(Modifier.fillMaxWidth().aspectRatio(2f / 3f))
            if (personal) HomeSkeletonBlock(Modifier.fillMaxWidth(.55f).height(10.dp))
            HomeSkeletonBlock(Modifier.fillMaxWidth(.86f).height(12.dp))
            HomeSkeletonBlock(Modifier.fillMaxWidth(.62f).height(12.dp))
        }
    }
}

private val LocalExplorePlaceholderPulse = staticCompositionLocalOf<State<Float>?> { null }

@Composable
private fun ExplorePoster(
    comic: ComicEntry,
    modifier: Modifier,
    onComic: (ComicEntry) -> Unit,
    reasonLabel: String? = null
) {
    val t = LocalIOS27Theme.current
    val semanticDescription = buildString {
        append(comic.displayTitle)
        if (comic.authors.isNotBlank()) append(", de ").append(comic.authors)
        if (!reasonLabel.isNullOrBlank()) append(". Motivo: ").append(reasonLabel)
    }
    Column(
        modifier
            .testTag("explore_poster")
            .semantics(mergeDescendants = true) {
                contentDescription = semanticDescription
            }
            .clickable(onClickLabel = "Ver detalhes de ${comic.displayTitle}") { onComic(comic) },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        BookCover(
            comic.coverUrl,
            comic.displayTitle,
            spine3d = false,
            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f)
        )
        if (!reasonLabel.isNullOrBlank()) {
            Text(
                reasonLabel.replaceFirst("Destaque do universo ", "Do universo "),
                color = t.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            comic.displayTitle,
            color = t.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            comic.authors,
            color = t.textSecondary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
