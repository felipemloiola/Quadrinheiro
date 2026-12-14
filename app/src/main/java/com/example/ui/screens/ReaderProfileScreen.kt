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
import com.example.ui.theme.LocalAppSettings
import com.example.ui.theme.LocalIOS27Theme
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ReaderProfileScreen(comics: List<ComicEntry>, profile: ReaderProfile, settings: AppSettings,
    listState: LazyListState, onSettings: () -> Unit, onLibrary: () -> Unit,
    onEditProfile: () -> Unit, onUpdateShowcase: (List<String>, List<String>, Map<String, String>) -> Unit,
    onCommitProfile: suspend (ReaderProfile, String) -> Boolean = { _, _ -> false },
    handleCheckUnavailable: Boolean = false,
    editorProfile: ReaderProfile = profile,
    onHandleChange: (String) -> Unit = {}, handleFeedback: String = "",
    onComic: (ComicEntry) -> Unit, onStatistics: () -> Unit,
    onSaveProfileChanges: (suspend (ProfileEditSubmission) -> Boolean)? = null,
    editorOwnerKey: String = editorProfile.handle,
    allowPersonalProfileEdit: Boolean = true) {
    key(editorOwnerKey) {
    val theme = LocalIOS27Theme.current
    val scope = rememberCoroutineScope()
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
    var editorDraftId by rememberSaveable { mutableStateOf("") }
    val draftResult = key(editorDraftId) {
        rememberProfileEditorDraft(editorDraftId, editorOwnerKey, editorProfile, settings, includeFavorites = true)
    }
    val editorDraft = draftResult?.getOrNull()
    val latestEditorDraft by rememberUpdatedState(editorDraft)
    val showcaseSettings = if (editorOpen) {
        editorDraft?.snapshot?.showcase?.applyTo(settings) ?: settings
    } else {
        pendingShowcase?.takeIf { it.first == settings }?.second ?: settings
    }
    fun favoriteSettings(): AppSettings {
        val live = latestSettings
        return if (editorOpen) {
            latestEditorDraft?.snapshot?.showcase?.applyTo(live) ?: live
        } else {
            pendingShowcase?.takeIf { it.first == live }?.second ?: live
        }
    }
    fun changeFavorite(transform: (AppSettings) -> AppSettings) {
        if (editorOpen) {
            val session = latestEditorDraft ?: return
            val before = favoriteSettings()
            val after = transform(before)
            if (after != before) scope.launch {
                session.setShowcase(ProfileEditShowcase.from(after))
            }
        } else {
            changeShowcase(transform)
        }
    }
    var editSlot by rememberSaveable { mutableIntStateOf(-1) }
    var characters by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var favoriteTargetId by rememberSaveable { mutableStateOf<String?>(null) }
    var returnFocusTo by remember { mutableStateOf<Pair<Boolean, Int>?>(null) }
    val term = query.trim()

    fun closeFavorite() {
        if (editSlot >= 0) returnFocusTo = characters to editSlot
        editSlot = -1
        query = ""
        favoriteTargetId = null
    }

    val menuHost = LocalLiquidGlassMenuHost.current
    val slotAnchors = remember { mutableMapOf<Pair<Boolean, Int>, LayoutCoordinates>() }
    var menuSlot by remember { mutableStateOf<Pair<Boolean, Int>?>(null) }
    val favoriteMenuId = remember { "profile_favorite_" + System.nanoTime() }
    DisposableEffect(menuHost, favoriteMenuId) {
        onDispose { menuHost?.dismissMenu(favoriteMenuId, restoreFocus = false) }
    }
    fun removeFavorite(inCharacters: Boolean, slot: Int, entry: String) {
        changeFavorite remove@{ current ->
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
        val openingDuringEdit = editorOpen
        val openingDraftId = editorDraftId
        val current = favoriteSettings()
        val favorites = if (isCharacter) current.profileFavoriteCharacters else current.profileFavoriteComicIds
        val entry = favorites.getOrNull(slot)
        val target = isCharacter to slot
        val anchor = slotAnchors[target]?.takeIf { it.isAttached }?.boundsInRoot()
            ?.let { IntRect(it.topLeft.round(), it.bottomRight.round()) }
            ?.takeIf { it.width > 0 && it.height > 0 }
        showFallbackActions = menuHost == null || anchor == null
        fun isCurrentTarget(): Boolean {
            if (editorOpen != openingDuringEdit || (openingDuringEdit && editorDraftId != openingDraftId)) return false
            val liveSettings = favoriteSettings()
            val live = if (isCharacter) liveSettings.profileFavoriteCharacters else liveSettings.profileFavoriteComicIds
            return live.getOrNull(slot) == entry
        }
        fun showPicker(artwork: Boolean) {
            if (!isCurrentTarget()) return
            returnFocusTo = null
            characters = isCharacter
            editSlot = slot
            favoriteTargetId = entry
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
                LiquidGlassMenuItemData(if (isCharacter) "Escolher arte" else "Escolher capa", Icons.Default.Image) { showPicker(true) },
                LiquidGlassMenuItemData(if (isCharacter) "Trocar personagem" else "Trocar HQ", Icons.Default.SwapHoriz,
                    showDividerBelow = true) { showPicker(false) },
                LiquidGlassMenuItemData("Remover dos favoritos", Icons.Default.DeleteOutline, destructive = true) {
                    if (isCurrentTarget()) {
                        removeFavorite(isCharacter, slot, entry)
                        returnFocusTo = isCharacter to slot
                    }
                }
            )
        ))
    }

    val favoriteSlotModifier: @Composable (Boolean, Boolean, Int) -> Modifier = { inEditor, isCharacter, slot ->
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
            val restoring = editorOpen == inEditor && returnFocusTo == target && editSlot < 0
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
                if (editorOpen != inEditor) return@onGloballyPositioned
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
    val targetIsCurrent = (!editorOpen || editorDraft != null) &&
        (if (characters) showcaseSettings.profileFavoriteCharacters else showcaseSettings.profileFavoriteComicIds)
            .getOrNull(editSlot) == favoriteTargetId
    LaunchedEffect(editSlot, targetIsCurrent, editorDraft, editorOpen) {
        if (editSlot >= 0 && !targetIsCurrent && (!editorOpen || editorDraft != null)) closeFavorite()
    }
    val pickerOpen = editSlot >= 0 && targetIsCurrent
    val canSearchCharacters = term.isEmpty() || term.length >= 2
    val shouldSearch = pickerOpen && !slotMenu && (if (characters) canSearchCharacters else term.length >= 2)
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
        resolveProfileFavorites(comics, settings)
    }
    val pickerComics = if (showcaseSettings == settings) byId else {
        remember(comics, showcaseSettings.profileFavoriteComicIds, showcaseSettings.profileShowcaseDetails) {
            resolveProfileFavorites(comics, showcaseSettings)
        }
    }
    val needsComicPickerCandidates = pickerOpen && !slotMenu && !characters
    var candidates by remember { mutableStateOf(emptyList<ComicEntry>()) }
    var candidatesReady by remember(comics, showcaseSettings.profileShowcaseDetails, remoteCatalog) { mutableStateOf(false) }
    LaunchedEffect(needsComicPickerCandidates, comics, showcaseSettings.profileShowcaseDetails, remoteCatalog) {
        if (!needsComicPickerCandidates) return@LaunchedEffect
        candidates = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val snapshots = showcaseSettings.profileShowcaseDetails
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
    LaunchedEffect(editorOpen, settings.profileFavoriteCharacters, settings.profileShowcaseDetails) {
        if (editorOpen) return@LaunchedEffect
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
    LaunchedEffect(pickerOpen, editSlot, slotMenu, characters, term) {
        if (!pickerOpen || slotMenu || !characters || !canSearchCharacters) return@LaunchedEffect
        try {
            seedCharacters = com.example.data.CharacterDirectory.searchSeed(context, term)
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            throw cancel
        } catch (_: java.io.IOException) {
            // Keep the indexed and remote search available if the bundled seed cannot be read.
        } catch (_: org.json.JSONException) {
        }
    }
    LaunchedEffect(shouldSearch, *searchKeys) {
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
            val closeEditor = {
                closeFavorite()
                editorOpen = false
            }
            if (editorDraft == null) {
                ProfileDraftLoading(failed = draftResult != null, onBack = closeEditor)
            } else {
                key(editorDraftId) {
                    ProfileEditorScreen(
                        editorProfile, settings, closeEditor, onCommitProfile, onHandleChange, handleFeedback,
                        onEditFavorite = ::openFavorite,
                        favoriteSlotModifier = { characters, slot -> favoriteSlotModifier(true, characters, slot) },
                        handleCheckUnavailable = handleCheckUnavailable,
                        onSaveProfileChanges = onSaveProfileChanges ?: { submission ->
                            // The legacy callback has no showcase parameter.
                            if (onCommitProfile(submission.profile, submission.banner)) {
                                submission.showcase?.takeIf { it != submission.baseShowcase }?.let {
                                    updateShowcase(it.comicIds, it.characters, it.details)
                                }
                                true
                            } else false
                        },
                        editorOwnerKey = editorOwnerKey,
                        allowPersonalProfileEdit = allowPersonalProfileEdit,
                        editorDraft = editorDraft
                    )
                }
            }
        }
    } else LazyColumn(state = listState, modifier = Modifier.fillMaxSize().testTag("reader_profile"),
        contentPadding = PaddingValues(bottom = 208.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        item(key = "profile_header") {
            Column(Modifier.fillMaxWidth().background(theme.bgPrimary)) {
                val hasBanner = settings.profileBannerUrl.isNotBlank()
                val bannerHeight = topInset + if (hasBanner) 144.dp else 88.dp
                val avatarSize = 80.dp
                val halfAvatar = 40.dp
                val bannerBackdrop = if (hasBanner && !LocalAppSettings.current.reduceTransparency) rememberLayerBackdrop() else null

                Box(Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(bannerHeight)
                            .align(Alignment.TopCenter)
                    ) {
                        if (hasBanner) Box(
                            Modifier.matchParentSize().then(
                                if (bannerBackdrop != null) Modifier.layerBackdrop(bannerBackdrop, reuseRecordedContent = true) else Modifier
                            )
                        ) {
                            ProfileImage(
                                settings.profileBannerUrl,
                                "Banner de " + profile.name,
                                Modifier.fillMaxSize().testTag("profile_banner")
                            )
                            Box(
                                Modifier.fillMaxSize().background(
                                    Brush.verticalGradient(
                                        0.00f to Color.Black.copy(alpha = 0.60f),
                                        0.38f to Color.Black.copy(alpha = 0.24f),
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
                            if (bannerBackdrop != null) {
                                CompositionLocalProvider(LocalLiquidGlassBackdrop provides bannerBackdrop) {
                                    LiquidMorphingIconButton(
                                        icon = LucideIcons.Settings,
                                        contentDescription = "Ajustes",
                                        onClick = onSettings,
                                        modifier = Modifier.size(48.dp).testTag("profile_settings"),
                                        size = 40.dp,
                                        adaptiveLuminance = true
                                    )
                                }
                            } else {
                                IconButton(onSettings, Modifier.size(48.dp).testTag("profile_settings")) {
                                    Box(Modifier.size(40.dp).background(theme.bgSecondary, CircleShape), contentAlignment = Alignment.Center) {
                                        Icon(LucideIcons.Settings, "Ajustes", tint = theme.textPrimary)
                                    }
                                }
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
                                ) {
                                    editorDraftId = UUID.randomUUID().toString()
                                    editorOpen = true
                                },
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
                                .then(favoriteSlotModifier(false, false, slot))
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
                        Column(Modifier.weight(1f).then(favoriteSlotModifier(false, true, slot))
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
    if (pickerOpen && slotMenu) {
        val slot = editSlot
        val name = showcaseSettings.profileFavoriteCharacters.getOrNull(slot)
        val comicId = showcaseSettings.profileFavoriteComicIds.getOrNull(slot)
        val selected = comicId?.let(pickerComics::get)
        val inCharacters = characters
        FavoriteArtworkSheet(
            comic = if (inCharacters) null else selected,
            character = if (inCharacters) name else null,
            portrait = if (inCharacters) showcaseSettings.profileShowcaseDetails["character:$name"].orEmpty() else "",
            onClose = ::closeFavorite,
            showSlotActions = showFallbackActions,
            onReplace = {
                returnFocusTo = null
                editSlot = slot
                favoriteTargetId = if (inCharacters) name else comicId
                slotMenu = false
            },
            onRemove = {
                (if (inCharacters) name else comicId)?.let { removeFavorite(inCharacters, slot, it) }
            },
            onChoose = { image ->
                changeFavorite choose@{ current ->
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
    if (pickerOpen && !slotMenu) {
        val panel = rememberCurationPanelState()
        CurationSheet(if (characters) "Personagem favorito" else "HQ favorita", onClose = ::closeFavorite,
            panel = panel, glass = true, editorialHeader = true, headerContent = {
                AppleTextField(
                    query, { query = it.take(100) }, "Buscar",
                    capsuleSearch = true,
                    usePlaceholderAsLabel = true,
                    enabled = panel.request == 0,
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                )
            }) {
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).editorialSheetBody()) {
                val haptics = LocalHapticFeedback.current
                val wideRows = !characters || LocalDensity.current.fontScale >= 1.35f || maxHeight < 250.dp || maxWidth < 250.dp
                val slot = editSlot
                val inCharacters = characters
                val favorites = if (inCharacters) showcaseSettings.profileFavoriteCharacters else showcaseSettings.profileFavoriteComicIds
                val selected = favorites.getOrNull(slot)
                val selectedEditionId = if (inCharacters) null else selected?.let(pickerComics::get)?.externalId?.takeIf { it.isNotBlank() }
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
                        changeFavorite commit@{ current ->
                            val old = if (inCharacters) current.profileFavoriteCharacters else current.profileFavoriteComicIds
                            if (old.getOrNull(slot) != selected) return@commit current
                            val next = old.toMutableList()
                            if (value == null) {
                                if (slot < next.size) next.removeAt(slot)
                        } else {
                            val duplicate = if (inCharacters) next.any { it.equals(value, ignoreCase = true) }
                            else next.any { it == value || (comic?.externalId?.isNotBlank() == true &&
                                (it == comic.externalId || pickerComics[it]?.externalId == comic.externalId)) }
                            if (duplicate) return@commit current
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
                    pickerComics[id]?.externalId?.takeIf { it.isNotBlank() }
                }
                val shownComics = remember(candidates, remoteComics, excludedEditions, term) {
                    val merged = com.example.data.CatalogSearchPolicy.unique(candidates + remoteComics)
                    val available = merged.filter(com.example.data.PortugueseSearchPolicy::accepts)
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
                    if (selected != null) item(span = { GridItemSpan(maxLineSpan) }) {
                        val currentTitle = if (characters) selected else pickerComics[selected]?.displayTitle
                        if (currentTitle != null) Text("Atual · $currentTitle", color = theme.textSecondary)
                    }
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
                        val shownCharacters = if (canSearchCharacters) characterResults.distinctBy { it.id } else emptyList()
                        items(shownCharacters, key = { it.id }) { result ->
                            val name = result.name.take(60)
                            val alreadyFavorite = excluded.any { it.equals(name, ignoreCase = true) }
                            val identity = result.originalName.takeUnless { result.name.contains(it, true) }.orEmpty()
                            FavoritePickerTile(
                                title = result.name,
                                subtitle = listOf(identity, if (alreadyFavorite) "Já está nos favoritos" else "")
                                    .filter(String::isNotBlank).joinToString(" · "),
                                selected = name == selected,
                                onSelect = { select(name, com.example.data.ProfileShowcase.characterSnapshot(result)) },
                                enabled = panel.request == 0 && !alreadyFavorite,
                                inlineArtworkWidth = if (wideRows) 72.dp else null,
                                titleLines = if (wideRows) 4 else 3
                            ) {
                                ProfileImage(result.image, result.name, Modifier.fillMaxWidth().aspectRatio(1f), face = true)
                            }
                        }
                        if (!searchLoading && !searchFailed && shownCharacters.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                if (canSearchCharacters) "Nenhum personagem encontrado. Tente o nome em português ou inglês."
                                else "Digite pelo menos duas letras para buscar personagens.",
                                color = theme.textSecondary
                            )
                        }
                    } else {
                        items(shownComics, key = { it.id }) { comic ->
                            val alreadyFavorite = comic.id in excludedEditions || comic.externalId in excludedEditions
                            val metaLine = remember(comic, alreadyFavorite) {
                                listOfNotNull(
                                    comic.issueNumber.takeIf { it > 0 }?.let { "Edição $it" },
                                    comic.publisher.takeIf { it.isNotBlank() },
                                    comic.releaseYear.takeIf { it > 0 }?.toString(),
                                    comic.authors.takeIf { it.isNotBlank() },
                                    comic.pageCount.takeIf { it > 0 }?.let { "$it págs" },
                                    "Já está nos favoritos".takeIf { alreadyFavorite }
                                ).joinToString(" • ")
                            }
                            FavoritePickerTile(comic.displayTitle, metaLine,
                                isSelectedEdition(comic),
                                { select(comic.id, comic = comic) }, enabled = panel.request == 0 && !alreadyFavorite,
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
}

private fun resolveProfileFavorites(comics: List<ComicEntry>, settings: AppSettings): Map<String, ComicEntry> = buildMap {
    for (id in settings.profileFavoriteComicIds) {
        if (id.isBlank()) continue
        val snapshot = settings.profileShowcaseDetails["comic:$id"]?.let(com.example.data.ProfileShowcase::restoreComic)
        val comic = comics.firstOrNull { it.id == id || it.externalId == id }
            ?: snapshot
            ?: com.example.data.CuratedCatalog.curatedComicsCatalog.firstOrNull { it.id == id || it.externalId == id }
        if (comic != null) put(id, comic.copy(coverUrl = snapshot?.coverUrl.orEmpty().ifBlank { comic.coverUrl }))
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
