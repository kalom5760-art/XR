package com.xr.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xr.app.ui.theme.XRTheme

private val Orange = Color(0xFFE48744)

/** 通用设置详情页：single = 单选；text = 文本编辑；info = 只读信息。 */
@Composable
fun SettingDetailScreen(
    title: String,
    mode: String,
    current: String,
    options: List<String> = emptyList(),
    isPassword: Boolean = false,
    infoLines: List<String> = emptyList(),
    onBack: () -> Unit,
    onPick: (String) -> Unit = {},
    onSave: (String) -> Unit = {}
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            Row(
                Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
                Text(title, fontSize = 20.sp, fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface)
            }
        }
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState())
        ) {
            when (mode) {
                "single" -> SingleChoice(current, options, onPick)
                "text" -> TextEditor(current, isPassword, onSave)
                "info" -> InfoView(infoLines)
            }
        }
    }
}

@Composable
private fun SingleChoice(current: String, options: List<String>, onPick: (String) -> Unit) {
    options.forEach { opt ->
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { onPick(opt) }
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(opt, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f))
            if (opt == current) {
                Box(
                    Modifier.size(24.dp).background(Orange, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White,
                        modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun TextEditor(current: String, isPassword: Boolean, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(current) }
    Column(Modifier.padding(16.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth().height(140.dp),
            label = { Text(if (isPassword) "API Key（仅存本机）" else "内容") },
            shape = RoundedCornerShape(16.dp),
            singleLine = isPassword,
            maxLines = if (isPassword) 1 else 6
        )
        Spacer(Modifier.height(16.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .background(Orange, RoundedCornerShape(24.dp))
                .clickable { onSave(text) }
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("保存", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun InfoView(lines: List<String>) {
    Column(Modifier.padding(20.dp)) {
        lines.forEach { line ->
            Text(line, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 24.sp)
            Spacer(Modifier.height(12.dp))
        }
    }
}
