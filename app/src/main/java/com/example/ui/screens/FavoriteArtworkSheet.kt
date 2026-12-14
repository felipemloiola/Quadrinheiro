package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.model.ComicEntry
import com.example.ui.components.*
import com.example.ui.theme.LocalIOS27Theme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

@Composable
internal fun FavoriteArtworkSheet(
    comic: ComicEntry?,
    character: String?,
    portrait: String,
    onClose: () -> Unit,
    onChoose: (String) -> Unit,
    showSlotActions: Boolean = true,
    onReplace: () -> Unit,
    onRemove: () -> Unit
) {
    val t = LocalIOS27Theme.current
    val current = comic?.coverUrl ?: ProfileShowcase.characterImage(portrait)
    var images by remember(current) { mutableStateOf(listOf(current).filter { it.isNotBlank() }) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var retryToken by remember { mutableIntStateOf(0) }

    LaunchedEffect(comic?.id, comic?.externalId, character, portrait, retryToken) {
        loading = true
        failed = false
        images = listOf(current).filter { it.isNotBlank() }
        try {
            if (comic != null) {
                val (choices, available) = loadFavoriteCoverChoices(current, {
                    ComicVineCatalog.coverChoices(comic)
                }, {
                    ComicVineCatalog.search(comic.displayTitle, 0).items.map { it.coverUrl }
                }, {
                    PortugueseBookSources.appleBrazil(comic.displayTitle, 0).map { it.coverUrl }
                })
                images = choices
                failed = !available
            } else if (character != null) {
                FavoritePortraits.observeChoices(character, current, portrait).collect { next ->
                    images = next
                }
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            failed = true
        } finally {
            loading = false
        }
    }

    val title = when {
        comic?.externalId?.ifBlank { comic.id }?.startsWith("cv-volume-") == true -> "Capas da coleção"
        character != null -> "Escolher arte"
        else -> "Escolher capa"
    }
    val haptics = LocalHapticFeedback.current
    val panel = rememberCurationPanelState()
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val selectedLabel = "Selecionada"
    val chooseLabel = if (character != null) "Usar arte" else "Usar capa"
    val titleStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
    val titleWidth = listOf(selectedLabel, chooseLabel)
        .maxOf { measurer.measure(it, titleStyle, softWrap = false, maxLines = 1).size.width }
    val cardWidth = maxOf(112.dp, with(density) { titleWidth.toDp() } + 21.dp)
    CurationSheet(title, onClose, compact = true, glass = false, panel = panel, editorialHeader = true) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(cardWidth),
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false).editorialSheetBody().selectableGroup(),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (loading) item(span = { GridItemSpan(maxLineSpan) }) {
                LoadingLine(Modifier.fillMaxWidth(), color = t.accent)
            }
            itemsIndexed(images, key = { _, image -> image }) { index, image ->
                FavoritePickerTile(
                    title = if (image == current) selectedLabel else chooseLabel,
                    subtitle = "",
                    accessibilityLabel = "${if (image == current) selectedLabel else chooseLabel} · ${comic?.displayTitle ?: character.orEmpty()} · Imagem ${index + 1}",
                    selected = image == current,
                    enabled = panel.request == 0,
                    onSelect = {
                        if (panel.request == 0) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            panel.closeAndCommit { if (image != current) onChoose(image) }
                        }
                    }
                ) {
                    if (comic != null) {
                        BookCover(image, comic.displayTitle, spine3d = false, modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f))
                    } else {
                        ProfileImage(image, character, Modifier.fillMaxWidth().aspectRatio(1f), face = true)
                    }
                }
            }
            if (comic == null && character == null) item(span = { GridItemSpan(maxLineSpan) }) {
                Text("Não foi possível identificar esta HQ.", color = t.textSecondary)
            } else if (!loading && (failed || images.size <= 1)) item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (failed) "Não foi possível buscar outras imagens agora."
                        else "Não encontramos outras imagens nesta busca.",
                        color = t.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                    if (failed) {
                        LiquidGlassPillButton(
                            label = "Tentar novamente",
                            onClick = { retryToken++ },
                            modifier = Modifier.testTag("retry_favorite_artwork"),
                            enabled = panel.request == 0
                        )
                    }
                }
            }
            if (showSlotActions) {
                item(span = { GridItemSpan(maxLineSpan) }) { LiquidGlassPillButton(
                    if (character == null) "Trocar HQ" else "Trocar personagem",
                    { panel.close(onReplace) }, Modifier.fillMaxWidth(),
                    prominent = true, enabled = panel.request == 0
                ) }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    HorizontalDivider(color = t.divider)
                    TextButton(
                        onClick = { panel.closeAndCommit(onRemove) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        enabled = panel.request == 0,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) { Text("Remover dos favoritos") }
                }
            }
        }
    }
}


internal suspend fun loadFavoriteCoverChoices(
    current: String,
    catalogCovers: suspend () -> List<String>,
    catalogSearch: suspend () -> List<String>,
    bookSearch: suspend () -> List<String>
): Pair<List<String>, Boolean> {
    var available = false
    suspend fun load(source: suspend () -> List<String>): List<String> = try {
        val result = source()
        coroutineContext.ensureActive()
        available = true
        result
    } catch (cancel: CancellationException) {
        throw cancel
    } catch (_: Exception) {
        emptyList()
    }
    val primary = load(catalogCovers)
    val images = if (primary.size < 3) primary + load(catalogSearch) + load(bookSearch) else primary
    return FavoritePortraits.merge(current, images) to available
}
