package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ReaderProfile
import com.example.model.AppSettings
import com.example.ui.components.*
import com.example.ui.theme.LocalIOS27Theme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun ProfileEditorScreen(profile: ReaderProfile, settings: AppSettings,
    onBack: () -> Unit, onSave: suspend (ReaderProfile, String) -> Boolean,
    onHandleChange: (String) -> Unit = {}, handleFeedback: String = "",
    onEditFavorite: ((Boolean, Int) -> Unit)? = null,
    favoriteSlotModifier: @Composable (Boolean, Int) -> Modifier = { _, _ -> Modifier },
    handleCheckUnavailable: Boolean = false,
    accountContent: (@Composable () -> Unit)? = null) {
    val theme = LocalIOS27Theme.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf(profile.name) }
    var bio by rememberSaveable { mutableStateOf(profile.bio) }
    var universe by rememberSaveable { mutableStateOf(profile.favoriteUniverse) }
    var preset by rememberSaveable { mutableStateOf(profile.avatarPreset) }
    var handle by rememberSaveable { mutableStateOf(profile.handle) }
    var yearly by rememberSaveable { mutableStateOf(profile.yearlyGoal.toString()) }
    var daily by rememberSaveable { mutableStateOf(profile.dailyPagesGoal.toString()) }
    var avatar by rememberSaveable { mutableStateOf(profile.avatarUrl) }
    var banner by rememberSaveable { mutableStateOf(settings.profileBannerUrl) }
    var showGoal by rememberSaveable { mutableStateOf(profile.showGoalOnHome) }
    var saving by remember { mutableStateOf(false) }
    var discardOpen by rememberSaveable { mutableStateOf(false) }
    var bannerSearchOpen by remember { mutableStateOf(false) }
    var bannerArtworkJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var imageBusy by remember { mutableStateOf(false) }
    var imageError by remember { mutableStateOf<String?>(null) }
    var pendingBanner by remember { mutableStateOf<Bitmap?>(null) }
    var pendingAvatar by remember { mutableStateOf<Bitmap?>(null) }
    val bannerPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            imageBusy = true; imageError = null
            try { pendingBanner = withContext(Dispatchers.IO) { decodeAvatarBitmapFromUri(context, uri, 2400) } }
            catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (_: Exception) { imageError = "Não foi possível preparar essa imagem. Escolha outra." }
            finally { imageBusy = false }
        }
    }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            imageBusy = true; imageError = null
            try { pendingAvatar = withContext(Dispatchers.IO) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { com.example.data.SafeImageFormats.decodeStreamSafely(it, bounds) }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) error("Imagem inválida")
                var sample = 1; while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1400) sample *= 2
                context.contentResolver.openInputStream(uri)?.use { com.example.data.SafeImageFormats.decodeStreamSafely(it, BitmapFactory.Options().apply { inSampleSize = sample }) }
            } }
            catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (_: Exception) { imageError = "Não foi possível abrir a foto." }
            finally { imageBusy = false }
        }
    }
    val draft = profile.copy(
        name = name.trim(), handle = if (handle == profile.handle) profile.handle
            else com.example.model.UsernameValidator.formatDisplayHandle(handle),
        bio = bio.trim(), avatarUrl = avatar, avatarPreset = preset, favoriteUniverse = universe,
        yearlyGoal = yearly.toIntOrNull()?.coerceIn(1, 1000) ?: profile.yearlyGoal,
        dailyPagesGoal = daily.toIntOrNull()?.coerceIn(1, 2000) ?: profile.dailyPagesGoal,
        showGoalOnHome = showGoal
    )
    val hasChanges = draft != profile || banner != settings.profileBannerUrl
    val closeEditor: () -> Unit = {
        onHandleChange(profile.handle)
        onBack()
    }
    val requestClose: () -> Unit = {
        if (!saving) {
            if (hasChanges) discardOpen = true else closeEditor()
        }
    }
    BackHandler(enabled = !bannerSearchOpen && pendingBanner == null && pendingAvatar == null, onBack = requestClose)
    if (discardOpen) AlertDialog(
        onDismissRequest = { discardOpen = false },
        title = { Text("Descartar alterações?") },
        confirmButton = { TextButton(onClick = { discardOpen = false; closeEditor() }) { Text("Descartar alterações") } },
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
                TextButton(enabled = name.isNotBlank() && !imageBusy && !saving, onClick = {
                    saving = true
                    scope.launch {
                        try {
                            if (onSave(draft, banner)) onBack()
                        } finally {
                            saving = false
                        }
                    }
                }, modifier = Modifier.testTag("save_profile")) { Text(if (saving) "Salvando…" else "Salvar", color = theme.accent) }
            }
        }
        item {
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
                        ProfileArtworkAction("Buscar arte", Icons.Default.Search, "search_profile_banner", !imageBusy) {
                            bannerSearchOpen = true
                        }
                        ProfileArtworkAction("Galeria", Icons.Default.PhotoLibrary, "gallery_profile_banner", !imageBusy) {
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
                            .clickable(enabled = !imageBusy) { bannerSearchOpen = true }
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
                                Box(
                                    modifier = Modifier
                                        .height(30.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.52f))
                                        .clickable(enabled = !imageBusy) {
                                            scope.launch {
                                                imageBusy = true
                                                imageError = null
                                                try {
                                                    pendingBanner = com.example.data.CatalogBanners.bitmapFromBannerValue(banner)
                                                } catch (cancel: kotlinx.coroutines.CancellationException) {
                                                    throw cancel
                                                } catch (_: Exception) {
                                                    imageError = "Não foi possível reenquadrar este banner. Escolha outra arte ou foto."
                                                } finally {
                                                    imageBusy = false
                                                }
                                            }
                                        }
                                        .padding(horizontal = 10.dp)
                                        .testTag("reframe_profile_banner"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Default.Crop, contentDescription = "Reenquadrar", tint = Color.White, modifier = Modifier.size(14.dp))
                                        Text("Ajustar", color = Color.White, fontSize = 12.sp, maxLines = 1)
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.52f))
                                        .clickable(enabled = !imageBusy) { banner = "" }
                                        .testTag("remove_profile_banner"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Remover banner", tint = Color.White, modifier = Modifier.size(15.dp))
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
                            .clickable(enabled = !imageBusy, role = Role.Button) {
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
                            .selectable(selected = preset == choice.id, role = Role.RadioButton, onClick = { preset = choice.id }),
                            contentAlignment = Alignment.Center) {
                            UserAvatar(profile.copy(avatarUrl = "", avatarPreset = choice.id), sizeDp = 36)
                        }
                    }
                }
                if (imageError != null) Text(imageError!!, color = theme.textSecondary, fontSize = 13.sp)
            }
        }
        item { SectionHeading("Informações") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Nome de usuário", color = theme.textSecondary, fontSize = 13.sp)
                AppleTextField(handle, { handle = it.take(60); onHandleChange(handle) }, "@usuário", useContentMaterial = true,
                    enabled = !saving, fieldModifier = Modifier.testTag("profile_username_field"))
                if (handleFeedback.isNotBlank()) Text(handleFeedback, color = theme.textSecondary, fontSize = 12.sp)
                if (handleCheckUnavailable) TextButton(onClick = { onHandleChange(handle) }) { Text("Tentar novamente") }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Nome", color = theme.textSecondary, fontSize = 13.sp)
                AppleTextField(name, { name = it.take(80) }, "Nome de exibição", useContentMaterial = true)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Biografia", color = theme.textSecondary, fontSize = 13.sp)
                AppleTextEditor(bio, { bio = it.take(400) }, "Conte um pouco sobre você")
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeading("Recomendações")
                Row(Modifier.fillMaxWidth().contentMaterialSurface(RoundedCornerShape(20.dp)).padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Editora ou universo", Modifier.weight(1f), color = theme.textPrimary, fontSize = 15.sp)
                    Box(Modifier.widthIn(max = 190.dp).heightIn(min = 44.dp).testTag("favorite_universe_picker"), contentAlignment = Alignment.CenterEnd) {
                        AppleMenuPicker(value = universe, onChange = { universe = it }, options = listOf("DC / Vertigo", "Marvel", "Image", "Dark Horse", "Mangás", "Quadrinhos nacionais", "Independentes").map { SegmentOption(it, it) })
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
                        val id = if (characters) settings.profileFavoriteCharacters.getOrNull(slot)
                            else settings.profileFavoriteComicIds.getOrNull(slot)
                        val comic = settings.profileShowcaseDetails["comic:$id"]
                            ?.let(com.example.data.ProfileShowcase::restoreComic)
                        val source = if (characters) settings.profileShowcaseDetails["character:$id"].orEmpty()
                            else comic?.coverUrl.orEmpty()
                        val name = if (characters) id else comic?.displayTitle
                        val type = if (characters) "personagem" else "HQ favorita"
                        val action = if (id == null) "Escolher" else "Editar"
                        Box(
                            Modifier.weight(1f).aspectRatio(if (characters) 1f else 2f / 3f)
                                .clip(RoundedCornerShape(12.dp)).background(theme.bgSecondary)
                                .then(favoriteSlotModifier(characters, slot))
                                .semantics { contentDescription = name ?: "$action $type ${slot + 1}" }
                                .combinedClickable(role = Role.Button, onLongClickLabel = "Opções do favorito",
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
                        AppleStepper(yearly.toIntOrNull() ?: 1, min = 1, max = 1000, onChange = { yearly = it.toString() })
                    }
                    HorizontalDivider(color = theme.divider)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text("Meta diária", color = theme.textPrimary, fontSize = 15.sp); Text("$daily páginas", color = theme.textSecondary, fontSize = 13.sp) }
                        AppleStepper(daily.toIntOrNull() ?: 1, min = 1, max = 2000, onChange = { daily = it.toString() })
                    }
                    HorizontalDivider(color = theme.divider)
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Exibir meta no Início", Modifier.weight(1f), color = theme.textPrimary)
                        Switch(showGoal, onCheckedChange = { showGoal = it }, modifier = Modifier.semantics {
                            contentDescription = "Exibir meta no Início"
                        })
                    }
                }
            }
        }
        if (accountContent != null) item { accountContent() }
    }
        SettingsBackButton(requestClose, Modifier.align(Alignment.TopStart).padding(start = 20.dp, top = 12.dp),
            backdrop = navigationGlass.backdrop, collapsed = backCollapsed, label = if (accountContent != null) "Ajustes" else "Perfil", collapseFraction = { backCollapseFraction.value })
    }
    if (bannerSearchOpen) {
        val favoriteTitle = settings.profileFavoriteComicIds.firstOrNull()?.let { settings.profileShowcaseDetails["comic:$it"]?.let(com.example.data.ProfileShowcase::restoreComic)?.displayTitle }.orEmpty()
        val character = settings.profileFavoriteCharacters.firstOrNull().orEmpty().substringBefore('(').trim()
        BannerArtworkPicker(initialQuery = favoriteTitle.ifBlank { character }, initialKind = if (favoriteTitle.isBlank() && character.isNotBlank()) "character" else "volume",
            onClose = {
                bannerArtworkJob?.cancel()
                bannerSearchOpen = false
            },
            onGallery = { bannerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onChoose = { art ->
                if (!imageBusy && pendingBanner == null) bannerArtworkJob = scope.launch {
                    imageBusy = true; imageError = null
                    try { pendingBanner = com.example.data.CatalogBanners.bitmap(art.url) }
                    catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                    catch (_: Exception) { imageError = "Não foi possível preparar essa arte. Escolha outra ou use a galeria." }
                    finally { imageBusy = false }
                }
            },
            preparing = imageBusy || pendingBanner != null,
            preparationError = imageError)
    }
    pendingBanner?.let { bitmap ->
        BannerCropModal(bitmap, { pendingBanner = null }, {
            banner = it
            pendingBanner = null
            bannerSearchOpen = false
        })
    }
    pendingAvatar?.let { bitmap -> ProfilePhotoCropModal(bitmap, onDismiss = { pendingAvatar = null }, onConfirmCrop = { avatar = it; pendingAvatar = null }) }
}

@Composable
private fun ProfileArtworkAction(label: String, icon: ImageVector, tag: String, enabled: Boolean, onClick: () -> Unit) {
    val theme = LocalIOS27Theme.current
    Box(Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag(tag)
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
