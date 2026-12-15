package com.xr.app.ui

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xr.app.BuildConfig
import com.xr.app.data.SettingsStore
import com.xr.app.data.UpdateChecker
import com.xr.app.data.compareVersion
import kotlinx.coroutines.launch

/** 关于 XR + 检查更新：版本随 GitHub 仓库走。 */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { SettingsStore.get(context) }
    val scope = rememberCoroutineScope()
    val checker = remember { UpdateChecker() }
    val localVersion = BuildConfig.VERSION_NAME

    var status by remember { mutableStateOf("尚未检查更新") }
    var checking by remember { mutableStateOf(false) }
    var release by remember { mutableStateOf<UpdateChecker.Release?>(null) }
    var updateState by remember { mutableStateOf("") }

    fun check() {
        checking = true
        status = "正在检查…"
        release = null
        updateState = ""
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
                    "older" -> "当前版本 $localVersion 高于仓库最新 ${r.release.version}"
                    else -> ""
                }
            } else {
                updateState = ""
                status = r.error ?: "检查失败"
            }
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
                Icon(Icons.Filled.Info, contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text("XR", fontSize = 26.sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface)
            Text("Your private, on-device AI agent.", fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Text("当前版本 $localVersion", fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)

            Spacer(Modifier.height(40.dp))
            Button(onClick = { check() }, enabled = !checking,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(24.dp)) {
                Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.padding(horizontal = 6.dp))
                Text(if (checking) "检查中…" else "检查更新")
            }
            Spacer(Modifier.height(12.dp))
            Text(text = status, fontSize = 14.sp, textAlign = TextAlign.Center,
                color = if (status.contains("新版本")) Color(0xFFE48744)
                else MaterialTheme.colorScheme.onSurfaceVariant)

            if (updateState == "new" && release != null) {
                val rel = release!!
                Spacer(Modifier.height(12.dp))
                Text("更新说明：${rel.notes}", fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                if (rel.apkUrl != null) {
                    Box(Modifier.fillMaxWidth().background(
                        MaterialTheme.colorScheme.primary, RoundedCornerShape(24.dp))
                        .clickable {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(rel.apkUrl)))
                        }.padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                        Text("下载新版 APK", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    }
                } else {
                    Box(Modifier.fillMaxWidth().background(
                        MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(24.dp))
                        .clickable {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(rel.pageUrl)))
                        }.padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                        Text("前往仓库页面", color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp)
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            Text("版本更新跟随仓库 kalom5760-art/XR 发布",
                fontSize = 12.sp, textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
        }
    }
}
