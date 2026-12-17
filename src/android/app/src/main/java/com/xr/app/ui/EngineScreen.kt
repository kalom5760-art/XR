package com.xr.app.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.xr.app.data.RuntimeManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val EngineOrange = Color(0xFFE48744)
private val EngineGreen = Color(0xFF5CB85C)
private val EngineRed = Color(0xFFD32F2F)

/** 终端的一行输出。 */
private data class TermLine(val text: String, val color: Color)

/**
 * 本机引擎页：真 Ubuntu 容器（PRoot）+ 真实终端输出 + 真实日志。
 * 所有状态都来自真实文件系统统计，不做假展示。
 */
@Composable
fun EngineScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val engine = remember { EngineManager(context) }
    val runtime = remember { RuntimeManager(context, engine.rootfsPath()) }
    val scope = rememberCoroutineScope()

    var rev by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var installMsg by remember { mutableStateOf("") }
    var installOk by remember { mutableStateOf<Boolean?>(null) }
    var cmd by remember { mutableStateOf("") }
    var sessionLines by remember { mutableStateOf(listOf<TermLine>()) }
    var history by remember { mutableStateOf(listOf<String>()) }
    var historyIdx by remember { mutableStateOf(-1) }
    var running by remember { mutableStateOf(false) }
    val termScroll = rememberScrollState()
    val keyboard = LocalSoftwareKeyboardController.current
    var rtProgress by remember { mutableStateOf(-1) }
    var runtimeMsg by remember { mutableStateOf("") }

    val stats = remember(rev) { engine.rootfsStats() }
    val state = remember(rev) { engine.state() }
    val rtItems = remember(rev) { runtime.items() }
    val logs = remember(rev) { engine.logs() }

    // 执行命令：流式追加输出，回车与按钮共用
    fun executeCmd(raw: String) {
        val c = raw.trim()
        if (running || c.isBlank() || !stats.ready) return
        sessionLines = sessionLines + TermLine("$ $c", EngineGreen)
        cmd = ""
        history = (listOf(c) + history.filter { it != c }).take(30)
        historyIdx = -1
        keyboard?.hide()
        scope.launch {
            running = true
            val sb = StringBuilder()
            engine.runStream(
                c,
                onLine = { line ->
                    sb.appendLine(line)
                    sessionLines = sessionLines + TermLine(line, Color(0xFFE8E8EC))
                    scope.launch { termScroll.animateScrollTo(sessionLines.size) }
                },
                onDone = { ok ->
                    running = false
                    val body = sb.toString().ifBlank { "(无输出)" }.trimEnd()
                    engine.appendLog("$ $c\n$body")
                    if (!ok) sessionLines = sessionLines + TermLine("[退出码非0]", EngineRed)
                    rev++
                }
            )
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
                Text("本机引擎", fontSize = 20.sp, fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { rev++ }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.Refresh, contentDescription = "刷新")
                }
            }
        }
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState())
        ) {
            // 引擎状态卡：显示真实统计
            CardBox {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(52.dp).background(EngineOrange.copy(alpha = 0.15f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Build, contentDescription = null, tint = EngineOrange,
                            modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Ubuntu 24.04", fontSize = 17.sp, fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface)
                        Text(state.detail, fontSize = 12.sp,
                            color = if (stats.ready) EngineGreen else EngineOrange)
                    }
                    if (!stats.ready) {
                        Button(
                            onClick = {
                                busy = true; installMsg = "正在解压 rootfs（约 30MB，首次较慢）…"; installOk = null
                                scope.launch {
                                    val r = withContext(Dispatchers.IO) { engine.install() }
                                    busy = false
                                    installOk = r.first
                                    installMsg = r.second
                                    Toast.makeText(context, r.second, Toast.LENGTH_LONG).show()
                                    rev++
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier.height(36.dp)
                        ) {
                            if (busy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            else Text("安装引擎")
                        }
                    }
                }
                if (busy) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { 1f }, modifier = Modifier.fillMaxWidth().height(3.dp),
                        color = EngineOrange
                    )
                    Text(installMsg, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else if (installMsg.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(installMsg, fontSize = 12.sp,
                        color = if (installOk == true) EngineGreen else EngineRed)
                }
            }

            // 运行时清单
            Spacer(Modifier.height(16.dp))
            Text("运行时", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = EngineOrange)
            Spacer(Modifier.height(6.dp))
            CardBox {
                rtItems.forEach { item ->
                    val isDsh = item.name.contains("DeepSeek", true)
                    val depsOk = !isDsh || runtime.dshDependenciesInstalled()
                    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).background(
                            if (item.installed && depsOk) EngineGreen else EngineRed, RoundedCornerShape(4.dp)))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${item.name} ${item.version}", fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                when {
                                    !item.installed -> "未安装"
                                    isDsh && !depsOk -> "待装依赖"
                                    else -> "已安装"
                                },
                                fontSize = 11.sp,
                                color = if (item.installed && depsOk) EngineGreen else EngineRed
                            )
                        }
                        if (!item.installed) {
                            Button(onClick = {
                                rtProgress = 0
                                scope.launch {
                                    val key = if (item.name.contains("Node", true)) "node" else "dsh"
                                    val r = withContext(Dispatchers.IO) {
                                        runtime.install(key) { pct -> rtProgress = pct }
                                    }
                                    runtimeMsg = r.second
                                    rtProgress = -1
                                    Toast.makeText(context, r.second, Toast.LENGTH_LONG).show()
                                    rev++
                                }
                            }, enabled = rtProgress < 0, modifier = Modifier.height(32.dp)) {
                                Text("安装", fontSize = 12.sp)
                            }
                        } else if (isDsh && !depsOk) {
                            Button(onClick = {
                                busy = true
                                installMsg = "正在容器内安装 DSH 依赖…"
                                installOk = null
                                scope.launch {
                                    val r = withContext(Dispatchers.IO) {
                                        engine.installDshDependencies { installMsg = it }
                                    }
                                    busy = false
                                    installOk = r.first
                                    installMsg = r.second
                                    Toast.makeText(context, r.second, Toast.LENGTH_LONG).show()
                                    rev++
                                }
                            }, enabled = !busy, modifier = Modifier.height(32.dp)) {
                                Text("装依赖", fontSize = 12.sp)
                            }
                        }
                    }
                }
                if (rtProgress >= 0) {
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { rtProgress / 100f },
                        modifier = Modifier.fillMaxWidth().height(5.dp), color = EngineOrange
                    )
                    Text("下载中 $rtProgress%", fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (runtimeMsg.isNotBlank()) {
                    Text(runtimeMsg, fontSize = 12.sp, color = EngineOrange)
                }
            }

            // 终端：真终端形态——连续输出区 + 底部固定输入行
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("终端", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = EngineOrange,
                    modifier = Modifier.weight(1f))
                if (sessionLines.isNotEmpty()) {
                    Text("清屏", fontSize = 12.sp, color = EngineRed,
                        modifier = Modifier.clickable {
                            sessionLines = emptyList()
                            scope.launch { withContext(Dispatchers.IO) { engine.clearLogs() } }
                        })
                }
            }
            Spacer(Modifier.height(6.dp))
            // 输出区（连续会话记录）——高度随内容自适应，不留大片空白
            Box(
                Modifier.fillMaxWidth()
                    .heightIn(min = 96.dp, max = 420.dp)
                    .background(Color(0xFF101014), RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .verticalScroll(termScroll)
            ) {
                if (sessionLines.isEmpty()) {
                    Text(
                        if (stats.ready) "输入命令后回车执行。"
                        else "引擎未就绪，请先安装引擎。",
                        fontSize = 12.sp, fontFamily = FontFamily.Monospace,
                        color = Color(0xFF8A8A92), lineHeight = 18.sp
                    )
                } else {
                    SelectionContainer {
                        Column {
                            sessionLines.forEach { line ->
                                Text(
                                    line.text,
                                    fontSize = 12.sp, fontFamily = FontFamily.Monospace,
                                    color = line.color, lineHeight = 18.sp
                                )
                            }
                        }
                    }
                }
            }
            // 输入行（固定在输出区下方）
            Row(
                Modifier.fillMaxWidth()
                    .background(Color(0xFF101014), RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("$", fontSize = 14.sp, fontFamily = FontFamily.Monospace, color = EngineGreen)
                Spacer(Modifier.width(6.dp))
                OutlinedTextField(
                    value = cmd,
                    onValueChange = { cmd = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("输入命令…", fontSize = 13.sp, color = Color(0xFF6A6A72)) },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = Color(0xFFE8E8EC)
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { executeCmd(cmd) }),
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF3A3A44),
                        unfocusedBorderColor = Color(0xFF2A2A32),
                        focusedContainerColor = Color(0xFF16161C),
                        unfocusedContainerColor = Color(0xFF16161C),
                        cursorColor = EngineGreen
                    ),
                    shape = RoundedCornerShape(8.dp)
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier.size(40.dp).background(
                        if (running || cmd.isBlank() || !stats.ready) Color(0xFF2A2A32) else EngineOrange,
                        RoundedCornerShape(8.dp)
                    ).clickable(enabled = !running && cmd.isNotBlank() && stats.ready) {
                        executeCmd(cmd)
                    },
                    contentAlignment = Alignment.Center
                ) {
                    if (running) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    else Text("↵", fontSize = 18.sp, color = Color.White)
                }
            }
            // 常用命令
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "uname -a" to "系统",
                    "cat /etc/os-release" to "版本",
                    "node -v" to "Node",
                    "df -h /" to "磁盘",
                    "ls /" to "根目录"
                ).forEach { (c, label) ->
                    Text(
                        label,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { cmd = c }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            // 历史命令翻页
            if (history.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("↑ 上一条", fontSize = 11.sp, color = EngineOrange,
                        modifier = Modifier.clickable {
                            val next = (historyIdx + 1).coerceAtMost(history.size - 1)
                            historyIdx = next; cmd = history[next]
                        })
                    Text("↓ 下一条", fontSize = 11.sp, color = EngineOrange,
                        modifier = Modifier.clickable {
                            val next = historyIdx - 1
                            historyIdx = next; cmd = if (next < 0) "" else history[next]
                        })
                    Text("历史 ${history.size} 条", fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun CardBox(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(16.dp)
    ).padding(16.dp), content = content)
}
