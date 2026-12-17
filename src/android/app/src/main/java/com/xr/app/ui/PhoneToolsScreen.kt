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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import com.xr.app.data.PhoneTools
import com.xr.app.data.SettingsStore
import com.xr.app.data.PermissionGuard

/** 手机操控面板：每张卡片真实调用一个设备能力，并用 Toast + 状态文字反馈。 */
@Composable
fun PhoneToolsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val tools = remember { PhoneTools(context) }
    val guard = remember { PermissionGuard(SettingsStore.get(context)) }

    var status by remember { mutableStateOf("工具已就绪，点按卡片执行") }
    var flashlightOn by remember { mutableStateOf(false) }
    var dndOn by remember { mutableStateOf(false) }
    var copyText by remember { mutableStateOf("XR 手机操控测试文本") }
    var clipboard by remember { mutableStateOf("（尚未读取）") }
    var appName by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        onDispose { tools.shutdown() }
    }

    fun feedback(message: String) {
        status = message
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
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
                    text = "手机操控",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp)
        ) {
            item {
                // 真实控制：打开任意 App
                ToolCard(
                    icon = Icons.Filled.Build,
                    title = "打开应用",
                    subtitle = "输入名字拉起对应 App（微信/QQ/浏览器…）",
                    onClick = {
                        if (appName.isBlank()) {
                            feedback("先在下方输入应用名")
                        } else {
                            val ok = tools.openApp(appName.trim())
                            feedback(if (ok) "已打开 ${appName.trim()}" else "没找到「${appName.trim()}」，请确认已安装")
                        }
                    }
                )
                Spacer(Modifier.height(8.dp))
                TextField(
                    value = appName, onValueChange = { appName = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("应用名，如：微信") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    )
                )
                Spacer(Modifier.height(14.dp))
            }

            item {
                ToolCard(
                    icon = Icons.Filled.Build,
                    title = "手电筒开关",
                    subtitle = if (flashlightOn) "当前：已开启（点击关闭）" else "当前：已关闭（点击打开）",
                    onClick = {
                        if (!guard.allow("手电筒")) {
                            feedback("手电筒被工具权限禁止：请到设置里调整「工具权限」")
                        } else {
                            val target = !flashlightOn
                            val ok = tools.toggleFlashlight(target)
                            if (ok) flashlightOn = target
                            feedback(
                                if (ok) "手电筒已${if (target) "打开" else "关闭"}"
                                else "手电筒切换失败：无相机或不支持闪光灯"
                            )
                        }
                    }
                )
                Spacer(Modifier.height(12.dp))
            }

            item {
                ToolCard(
                    icon = Icons.Filled.Info,
                    title = "振动一下",
                    subtitle = "让设备振动 300 毫秒",
                    onClick = {
                        if (!guard.allow("振动")) {
                            feedback("振动被工具权限禁止：请到设置里调整「工具权限」")
                        } else {
                            tools.vibrate(300L)
                            feedback("已振动 300ms")
                        }
                    }
                )
                Spacer(Modifier.height(12.dp))
            }

            item {
                ToolCard(
                    icon = Icons.Filled.Info,
                    title = "复制文本到剪贴板",
                    subtitle = if (copyText.isBlank()) "当前文本为空，将复制空文本" else "内容：${copyText.take(24)}",
                    onClick = {
                        tools.copy(copyText)
                        feedback("已复制到剪贴板")
                    }
                )
                Spacer(Modifier.height(12.dp))
            }

            item {
                ToolCard(
                    icon = Icons.Filled.List,
                    title = "读取剪贴板",
                    subtitle = clipboard,
                    onClick = {
                        if (!guard.allow("剪贴板读取")) {
                            feedback("工具权限不足：请到设置里调整「工具权限」")
                        } else {
                            val value = tools.readClipboard()
                            clipboard = if (value.isNullOrEmpty()) "（剪贴板为空）" else value
                            feedback("已读取剪贴板")
                        }
                    }
                )
                Spacer(Modifier.height(12.dp))
            }

            item {
                ToolCard(
                    icon = Icons.Filled.Lock,
                    title = "勿扰模式",
                    subtitle = if (dndOn) "当前：开启（点击关闭）" else "当前：关闭（点击开启）",
                    onClick = {
                        if (!guard.allow("勿扰模式")) {
                            feedback("工具权限不足：请到设置里调整「工具权限」")
                        } else {
                            val target = !dndOn
                            val ok = tools.setDnd(target)
                            if (ok) dndOn = target
                            feedback(
                                if (ok) "勿扰已${if (target) "开启" else "关闭"}"
                                else "勿扰切换失败：需要通知使用权"
                            )
                        }
                    }
                )
                Spacer(Modifier.height(12.dp))
            }

            item {
                ToolCard(
                    icon = Icons.Filled.Settings,
                    title = "打开系统设置",
                    subtitle = "跳转到 Android 系统设置页",
                    onClick = {
                        tools.openSettings()
                        feedback("正在打开系统设置")
                    }
                )
                Spacer(Modifier.height(12.dp))
            }

            item {
                ToolCard(
                    icon = Icons.Filled.Info,
                    title = "TTS 朗读测试",
                    subtitle = if (tools.ttsAvailable()) "语音引擎：就绪" else "语音引擎：未就绪（点击将初始化）",
                    onClick = {
                        val ready = tools.ttsAvailable()
                        tools.speak("XR 手机操控朗读测试")
                        feedback(if (ready) "正在朗读测试文本" else "正在初始化语音引擎并朗读")
                    }
                )
                Spacer(Modifier.height(12.dp))
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            text = "状态：$status",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        androidx.compose.material3.OutlinedTextField(
                            value = copyText,
                            onValueChange = { copyText = it },
                            label = { Text("要复制的文本") },
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                            shape = RoundedCornerShape(16.dp)
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun ToolCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        tonalElevation = 2.dp
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(42.dp).background(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    RoundedCornerShape(12.dp)
                ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
