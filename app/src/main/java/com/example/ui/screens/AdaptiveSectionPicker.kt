package com.example.ui.screens

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.AppleMenuPicker
import com.example.ui.components.SegmentOption
import com.example.ui.components.LiquidGlassSegmentedControl
import com.example.ui.components.SegmentedControlGeometry
import com.example.ui.components.rememberCurrentBackdrop

@Composable
internal fun AdaptiveSectionPicker(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    pickerLabel: String,
    modifier: Modifier = Modifier,
    showPickerLabel: Boolean = false,
    inlineWhenNarrow: Boolean = false
) {
    val measure = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium)
    val minimumWidth = remember(labels, measure, density) {
        val widths = labels.map { measure.measure(it, style, softWrap = false, maxLines = 1).size.width }
        val geometry = SegmentedControlGeometry
        val padding = (geometry.OPTICAL_HORIZONTAL_SPACE_DP + geometry.TRACK_INSET_DP).dp * 2
        maxOf(48.dp, with(density) { widths.max().toDp() } + 14.dp) * labels.size + padding
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        if (minimumWidth <= maxWidth) {
            LiquidGlassSegmentedControl(labels, selected, onSelect, rememberCurrentBackdrop(), labelSize = style.fontSize)
        } else if (inlineWhenNarrow) {
            // A sheet with its own scroll container needs no nested popup or second gesture axis.
            Column(Modifier.fillMaxWidth().selectableGroup()) {
                labels.forEachIndexed { index, label ->
                    SectionChoiceRow(label, selected == index) { if (selected != index) onSelect(index) }
                }
            }
        } else {
            AppleMenuPicker(
                options = remember(labels) { labels.mapIndexed { i, name -> SegmentOption(i, name) } },
                value = selected,
                onChange = { if (it != selected) onSelect(it) },
                sectionLabel = pickerLabel,
                showSectionLabel = showPickerLabel
            )
        }
    }
}
