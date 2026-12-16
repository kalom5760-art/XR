package com.xr.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.StatFs
import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xr.app.BuildConfig
import com.xr.app.data.AppNotifier
import com.xr.app.data.DeviceTools
import com.xr.app.data.Sandbox
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class DiagnosticsData(
    val buildVersionName: String,
    val buildVersionCode: Int,
    val pmVersionName: String,
    val pmVersionCode: Long,
    val androidRelease: String,
    val sdk: Int,
    val model: String,
    val brand: String,
    val arch: String,
    val networkAvailable: Boolean,
    val dndEnabled: Boolean,
    val notificationEnabled: Boolean,
    val postPermission: Boolean,
    val filesDir: String,
    val availableMb: Long,
    val sandboxInfo: String
)

private fun Boolean.yesNo(): String = if (this) "是" else "否"

private fun collectDiagnostics(context: Context): DiagnosticsData {
    val buildName = BuildConfig.VERSION_NAME
    val buildCode = BuildConfig.VERSION_CODE

    var pmName = "读取失败"
    var pmCode = -1L
    try {
        @Suppress("DEPRECATION")
        val pi = context.packageManager.getPackageInfo(context.packageName, 0)
        pmName = pi.versionName ?: "未知"
        pmCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pi.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            pi.versionCode.toLong()
        }
    } catch (_: Throwable) {
        // 保留默认值，诊断页不因单项读取失败而崩溃
    }

    val availableMb = try {
        StatFs(context.filesDir.absolutePath).availableBytes / (1024L * 1024L)
    } catch (_: Throwable) {
        -1L
    }

    val tools = DeviceTools(context)
    val network = try { tools.isNetworkAvailable() } catch (_: Throwable) { false }
    val dnd = try { tools.isDndEnabled() } catch (_: Throwable) { false }
    val notifyEnabled = try { AppNotifier.isEnabled(context) } catch (_: Throwable) { false }
    val postPerm = try { AppNotifier.hasPostPermission(context) } catch (_: Throwable) { false }
    val sandbox = try { Sandbox(context).info() } catch (t: Throwable) { "读取失败：${t.message ?: t::class.java.simpleName}" }

    return DiagnosticsData(
        buildVersionName = buildName,
        buildVersionCode = buildCode,
        pmVersionName = pmName,
        pmVersionCode = pmCode,
        androidRelease = Build.VERSION.RELEASE ?: "未知",
        sdk = Build.VERSION.SDK_INT,
        model = Build.MODEL ?: "未知",
        brand = Build.BRAND ?: "未知",
        arch = Build.SUPPORTED_ABIS.firstOrNull() ?: "未知",
        networkAvailable = network,
        dndEnabled = dnd,
        notificationEnabled = notifyEnabled,
        postPermission = postPerm,
        filesDir = context.filesDir.absolutePath,
        availableMb = availableMb,
        sandboxInfo = sandbox
    )
}

private fun DiagnosticsData.toReport(): String = buildString {
    appendLine("=== XR 诊断报告 ===")
    appendLine("生成时间：${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())}")
    appendLine()
    appendLine("App 版本(BuildConfig)：$buildVersionName ($buildVersionCode)")
    appendLine("App 版本(PackageManager)：$pmVersionName ($pmVersionCode)")
    appendLine("Android 版本：$androidRelease")
    appendLine("SDK：$sdk")
    appendLine("设备型号：$model")
    appendLine("品牌：$brand")
    appendLine("架构：$arch")
    appendLine()
    appendLine("网络可用：${networkAvailable.yesNo()}")
    appendLine("勿扰模式：${dndEnabled.yesNo()}")
    appendLine("通知总开关：${notificationEnabled.yesNo()}")
    appendLine("POST_NOTIFICATIONS 权限：${postPermission.yesNo()}")
    appendLine()
    appendLine("存储路径：$filesDir")
    appendLine("可用空间：${if (availableMb >= 0) "${availableMb} MB" else "读取失败"}")
    appendLine()
    appendLine("沙箱：$sandboxInfo")
}

@Composable
private fun InfoRow(icon: ImageVector, label: String, value: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

/** 真实诊断页：读取设备/应用/存储/权限状态，并可一键复制报告。 */
@Composable
fun DiagnosticsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var reloadKey by remember { mutableStateOf(0) }
    var info by remember { mutableStateOf<DiagnosticsData?>(null) }

    LaunchedEffect(Unit, reloadKey) {
        info = collectDiagnostics(context)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            Row(
                Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
                }
                Text(
                    "诊断",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { reloadKey++ }) {
                    Icon(Icons.Filled.Refresh, contentDescription = "刷新")
                }
            }
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                Button(
                    onClick = {
                        val text = (info ?: collectDiagnostics(context)).toReport()
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("XR 诊断报告", text))
                        Toast.makeText(context, "诊断报告已复制", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth().padding(16.dp).height(48.dp),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Icon(
                        Icons.Filled.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("复制诊断报告")
                }
            }
        }
    ) { pad ->
        val data = info
        if (data == null) {
            Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                Modifier.fillMaxSize().padding(pad)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InfoRow(
                    Icons.Filled.Build,
                    "App 版本",
                    "${data.buildVersionName} (${data.buildVersionCode}) · 包信息 ${data.pmVersionName} (${data.pmVersionCode})"
                )
                InfoRow(Icons.Filled.Info, "Android 版本", "${data.androidRelease} · SDK ${data.sdk}")
                InfoRow(Icons.Filled.Build, "设备", "型号 ${data.model} · 品牌 ${data.brand} · 架构 ${data.arch}")
                InfoRow(
                    Icons.Filled.CheckCircle,
                    "网络 / 勿扰",
                    "网络可用：${data.networkAvailable.yesNo()} · 勿扰模式：${data.dndEnabled.yesNo()}"
                )
                InfoRow(
                    Icons.Filled.CheckCircle,
                    "通知权限",
                    "系统开关：${data.notificationEnabled.yesNo()} · POST_NOTIFICATIONS：${data.postPermission.yesNo()}"
                )
                InfoRow(
                    Icons.Filled.Build,
                    "存储",
                    "${data.filesDir} · 可用 ${if (data.availableMb >= 0) "${data.availableMb} MB" else "读取失败"}"
                )
                InfoRow(Icons.Filled.Info, "沙箱", data.sandboxInfo)
            }
        }
    }
}
