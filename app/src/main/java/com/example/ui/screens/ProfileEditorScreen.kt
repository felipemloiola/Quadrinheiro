package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ReaderProfile
import com.example.model.AppSettings
import com.example.ui.components.*
import com.example.ui.theme.LocalIOS27Theme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
internal fun ProfileEditorScreen(profile: ReaderProfile, settings: AppSettings,
    onBack: () -> Unit, onSave: suspend (ReaderProfile, String) -> Boolean,
    onHandleChange: (String) -> Unit = {}, handleFeedback: String = "",
    onEditFavorite: ((Boolean, Int) -> Unit)? = null,
    favoriteSlotModifier: @Composable (Boolean, Int) -> Modifier = { _, _ -> Modifier },
    handleCheckUnavailable: Boolean = false,
    onSaveProfileChanges: (suspend (ProfileEditSubmission) -> Boolean)? = null,
    editorOwnerKey: String = profile.handle,
    allowPersonalProfileEdit: Boolean = true,
    editorDraft: ProfileEditorDraft? = null,
    accountContent: (@Composable () -> Unit)? = null) {
    key(editorOwnerKey) {
        val draft = if (editorDraft != null) {
            Result.success(editorDraft)
        } else {
            val id = rememberSaveable { UUID.randomUUID().toString() }
            rememberProfileEditorDraft(id, editorOwnerKey, profile, settings, includeFavorites = onEditFavorite != null)
        }
        val session = draft?.getOrNull()
        if (session == null) {
            ProfileDraftLoading(failed = draft != null, onBack = onBack)
        } else {
            ProfileEditorForm(session, profile, settings, onBack, onSave, onSaveProfileChanges, onHandleChange,
                handleFeedback, onEditFavorite, favoriteSlotModifier, handleCheckUnavailable,
                allowPersonalProfileEdit, accountContent)
        }
    }
}

@Composable
internal fun ProfileDraftLoading(failed: Boolean, onBack: () -> Unit) {
    val theme = LocalIOS27Theme.current
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        if (failed) {
            Text("Não foi possível abrir o rascunho. Volte ao perfil e tente novamente.", color = theme.textPrimary)
        } else {
            LoadingLine(Modifier.fillMaxWidth(), color = theme.accent)
        }
        TextButton(onClick = onBack) { Text("Voltar") }
    }
}

@OptIn(ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ProfileEditorForm(
    session: ProfileEditorDraft,
    currentProfile: ReaderProfile,
    settings: AppSettings,
    onBack: () -> Unit,
    onSave: suspend (ReaderProfile, String) -> Boolean,
    onSaveProfileChanges: (suspend (ProfileEditSubmission) -> Boolean)?,
    onHandleChange: (String) -> Unit,
    handleFeedback: String,
    onEditFavorite: ((Boolean, Int) -> Unit)?,
    favoriteSlotModifier: @Composable (Boolean, Int) -> Modifier,
    handleCheckUnavailable: Boolean,
    allowPersonalProfileEdit: Boolean,
    accountContent: (@Composable () -> Unit)?
) {
    val theme = LocalIOS27Theme.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snapshot = session.snapshot
    val profile = snapshot.baseProfile
    val favoriteSettings = snapshot.showcase?.applyTo(settings) ?: settings
    var name by rememberSaveable { mutableStateOf(profile.name) }
    var bio by rememberSaveable { mutableStateOf(profile.bio) }
    var universe by rememberSaveable { mutableStateOf(profile.favoriteUniverse) }
    var preset by rememberSaveable { mutableStateOf(profile.avatarPreset) }
    var handle by rememberSaveable { mutableStateOf(profile.handle) }
    var yearly by rememberSaveable { mutableStateOf(profile.yearlyGoal.toString()) }
    var daily by rememberSaveable { mutableStateOf(profile.dailyPagesGoal.toString()) }
    val avatar = snapshot.avatar
    val banner = snapshot.banner
    var showGoal by rememberSaveable { mutableStateOf(profile.showGoalOnHome) }
    var saving by remember { mutableStateOf(false) }
    var discardOpen by rememberSaveable { mutableStateOf(false) }
    var bannerSearchOpen by rememberSaveable { mutableStateOf(false) }
    val bannerSearchFocus = remember { FocusRequester() }
    val bannerGalleryFocus = remember { FocusRequester() }
    val bannerSurfaceFocus = remember { FocusRequester() }
    val bannerAdjustFocus = remember { FocusRequester() }
    val avatarFocus = remember { FocusRequester() }
    val windowInfo = LocalWindowInfo.current
    var returnFocus by rememberSaveable { mutableStateOf("") }
    var focusAfterGallery by rememberSaveable { mutableStateOf("") }
    var bannerArtworkJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var preparingImage by remember { mutableStateOf(false) }
    val imageBusy = preparingImage || session.busy
    var imageError by remember { mutableStateOf<String?>(null) }
    var saveError by rememberSaveable { mutableStateOf(false) }

    fun prepareCrop(kind: ProfileCropKind, failureMessage: String, load: suspend () -> Bitmap?) {
        if (preparingImage || session.busy || session.snapshot.pendingCrop != null || saving) return
        preparingImage = true
        imageError = null
        bannerArtworkJob = scope.launch {
            try {
                val bitmap = load() ?: error("Image unavailable")
                session.startCrop(kind, bitmap)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                imageError = failureMessage
            } catch (_: OutOfMemoryError) {
                imageError = failureMessage
            } finally {
                preparingImage = false
            }
        }
    }
    LaunchedEffect(session) {
        session.restoreCrop()
        if (session.snapshot.pendingCrop != null && session.sourceBitmap == null) {
            imageError = "O recorte anterior não está disponível. Escolha outra imagem."
            session.closeCrop()
        }
    }
    val bannerPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (focusAfterGallery.isNotEmpty()) returnFocus = focusAfterGallery
        focusAfterGallery = ""
        if (uri != null) prepareCrop(ProfileCropKind.Banner, "Não foi possível preparar essa imagem. Escolha outra.") {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { decodeAvatarBitmapFromUri(context, uri, 2400) }
        }
    }
    LaunchedEffect(returnFocus, windowInfo.isWindowFocused, bannerSearchOpen, imageBusy, snapshot.pendingCrop) {
        if (!windowInfo.isWindowFocused || bannerSearchOpen || imageBusy || snapshot.pendingCrop != null) return@LaunchedEffect
        val requester = when (returnFocus) {
            "search" -> bannerSearchFocus
            "gallery" -> bannerGalleryFocus
            "banner" -> bannerSurfaceFocus
            "adjust" -> bannerAdjustFocus
            "avatar" -> avatarFocus
            else -> return@LaunchedEffect
        }
        withFrameNanos { }
        try {
            requester.requestFocus()
        } catch (_: IllegalStateException) {
            // The lazy item can be outside the viewport after a window size change.
        }
        returnFocus = ""
    }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (focusAfterGallery.isNotEmpty()) returnFocus = focusAfterGallery
        focusAfterGallery = ""
        if (uri != null) prepareCrop(ProfileCropKind.Avatar, "Não foi possível abrir a foto. Escolha outra.") {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { decodeAvatarBitmapFromUri(context, uri, 1400) }
        }
    }
    val draft = profile.copy(
        name = if (name == profile.name || !allowPersonalProfileEdit) profile.name else name.trim(),
        handle = if (handle == profile.handle || !allowPersonalProfileEdit) profile.handle
            else com.example.model.UsernameValidator.formatDisplayHandle(handle),
        bio = if (bio == profile.bio || !allowPersonalProfileEdit) profile.bio else bio.trim(),
        avatarUrl = if (allowPersonalProfileEdit) avatar else profile.avatarUrl,
        avatarPreset = if (allowPersonalProfileEdit) preset else profile.avatarPreset,
        favoriteUniverse = universe,
        yearlyGoal = if (yearly == profile.yearlyGoal.toString()) profile.yearlyGoal
            else yearly.toIntOrNull()?.coerceIn(1, 1000) ?: profile.yearlyGoal,
        dailyPagesGoal = if (daily == profile.dailyPagesGoal.toString()) profile.dailyPagesGoal
            else daily.toIntOrNull()?.coerceIn(1, 2000) ?: profile.dailyPagesGoal,
        showGoalOnHome = showGoal
    )
    val submission = ProfileEditSubmission(
        profile, draft, snapshot.baseBanner, if (allowPersonalProfileEdit) banner else snapshot.baseBanner,
        snapshot.baseShowcase, snapshot.showcase
    )
    fun finishEditor() {
        if (saving) return
        saving = true
        bannerArtworkJob?.cancel()
        scope.launch {
            try {
                session.remove()
                onBack()
            } finally {
                saving = false
            }
        }
    }
    fun discardEditor() {
        if (allowPersonalProfileEdit) onHandleChange(currentProfile.handle)
        finishEditor()
    }
    val requestClose: () -> Unit = {
        if (!saving && !session.busy) {
            if (submission.hasChanges) discardOpen = true else discardEditor()
        }
    }
    BackHandler(enabled = !bannerSearchOpen && session.sourceBitmap == null, onBack = requestClose)
    if (discardOpen) AlertDialog(
        onDismissRequest = { discardOpen = false },
        title = { Text("Descartar alterações?") },
        confirmButton = { TextButton(onClick = { discardOpen = false; discardEditor() }) { Text("Descartar alterações") } },
        dismissButton = { TextButton(onClick = { discardOpen = false }) { Text("Continuar editando") } }
    )
    val editorScroll = rememberLazyListState()
    val backCollapsed by rememberScrollCollapsed(editorScroll)
    val navigationGlass = rememberNavigationGlass()
    val backCollapseFraction = rememberScrollEdgeFraction(editorScroll)
    Box(Modifier.fillMaxSize()) {
    LazyColumn(Modifier.fillMaxSize().then(navigationGlass.content).testTag("profile_editor"), state = editorScroll,
        contentPadding = PaddingValues(20.dp, 68.dp, 20.dp, 200.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Editar perfil", modifier = Modifier.weight(1f).semantics { heading() }, color = theme.textPrimary, fontSize = 18.sp)
                TextButton(enabled = (!allowPersonalProfileEdit || name.isNotBlank()) && !imageBusy && !saving, onClick = {
                    if (saving || session.busy) return@TextButton
                    saving = true
                    saveError = false
                    scope.launch {
                        try {
                            val saved = onSaveProfileChanges?.let { save ->
                                !submission.hasChanges || save(submission)
                            } ?: onSave(draft, submission.banner)
                            if (saved) {
                                session.remove()
                                onBack()
                            } else {
                                saveError = true
                            }
                        } catch (cancel: CancellationException) {
                            throw cancel
                        } catch (_: Exception) {
                            saveError = true
                        } finally {
                            saving = false
                        }
                    }
                }, modifier = Modifier.testTag("save_profile")) { Text(if (saving) "Salvando…" else "Salvar", color = theme.accent) }
            }
            if (saveError) Text(
                handleFeedback.ifBlank { "Não foi possível salvar. Revise as alterações e tente novamente." },
                color = theme.textSecondary,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
        if (allowPersonalProfileEdit) item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeading("Aparência do perfil", "Toque na foto ou escolha uma arte para o banner.")
                val bannerHeight = 132.dp
                val avatarSize = 76.dp
                val halfAvatar = 38.dp
                val measurer = rememberTextMeasurer()
                val textStyle = LocalTextStyle.current.copy(fontSize = 12.5.sp)
                val density = LocalDensity.current
                val actionWidth = with(density) {
                    listOf("Buscar arte", "Galeria").sumOf { measurer.measure(it, textStyle, softWrap = false).size.width }
                        .toDp() + 102.dp
                }
                val bannerActions: @Composable (Modifier) -> Unit = { position ->
                    FlowRow(position.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProfileArtworkAction("Buscar arte", Icons.Default.Search, "search_profile_banner", !imageBusy && !saving,
                            Modifier.focusRequester(bannerSearchFocus)) {
                            returnFocus = "search"
                            bannerSearchOpen = true
                        }
                        ProfileArtworkAction("Galeria", Icons.Default.PhotoLibrary, "gallery_profile_banner", !imageBusy && !saving,
                            Modifier.focusRequester(bannerGalleryFocus)) {
                            focusAfterGallery = "gallery"
                            bannerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    }
                }
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                val actionsFitBesideAvatar = maxWidth >= 104.dp + actionWidth
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(bannerHeight + halfAvatar)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(bannerHeight)
                            .align(Alignment.TopCenter)
                            .clip(RoundedCornerShape(18.dp))
                            .background(theme.bgSecondary)
                            .focusRequester(bannerSurfaceFocus)
                            .clickable(enabled = !imageBusy && !saving, role = Role.Button,
                                onClickLabel = "Escolher banner") {
                                returnFocus = "banner"
                                bannerSearchOpen = true
                            }
                    ) {
                        if (banner.isNotBlank()) {
                            ProfileImage(banner, "Banner do perfil", Modifier.fillMaxSize())
                        } else {
                            Row(
                                modifier = Modifier.align(Alignment.Center),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddPhotoAlternate,
                                    contentDescription = null,
                                    tint = theme.textTertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text("Adicionar banner", color = theme.textTertiary, fontSize = 13.sp)
                            }
                        }
                        if (banner.isNotBlank()) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ProfileBannerAction(
                                    Icons.Default.Crop,
                                    "Ajustar banner",
                                    !imageBusy && !saving,
                                    modifier = Modifier.focusRequester(bannerAdjustFocus).testTag("reframe_profile_banner")
                                ) {
                                    returnFocus = "adjust"
                                    prepareCrop(ProfileCropKind.Banner, "Não foi possível reenquadrar este banner. Escolha outra imagem.") {
                                        com.example.data.CatalogBanners.bitmapFromBannerValue(banner)
                                    }
                                }
                                ProfileBannerAction(
                                    Icons.Default.Close,
                                    "Remover banner",
                                    !imageBusy && !saving,
                                    modifier = Modifier
                                        .testTag("remove_profile_banner")
                                ) {
                                    scope.launch { session.setBanner("") }
                                }
                            }
                        }
                        if (imageBusy) {
                            LoadingSpinner(
                                Modifier.align(Alignment.Center).size(24.dp),
                                color = theme.accent
                            )
                        }
                    }

                    Box(
                        Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 16.dp)
                            .size(avatarSize)
                            .clip(CircleShape)
                            .background(theme.bgPrimary)
                            .padding(2.5.dp)
                            .clip(CircleShape)
                            .semantics { contentDescription = "Alterar foto do perfil" }
                            .focusRequester(avatarFocus)
                            .clickable(enabled = !imageBusy && !saving, role = Role.Button) {
                                focusAfterGallery = "avatar"
                                avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                    ) {
                        UserAvatar(profile.copy(avatarUrl = avatar, avatarPreset = preset), sizeDp = 71)
                    }

                    if (actionsFitBesideAvatar) {
                        bannerActions(Modifier.align(Alignment.BottomStart).padding(start = 104.dp))
                    }
                }
                if (!actionsFitBesideAvatar) bannerActions(Modifier)
                }
                }
                if (avatar.isBlank()) FlowRow(
                    modifier = Modifier.fillMaxWidth().selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    com.example.model.AppleAvatarPreset.entries.forEach { choice ->
                        Box(Modifier.size(48.dp).clip(CircleShape).semantics { contentDescription = choice.label }
                            .selectable(selected = preset == choice.id, enabled = !saving,
                                role = Role.RadioButton, onClick = { preset = choice.id }),
                            contentAlignment = Alignment.Center) {
                            UserAvatar(profile.copy(avatarUrl = "", avatarPreset = choice.id), sizeDp = 36)
                        }
                    }
                }
                imageError?.let { Text(it, color = theme.textSecondary, fontSize = 13.sp) }
            }
        }
        if (allowPersonalProfileEdit) item { SectionHeading("Informações") }
        if (allowPersonalProfileEdit) item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Nome de usuário", color = theme.textSecondary, fontSize = 13.sp)
                AppleTextField(handle, { handle = it.take(60); onHandleChange(handle) }, "@usuário", useContentMaterial = true,
                    enabled = !saving, fieldModifier = Modifier.testTag("profile_username_field"))
                if (handleFeedback.isNotBlank()) Text(handleFeedback, color = theme.textSecondary, fontSize = 12.sp)
                if (handleCheckUnavailable) TextButton(onClick = { onHandleChange(handle) }) { Text("Tentar novamente") }
            }
        }
        if (allowPersonalProfileEdit) item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Nome", color = theme.textSecondary, fontSize = 13.sp)
                AppleTextField(name, { name = it.take(80) }, "Nome de exibição", useContentMaterial = true, enabled = !saving)
            }
        }
        if (allowPersonalProfileEdit) item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Biografia", color = theme.textSecondary, fontSize = 13.sp)
                AppleTextEditor(bio, { if (!saving) bio = it.take(400) }, "Conte um pouco sobre você")
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeading("Recomendações")
                FlowRow(Modifier.fillMaxWidth().contentMaterialSurface(RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Editora ou universo", Modifier.align(Alignment.CenterVertically), color = theme.textPrimary, fontSize = 15.sp)
                    Box(Modifier.heightIn(min = 48.dp).testTag("favorite_universe_picker"), contentAlignment = Alignment.CenterStart) {
                        val universes = listOf("DC / Vertigo", "Marvel", "Image", "Dark Horse", "Mangás", "Quadrinhos nacionais", "Independentes")
                        if (universe in universes && !saving) {
                            AppleMenuPicker(value = universe, onChange = { universe = it }, options = universes.map { SegmentOption(it, it) })
                        } else {
                            if (saving) {
                                Text(universe.takeIf(String::isNotBlank) ?: "Selecionar editora", color = theme.textSecondary)
                            } else {
                                val prompt = SegmentOption(universe, "Selecionar editora")
                                AppleMenuPicker(value = universe, onChange = { universe = it },
                                    options = listOf(prompt) + universes.map { SegmentOption(it, it) })
                            }
                        }
                    }
                }
                Text("Sua preferência ajuda nas sugestões.", Modifier.padding(horizontal = 16.dp), color = theme.textSecondary, fontSize = 12.sp)
            }
        }
        if (onEditFavorite != null) item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeading("Favoritos")
                listOf(false to "HQs favoritas", true to "Personagens favoritos").forEach { (characters, label) ->
                    Text(label, color = theme.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { repeat(4) { slot ->
                        val id = if (characters) favoriteSettings.profileFavoriteCharacters.getOrNull(slot)
                            else favoriteSettings.profileFavoriteComicIds.getOrNull(slot)
                        val comic = favoriteSettings.profileShowcaseDetails["comic:$id"]
                            ?.let(com.example.data.ProfileShowcase::restoreComic)
                        val source = if (characters) favoriteSettings.profileShowcaseDetails["character:$id"].orEmpty()
                            else comic?.coverUrl.orEmpty()
                        val name = if (characters) id else comic?.displayTitle
                        val type = if (characters) "personagem" else "HQ favorita"
                        val action = if (id == null) "Escolher" else "Editar"
                        Box(
                            Modifier.weight(1f).aspectRatio(if (characters) 1f else 2f / 3f)
                                .clip(RoundedCornerShape(12.dp)).background(theme.bgSecondary)
                                .then(favoriteSlotModifier(characters, slot))
                                .semantics { contentDescription = name ?: "$action $type ${slot + 1}" }
                                .combinedClickable(enabled = !saving && !session.busy, role = Role.Button, onLongClickLabel = "Opções do favorito",
                                    onLongClick = { onEditFavorite(characters, slot) }, onClick = { onEditFavorite(characters, slot) }),
                            contentAlignment = Alignment.Center
                        ) {
                            if (source.isNotBlank()) ProfileImage(source, null, Modifier.fillMaxSize(), face = characters)
                            else Icon(Icons.Default.Add, null, tint = theme.textSecondary)
                        }
                    } }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeading("Leitura")
                Column(Modifier.fillMaxWidth().contentMaterialSurface(RoundedCornerShape(20.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text("Meta anual", color = theme.textPrimary, fontSize = 15.sp); Text("$yearly HQs", color = theme.textSecondary, fontSize = 13.sp) }
                        AppleStepper(yearly.toIntOrNull() ?: 1, min = 1, max = 1000, onChange = { if (!saving) yearly = it.toString() })
                    }
                    HorizontalDivider(color = theme.divider)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text("Meta diária", color = theme.textPrimary, fontSize = 15.sp); Text("$daily páginas", color = theme.textSecondary, fontSize = 13.sp) }
                        AppleStepper(daily.toIntOrNull() ?: 1, min = 1, max = 2000, onChange = { if (!saving) daily = it.toString() })
                    }
                    HorizontalDivider(color = theme.divider)
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Exibir meta no Início", Modifier.weight(1f), color = theme.textPrimary)
                        Switch(showGoal, onCheckedChange = { showGoal = it }, enabled = !saving, modifier = Modifier.semantics {
                            contentDescription = "Exibir meta no Início"
                        })
                    }
                }
            }
        }
        session.error?.let { message ->
            item { Text(message, color = theme.textSecondary, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
        }
        if (accountContent != null) item { accountContent() }
    }
        SettingsBackButton(requestClose, Modifier.align(Alignment.TopStart).padding(start = 20.dp, top = 12.dp),
            backdrop = navigationGlass.backdrop, collapsed = backCollapsed, label = if (accountContent != null) "Ajustes" else "Perfil", collapseFraction = { backCollapseFraction.value })
    }
    if (bannerSearchOpen && allowPersonalProfileEdit) {
        val favoriteTitle = favoriteSettings.profileFavoriteComicIds.firstOrNull()
            ?.let { favoriteSettings.profileShowcaseDetails["comic:$it"]?.let(com.example.data.ProfileShowcase::restoreComic)?.displayTitle }.orEmpty()
        val character = favoriteSettings.profileFavoriteCharacters.firstOrNull().orEmpty().substringBefore('(').trim()
        BannerArtworkPicker(initialQuery = favoriteTitle.ifBlank { character }, initialKind = if (favoriteTitle.isBlank() && character.isNotBlank()) "character" else "volume",
            onClose = {
                bannerArtworkJob?.cancel()
                bannerSearchOpen = false
            },
            onGallery = { bannerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onChoose = { art ->
                prepareCrop(ProfileCropKind.Banner, "Não foi possível preparar essa arte. Escolha outra ou use a galeria.") {
                    com.example.data.CatalogBanners.bitmap(art.url)
                }
            },
            preparing = imageBusy || snapshot.pendingCrop != null,
            preparationError = imageError ?: session.error)
    }
    val bitmap = session.sourceBitmap
    if (allowPersonalProfileEdit && bitmap != null) {
        val cancelCrop = { scope.launch { session.closeCrop() }; Unit }
        when (snapshot.pendingCrop) {
            ProfileCropKind.Banner -> BannerCropModal(bitmap, cancelCrop, { result ->
                scope.launch {
                    if (session.closeCrop(result)) bannerSearchOpen = false
                }
            }, savingResult = session.busy, storageError = session.error)
            ProfileCropKind.Avatar -> ProfilePhotoCropModal(bitmap, cancelCrop, { result ->
                scope.launch { session.closeCrop(result) }
            }, savingResult = session.busy, storageError = session.error)
            null -> Unit
        }
    }
}

@Composable
private fun ProfileBannerAction(icon: ImageVector, label: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val opaque = com.example.ui.theme.LocalAppSettings.current.reduceTransparency
    IconButton(onClick, modifier.size(48.dp), enabled = enabled) {
        Box(
            Modifier.size(36.dp).background(Color.Black.copy(alpha = if (opaque) 1f else .72f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, label, tint = Color.White.copy(alpha = if (enabled) 1f else .52f), modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun ProfileArtworkAction(label: String, icon: ImageVector, tag: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val theme = LocalIOS27Theme.current
    Box(modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag(tag)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Row(Modifier.heightIn(min = 32.dp).clip(CircleShape)
            .background(theme.textPrimary.copy(alpha = if (theme.isDark) .10f else .07f))
            .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            val ink = theme.textPrimary.copy(alpha = if (enabled) 1f else .48f)
            Icon(icon, null, tint = ink, modifier = Modifier.size(14.dp))
            Text(label, color = ink, fontSize = 12.5.sp)
        }
    }
}
