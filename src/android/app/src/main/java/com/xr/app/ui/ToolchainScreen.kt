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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xr.app.data.EngineManager
import com.xr.app.data.ToolchainManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 工具链页：声明式系统工具 + CLI 扩展，装进 Ubuntu 容器，装完真实校验。 */
@Composable
fun ToolchainScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val engine = remember { EngineManager(context) }
    val tc = remember { ToolchainManager(context, engine) }
    val scope = rememberCoroutineScope()

    var installed by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var checking by remember { mutableStateOf(true) }
    var installingId by remember { mutableStateOf<String?>(null) }
    var output by remember { mutableStateOf("") }
    var showOutput by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { tc.checkAll() }.also {
            installed = it
            checking = false
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
                Column(Modifier.weight(1f)) {
                    Text("工具链", fontSize = 20.sp, fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface)
                    Text("装进 Ubuntu 容器 · 装完校验 · PATH 可用", fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp).verticalScroll(scroll)) {
            val ready = engine.isRootfsReady()
            if (!ready) {
                Text("引擎未就绪：请先到「本机引擎」安装引擎。下面工具列表可先查看，但需引擎就绪后才能安装。",
                    fontSize = 13.sp, color = Color(0xFFD32F2F))
                Spacer(Modifier.height(8.dp))
            }
            ToolchainManager.Group.values().forEach { group ->
                val list = tc.tools.filter { it.group == group }
                Spacer(Modifier.height(12.dp))
                Text(group.label, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE48744))
                Spacer(Modifier.height(6.dp))
                list.forEach { tool ->
                    val isInst = installed[tool.id] == true
                    Row(
                        Modifier.fillMaxWidth().background(
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            RoundedCornerShape(12.dp)
                        ).padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(tool.name, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface)
                                if (isInst) {
                                    Spacer(Modifier.width(6.dp))
                                    Icon(Icons.Filled.CheckCircle, contentDescription = "已装",
                                        tint = Color(0xFF5CB85C), modifier = Modifier.size(14.dp))
                                }
                            }
                            Text(tool.desc, fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (!isInst) {
                            Button(
                                onClick = {
                                    installingId = tool.id
                                    output = ""
                                    showOutput = true
                                    scope.launch {
                                        val sb = StringBuilder()
                                        engine.runStream(
                                            tool.installCmd,
                                            onLine = { line -> sb.appendLine(line); output = sb.toString() },
                                            onDone = { ok ->
                                                scope.launch(Dispatchers.IO) {
                                                    val verified = tc.isInstalled(tool)
                                                    withContext(Dispatchers.Main) {
                                                        installingId = null
                                                        installed = installed + (tool.id to verified)
                                                        Toast.makeText(
                                                            context,
                                                            if (verified) "${tool.name} 已安装" else "${tool.name} 安装后校验失败",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                }
                                            }
                                        )
                                    }
                                },
                                enabled = ready && (installingId == null || installingId == tool.id),
                                modifier = Modifier.height(36.dp)
                            ) {
                                if (installingId == tool.id) {
                                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                                } else Text("安装", fontSize = 12.sp)
                            }
                        } else {
                            Text("已安装", fontSize = 12.sp, color = Color(0xFF5CB85C))
                        }
                    }
                }
            }

            // 实时输出区
            if (showOutput) {
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("安装输出", fontSize = 14.sp, fontWeight = FontWeight.Medium,
                        color = Color(0xFFE48744), modifier = Modifier.weight(1f))
                    Text("关闭", fontSize = 12.sp, color = Color(0xFFD32F2F),
                        modifier = Modifier.clickable { showOutput = false })
                }
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth().heightIn(min = 80.dp, max = 280.dp)
                    .background(Color(0xFF101014), RoundedCornerShape(12.dp)).padding(12.dp)
                    .verticalScroll(scroll)) {
                    SelectionContainer {
                        Text(output.ifBlank { "执行中…" }, fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace, color = Color(0xFFD6D6D6), lineHeight = 16.sp)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
