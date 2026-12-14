package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalIOS27Theme

/** Equal touch targets and one baseline; content scrolls in a separate clipped region. */
@Composable
internal fun SheetToolbar(
    title: String,
    closeTag: String,
    shareTag: String,
    onClose: () -> Unit,
    onShare: () -> Unit,
    onSave: (() -> Unit)? = null,
    expandLabel: String,
    onToggleExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalIOS27Theme.current
    val density = LocalDensity.current
    val measure = rememberTextMeasurer(cacheSize = 2)
    val style = androidx.compose.material3.LocalTextStyle.current.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    val titleWidth = with(density) { measure.measure(title, style, softWrap = false).size.width.toDp() }
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        val trailingWidth = if (onSave == null) 48.dp else 96.dp
        // Reserve equal margins so adding Save never shifts the heading to the left.
        val stackTitle = maxWidth - trailingWidth * 2 < titleWidth + 8.dp
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().heightIn(min = 54.dp), contentAlignment = Alignment.Center) {
                LiquidMorphingIconButton(Icons.Default.Close, "Fechar", onClose,
                    Modifier.align(Alignment.CenterStart).testTag(closeTag),
                    size = 40.dp, iconTint = theme.textPrimary, iconSize = 21.dp)
                if (!stackTitle) {
                    SheetHeading(title, expandLabel, onToggleExpand, Modifier.padding(horizontal = trailingWidth))
                }
                LiquidGlassEffectContainer(Modifier.align(Alignment.CenterEnd), spacing = 0.dp) {
                    LiquidMorphingIconButton(LucideIcons.ShareIos, "Compartilhar", onShare,
                        Modifier.testTag(shareTag), size = 40.dp, slotIndex = 0,
                        iconTint = theme.textPrimary, iconSize = 21.dp)
                    onSave?.let { save ->
                        LiquidMorphingIconButton(Icons.Default.Check, "Salvar", save,
                            Modifier.testTag("modal_header_save_button"), size = 40.dp, slotIndex = 1,
                            iconTint = theme.accent, iconSize = 23.dp)
                    }
                }
            }
            if (stackTitle) {
                SheetHeading(title, expandLabel, onToggleExpand, Modifier.padding(bottom = 8.dp))
            }
        }
    }
}

@Composable
private fun SheetHeading(title: String, expandLabel: String, onToggleExpand: () -> Unit, modifier: Modifier) {
    Text(
        title,
        modifier.padding(horizontal = 4.dp).semantics {
            heading()
            customActions = listOf(CustomAccessibilityAction(expandLabel) { onToggleExpand(); true })
        },
        color = LocalIOS27Theme.current.textPrimary, fontSize = 17.sp,
        fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
        softWrap = true
    )
}
