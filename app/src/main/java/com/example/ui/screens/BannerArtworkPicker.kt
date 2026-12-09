package com.example.ui.screens

import com.example.ui.components.LoadingLine

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.BannerArtwork
import com.example.data.BannerErrorKind
import com.example.data.BannerSearchException
import com.example.data.CatalogBanners
import com.example.ui.components.AppleSegmentedPicker
import com.example.ui.components.AppleTextField
import com.example.ui.components.CurationSheet
import com.example.ui.components.LiquidGlassPillButton
import com.example.ui.components.curationPickerCard
import com.example.ui.components.editorialSheetBody
import com.example.ui.components.rememberCurationPanelState
import com.example.ui.theme.LocalIOS27Theme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

@Composable
internal fun BannerArtworkPicker(
    initialQuery: String,
    initialKind: String,
    onClose: () -> Unit,
    onGallery: () -> Unit,
    onChoose: (BannerArtwork) -> Unit,
    preparing: Boolean = false,
    preparationError: String? = null,
    searchArtwork: suspend (String, String, android.content.Context) -> List<BannerArtwork> = CatalogBanners::search
) {
    val t = LocalIOS27Theme.current
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val panel = rememberCurationPanelState()
    val canInteract = !preparing && panel.request == 0
    var query by rememberSaveable { mutableStateOf(initialQuery.take(100)) }
    var kind by rememberSaveable { mutableIntStateOf(if (initialKind == "character") 1 else 0) }
    var hasEditedQuery by rememberSaveable { mutableStateOf(false) }
    var generation by remember { mutableIntStateOf(0) }
    val term = query.trim()
    val searchTerm = term.ifBlank { if (hasEditedQuery) "" else "Batman" }
    val requestKind = if (kind == 1) "character" else "volume"
    val canSearch = searchTerm.length >= 2
    var immediateTerm by remember { mutableStateOf<String?>(null) }
    var items by remember(searchTerm, requestKind, generation) { mutableStateOf(emptyList<BannerArtwork>()) }
    var loading by remember(searchTerm, requestKind, generation) { mutableStateOf(canSearch) }
    var hasResult by remember(searchTerm, requestKind, generation) { mutableStateOf(false) }
    var errorMessage by remember(searchTerm, requestKind, generation) { mutableStateOf<String?>(null) }

    fun submit() {
        immediateTerm = searchTerm
        generation++
    }

    LaunchedEffect(searchTerm, requestKind, generation) {
        if (!canSearch) return@LaunchedEffect
        try {
            if (immediateTerm != searchTerm) delay(320)
            val next = searchArtwork(searchTerm, requestKind, context)
            coroutineContext.ensureActive()
            items = next
            hasResult = true
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (e: BannerSearchException) {
            errorMessage = when (e.kind) {
                BannerErrorKind.RATE_LIMITED -> "Limite temporário da API de artes atingido. Aguarde alguns instantes e tente novamente ou escolha da galeria."
                BannerErrorKind.MISSING_CONFIG -> "Configuração do provedor de artes ausente no servidor. Tente novamente ou use a galeria."
                BannerErrorKind.NETWORK_ERROR -> "Sem conexão com o serviço de artes. Verifique sua internet e tente novamente."
                BannerErrorKind.SERVICE_UNAVAILABLE -> "O serviço de busca de artes está temporariamente indisponível. Tente novamente ou escolha da galeria."
            }
        } catch (_: Exception) {
            errorMessage = "A busca de artes está indisponível agora. Tente novamente ou use a galeria."
        } finally {
            loading = false
        }
    }
    CurationSheet("Escolher banner", onClose, panel = panel, glass = true, editorialHeader = true, headerContent = {
        AppleTextField(
            query,
            {
                hasEditedQuery = true
                immediateTerm = null
                query = it.take(100)
            },
            if (kind == 1) "Nome do personagem" else "Título da HQ",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 8.dp),
            enabled = canInteract,
            usePlaceholderAsLabel = true,
            capsuleSearch = true
        )
    }) {
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f).editorialSheetBody().testTag("banner_artwork_picker"),
            contentPadding = PaddingValues(8.dp, 8.dp, 8.dp, 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                AppleSegmentedPicker(listOf("HQs", "Personagens"), kind, { next ->
                    if (canInteract) {
                        immediateTerm = null
                        kind = next
                    }
                }, Modifier.fillMaxWidth())
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidGlassPillButton(
                        label = "Buscar artes",
                        onClick = { submit() },
                        enabled = query.trim().length >= 2 && !loading && canInteract,
                        prominent = true,
                        modifier = Modifier.fillMaxWidth().testTag("search_banner_artwork")
                    )
                    LiquidGlassPillButton(
                        label = "Abrir galeria",
                        onClick = onGallery,
                        enabled = canInteract,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            if (loading || preparing) item {
                Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (preparing) "Preparando imagem…" else "Buscando artes…", color = t.textSecondary)
                    LoadingLine(Modifier.fillMaxWidth(), color = t.accent)
                }
            }
            if (preparationError != null) item { Text(preparationError, color = t.textSecondary) }
            if (errorMessage != null) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(errorMessage!!, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = t.textSecondary)
                        LiquidGlassPillButton(
                            label = "Tentar novamente",
                            onClick = { submit() },
                            enabled = !loading && canSearch && canInteract,
                            modifier = Modifier.testTag("retry_banner_artwork")
                        )
                    }
                }
            } else if (!loading && hasResult && items.isEmpty()) {
                item { Text("Nenhuma arte horizontal encontrada. Tente outra HQ ou personagem.", color = t.textSecondary) }
            } else if (!canSearch) {
                item {
                    Text(if (term.isNotBlank()) "Digite pelo menos duas letras para buscar artes."
                        else "Busque uma HQ ou personagem para escolher uma arte horizontal.", color = t.textSecondary)
                }
            }
            items(items, key = { it.url }) { art ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .curationPickerCard()
                        .clickable(enabled = canInteract, role = Role.Button) {
                            if (panel.request == 0) {
                                keyboard?.hide()
                                onChoose(art)
                            }
                        }
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AsyncImage(
                        ImageRequest.Builder(context).data(art.url).size(600, 200).allowHardware(true).build(),
                        "Arte de ${art.title}",
                        Modifier.fillMaxWidth().aspectRatio(3f).clip(com.kyant.shapes.ContinuousRoundedRectangle(10.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(art.title, Modifier.weight(1f), color = t.textPrimary, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Text("Usar arte", color = t.accent)
                    }
                }
            }
        }
    }
}

