package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.LocalIOS27Theme

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ReaderProfileScreen(comics: List<ComicEntry>, profile: ReaderProfile, settings: AppSettings,
    listState: LazyListState, onSettings: () -> Unit, onLibrary: () -> Unit,
    onEditProfile: () -> Unit, onUpdateShowcase: (List<String>, List<String>, Map<String, String>) -> Unit,
    onCommitProfile: suspend (ReaderProfile, String) -> Boolean = { _, _ -> false },
    handleCheckUnavailable: Boolean = false,
    editorProfile: ReaderProfile = profile,
    onHandleChange: (String) -> Unit = {}, handleFeedback: String = "",
    onComic: (ComicEntry) -> Unit, onStatistics: () -> Unit) {
    val theme = LocalIOS27Theme.current
    val latestSettings by rememberUpdatedState(settings)
    val updateShowcase by rememberUpdatedState(onUpdateShowcase)
    // Preserve changes accepted this frame until the ViewModel's emission reaches Compose.
    var pendingShowcase by remember(profile.handle) { mutableStateOf<Pair<AppSettings, AppSettings>?>(null) }
    SideEffect {
        if (pendingShowcase?.first != settings) pendingShowcase = null
    }
    fun changeShowcase(transform: (AppSettings) -> AppSettings) {
        val base = latestSettings
        val current = pendingShowcase?.takeIf { it.first == base }?.second ?: base
        val next = transform(current)
        if (next != current) {
            pendingShowcase = base to next
            updateShowcase(next.profileFavoriteComicIds, next.profileFavoriteCharacters, next.profileShowcaseDetails)
        }
    }
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val context = androidx.compose.ui.platform.LocalContext.current
    var showFallbackActions by rememberSaveable { mutableStateOf(false) }
    var slotMenu by rememberSaveable { mutableStateOf(false) }
    val remoteCatalog by com.example.data.ModernCatalog.entries.collectAsState()
    LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.example.data.CharacterDirectory.preload(context)
        }
    }
    var editorOpen by rememberSaveable { mutableStateOf(false) }
    var editSlot by rememberSaveable { mutableIntStateOf(-1) }
    var characters by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var returnFocusTo by remember { mutableStateOf<Pair<Boolean, Int>?>(null) }
    val term = query.trim()

    fun closeFavorite() {
        if (editSlot >= 0) returnFocusTo = characters to editSlot
        editSlot = -1
        query = ""
    }

    val menuHost = LocalLiquidGlassMenuHost.current
    val slotAnchors = remember { mutableMapOf<Pair<Boolean, Int>, LayoutCoordinates>() }
    var menuSlot by remember { mutableStateOf<Pair<Boolean, Int>?>(null) }
    val favoriteMenuId = remember { "profile_favorite_" + System.nanoTime() }
    DisposableEffect(menuHost, favoriteMenuId) {
        onDispose { menuHost?.dismissMenu(favoriteMenuId, restoreFocus = false) }
    }
    fun removeFavorite(inCharacters: Boolean, slot: Int, entry: String) {
        changeShowcase remove@{ current ->
            val ids = current.profileFavoriteComicIds.toMutableList()
            val names = current.profileFavoriteCharacters.toMutableList()
            val slots = if (inCharacters) names else ids
            if (slots.getOrNull(slot) != entry) return@remove current
            slots.removeAt(slot)
            val retained = current.profileShowcaseDetails.filterKeys { key ->
                ids.any { key == "comic:$it" } || names.any { key == "character:$it" }
            }
            current.copy(profileFavoriteComicIds = ids, profileFavoriteCharacters = names, profileShowcaseDetails = retained)
        }
    }
    fun openFavorite(isCharacter: Boolean, slot: Int) {
        val favorites = if (isCharacter) latestSettings.profileFavoriteCharacters else latestSettings.profileFavoriteComicIds
        val entry = favorites.getOrNull(slot)
        val target = isCharacter to slot
        val anchor = slotAnchors[target]?.takeIf { it.isAttached }?.boundsInRoot()
            ?.let { IntRect(it.topLeft.round(), it.bottomRight.round()) }
            ?.takeIf { it.width > 0 && it.height > 0 }
        showFallbackActions = menuHost == null || anchor == null
        fun showPicker(artwork: Boolean) {
            val live = if (isCharacter) latestSettings.profileFavoriteCharacters else latestSettings.profileFavoriteComicIds
            if (live.getOrNull(slot) != entry) return
            returnFocusTo = null
            characters = isCharacter
            editSlot = slot
            slotMenu = artwork
            query = ""
        }
        if (entry == null || anchor == null || menuHost == null) {
            showPicker(artwork = entry != null)
            return
        }
        val label = if (isCharacter) "Personagem favorito" else "HQ favorita"
        menuSlot = target
        menuHost.showMenu(LiquidGlassMenuRequest(
            id = favoriteMenuId, anchorBounds = anchor, triggerLabel = label,
            selectionMenu = false, onDismiss = { menuSlot = null },
            restoreTriggerFocus = { returnFocusTo = isCharacter to slot },
            items = listOf(
                LiquidGlassMenuItemData(if (isCharacter) "Escolher retrato" else "Escolher capa", Icons.Default.Image) { showPicker(true) },
                LiquidGlassMenuItemData(if (isCharacter) "Trocar personagem" else "Trocar HQ", Icons.Default.SwapHoriz,
                    showDividerBelow = true) { showPicker(false) },
                LiquidGlassMenuItemData("Remover dos favoritos", Icons.Default.DeleteOutline, destructive = true) {
                    removeFavorite(isCharacter, slot, entry)
                    returnFocusTo = isCharacter to slot
                }
            )
        ))
    }

    val favoriteSlotModifier: @Composable (Boolean, Int) -> Modifier = { isCharacter, slot ->
        Modifier.composed {
            val requester = remember { FocusRequester() }
            val windowInfo = LocalWindowInfo.current
            var placement by remember { mutableStateOf<LayoutCoordinates?>(null) }
            val target = isCharacter to slot
            DisposableEffect(target, menuHost) {
                onDispose {
                    if (slotAnchors[target] === placement) {
                        slotAnchors.remove(target)
                        if (menuSlot == target) menuHost?.dismissMenu(favoriteMenuId, restoreFocus = false)
                    }
                }
            }
            val restoring = returnFocusTo == target && editSlot < 0
            LaunchedEffect(restoring, placement, windowInfo.isWindowFocused) {
                if (restoring && windowInfo.isWindowFocused) {
                    // A lazy slot can leave the screen while the sheet returns window focus.
                    repeat(2) {
                        withFrameNanos { }
                        if (placement?.isAttached != true || returnFocusTo != target || editSlot >= 0) return@LaunchedEffect
                        try {
                            requester.requestFocus()
                            returnFocusTo = null
                            return@LaunchedEffect
                        } catch (_: IllegalStateException) {
                            // The focus node may still be attaching after the window handoff.
                        }
                    }
                }
            }
            Modifier.focusRequester(requester).trackMenuPress(menuHost, favoriteMenuId).onGloballyPositioned { coordinates ->
                placement = coordinates
                slotAnchors[target] = coordinates
                if (menuSlot == target && coordinates.isAttached) {
                    val bounds = coordinates.boundsInRoot()
                    val rect = IntRect(bounds.topLeft.round(), bounds.bottomRight.round())
                    if (rect.width > 0 && rect.height > 0) menuHost?.updateAnchorBounds(favoriteMenuId, rect)
                    else menuHost?.dismissMenu(favoriteMenuId, restoreFocus = false)
                }
            }
        }
    }
    var retrySearch by remember { mutableIntStateOf(0) }
    val shouldSearch = editSlot >= 0 && !slotMenu && (characters || term.length >= 2)
    val searchKeys = arrayOf<Any>(editSlot, slotMenu, characters, term, settings.searchProvider, settings.hdCovers, retrySearch)
    var remoteComics by remember(*searchKeys) { mutableStateOf(emptyList<ComicEntry>()) }
    var seedCharacters by remember(editSlot, slotMenu, characters, term) { mutableStateOf(emptyList<com.example.data.CharacterResult>()) }
    var additionalCharacters by remember(*searchKeys) { mutableStateOf(emptyList<com.example.data.CharacterResult>()) }
    val characterResults = remember(seedCharacters, additionalCharacters, term) {
        com.example.data.CharacterDirectory.match(seedCharacters + additionalCharacters, term)
    }
    var searchLoading by remember(*searchKeys) { mutableStateOf(shouldSearch) }
    var searchFailed by remember(*searchKeys) { mutableStateOf(false) }
    // Fast O(1) lookup for the 4 showcase comic slots — avoids scanning/normalizing hundreds of catalog entries on tab switch.
    val byId = remember(comics, settings.profileFavoriteComicIds, settings.profileShowcaseDetails) {
        buildMap<String, ComicEntry> {
            for (favId in settings.profileFavoriteComicIds) {
                if (favId.isBlank()) continue
                val snapshot = settings.profileShowcaseDetails["comic:$favId"]?.let(com.example.data.ProfileShowcase::restoreComic)
                val resolved = comics.firstOrNull { it.id == favId || it.externalId == favId }
                    ?: snapshot
                    ?: com.example.data.CuratedCatalog.curatedComicsCatalog.firstOrNull { it.id == favId || it.externalId == favId }
                if (resolved != null) {
                    put(favId, resolved.copy(coverUrl = snapshot?.coverUrl.orEmpty().ifBlank { resolved.coverUrl }))
                }
            }
        }
    }
    val needsComicPickerCandidates = editSlot >= 0 && !slotMenu && !characters
    var candidates by remember { mutableStateOf(emptyList<ComicEntry>()) }
    var candidatesReady by remember(comics, settings.profileShowcaseDetails, remoteCatalog) { mutableStateOf(false) }
    LaunchedEffect(needsComicPickerCandidates, comics, settings.profileShowcaseDetails, remoteCatalog) {
        if (!needsComicPickerCandidates) return@LaunchedEffect
        candidates = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val snapshots = settings.profileShowcaseDetails
                .filterKeys { it.startsWith("comic:") }
                .values
                .mapNotNull(com.example.data.ProfileShowcase::restoreComic)
            com.example.data.CatalogSearchPolicy.unique(
                snapshots + comics + remoteCatalog + com.example.data.CuratedCatalog.curatedComicsCatalog
            )
        }
        candidatesReady = true
    }
    val readCount = remember(comics) { comics.count { it.status == ReadingStatus.READ } }
    val readingCount = remember(comics) { comics.count { it.status == ReadingStatus.READING } }
    val ratedCount = remember(comics) { comics.count { it.rating > 0f } }
    val reviews = remember(comics) { comics.filter { it.review.isNotBlank() }.sortedByDescending { it.updatedAt }.take(3) }
    LaunchedEffect(settings.profileFavoriteCharacters, settings.profileShowcaseDetails) {
        fun needsSnapshot(detail: String?) = detail.isNullOrBlank() || !detail.trimStart().startsWith("{")
        val missing = settings.profileFavoriteCharacters.filter { needsSnapshot(settings.profileShowcaseDetails["character:$it"]) }
        if (missing.isEmpty()) return@LaunchedEffect
        val snapshots = mutableMapOf<String, String>()
        try {
            for (name in missing) {
                val result = com.example.data.CharacterDirectory.search(context, name)
                    .firstOrNull { it.name.take(60).equals(name, ignoreCase = true) } ?: continue
                val existingImage = com.example.data.ProfileShowcase.characterImage(settings.profileShowcaseDetails["character:$name"].orEmpty())
                snapshots[name] = com.example.data.ProfileShowcase.characterSnapshot(result, existingImage.ifBlank { result.image })
            }
            coroutineContext.ensureActive()
            if (snapshots.isNotEmpty()) changeShowcase { current ->
                val additions = snapshots.filterKeys {
                    it in current.profileFavoriteCharacters &&
                        current.profileShowcaseDetails["character:$it"] == settings.profileShowcaseDetails["character:$it"]
                }.mapKeys { (name, _) -> "character:$name" }
                current.copy(profileShowcaseDetails = current.profileShowcaseDetails + additions)
            }
        } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
        catch (_: Exception) { }
    }
    val multiSearchEngine = remember { com.example.data.MultiApiSearchEngine() }
    LaunchedEffect(editSlot, slotMenu, characters, term) {
        if (editSlot < 0 || slotMenu || !characters) return@LaunchedEffect
        try {
            seedCharacters = com.example.data.CharacterDirectory.searchSeed(context, term)
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            throw cancel
        } catch (_: java.io.IOException) {
            // Keep the indexed and remote search available if the bundled seed cannot be read.
        } catch (_: org.json.JSONException) {
        }
    }
    LaunchedEffect(*searchKeys) {
        if (!shouldSearch) return@LaunchedEffect
        try {
            kotlinx.coroutines.delay(180)
            if (characters) {
                val local = com.example.data.CharacterDirectory.searchLocal(context, term)
                coroutineContext.ensureActive()
                additionalCharacters = local
                val (results, available) = com.example.data.CharacterDirectory.searchWithAvailability(context, term)
                coroutineContext.ensureActive()
                additionalCharacters = local + results
                searchFailed = !available
            } else {
                multiSearchEngine.searchForUser(term, "PT", settings.searchProvider, settings.hdCovers, groupWorks = false)
                    .collect { partial ->
                        coroutineContext.ensureActive()
                        remoteComics = partial
                    }
            }
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            throw cancel
        } catch (_: Exception) {
            searchFailed = true
        } finally {
            searchLoading = false
        }
    }
    AppPageTransition(
        page = AppPage(if (editorOpen) "profileEditor" else "profile", null, null, false),
        backEnabled = false, // The editor confirms unsaved changes before leaving.
        onBack = { editorOpen = false }
    ) { page ->
    if (page.tab == "profileEditor") {
        Box(Modifier.fillMaxSize().background(theme.bgPrimary).statusBarsPadding()) {
            ProfileEditorScreen(
                editorProfile, settings, { editorOpen = false }, onCommitProfile, onHandleChange, handleFeedback,
                onEditFavorite = ::openFavorite, favoriteSlotModifier = favoriteSlotModifier,
                handleCheckUnavailable = handleCheckUnavailable
            )
        }
    } else LazyColumn(state = listState, modifier = Modifier.fillMaxSize().testTag("reader_profile"),
        contentPadding = PaddingValues(bottom = 208.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        item(key = "profile_header") {
            Column(Modifier.fillMaxWidth().background(theme.bgPrimary)) {
                val hasBanner = settings.profileBannerUrl.isNotBlank()
                val bannerHeight = topInset + if (hasBanner) 144.dp else 88.dp
                val avatarSize = 80.dp
                val halfAvatar = 40.dp

                Box(Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(bannerHeight)
                            .align(Alignment.TopCenter)
                    ) {
                        if (hasBanner) {
                            ProfileImage(
                                settings.profileBannerUrl,
                                "Banner de " + profile.name,
                                Modifier.fillMaxSize().testTag("profile_banner")
                            )
                            Box(
                                Modifier.fillMaxSize().background(
                                    Brush.verticalGradient(
                                        0.00f to Color.Black.copy(alpha = 0.28f),
                                        0.38f to Color.Transparent,
                                        0.68f to theme.bgPrimary.copy(alpha = 0.35f),
                                        0.88f to theme.bgPrimary.copy(alpha = 0.78f),
                                        1.00f to theme.bgPrimary
                                    )
                                )
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .padding(top = topInset)
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Perfil",
                                color = if (hasBanner) Color.White else theme.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 32.sp
                            )
                            IconButton(
                                onClick = onSettings,
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("profile_settings")
                                    .background(
                                        if (hasBanner) Color.Black.copy(alpha = 0.38f) else theme.bgSecondary.copy(alpha = 0.85f),
                                        CircleShape
                                    )
                            ) {
                                Icon(
                                    LucideIcons.Settings,
                                    "Ajustes",
                                    tint = if (hasBanner) Color.White else theme.textPrimary
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 20.dp, top = bannerHeight - halfAvatar)
                            .size(avatarSize)
                            .clip(CircleShape)
                            .background(theme.bgPrimary)
                            .padding(2.5.dp)
                            .clip(CircleShape)
                            .testTag("profile_avatar")
                    ) {
                        UserAvatar(profile, sizeDp = 75)
                    }

                    BoxWithConstraints(
                        Modifier.fillMaxWidth().padding(start = 112.dp, top = bannerHeight, end = 20.dp)
                    ) {
                        val density = LocalDensity.current
                        val textMeasurer = rememberTextMeasurer(cacheSize = 2)
                        val nameStyle = LocalTextStyle.current.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        val actionStyle = LocalTextStyle.current.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        val nameWidth = textMeasurer.measure(profile.name, style = nameStyle, softWrap = false).size.width
                        val actionWidth = textMeasurer.measure("Editar perfil", style = actionStyle, softWrap = false).size.width
                        val stack = density.fontScale > 1.15f || with(density) {
                            nameWidth + actionWidth + 10.dp.roundToPx() + 2 * 14.dp.roundToPx() > maxWidth.roundToPx()
                        }
                        val name: @Composable (Modifier) -> Unit = { modifier ->
                            Text(
                                text = profile.name,
                                color = theme.textPrimary,
                                style = nameStyle,
                                modifier = modifier.semantics { heading() }
                            )
                        }
                        val edit: @Composable () -> Unit = {
                            val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                            Box(
                                Modifier.heightIn(min = 48.dp).clickable(
                                    interactionSource = interaction,
                                    indication = null,
                                    role = Role.Button
                                ) { editorOpen = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Editar perfil",
                                    color = theme.textPrimary.copy(alpha = 0.88f),
                                    style = actionStyle,
                                    modifier = Modifier
                                        .pressScaleFeedback(interaction, targetScale = 0.96f)
                                        .clip(CircleShape)
                                        .background(theme.textPrimary.copy(alpha = if (theme.isDark) 0.10f else 0.07f))
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                        if (stack) {
                            Column {
                                name(Modifier.fillMaxWidth())
                                edit()
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                name(Modifier.weight(1f).padding(end = 10.dp))
                                edit()
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (profile.handle.isNotBlank()) {
                        Text(profile.handle, color = theme.textSecondary, fontSize = 14.sp)
                    }
                    if (profile.bio.isNotBlank()) {
                        Text(profile.bio, color = theme.textSecondary, fontSize = 15.sp, lineHeight = 21.sp)
                    }
                    Row(Modifier.fillMaxWidth().clickable(onClick = onStatistics).padding(vertical = 14.dp), horizontalArrangement = Arrangement.SpaceAround) {
                        ProfileMetric("$readCount", "Lidos", Modifier.weight(1f))
                        Box(Modifier.width(1.dp).height(36.dp).background(theme.divider))
                        ProfileMetric("$readingCount", "Em leitura", Modifier.weight(1f))
                        Box(Modifier.width(1.dp).height(36.dp).background(theme.divider))
                        ProfileMetric("$ratedCount", "Avaliações", Modifier.weight(1f))
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeading("HQs favoritas", "Escolha quatro histórias que dizem quem você é.")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(4) { slot ->
                        val comic = settings.profileFavoriteComicIds.getOrNull(slot)?.let(byId::get)
                        Column(Modifier.weight(1f).testTag("favorite-comic-$slot"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(10.dp)).background(theme.bgSecondary)
                                .then(favoriteSlotModifier(false, slot))
                                .semantics { contentDescription = comic?.displayTitle ?: "Escolher HQ favorita ${slot + 1}" }
                                .combinedClickable(role = Role.Button, onLongClickLabel = "Opções do favorito",
                                    onLongClick = { openFavorite(false, slot) }, onClick = { openFavorite(false, slot) }), contentAlignment = Alignment.Center) {
                                if (comic != null) BookCover(comic.coverUrl, comic.displayTitle,
                                    modifier = Modifier.fillMaxSize().clearAndSetSemantics {})
                                else Icon(Icons.Default.Add, null, tint = theme.textTertiary)
                            }
                            Text(comic?.displayTitle ?: "Escolher", Modifier.clearAndSetSemantics {}, color = theme.textSecondary, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeading("Personagens favoritos")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(4) { slot ->
                        val name = settings.profileFavoriteCharacters.getOrNull(slot)
                        Column(Modifier.weight(1f).then(favoriteSlotModifier(true, slot))
                            .semantics { contentDescription = name ?: "Escolher personagem ${slot + 1}" }
                            .combinedClickable(role = Role.Button, onLongClickLabel = "Opções do favorito",
                                    onLongClick = { openFavorite(true, slot) }, onClick = { openFavorite(true, slot) })
                            .testTag("favorite-character-$slot"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(theme.bgSecondary), contentAlignment = Alignment.Center) {
                                if (name == null) Icon(Icons.Default.Add, null, tint = theme.textTertiary)
                                else if (!settings.profileShowcaseDetails["character:$name"].isNullOrBlank()) ProfileImage(settings.profileShowcaseDetails["character:$name"].orEmpty(), null, Modifier.fillMaxSize(), face = true)
                                else Text(name.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1) }, color = theme.accent, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            }
                            Text(name ?: "Escolher", Modifier.clearAndSetSemantics {}, color = theme.textSecondary, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().contentMaterialSurface(RoundedCornerShape(22.dp))) {
                ProfileLink("Biblioteca", "Estante, diário e listas", Icons.AutoMirrored.Filled.MenuBook, onLibrary)
            }
        }
        if (reviews.isNotEmpty()) {
            item { Box(Modifier.padding(horizontal = 20.dp)) { SectionHeading("Suas resenhas") } }
            items(reviews, key = { "review-${it.id}" }) { comic ->
                Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().contentMaterialSurface(RoundedCornerShape(20.dp)).clickable { onComic(comic) }.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(comic.displayTitle, fontWeight = FontWeight.SemiBold, color = theme.textPrimary)
                    Text(comic.review, color = theme.textSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
                }
            }
        }
    }
    }
    if (editSlot >= 0 && slotMenu) {
        val slot = editSlot
        val name = settings.profileFavoriteCharacters.getOrNull(slot)
        val comicId = settings.profileFavoriteComicIds.getOrNull(slot)
        val selected = comicId?.let(byId::get)
        val inCharacters = characters
        FavoriteArtworkSheet(
            comic = if (inCharacters) null else selected,
            character = if (inCharacters) name else null,
            portrait = if (inCharacters) settings.profileShowcaseDetails["character:$name"].orEmpty() else "",
            onClose = ::closeFavorite,
            showSlotActions = showFallbackActions,
            onReplace = {
                returnFocusTo = null
                editSlot = slot
                slotMenu = false
            },
            onRemove = {
                (if (inCharacters) name else comicId)?.let { removeFavorite(inCharacters, slot, it) }
            },
            onChoose = { image ->
                changeShowcase choose@{ current ->
                    val details = current.profileShowcaseDetails.toMutableMap()
                    if (inCharacters) {
                        if (name == null || current.profileFavoriteCharacters.getOrNull(slot) != name) return@choose current
                        val portrait = runCatching { org.json.JSONObject(details["character:$name"].orEmpty()) }
                            .getOrDefault(org.json.JSONObject())
                        details["character:$name"] = portrait.put("image", image).toString()
                    } else {
                        if (comicId == null || selected == null || current.profileFavoriteComicIds.getOrNull(slot) != comicId) return@choose current
                        details["comic:$comicId"] = com.example.data.ProfileShowcase.comicSnapshot(selected.copy(coverUrl = image))
                    }
                    current.copy(profileShowcaseDetails = details)
                }
            }
        )
    }
    if (editSlot >= 0 && !slotMenu) {
        val panel = rememberCurationPanelState()
        CurationSheet(if (characters) "Personagem favorito" else "HQ favorita", onClose = ::closeFavorite,
            panel = panel, glass = true, editorialHeader = true, headerContent = {
                AppleTextField(
                    query, { query = it.take(100) }, "Buscar",
                    capsuleSearch = true,
                    usePlaceholderAsLabel = true,
                    enabled = panel.request == 0,
                    modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
                        .background(theme.bgSecondary, com.kyant.shapes.ContinuousCapsule)
                )
            }) {
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).editorialSheetBody()) {
                val haptics = LocalHapticFeedback.current
                val wideRows = !characters || LocalDensity.current.fontScale >= 1.35f || maxHeight < 250.dp || maxWidth < 250.dp
                val slot = editSlot
                val inCharacters = characters
                val favorites = if (inCharacters) settings.profileFavoriteCharacters else settings.profileFavoriteComicIds
                val selected = favorites.getOrNull(slot)
                val selectedEditionId = if (inCharacters) null else selected?.let(byId::get)?.externalId?.takeIf { it.isNotBlank() }
                fun isSelectedEdition(comic: ComicEntry): Boolean =
                    selected != null && (comic.id == selected || comic.externalId == selected ||
                        (selectedEditionId != null && comic.externalId == selectedEditionId))
                fun select(value: String?, characterDetail: String? = null, comic: ComicEntry? = null) {
                    if (panel.request != 0) return
                    if (value != null) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (value == selected || (comic != null && isSelectedEdition(comic))) {
                        panel.close()
                        return
                    }
                    panel.closeAndCommit {
                        changeShowcase commit@{ current ->
                            val old = if (inCharacters) current.profileFavoriteCharacters else current.profileFavoriteComicIds
                            if (old.getOrNull(slot) != selected) return@commit current
                            val next = old.toMutableList()
                            if (value == null) {
                                if (slot < next.size) next.removeAt(slot)
                        } else {
                            if (value in next || (comic?.externalId?.isNotBlank() == true && comic.externalId in next)) return@commit current
                            if (slot < next.size) next[slot] = value else next.add(value)
                        }

                            val nextIds = if (inCharacters) current.profileFavoriteComicIds else next.take(4)
                            val nextCharacters = if (inCharacters) next.take(4) else current.profileFavoriteCharacters
                            val details = current.profileShowcaseDetails.toMutableMap()
                            if (value != null) {
                                if (inCharacters && characterDetail != null) details["character:$value"] = characterDetail
                                if (comic != null) details["comic:$value"] = com.example.data.ProfileShowcase.comicSnapshot(comic)
                            }
                            val retained = details.filterKeys { key ->
                                nextIds.any { key == "comic:$it" } || nextCharacters.any { key == "character:$it" }
                            }
                            current.copy(profileFavoriteComicIds = nextIds, profileFavoriteCharacters = nextCharacters, profileShowcaseDetails = retained)
                        }
                    }
                }
                val excluded = favorites.filterIndexed { index, _ -> index != editSlot }.toSet()
                val excludedEditions = excluded + excluded.mapNotNull { id ->
                    byId[id]?.externalId?.takeIf { it.isNotBlank() }
                }
                val shownComics = remember(candidates, remoteComics, excludedEditions, term) {
                    val merged = com.example.data.CatalogSearchPolicy.unique(candidates + remoteComics)
                    val available = merged.filter {
                        it.id !in excludedEditions && it.externalId !in excludedEditions && com.example.data.PortugueseSearchPolicy.accepts(it)
                    }
                    if (term.isBlank()) {
                        available.take(80)
                    } else {
                        com.example.data.CatalogSearchPolicy.filterAndRankForQuery(
                            available,
                            term,
                            "PT",
                            groupWorks = false
                        ).take(80)
                    }
                }
                LazyVerticalGrid(
                    columns = if (wideRows) GridCells.Fixed(1) else GridCells.Adaptive(120.dp),
                    modifier = Modifier.testTag("profile_favorite_picker_results"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 20.dp)
                ) {
                    if (selected != null && showFallbackActions) item(span = { GridItemSpan(maxLineSpan) }) {
                        LiquidGlassPillButton("Remover dos favoritos", onClick = { select(null) }, enabled = panel.request == 0)
                    }
                    if (searchLoading || (!characters && !candidatesReady)) item(span = { GridItemSpan(maxLineSpan) }) {
                        LoadingLine(Modifier.fillMaxWidth(), color = theme.accent)
                    }
                    if (searchFailed) item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                if (characters) "Não foi possível carregar os personagens."
                                else "Não foi possível consultar o catálogo online.",
                                color = theme.textSecondary,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                            )
                            LiquidGlassPillButton("Tentar novamente", { retrySearch++ }, enabled = panel.request == 0)
                        }
                    }
                    if (characters) {
                        val shownCharacters = characterResults.filter { it.name.take(60) !in excluded }.distinctBy { it.id }
                        items(shownCharacters, key = { it.id }) { result ->
                            val name = result.name.take(60)
                            FavoritePickerTile(
                                title = result.name,
                                subtitle = result.originalName.takeUnless { result.name.contains(it, true) }.orEmpty(),
                                selected = name == selected,
                                onSelect = { select(name, com.example.data.ProfileShowcase.characterSnapshot(result)) },
                                enabled = panel.request == 0,
                                inlineArtworkWidth = if (wideRows) 72.dp else null,
                                titleLines = if (wideRows) 4 else 3
                            ) {
                                ProfileImage(result.image, result.name, Modifier.fillMaxWidth().aspectRatio(1f), face = true)
                            }
                        }
                        if (!searchLoading && !searchFailed && shownCharacters.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { Text("Nenhum personagem encontrado. Tente o nome em português ou inglês.", color = theme.textSecondary) }
                    } else {
                        items(shownComics, key = { it.id }) { comic ->
                            val metaLine = remember(comic) {
                                listOfNotNull(
                                    comic.issueNumber.takeIf { it > 0 }?.let { "Edição $it" },
                                    comic.publisher.takeIf { it.isNotBlank() },
                                    comic.releaseYear.takeIf { it > 0 }?.toString(),
                                    comic.authors.takeIf { it.isNotBlank() },
                                    comic.pageCount.takeIf { it > 0 }?.let { "$it págs" }
                                ).joinToString(" • ")
                            }
                            FavoritePickerTile(comic.displayTitle, metaLine,
                                isSelectedEdition(comic),
                                { select(comic.id, comic = comic) }, enabled = panel.request == 0,
                                inlineArtworkWidth = if (wideRows) 52.dp else null, titleLines = if (wideRows) 4 else 3) {
                                BookCover(comic.coverUrl, comic.displayTitle, spine3d = false, modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f))
                            }
                        }
                        if (candidatesReady && !searchLoading && !searchFailed && shownComics.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                if (term.isBlank()) "Nenhuma HQ disponível para este favorito. Busque no catálogo."
                                else if (term.length < 2) "Digite pelo menos duas letras para buscar no catálogo."
                                else "Nenhuma HQ encontrada. Tente outro título.",
                                color = theme.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun FavoritePickerTile(
    title: String,
    subtitle: String,
    selected: Boolean,
    onSelect: () -> Unit,
    enabled: Boolean = true,
    accessibilityLabel: String? = null,
    inlineArtworkWidth: Dp? = null,
    titleLines: Int = 2,
    artwork: @Composable () -> Unit
) {
    val theme = LocalIOS27Theme.current
    val largeType = LocalDensity.current.fontScale >= 1.35f
    val tileModifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .then(if (inlineArtworkWidth != null) Modifier else Modifier.clip(RoundedCornerShape(12.dp)))
            .then(
                if (accessibilityLabel == null) Modifier
                else Modifier.semantics { contentDescription = accessibilityLabel }
            )
            .selectable(selected, enabled = enabled, role = Role.Button, onClick = onSelect)
    val preview: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier.clip(RoundedCornerShape(10.dp)).clearAndSetSemantics {}) {
            artwork()
            if (selected && inlineArtworkWidth == null) {
                Icon(Icons.Default.Check, null, Modifier.align(Alignment.TopEnd).padding(8.dp)
                    .background(theme.bgPrimary, CircleShape).padding(5.dp), tint = theme.accent)
            }
        }
    }
    val caption: @Composable (Modifier) -> Unit = { modifier ->
        Column(
            modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                .then(if (accessibilityLabel == null) Modifier else Modifier.clearAndSetSemantics {})
        ) {
            Text(title, color = theme.textPrimary, style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold, maxLines = if (largeType) Int.MAX_VALUE else titleLines, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) {
                Text(subtitle, color = theme.textSecondary, style = MaterialTheme.typography.bodySmall,
                    maxLines = if (largeType) Int.MAX_VALUE else if (inlineArtworkWidth != null) 4 else 3, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    if (inlineArtworkWidth == null) {
        Column(tileModifier) {
            preview(Modifier)
            caption(Modifier)
        }
    } else {
        Column(tileModifier) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                preview(Modifier.width(inlineArtworkWidth))
                caption(Modifier.weight(1f))
                if (selected) Icon(Icons.Default.Check, null, tint = theme.accent, modifier = Modifier.size(20.dp))
            }
            HorizontalDivider(Modifier.padding(start = inlineArtworkWidth + 14.dp), thickness = 0.5.dp, color = theme.divider)
        }
    }
}

@Composable
private fun ProfileMetric(value: String, label: String, modifier: Modifier = Modifier) {
    val t = LocalIOS27Theme.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(value, color = t.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(label, color = t.textSecondary, fontSize = 12.sp)
    }
}

@Composable
internal fun SectionHeading(title: String, subtitle: String? = null) {
    val t = LocalIOS27Theme.current
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(title, modifier = Modifier.semantics { heading() }, color = t.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        if (subtitle != null) Text(subtitle, color = t.textSecondary, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun ProfileLink(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    val t = LocalIOS27Theme.current
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .pressScaleFeedback(interactionSource, targetScale = 0.985f)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, null, tint = t.accent)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = t.textPrimary, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = t.textSecondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = t.textTertiary)
    }
}
