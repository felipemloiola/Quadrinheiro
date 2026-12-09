package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalIOS27Theme

@Composable
fun AppleTextEditor(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    minLines: Int = 4,
    maxLines: Int = 8,
    label: String? = null,
    fieldModifier: Modifier = Modifier
) {
    val theme = LocalIOS27Theme.current
    val contentAlpha = if (enabled) 1f else 0.55f
    Column(
        modifier = modifier
            .fillMaxWidth()
            .inputWellSurface(RoundedCornerShape(14.dp))
            .then(if (label != null) Modifier.semantics(mergeDescendants = true) {} else Modifier)
            .padding(14.dp)
    ) {
        if (label != null) {
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = theme.textSecondary.copy(alpha = contentAlpha)
            )
            Spacer(modifier = Modifier.height(4.dp))
        }
        BasicTextField(
            value = value,
            onValueChange = onChange,
            enabled = enabled,
            modifier = fieldModifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = theme.textPrimary.copy(alpha = contentAlpha),
                lineHeight = 23.sp
            ),
            minLines = minLines,
            maxLines = maxLines,
            cursorBrush = SolidColor(theme.accent),
            decorationBox = { field ->
                Box {
                    if (value.isBlank()) {
                        Text(
                            text = placeholder,
                            color = theme.textSecondary.copy(alpha = contentAlpha),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                    field()
                }
            }
        )
    }
}
