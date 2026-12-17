package com.xr.app.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xr.app.data.ModelFetcher
import com.xr.app.data.SettingsStore
import kotlinx.coroutines.launch
import org.json.JSONArray

private val ModelOrange = Color(0xFFE48744)
private val ModelGreen = Color(0xFF5CB85C)
private val ModelBlue = Color(0xFF4A90D9)
private enum class EditTarget { NONE, CUSTOM_MODEL, BASE_URL, API_KEY }

/** 模型配置：连接设置 + 真实拉取模型列表 + 搜索 + 选择当前模型。 */
@Composable
fun ModelConfigScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { SettingsStore.get(context) }
    val scope = rememberCoroutineScope()
    val fetcher = remember { ModelFetcher() }

    var rev by remember { mutableStateOf(0) }
    val baseUrl = remember(rev) { store.baseUrl }
    val apiKey = remember(rev) { store.apiKey }
    val customModel = remember(rev) { store.customModel }

    var editing by remember { mutableStateOf(EditTarget.NONE) }
    var draft by remember { mutableStateOf("") }
    var models by remember { mutableStateOf(parseModels(store.modelListCache)) }
    var fetching by remember { mutableStateOf(false) }
    var connectionStatus by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    fun saved() { rev++; editing = EditTarget.NONE; Toast.makeText(context, "已保存", Toast.LENGTH_SHORT).show() }
    fun saveText() {
        when (editing) {
            EditTarget.CUSTOM_MODEL -> store.customModel = draft
            EditTarget.BASE_URL -> store.baseUrl = draft
            EditTarget.API_KEY -> store.apiKey = draft
            else -> return
        }
        saved()
    }

    fun testConnection() {
        fetching = true; connectionStatus = "正在连接…"
        scope.launch {
            val r = fetcher.fetch(store.baseUrl, store.apiKey)
            fetching = false
            if (r.ok) {
                models = r.models
                store.modelListCache = JSONArray(r.models).toString()
                connectionStatus = "连接正常 · 列出 ${r.models.size} 个模型"
                Toast.makeText(context, "找到 ${r.models.size} 个模型", Toast.LENGTH_SHORT).show()
            } else {
                connectionStatus = "连接失败：${r.error}"
                Toast.makeText(context, connectionStatus, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val filtered = if (search.isBlank()) models else models.filter { it.contains(search, ignoreCase = true) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
                Text("模型", fontSize = 20.sp, fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface)
            }
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            // 顶部状态卡
            StatusHeader(
                modelCount = models.size,
                currentModel = customModel.ifEmpty { "未选择" },
                connected = models.isNotEmpty()
            )

            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
                item {
                    SectionTitle("连接")
                    CardBox {
                        ConfigRow(Icons.Filled.Link, "模型标识", customModel.ifEmpty { "未设置" }) {
                            draft = customModel; editing = EditTarget.CUSTOM_MODEL
                        }
                        if (editing == EditTarget.CUSTOM_MODEL) InlineEditor(draft, false, { draft = it }) { saveText() }
                        ConfigRow(Icons.Filled.Settings, "接口地址", baseUrl) {
                            draft = baseUrl; editing = EditTarget.BASE_URL
                        }
                        if (editing == EditTarget.BASE_URL) InlineEditor(draft, false, { draft = it }) { saveText() }
                        ConfigRow(Icons.Filled.Email, "API Key", if (apiKey.isEmpty()) "未设置" else "••••••••") {
                            draft = apiKey; editing = EditTarget.API_KEY
                        }
                        if (editing == EditTarget.API_KEY) InlineEditor(draft, true, { draft = it }) { saveText() }
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth().clickable { testConnection() }.padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            if (fetching) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            else Icon(Icons.Filled.Mic, contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text("测试连接", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
                                Text(connectionStatus.ifEmpty { "点击从接口拉取模型列表" },
                                    fontSize = 12.sp, color = if (connectionStatus.startsWith("连接正常")) ModelGreen
                                    else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(18.dp))
                    SectionTitle("模型 · ${models.size}")
                    CardBox {
                        OutlinedTextField(
                            value = search, onValueChange = { search = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("搜索模型") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            singleLine = true, shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("共 ${filtered.size} 个", fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            if (models.isNotEmpty()) {
                                Text("获取模型", fontSize = 12.sp, color = ModelBlue,
                                    modifier = Modifier.clickable { testConnection() })
                            }
                        }
                    }
                }

                items(filtered) { model ->
                    ModelRow(
                        model = model,
                        selected = model == customModel,
                        onClick = {
                            store.customModel = model
                            rev++
                            Toast.makeText(context, "已选择：$model", Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

private fun parseModels(json: String): List<String> = try {
    val arr = JSONArray(json)
    (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
} catch (_: Exception) { emptyList() }

@Composable
private fun StatusHeader(modelCount: Int, currentModel: String, connected: Boolean) {
    Row(Modifier.fillMaxWidth().background(ModelOrange.copy(alpha = 0.10f)).padding(20.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(56.dp).background(ModelOrange.copy(alpha = 0.2f), CircleShape),
            contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Build, contentDescription = null, tint = ModelOrange, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("模型", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).background(if (connected) ModelGreen else Color.Gray, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text("${if (connected) "可用" else "未连接"} · $currentModel",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$modelCount", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ModelOrange)
            Text("模型", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(16.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("OpenAI", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = ModelOrange)
            Text("协议", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = ModelOrange,
        modifier = Modifier.padding(vertical = 12.dp))
}

@Composable
private fun CardBox(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), RoundedCornerShape(16.dp)
    ).padding(14.dp), content = content)
}

@Composable
private fun ConfigRow(icon: ImageVector, label: String, value: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
            Text(value, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Filled.Settings, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun InlineEditor(value: String, isPassword: Boolean, onValueChange: (String) -> Unit, onSave: () -> Unit) {
    Column(Modifier.padding(vertical = 6.dp)) {
        OutlinedTextField(
            value = value, onValueChange = onValueChange, modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp), singleLine = true,
            visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None
        )
        Spacer(Modifier.height(8.dp))
        Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) { Text("保存") }
    }
}

@Composable
private fun ModelRow(model: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Build, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(model, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (selected) Icon(Icons.Filled.Check, contentDescription = "当前模型", tint = ModelOrange,
            modifier = Modifier.size(20.dp))
    }
}
