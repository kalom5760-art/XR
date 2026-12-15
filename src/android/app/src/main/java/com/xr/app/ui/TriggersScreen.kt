package com.xr.app.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xr.app.data.Trigger
import com.xr.app.data.TriggerManager

/** 触发配置页：真实读写 SharedPreferences，真实设置/取消 AlarmManager 闹钟。 */
@Composable
fun TriggersScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val manager = remember { TriggerManager(context) }
    var triggers by remember { mutableStateOf(manager.list()) }
    var message by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf("5") }
    val listState = rememberScrollState()

    fun refresh() {
        triggers = manager.list()
    }

    // 分享面板触发配置：首次进入时真实写入一条持久化配置
    LaunchedEffect(Unit) {
        try {
            if (manager.list().none { it.type == "分享" }) {
                manager.add("分享", "系统分享面板触发（需在系统分享中选择 XR）")
            }
        } catch (_: Exception) {
            // manager.add 内部已兜底
        }
        refresh()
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
                    text = "触发配置",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .verticalScroll(listState)
        ) {
            // ---- 已配置触发器列表 ----
            SectionHeader("已配置触发器（${triggers.size}）", Icons.Filled.List)
            Spacer(Modifier.height(10.dp))

            if (triggers.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                ) {
                    Text(
                        text = "还没有触发器，可在下方添加定时任务",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    triggers.forEach { trigger ->
                        TriggerCard(
                            trigger = trigger,
                            onToggle = { enabled ->
                                manager.setEnabled(trigger.id, enabled)
                                if (trigger.type == "定时") {
                                    if (enabled) {
                                        val parsed = parseTimedConfig(trigger.config)
                                        manager.scheduleAlarm(trigger.id, parsed.first, parsed.second)
                                        Toast.makeText(context, "已开启定时任务", Toast.LENGTH_SHORT).show()
                                    } else {
                                        manager.cancelAlarm(trigger.id)
                                        Toast.makeText(context, "已关闭定时任务", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                refresh()
                            },
                            onDelete = {
                                manager.cancelAlarm(trigger.id)
                                val ok = manager.remove(trigger.id)
                                refresh()
                                Toast.makeText(
                                    context,
                                    if (ok) "已删除触发器" else "删除失败",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // ---- 添加定时任务 ----
            SectionHeader("添加定时任务", Icons.Filled.Add)
            Spacer(Modifier.height(10.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            ) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text("提醒消息") },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = minutes,
                        onValueChange = { minutes = it },
                        label = { Text("多少分钟后提醒") },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            val text = message.trim()
                            val mins = minutes.trim().toIntOrNull() ?: 0
                            if (text.isBlank() || mins <= 0) {
                                Toast.makeText(context, "请填写消息和有效分钟数", Toast.LENGTH_SHORT).show()
                            } else {
                                val ok = manager.add("定时", encodeTimedConfig(mins, text))
                                val id = manager.lastAddedId
                                if (ok && id != null) {
                                    manager.scheduleAlarm(id, mins, text)
                                    message = ""
                                    refresh()
                                    Toast.makeText(context, "定时任务已添加", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "添加失败，请重试", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(23.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("添加定时任务")
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // ---- 分享面板说明卡 ----
            SectionHeader("分享面板", Icons.Filled.Build)
            Spacer(Modifier.height(10.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            ) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(40.dp).background(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            CircleShape
                        ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Build,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "系统分享面板触发（需在系统分享中选择 XR）",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "已写入一条分享触发配置，开关与删除对这条配置同样生效",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SectionHeader(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun TriggerCard(
    trigger: Trigger,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = trigger.type,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = displayConfig(trigger),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(checked = trigger.enabled, onCheckedChange = onToggle)
            IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "删除触发器",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/** 定时配置内部存成 "分钟|消息"，展示时转成可读文本。 */
private fun encodeTimedConfig(minutes: Int, message: String): String = "$minutes|$message"

private fun parseTimedConfig(config: String): Pair<Int, String> {
    return try {
        val sep = config.indexOf('|')
        if (sep > 0) {
            val mins = config.substring(0, sep).trim().toIntOrNull() ?: 1
            val msg = config.substring(sep + 1)
            mins to msg
        } else {
            1 to config
        }
    } catch (_: Exception) {
        1 to config
    }
}

private fun displayConfig(trigger: Trigger): String {
    return if (trigger.type == "定时") {
        val parsed = parseTimedConfig(trigger.config)
        "${parsed.first} 分钟后：${parsed.second}"
    } else {
        trigger.config
    }
}
