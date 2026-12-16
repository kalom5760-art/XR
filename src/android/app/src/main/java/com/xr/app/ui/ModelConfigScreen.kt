package com.xr.app.ui

import android.widget.Toast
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xr.app.data.SettingsStore

private val ModelConfigOrange = Color(0xFFE48744)

private enum class EditTarget {
    NONE, CUSTOM_MODEL, BASE_URL, API_KEY
}

/** 模型配置：模型标识、接口地址、API 密钥三项。 */
@Composable
fun ModelConfigScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { SettingsStore.get(context) }

    // rev 递增触发重新读取 store，本地状态与持久化保持一致
    var rev by remember { mutableStateOf(0) }
    val baseUrl = remember(rev) { store.baseUrl }
    val apiKey = remember(rev) { store.apiKey }
    val customModel = remember(rev) { store.customModel }

    var editing by remember { mutableStateOf(EditTarget.NONE) }
    var draft by remember { mutableStateOf("") }

    fun saved() {
        rev++
        editing = EditTarget.NONE
        Toast.makeText(context, "已保存", Toast.LENGTH_SHORT).show()
    }

    fun saveText() {
        when (editing) {
            EditTarget.CUSTOM_MODEL -> store.customModel = draft
            EditTarget.BASE_URL -> store.baseUrl = draft
            EditTarget.API_KEY -> store.apiKey = draft
            else -> return
        }
        saved()
    }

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
                Text(
                    "模型", fontSize = 20.sp, fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState())
        ) {
            SectionHeader(Icons.Filled.Build, "模型")

            ConfigRow(Icons.Filled.Settings, "模型标识", customModel.ifEmpty { "暂无模型" }) {
                draft = customModel; editing = EditTarget.CUSTOM_MODEL
            }
            if (editing == EditTarget.CUSTOM_MODEL) {
                InlineTextEditor(draft, false, false, { draft = it }) { saveText() }
            }

            ConfigRow(Icons.Filled.LocationOn, "接口地址", baseUrl) {
                draft = baseUrl; editing = EditTarget.BASE_URL
            }
            if (editing == EditTarget.BASE_URL) {
                InlineTextEditor(draft, false, false, { draft = it }) { saveText() }
            }

            ConfigRow(Icons.Filled.Email, "API 密钥", if (apiKey.isEmpty()) "未设置" else "••••••••") {
                draft = apiKey; editing = EditTarget.API_KEY
            }
            if (editing == EditTarget.API_KEY) {
                InlineTextEditor(draft, true, false, { draft = it }) { saveText() }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SectionHeader(icon: ImageVector, title: String) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = ModelConfigOrange, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = ModelConfigOrange)
    }
}

@Composable
private fun ConfigRow(icon: ImageVector, label: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
            if (value.isNotEmpty()) {
                Text(value, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(Icons.Filled.Settings, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun InlineTextEditor(
    value: String,
    isPassword: Boolean,
    multiline: Boolean,
    onValueChange: (String) -> Unit,
    onSave: () -> Unit
) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            label = {
                Text(when {
                    isPassword -> "API 密钥（仅存本机）"
                    multiline -> "系统提示词"
                    else -> "内容"
                })
            },
            shape = RoundedCornerShape(14.dp),
            visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
            singleLine = !multiline,
            maxLines = if (multiline) 6 else 1
        )
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier.fillMaxWidth().background(ModelConfigOrange, RoundedCornerShape(24.dp))
                .clickable(onClick = onSave).padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("保存", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
    }
}
