package com.xr.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.xr.app.data.ToolPlan

@Composable
fun MessageBubble(
    role: String,
    text: String,
    isError: Boolean,
    thinking: Boolean,
    fontSize: TextUnit,
    steps: List<ToolPlan.Step> = emptyList(),
    stepsRunning: Boolean = false,
    answer: String = ""
) {
    val isUser = role.equals("user", ignoreCase = true)
    val showErrorStyle = isError && !thinking

    // 工具步骤气泡
    if (steps.isNotEmpty()) {
        StepsBubble(steps = steps, running = stepsRunning, answer = answer, fontSize = fontSize)
        // 步骤气泡下方显示最终回答
        if (!stepsRunning && answer.isNotBlank()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                Box(
                    Modifier.widthIn(max = 320.dp).wrapContentWidth()
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            RoundedCornerShape(18.dp)
                        ).padding(12.dp)
                ) {
                    Text(text = answer, fontSize = fontSize, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        return
    }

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
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        Box(
            Modifier.widthIn(max = 320.dp).wrapContentWidth()
                .background(bubbleColor, RoundedCornerShape(18.dp)).padding(12.dp)
        ) {
            Text(displayedText, color = textColor, fontSize = displayedFontSize)
        }
    }
}

/** 执行步骤气泡：运行中逐步列出；完成后压缩成一行可展开。 */
@Composable
private fun StepsBubble(
    steps: List<ToolPlan.Step>,
    running: Boolean,
    answer: String,
    fontSize: TextUnit
) {
    var expanded by remember { mutableStateOf(false) }
    val done = steps.count { it.ok }
    val total = steps.size
    val last = steps.lastOrNull()

    Column(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalAlignment = Alignment.Start
    ) {
        if (running) {
            // 执行中：逐步列出每个步骤 + 耗时
            steps.forEach { s ->
                StepRow(step = s, fontSize = fontSize)
            }
            if (steps.isEmpty()) {
                Text("思考中…", fontSize = fontSize,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 4.dp))
            }
        } else {
            // 完成：压缩成一行，可展开
            Box(
                Modifier
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        RoundedCornerShape(18.dp)
                    )
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = Color(0xFF5CB85C),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.padding(horizontal = 4.dp))
                    Text(
                        text = last?.name ?: "执行完成",
                        fontSize = fontSize * 0.9f,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "$done/$total",
                        fontSize = fontSize * 0.85f,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Icon(
                        if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = if (expanded) "收起" else "展开",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column(Modifier.padding(start = 8.dp, top = 6.dp)) {
                    steps.forEach { StepRow(step = it, fontSize = fontSize) }
                }
            }
        }
    }
}

@Composable
private fun StepRow(step: ToolPlan.Step, fontSize: TextUnit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(8.dp).background(
                if (step.ok) Color(0xFF5CB85C) else Color(0xFFD32F2F),
                RoundedCornerShape(4.dp)
            )
        )
        Spacer(Modifier.padding(horizontal = 6.dp))
        Text(
            text = step.name,
            fontSize = fontSize * 0.9f,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "${step.elapsedMs / 1000.0}s".let {
                if (it.endsWith(".0s")) "${step.elapsedMs / 1000}s" else it
            },
            fontSize = fontSize * 0.8f,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
