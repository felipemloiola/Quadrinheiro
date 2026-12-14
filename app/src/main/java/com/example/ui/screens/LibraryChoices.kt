package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CuratedCatalog
import com.example.ui.components.AppleMenuPicker
import com.example.ui.components.CurationSheet
import com.example.ui.components.GlassMenuMetrics
import com.example.ui.components.SegmentOption
import com.example.ui.theme.LocalIOS27Theme

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun LibrarySummary(
    count: Int,
    activeFilters: Int,
    sort: String,
    onSort: (String) -> Unit,
    availableHeight: Dp,
    viewportTop: () -> Float
) {
    val theme = LocalIOS27Theme.current
    val density = LocalDensity.current
    val measure = rememberTextMeasurer()
    val options = remember {
        listOf(
            SegmentOption("RECENT", "Mais Recentes", Icons.Default.Schedule),
            SegmentOption("RATING", "Melhor Avaliação", Icons.Default.Star),
            SegmentOption("TITLE", "Título (A–Z)", Icons.AutoMirrored.Filled.MenuBook),
            SegmentOption("YEAR", "Ano de Lançamento", Icons.Default.CalendarMonth)
        )
    }
    val sortWidth = remember(measure, density) {
        val style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        with(density) {
            options.maxOf { measure.measure(it.label, style, softWrap = false, maxLines = 1).size.width }.toDp() + 47.dp
        }
    }
    val current = options.firstOrNull { it.value == sort } ?: options.first()
    var choicesOpen by remember { mutableStateOf(false) }
    val trigger = remember { FocusRequester() }
    fun closeChoices() {
        choicesOpen = false
        trigger.requestFocus()
    }
    if (choicesOpen) {
        CurationSheet("Ordenar Biblioteca", ::closeChoices, compact = true, editorialHeader = true) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).selectableGroup()) {
                options.forEach { option ->
                    SectionChoiceRow(option.label, option.value == current.value) {
                        onSort(option.value)
                        closeChoices()
                    }
                }
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val canFitSortTrigger = sortWidth <= maxWidth
        val menuStyle = LocalTextStyle.current.copy(fontSize = GlassMenuMetrics.font, lineHeight = GlassMenuMetrics.line, fontWeight = FontWeight.SemiBold)
        val menuHeight = remember(maxWidth, density, measure, menuStyle) {
            with(density) {
                val widest = options.maxOf { measure.measure(it.label, menuStyle).size.width }
                // RetainedGlassMenu reserves space for the row icon, checkmark and horizontal padding.
                val labelSpace = minOf(widest, (maxWidth - GlassMenuMetrics.selectionOverhead).roundToPx()).coerceAtLeast(1)
                options.sumOf { option ->
                    val labelHeight = measure.measure(option.label, menuStyle, constraints = Constraints(maxWidth = labelSpace)).size.height
                    maxOf(48.dp.roundToPx(), labelHeight + 2 * GlassMenuMetrics.textPad.roundToPx())
                } + (GlassMenuMetrics.inset * 2 + GlassMenuMetrics.screenMargin).roundToPx()
            }
        }
        var sideHasSpace by remember { mutableStateOf(true) }
        val measureSpace = Modifier.onGloballyPositioned { coordinates ->
            val top = coordinates.positionInWindow().y - viewportTop()
            val above = top + coordinates.size.height
            val below = with(density) { availableHeight.toPx() } - top
            sideHasSpace = maxOf(above, below) >= menuHeight
        }
        FlowRow(
            Modifier.fillMaxWidth().testTag("shelf_summary"),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val total = if (count == 1) "1 HQ" else "$count HQs"
            val criteria = when (activeFilters) {
                0 -> ""
                1 -> " · 1 filtro"
                else -> " · $activeFilters filtros"
            }
            Text(total + criteria, color = theme.textSecondary, fontSize = 13.sp,
                modifier = Modifier.align(Alignment.CenterVertically).padding(end = 6.dp))
            if (availableHeight >= 220.dp && canFitSortTrigger && sideHasSpace) {
                AppleMenuPicker(options, current.value, onSort, Modifier.testTag("shelf_sort").then(measureSpace))
            } else {
                Row(
                    Modifier.heightIn(min = 48.dp).testTag("shelf_sort").then(measureSpace).focusRequester(trigger).combinedClickable(
                        role = Role.Button,
                        onLongClickLabel = "Mostrar opções de ordem",
                        onLongClick = { choicesOpen = true },
                        onClick = { choicesOpen = true }
                    ).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(current.label, color = theme.textPrimary, modifier = Modifier.weight(1f, fill = false))
                    Icon(Icons.Default.UnfoldMore, null, Modifier.size(18.dp), tint = theme.textSecondary)
                }
            }
        }
    }
}

@Composable
internal fun LibraryFiltersSheet(
    genre: String,
    onGenre: (String) -> Unit,
    layout: String,
    onLayout: (String) -> Unit,
    activeFilters: Int,
    onClear: () -> Unit,
    onClose: () -> Unit
) {
    val theme = LocalIOS27Theme.current
    CurationSheet("Filtros e visualização", onClose, compact = true, editorialHeader = true) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp).testTag("shelf_filters_sheet"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Editora e formato", color = theme.textPrimary, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
            Column(Modifier.selectableGroup()) {
                val choices = remember(genre) {
                    if (genre in CuratedCatalog.shelfGenres) CuratedCatalog.shelfGenres else CuratedCatalog.shelfGenres + genre
                }
                choices.forEach { option ->
                    SectionChoiceRow(if (option == "Todos") "Todas as editoras e formatos" else option, genre == option) { onGenre(option) }
                }
            }
            Text("Visualização", color = theme.textPrimary, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
            ShelfLayoutPicker(layout, onLayout)
            if (activeFilters > 0) TextButton(onClick = onClear) { Text("Limpar filtros") }
        }
    }
}

@Composable
internal fun SectionChoiceRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    val theme = LocalIOS27Theme.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(20.dp)) {
            if (selected) Icon(Icons.Default.Check, null, tint = theme.accent)
        }
        Text(label, color = theme.textPrimary)
    }
}
