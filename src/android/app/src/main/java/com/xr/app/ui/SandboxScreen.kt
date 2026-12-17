package com.xr.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xr.app.data.Sandbox
import com.xr.app.data.ShellResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SandboxScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val sandbox = remember { Sandbox(context) }
    val scope = rememberCoroutineScope()

    var command by remember { mutableStateOf("pwd") }
    var result by remember { mutableStateOf<ShellResult?>(null) }
    var files by remember { mutableStateOf(sandbox.listFiles()) }
    var selectedFile by remember { mutableStateOf<String?>(null) }
    var fileContent by remember { mutableStateOf("") }
    var newFileName by remember { mutableStateOf("") }
    var newFileContent by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("就绪") }

    fun refreshFiles() {
        files = sandbox.listFiles()
    }

    fun execute(cmd: String) {
        command = cmd
        result = null
        message = "执行中…"
        scope.launch {
            val r = withContext(Dispatchers.IO) { sandbox.run(cmd) }
            result = r
            message = "执行完毕"
            refreshFiles()
        }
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
                Column(Modifier.weight(1f)) {
                    Text("命令执行器", style = MaterialTheme.typography.titleLarge)
                    Text("Android shell · ${sandbox.info()}", style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = { refreshFiles(); message = "已刷新文件" }) {
                    Icon(Icons.Filled.Refresh, contentDescription = "刷新")
                }
            }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    "这是 Android 系统的 shell（白名单命令），不是 Linux 容器。" +
                    "需要完整的 Ubuntu 环境、Node.js 与 DSH，请到「设置 → 本机引擎」。",
                    fontSize = 12.sp, lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Build, contentDescription = null)
                            Text("命令执行", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp))
                        }
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = command,
                            onValueChange = { command = it },
                            label = { Text("输入命令") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { execute(command) }) {
                                Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text("执行", modifier = Modifier.padding(start = 6.dp))
                            }
                            listOf("pwd", "ls", "uname -a", "echo hello").forEach { quick ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier.clickable { execute(quick) }
                                ) {
                                    Text(quick, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("状态：$message", style = MaterialTheme.typography.bodySmall)
                        result?.let { r ->
                            Surface(
                                Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = if (r.ok) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    text = r.output,
                                    modifier = Modifier.padding(12.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (r.ok) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.List, contentDescription = null)
                            Text("文件", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp))
                        }
                        Spacer(Modifier.height(12.dp))
                        if (files.isEmpty()) {
                            Text("（沙箱内暂无文件）", style = MaterialTheme.typography.bodyMedium)
                        } else {
                            files.forEach { name ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        scope.launch {
                                            val content = withContext(Dispatchers.IO) { sandbox.readFile(name) }
                                            selectedFile = name
                                            fileContent = content ?: "（读取失败）"
                                        }
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                ) {
                                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Text(name, modifier = Modifier.padding(start = 8.dp))
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                            }
                        }
                        selectedFile?.let { name ->
                            Spacer(Modifier.height(12.dp))
                            Text("内容：$name", style = MaterialTheme.typography.labelLarge)
                            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                Text(fileContent, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Text("新建文件", style = MaterialTheme.typography.labelLarge)
                        OutlinedTextField(
                            value = newFileName,
                            onValueChange = { newFileName = it },
                            label = { Text("文件名") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = newFileContent,
                            onValueChange = { newFileContent = it },
                            label = { Text("内容") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                if (newFileName.isBlank()) {
                                    message = "文件名不能为空"
                                } else {
                                    scope.launch {
                                        val ok = withContext(Dispatchers.IO) { sandbox.writeFile(newFileName, newFileContent) }
                                        message = if (ok) "已写入 $newFileName" else "写入失败"
                                        if (ok) {
                                            newFileName = ""
                                            newFileContent = ""
                                            refreshFiles()
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("写入文件")
                        }
                    }
                }
            }
        }
    }
}
