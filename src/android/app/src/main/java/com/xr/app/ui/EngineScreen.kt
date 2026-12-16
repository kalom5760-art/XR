package com.xr.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xr.app.BuildConfig
import com.xr.app.data.Sandbox

private val EngineOrange = Color(0xFFE48744)
private val EngineGreen = Color(0xFF5CB85C)

/**
 * 本机引擎状态页：如实反映 App 内建命令沙箱的真实状态与能力。
 * 不提供"启动/停止"等假按钮——本引擎随 App 生命周期常驻，命令在调用时即时执行。
 */
@Composable
fun EngineScreen(onBack: () -> Unit, onOpenSandbox: () -> Unit = {}) {
    val context = LocalContext.current
    val sandbox = remember { Sandbox(context) }
    var rev by remember { mutableStateOf(0) }
    val logs = remember(rev) { sandbox.logs() }
    val files = remember(rev) { sandbox.listFiles() }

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
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            // 状态卡
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(52.dp).background(EngineOrange.copy(alpha = 0.15f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Build, contentDescription = null, tint = EngineOrange,
                            modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.padding(horizontal = 10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("命令沙箱", fontSize = 17.sp, fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(7.dp).background(EngineGreen, RoundedCornerShape(4.dp)))
                            Spacer(Modifier.padding(horizontal = 4.dp))
                            Text("运行中 · 随 App 常驻", fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            SectionTitle("运行环境")
            Card {
                InfoRow("引擎版本", BuildConfig.VERSION_NAME)
                InfoRow("Android 版本", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                InfoRow("设备架构", Build.SUPPORTED_ABIS.firstOrNull() ?: "未知")
                InfoRow("设备型号", Build.MODEL)
                InfoRow("版本代码", "${com.xr.app.BuildConfig.VERSION_CODE}")
                InfoRow("沙箱目录", sandbox.rootDir.absolutePath)
            }

            SectionTitle("命令能力")
            Card {
                InfoRow("可用命令", "12 条（白名单）")
                InfoRow("沙箱文件", "${files.size} 个")
                InfoRow("执行日志", "${logs.size} 条")
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().background(EngineOrange, RoundedCornerShape(20.dp))
                    .clickable(onClick = onOpenSandbox).padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center) {
                    Text("打开命令终端", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }

            SectionTitle("命令日志")
            Card {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("最近 ${logs.size} 条真实执行记录", fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    IconButton(onClick = {
                        sandbox.clearLogs(); rev++
                        Toast.makeText(context, "日志已清空", Toast.LENGTH_SHORT).show()
                    }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.Delete, contentDescription = "清空日志",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                }
                if (logs.isEmpty()) {
                    Text("暂无执行记录。到命令终端执行一条命令试试。", fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.padding(top = 6.dp))
                } else {
                    logs.take(20).forEach { log ->
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.Top) {
                            Box(Modifier.size(7.dp).padding(top = 4.dp)
                                .background(if (log.ok) EngineGreen else Color(0xFFD32F2F), RoundedCornerShape(4.dp)))
                            Spacer(Modifier.padding(horizontal = 6.dp))
                            Column(Modifier.weight(1f)) {
                                Text(log.command, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                                Text("${log.time} · ${log.elapsedMs}ms", fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = EngineOrange,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 12.dp))
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(16.dp)
        ).padding(16.dp), content = content
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f))
        Text(value, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1.6f))
    }
}
