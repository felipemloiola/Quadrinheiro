package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LiquidMorphingIconButton(Icons.Default.Close, "Fechar", onClose,
            Modifier.testTag(closeTag), size = 40.dp, iconTint = theme.textSecondary, iconSize = 21.dp)
        Text(title, Modifier.weight(1f).padding(horizontal = 8.dp).semantics {
            customActions = listOf(CustomAccessibilityAction(expandLabel) { onToggleExpand(); true })
        }, color = theme.textPrimary, fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        LiquidMorphingIconButton(LucideIcons.ShareIos, "Compartilhar", onShare,
            Modifier.testTag(shareTag), size = 40.dp, iconTint = theme.accent, iconSize = 21.dp)
        onSave?.let { save ->
            LiquidMorphingIconButton(Icons.Default.Check, "Salvar", save,
                Modifier.testTag("modal_header_save_button"), size = 40.dp, iconTint = theme.accent, iconSize = 23.dp)
        }
    }
}
