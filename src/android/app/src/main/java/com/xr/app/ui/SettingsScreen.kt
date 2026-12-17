package com.xr.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xr.app.data.SettingsStore
import com.xr.app.ui.theme.XRTheme

private enum class Trailing { Arrow, Switch, None }
private enum class Action { None, Single, Text, Info, SwitchToggle, SystemPermission, Notification, TestNotification, ResetMemory, About, PhoneTools, Skills, SearchSettings, Media, Triggers, Sandbox, ModelConfig, Engine, Toolchain, Diagnostics, HelpCommunity, Privacy, ScreenControl }

private data class SettingItem(
    val key: String,
    val title: String,
    val icon: ImageVector,
    val iconTint: Color,
    val trailing: Trailing = Trailing.Arrow,
    val action: Action = Action.None,
    val options: List<String> = emptyList(),
    val isPassword: Boolean = false,
    val infoLines: List<String> = emptyList(),
    val phIcon: Int? = null  // Phosphor 矢量图 drawable id；有值时优先用它
)

private data class SettingGroup(val title: String, val items: List<SettingItem>)

private data class Detail(
    val key: String,
    val title: String, val mode: String, val current: String,
    val options: List<String>, val isPassword: Boolean, val infoLines: List<String>
)

private val Orange = Color(0xFFE48744)
private val Teal = Color(0xFF65AAA6)
private val Blue = Color(0xFF5B8DEF)
private val Purple = Color(0xFF9B7EDE)
private val Green = Color(0xFF5CB85C)
private val Pink = Color(0xFFE07A9B)
private val Amber = Color(0xFFE0A83C)
private val Gray = Color(0xFF8A94A6)

private fun Context.deviceInfo(): DeviceInfo {
    val tools = com.xr.app.data.DeviceTools(this)
    val net = if (tools.isNetworkAvailable()) "已连接" else "未连接"
    val dnd = if (tools.isDndEnabled()) "开启" else "关闭"
    val skillsDir = java.io.File(filesDir, "skills")
    val skillCount = skillsDir.listFiles { f -> f.isDirectory }?.size ?: 0
    return DeviceInfo(net, dnd, skillCount)
}

private data class DeviceInfo(val network: String, val dnd: String, val skillCount: Int)

private fun buildGroups(context: android.content.Context): List<SettingGroup> {
    val dev = context.deviceInfo()
    return listOf(
    SettingGroup("AI", listOf(
        SettingItem("model", "模型", Icons.Filled.Build, Blue, trailing = Trailing.Arrow,
            action = Action.ModelConfig, options = emptyList()),
        SettingItem("tool_permission", "工具权限", Icons.Filled.Lock, Green, action = Action.Single,
            options = listOf("完全权限", "仅允许安全工具", "全部询问")),
        SettingItem("system_prompt", "人设与系统提示词", Icons.Filled.AccountCircle, Purple, action = Action.Text)
    )),
    SettingGroup("能力", listOf(
        SettingItem("手机操控", "手机操控", Icons.Filled.Phone, Orange, Trailing.Arrow, Action.PhoneTools,
            phIcon = PhIcons.Gear),
        SettingItem("screen_control", "屏幕控制", Icons.Filled.Build, Pink, Trailing.Arrow, Action.ScreenControl,
            phIcon = PhIcons.Sparkle),
        SettingItem("search_mode", "联网搜索", Icons.Filled.LocationOn, Blue, action = Action.Single,
            phIcon = PhIcons.Search,
            options = listOf("默认", "始终开启", "始终关闭")),
        SettingItem("search_test", "搜索测试", Icons.Filled.Search, Blue, action = Action.SearchSettings,
            phIcon = PhIcons.Funnel),
        SettingItem("image_video", "图像与视频", Icons.Filled.PlayArrow, Pink, action = Action.Media,
            phIcon = PhIcons.Image),
        SettingItem("skills", "技能 Skills", Icons.Filled.Star, Purple, action = Action.Skills,
            phIcon = PhIcons.Sparkle),
        SettingItem("triggers", "触发配置", Icons.Filled.Settings, Amber, action = Action.Triggers,
            phIcon = PhIcons.Clock),
        SettingItem("sandbox", "命令执行器", Icons.Filled.Build, Teal, action = Action.Sandbox,
            phIcon = PhIcons.Terminal),
        SettingItem("memory", "记忆管理", Icons.Filled.List, Gray, action = Action.ResetMemory,
            phIcon = PhIcons.Brain)
    )),
    SettingGroup("外观", listOf(
        SettingItem("theme", "主题", Icons.Filled.Star, Blue, action = Action.Single,
            options = listOf("跟随系统", "浅色", "深色")),
        SettingItem("font_scale", "对话字号", Icons.Filled.Edit, Orange, action = Action.Single,
            options = listOf("小", "标准", "大", "特大")),
        SettingItem("动效与过渡", "动效与过渡", Icons.Filled.Refresh, Purple, Trailing.Switch, Action.SwitchToggle)
    )),
    SettingGroup("通用", listOf(
        SettingItem("language", "语言", Icons.Filled.Email, Blue, action = Action.Single,
            options = listOf("跟随系统", "简体中文", "English")),
        SettingItem("notification", "通知", Icons.Filled.Notifications, Pink, Trailing.Switch, Action.Notification),
        SettingItem("test_notification", "发送测试通知", Icons.Filled.Notifications, Pink, action = Action.TestNotification),
        SettingItem("voice", "语音", Icons.Filled.Phone, Orange, action = Action.Single,
            options = listOf("系统", "轻量", "高质", "关闭")),
        SettingItem("performance", "性能", Icons.Filled.Star, Green, action = Action.Single,
            options = listOf("自动", "省电", "性能")),
        SettingItem("后台运行", "后台运行", Icons.Filled.Refresh, Teal, Trailing.Switch, Action.SwitchToggle),
        SettingItem("system_permission", "系统权限", Icons.Filled.Lock, Amber, action = Action.SystemPermission),
        SettingItem("privacy", "隐私与分享", Icons.Filled.Share, Gray, action = Action.Privacy)
    )),
    SettingGroup("引擎", listOf(
        SettingItem("local_engine", "本机引擎", Icons.Filled.Send, Teal, action = Action.Engine,
            options = emptyList()),
        SettingItem("toolchain", "工具链", Icons.Filled.Build, Teal, action = Action.Toolchain,
            options = emptyList())
    )),
    SettingGroup("帮助与关于", listOf(
        SettingItem("help", "使用帮助与社区", Icons.Filled.Info, Green, action = Action.HelpCommunity),
        SettingItem("diagnostics", "诊断", Icons.Filled.CheckCircle, Pink, action = Action.Diagnostics),
        SettingItem("about", "关于 XR", Icons.Filled.Info, Orange, action = Action.About)
    ))
    )
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onThemeApplied: () -> Unit = {},
    onAbout: () -> Unit = {},
    onPhoneTools: () -> Unit = {},
    onSkills: () -> Unit = {},
    onSearchTest: () -> Unit = {},
    onMedia: () -> Unit = {},
    onTriggers: () -> Unit = {},
    onSandbox: () -> Unit = {},
    onModelConfig: () -> Unit = {},
    onEngine: () -> Unit = {},
    onToolchain: () -> Unit = {},
    onDiagnostics: () -> Unit = {},
    onHelpCommunity: () -> Unit = {},
    onPrivacy: () -> Unit = {},
    onScreenControl: () -> Unit = {}
) {
    val context = LocalContext.current
    val store = remember { SettingsStore.get(context) }
    var query by remember { mutableStateOf("") }
    var rev by remember { mutableStateOf(0) }
    var detail by remember { mutableStateOf<Detail?>(null) }

    if (detail != null) {
        DetailView(
            detail = detail!!,
            onBack = { detail = null },
            onPick = { picked ->
                when (detail!!.key) {
                    "model" -> store.model = picked
                    "tool_permission" -> store.toolPermission = picked
                    "search_mode" -> store.searchMode = picked
                    "theme" -> { store.theme = picked; onThemeApplied() }
                    "font_scale" -> store.fontScale = picked
                    "language" -> {
                        store.language = picked
                        // 重建 Activity 让 Locale 生效
                        (context as? android.app.Activity)?.recreate()
                    }
                    "voice" -> store.voice = picked
                    "performance" -> store.performance = picked
                }
                detail = null; rev++
            },
            onSave = { text ->
                when (detail!!.key) {
                    "system_prompt" -> store.systemPrompt = text
                    "api_key" -> store.apiKey = text
                    "base_url" -> store.baseUrl = text
                    "custom_model" -> store.customModel = text
                    "github_token" -> store.githubToken = text
                }
                detail = null; rev++
            }
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
                Text(text = "设置", fontSize = 20.sp, fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface)
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                TextField(
                    value = query, onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    placeholder = { Text("搜索设置", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f), fontSize = 14.sp) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp)) },
                    singleLine = true, shape = RoundedCornerShape(26.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent
                    )
                )
            }
            EngineCard(onClick = onEngine)
            LazyColumn(Modifier.fillMaxSize()) {
                buildGroups(context).forEach { group ->
                    val matched = group.items.filter { it.title.contains(query, ignoreCase = true) }
                    if (matched.isNotEmpty()) {
                        item(key = "h_${group.title}") { GroupHeader(group.title) }
                        items(items = matched, key = { "${group.title}_${it.key}" }) { item ->
                            val displayValue = readValue(store, item, rev)
                            SettingRow(
                                item = item,
                                displayValue = displayValue,
                                checked = if (item.action == Action.Notification) {
                                    com.xr.app.data.AppNotifier.isEnabled(context) &&
                                        com.xr.app.data.AppNotifier.hasPostPermission(context)
                                } else if (item.trailing == Trailing.Switch) store.switchOn(item.key) else false,
                                onCheckedChange = { v ->
                                    store.setSwitch(item.key, v)
                                    if (item.action == Action.Notification) openNotificationSettings(context)
                                    rev++
                                },
                                onClick = {
                                    when (item.action) {
                                        Action.Single -> detail = Detail(item.key, item.title, "single", displayValue ?: "", item.options, false, emptyList())
                                        Action.Text -> detail = Detail(item.key, item.title, "text", when (item.key) {
                                            "system_prompt" -> store.systemPrompt
                                            "api_key" -> store.apiKey
                                            "base_url" -> store.baseUrl
                                            "custom_model" -> store.customModel
                                            "github_token" -> store.githubToken
                                            else -> ""
                                        }, emptyList(), item.isPassword, emptyList())
                                        Action.Info -> detail = Detail(item.key, item.title, "info", "", emptyList(), false, item.infoLines)
                                        Action.About -> onAbout()
                                        Action.PhoneTools -> onPhoneTools()
                                        Action.Skills -> onSkills()
                                        Action.SearchSettings -> onSearchTest()
                                        Action.Media -> onMedia()
                                        Action.Triggers -> onTriggers()
                                        Action.Sandbox -> onSandbox()
                                        Action.ModelConfig -> onModelConfig()
                                        Action.Engine -> onEngine()
                                        Action.Toolchain -> onToolchain()
                                        Action.Diagnostics -> onDiagnostics()
                                        Action.HelpCommunity -> onHelpCommunity()
                                        Action.Privacy -> onPrivacy()
                                        Action.ScreenControl -> onScreenControl()
                                        Action.SystemPermission -> openAppDetails(context)
                                        Action.Notification -> openNotificationSettings(context)
                                        Action.TestNotification -> {
                                            val ok = com.xr.app.data.AppNotifier(context).test()
                                            Toast.makeText(context, if (ok) "测试通知已发送" else "发送失败，请检查通知权限", Toast.LENGTH_SHORT).show()
                                        }
                                        Action.ResetMemory -> {
                                            store.clearMemory(); rev++
                                            Toast.makeText(context, "会话记忆已清空", Toast.LENGTH_SHORT).show()
                                        }
                                        else -> {}
                                    }
                                }
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(32.dp)) }
            }
        }
    }
}

private fun readValue(store: SettingsStore, item: SettingItem, rev: Int): String? = when (item.key) {
    "model" -> store.customModel.ifEmpty { "暂无模型" }
    "tool_permission" -> store.toolPermission
    "system_prompt" -> if (store.systemPrompt.isBlank()) "未设置" else "已设置"
    "api_key" -> if (store.apiKey.isBlank()) "未设置" else "已配置"
    "github_token" -> if (store.githubToken.isBlank()) "未设置" else "已配置"
    "base_url" -> store.baseUrl
    "custom_model" -> store.customModel
    "search_mode" -> store.searchMode
    "memory" -> "${store.memoryCount} 条"
    "theme" -> store.theme
    "font_scale" -> store.fontScale
    "language" -> store.language
    "voice" -> store.voice
    "performance" -> store.performance
    "about" -> com.xr.app.BuildConfig.VERSION_NAME
    "sandbox", "local_engine" -> "运行中"
    "engine_params" -> "本机"
    "help" -> "问 AI"

    else -> null
}

@Composable
private fun DetailView(
    detail: Detail,
    onBack: () -> Unit,
    onPick: (String) -> Unit,
    onSave: (String) -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
                Text(text = detail.title, fontSize = 20.sp, fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface)
            }
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState())) {
            when (detail.mode) {
                "single" -> detail.options.forEach { opt ->
                    Row(Modifier.fillMaxWidth().clickable { onPick(opt) }.padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(text = opt, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f))
                        if (opt == detail.current) {
                            Box(Modifier.size(24.dp).background(Orange, CircleShape),
                                contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White,
                                    modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
                "text" -> {
                    var text by remember { mutableStateOf(detail.current) }
                    Column(Modifier.padding(16.dp)) {
                        OutlinedTextField(
                            value = text, onValueChange = { text = it },
                            modifier = Modifier.fillMaxWidth().height(150.dp),
                            label = { Text(if (detail.isPassword) "API Key（仅存本机）" else "内容") },
                            shape = RoundedCornerShape(16.dp),
                            singleLine = detail.isPassword,
                            maxLines = if (detail.isPassword) 1 else 6
                        )
                        Spacer(Modifier.height(16.dp))
                        Box(Modifier.fillMaxWidth().background(Orange, RoundedCornerShape(24.dp))
                            .clickable { onSave(text) }.padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center) {
                            Text(text = "保存", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                "info" -> Column(Modifier.padding(20.dp)) {
                    detail.infoLines.forEach { line ->
                        Text(text = line, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface, lineHeight = 24.sp)
                        Spacer(Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}

private fun openAppDetails(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.parse("package:${context.packageName}")
    }
    context.startActivity(intent)
}

private fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    }
    runCatching { context.startActivity(intent) }
}

@Composable
private fun EngineCard(onClick: () -> Unit) {
    Surface(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(Teal.copy(alpha = 0.18f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Build, contentDescription = null, tint = Teal, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(text = "本地引擎", fontSize = 15.sp, fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).background(Green, CircleShape))
                    Spacer(Modifier.width(6.dp))
                    Text(text = "运行中 · XR ${com.xr.app.BuildConfig.VERSION_NAME}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Icon(painterResource(PhIcons.Play), contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun GroupHeader(title: String) {
    Text(text = title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Orange,
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 24.dp, vertical = 10.dp))
}

@Composable
private fun SettingRow(
    item: SettingItem, displayValue: String?, checked: Boolean,
    onCheckedChange: (Boolean) -> Unit, onClick: () -> Unit
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 7.dp)
        .then(if (item.trailing != Trailing.Switch) Modifier.clickable { onClick() } else Modifier),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).background(item.iconTint.copy(alpha = 0.16f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center) {
            if (item.phIcon != null) {
                Icon(painterResource(item.phIcon), contentDescription = null,
                    tint = item.iconTint, modifier = Modifier.size(21.dp))
            } else {
                Icon(item.icon, contentDescription = null, tint = item.iconTint, modifier = Modifier.size(21.dp))
            }
        }
        Spacer(Modifier.width(14.dp))
        Text(text = item.title, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f))
        when (item.trailing) {
            Trailing.Arrow -> {
                if (displayValue != null) {
                    Text(text = displayValue, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(6.dp))
                }
                Icon(painterResource(PhIcons.Play), contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
            }
            Trailing.Switch -> Switch(checked = checked, onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Orange,
                    uncheckedThumbColor = Color.White, uncheckedTrackColor = MaterialTheme.colorScheme.outline))
            Trailing.None -> {}
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun SettingsScreenPreview() {
    XRTheme { SettingsScreen(onBack = {}) }
}
