package com.xr.app.ui

import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xr.app.data.ModelClient
import com.xr.app.data.ScreenAgent
import com.xr.app.data.ScreenControlService
import com.xr.app.data.SettingsStore
import kotlinx.coroutines.launch

private val ScreenOrange = Color(0xFFE48744)
private val ScreenGreen = Color(0xFF5CB85C)
private val ScreenRed = Color(0xFFD32F2F)

/**
 * 屏幕智能体页：说人话任务（"帮我打开微信的扫一扫"），
 * AI 读屏 → 决策 → 手势执行 → 验证，循环直到完成。逐步展示。
 */
@Composable
fun ScreenControlScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { SettingsStore.get(context) }
    val scope = rememberCoroutineScope()
    val agent = remember { ScreenAgent(ModelClient(), store) }

    var granted by remember { mutableStateOf(checkAccessibility(context)) }
    var task by remember { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }
    var finalMsg by remember { mutableStateOf("") }
    val steps = remember { mutableStateListOf<ScreenAgent.AgentStep>() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
                Text("屏幕智能体", fontSize = 20.sp, fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface)
            }
        }
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad)
        ) {
            // 授权状态条
            Row(
                Modifier.fillMaxWidth().background(
                    if (granted) ScreenGreen.copy(alpha = 0.10f) else ScreenRed.copy(alpha = 0.10f)
                ).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(8.dp).background(
                    if (granted) ScreenGreen else ScreenRed, RoundedCornerShape(4.dp)))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (granted) "屏幕控制已授权 · 智能体可代你操作手机"
                    else "未授权：请到系统无障碍设置开启「XR 屏幕控制」",
                    fontSize = 13.sp,
                    color = if (granted) ScreenGreen else ScreenRed,
                    modifier = Modifier.weight(1f)
                )
                if (!granted) {
                    Button(onClick = {
                        context.startActivity(
                            android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }, modifier = Modifier.height(32.dp)) {
                        Text("去开启", fontSize = 12.sp)
                    }
                }
            }

            // 任务输入
            Column(Modifier.padding(horizontal = 16.dp)) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = task, onValueChange = { task = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("告诉智能体要做什么") },
                    placeholder = { Text("例如：帮我打开 Chrome 的设置") },
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    enabled = !running
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        if (task.isBlank() || running) return@Button
                        running = true
                        finalMsg = ""
                        steps.clear()
                        scope.launch {
                            val result = agent.run(task.trim()) { s ->
                                steps.add(s)
                            }
                            finalMsg = result.finalMessage
                            running = false
                        }
                    },
                    enabled = !running && task.isNotBlank() && granted,
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(23.dp)
                ) {
                    Text(if (running) "智能体执行中…" else "开始执行", fontSize = 15.sp)
                }
            }

            // 执行过程流
            Column(
                Modifier.fillMaxSize().padding(horizontal = 16.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (steps.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Text("执行过程", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = ScreenOrange)
                    Spacer(Modifier.height(6.dp))
                    steps.forEach { s ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(8.dp).background(
                                if (s.ok) ScreenGreen else ScreenRed, RoundedCornerShape(4.dp)))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(s.name, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                                if (s.detail.isNotBlank()) {
                                    Text(s.detail, fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text("${s.elapsedMs}ms", fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (finalMsg.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(finalMsg, fontSize = 14.sp,
                        color = if (steps.lastOrNull()?.ok == true) ScreenGreen else ScreenRed)
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

private fun checkAccessibility(context: Context): Boolean {
    val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
    val enabled = am?.getEnabledAccessibilityServiceList(
        android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK
    ) ?: emptyList()
    return enabled.any { it.resolveInfo.serviceInfo.packageName == context.packageName }
}
