package com.xr.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun MessageBubble(
    role: String,
    text: String,
    isError: Boolean,
    thinking: Boolean,
    fontSize: androidx.compose.ui.unit.TextUnit
) {
    val isUser = role.equals("user", ignoreCase = true)
    val showErrorStyle = isError && !thinking

    val displayedText = when {
        thinking -> "思考中…"
        text.isBlank() -> "…"
        else -> text
    }

    val bubbleColor = when {
        showErrorStyle -> Color(0xFFD32F2F).copy(alpha = 0.06f)
        isUser -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    }

    val textColor = when {
        thinking -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
        showErrorStyle -> Color(0xFFC62828)
        else -> MaterialTheme.colorScheme.onSurface
    }

    val displayedFontSize = if (showErrorStyle) fontSize * 0.9f else fontSize

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .wrapContentWidth()
                .background(bubbleColor, RoundedCornerShape(18.dp))
                .padding(12.dp)
        ) {
            Text(
                text = displayedText,
                color = textColor,
                fontSize = displayedFontSize
            )
        }
    }
}
