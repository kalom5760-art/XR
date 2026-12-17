package com.xr.app.ui

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xr.app.BuildConfig
import com.xr.app.data.ApkDownloader
import com.xr.app.data.SettingsStore
import com.xr.app.data.UpdateChecker
import com.xr.app.data.compareVersion
import kotlinx.coroutines.launch

/** 关于 XR + 检查更新：进入页面自动检测，应用内下载 APK 带进度条。 */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { SettingsStore.get(context) }
    val scope = rememberCoroutineScope()
    val checker = remember { UpdateChecker() }
    val downloader = remember { ApkDownloader(context) }
    val localVersion = BuildConfig.VERSION_NAME

    var status by remember { mutableStateOf("正在自动检查更新…") }
    var checking by remember { mutableStateOf(true) }
    var release by remember { mutableStateOf<UpdateChecker.Release?>(null) }
    var updateState by remember { mutableStateOf("") }
    var progress by remember { mutableStateOf(-1) } // -1=未在下载
    var downloadedUri by remember { mutableStateOf<android.net.Uri?>(null) }

    fun check(silent: Boolean = false) {
        checking = true
        if (!silent) status = "正在检查…"
        scope.launch {
            val r = checker.latest(store.githubToken)
            checking = false
            if (r.ok && r.release != null) {
                release = r.release
                val cmp = compareVersion(r.release.version, localVersion)
                updateState = when {
                    cmp > 0 -> "new"
                    cmp == 0 -> "up-to-date"
                    else -> "older"
                }
                status = when (updateState) {
                    "new" -> "发现新版本 ${r.release.version}（当前 $localVersion）"
                    "up-to-date" -> "已是最新版本 $localVersion"
                    else -> "当前版本 $localVersion 高于仓库最新 ${r.release.version}"
                }
            } else {
                updateState = ""
                status = if (silent) "自动检查失败，可手动重试" else (r.error ?: "检查失败")
            }
        }
    }

    // 进入页面自动检测一次
    LaunchedEffect(Unit) { check(silent = true) }

    val hasNew = updateState == "new" && release != null
    val downloading = progress >= 0
    val canDownload = hasNew && release?.apkUrl != null

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
                Text(text = "关于 XR", fontSize = 20.sp, fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface)
            }
        }
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(48.dp))
            Box(
                Modifier.size(88.dp).background(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(com.xr.app.R.mipmap.ic_launcher),
                    contentDescription = "XR 图标",
                    modifier = Modifier.size(56.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
            Text("XR", fontSize = 26.sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface)
            Text("Your private, on-device AI agent.", fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Text("当前版本 $localVersion", fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            // 构建信息：用于确认手机上装的是不是最新那个包
            Text(
                "${BuildConfig.BUILD_TYPE_LABEL} · 构建于 ${BuildConfig.BUILD_TIME}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(40.dp))
            // 一个按钮：检查更新 → 发现新版变"下载安装"→ 下载中显示进度 → 下完变"点击安装"
            Button(
                onClick = {
                    when {
                        downloadedUri != null -> downloader.install(downloadedUri!!)
                        downloading -> Unit // 下载中不可点
                        canDownload -> {
                            progress = 0
                            scope.launch {
                                val rel = release!!
                                val res = downloader.download(rel.apkUrl!!, rel.version) { pct -> progress = pct }
                                if (res.ok && res.uri != null) {
                                    downloadedUri = res.uri
                                    status = "下载完成，点击安装"
                                } else {
                                    progress = -1
                                    status = res.error ?: "下载失败"
                                    Toast.makeText(context, status, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                        else -> check()
                    }
                },
                enabled = !checking && !downloading,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(24.dp)
            ) {
                Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.padding(horizontal = 6.dp))
                Text(when {
                    checking -> "检查中…"
                    downloading -> "下载中 $progress%"
                    downloadedUri != null -> "点击安装"
                    hasNew -> "下载安装 ${release!!.version}"
                    else -> "检查更新"
                })
            }

            // 下载进度条
            if (downloading) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.height(12.dp))
            Text(text = status, fontSize = 14.sp, textAlign = TextAlign.Center,
                color = if (status.contains("新版本")) Color(0xFFE48744)
                else MaterialTheme.colorScheme.onSurfaceVariant)

            if (hasNew) {
                Spacer(Modifier.height(12.dp))
                Text("更新说明：${release!!.notes}", fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }

            Spacer(Modifier.height(24.dp))
            Text("版本更新跟随仓库 kalom5760-art/XR 发布",
                fontSize = 12.sp, textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
        }
    }
}
