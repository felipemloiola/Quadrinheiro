package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CatalogPagePolicy
import com.example.ui.theme.LocalAppleMaterials

@Composable
internal fun CatalogEditionMetadata(
    entryId: String,
    synopsis: String,
    pages: String,
    metadataLoading: Boolean,
    pageEditorOpen: Boolean,
    pagesError: Boolean,
    onOpenPageEditor: () -> Unit,
    onChangePages: (String) -> Unit,
    translationLoading: Boolean = false,
    translationFailed: Boolean = false,
    onRetryTranslation: (() -> Unit)? = null
) {
    val s = LocalAppleMaterials.current.scheme
    var expanded by remember(entryId) { mutableStateOf(false) }
    var overflowing by remember(synopsis) { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (synopsis.isBlank() && metadataLoading) {
            Text(
                text = "Buscando dados da edição…",
                color = s.textSecondary,
                fontSize = 13.sp
            )
        }
        if (synopsis.isNotBlank()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Sinopse",
                        color = s.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    if (translationLoading) {
                        Text(
                            text = "Traduzindo…",
                            color = s.textTertiary,
                            fontSize = 11.5.sp
                        )
                    }
                }
                Text(
                    text = synopsis,
                    color = s.textSecondary,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    maxLines = if (expanded) Int.MAX_VALUE else 4,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { if (!expanded) overflowing = it.hasVisualOverflow },
                    modifier = Modifier.testTag("edition_synopsis")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (overflowing || expanded) {
                        AppleTextAction(
                            label = if (expanded) "Menos" else "Mais",
                            onClick = { expanded = !expanded },
                            color = s.accentColor,
                            fontSize = 13.sp,
                            contentPadding = PaddingValues(horizontal = 0.dp)
                        )
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                    if (translationFailed && onRetryTranslation != null) {
                        AppleTextAction(
                            label = "Traduzir sinopse",
                            onClick = onRetryTranslation,
                            color = s.accentColor,
                            fontSize = 12.5.sp,
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.testTag("retry_synopsis_translation")
                        )
                    }
                }
            }
        }
    }
}

