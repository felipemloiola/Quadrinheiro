package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Compact prompts use the standard Apple Liquid Glass dialog surface and actions. */
@Composable
internal fun CurationPrompt(
    title: String,
    onDismiss: () -> Unit,
    confirmLabel: String,
    onConfirm: () -> Unit,
    cancelLabel: String = "Cancelar",
    onCancel: () -> Unit = {},
    confirmEnabled: Boolean = true,
    alternativeLabel: String? = null,
    onAlternative: () -> Unit = {},
    confirmDestructive: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val stacked = alternativeLabel != null || confirmLabel.length > 14 || cancelLabel.length > 14
    LiquidGlassDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        confirmButton = {
            if (stacked) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidGlassDialogAction(
                        label = confirmLabel,
                        onClick = {
                            onDismiss()
                            onConfirm()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        prominent = !confirmDestructive,
                        destructive = confirmDestructive,
                        enabled = confirmEnabled
                    )
                    alternativeLabel?.let { alt ->
                        LiquidGlassDialogAction(
                            label = alt,
                            onClick = {
                                onDismiss()
                                onAlternative()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    LiquidGlassDialogAction(
                        label = cancelLabel,
                        onClick = {
                            onDismiss()
                            onCancel()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                LiquidGlassDialogAction(
                    label = confirmLabel,
                    onClick = {
                        onDismiss()
                        onConfirm()
                    },
                    prominent = !confirmDestructive,
                    destructive = confirmDestructive,
                    enabled = confirmEnabled
                )
            }
        },
        dismissButton = if (stacked) null else {
            {
                LiquidGlassDialogAction(
                    label = cancelLabel,
                    onClick = {
                        onDismiss()
                        onCancel()
                    }
                )
            }
        },
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content
            )
        }
    )
}
