package com.xr.app.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xr.app.data.SettingsStore
import com.xr.app.data.WebSearch
import kotlinx.coroutines.launch

/** 联网搜索：配置 Tavily API Key 并验证真实搜索。 */
@Composable
fun SearchTestScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { SettingsStore.get(context) }
    var key by remember { mutableStateOf(store.searchApiKey) }
    var query by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("配置 API Key 后输入关键词搜索") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val web = remember { WebSearch(store) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
                Text("联网搜索", fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).padding(16.dp).verticalScroll(rememberScrollState())
        ) {
            Text("Tavily API Key（免费额度每月 1000 次，tavily.com 申请）", fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = key, onValueChange = { key = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("API Key") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                shape = RoundedCornerShape(16.dp)
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = {
                store.searchApiKey = key.trim()
                Toast.makeText(context, "API Key 已保存", Toast.LENGTH_SHORT).show()
            }, modifier = Modifier.fillMaxWidth()) {
                Text("保存 Key")
            }
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("搜索关键词") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = {
                if (query.isBlank()) return@Button
                busy = true; result = "搜索中…"
                scope.launch {
                    val r = web.search(query.trim())
                    result = if (r.ok) {
                        buildString {
                            if (r.answer.isNotBlank()) append("摘要：${r.answer}\n\n")
                            r.items.forEachIndexed { i, it ->
                                append("${i + 1}. ${it.title}\n${it.url}\n${it.content.take(200)}\n\n")
                            }
                        }
                    } else "搜索失败：${r.error ?: "无结果"}"
                    busy = false
                }
            }, enabled = !busy && query.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.padding(horizontal = 6.dp))
                Text(if (busy) "搜索中…" else "搜索")
            }
            Spacer(Modifier.height(20.dp))
            Text(result, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 22.sp)
        }
    }
}
