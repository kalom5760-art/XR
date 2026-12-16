package com.xr.app.ui

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.xr.app.data.MediaStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun mediaPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= 33) {
        arrayOf(
            "android.permission.READ_MEDIA_IMAGES",
            "android.permission.READ_MEDIA_VIDEO"
        )
    } else {
        arrayOf("android.permission.READ_EXTERNAL_STORAGE")
    }

private fun hasMediaPermissions(context: Context): Boolean =
    mediaPermissions().all { permission ->
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { MediaStore(context) }
    var hasPermission by remember { mutableStateOf(hasMediaPermissions(context)) }

    var tab by remember { mutableStateOf(0) } // 0 = images, 1 = videos
    var images by remember { mutableStateOf<List<MediaStore.MediaItem>>(emptyList()) }
    var videos by remember { mutableStateOf<List<MediaStore.MediaItem>>(emptyList()) }
    var info by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<MediaStore.MediaItem?>(null) }

    fun reload(allowed: Boolean) {
        if (!allowed) return
        images = store.listImages()
        videos = store.listVideos()
        info = store.getInfo()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grantResults ->
        val granted = mediaPermissions().all { permission ->
            grantResults[permission] == true
        }
        hasPermission = granted
        if (granted) reload(true)
    }

    LaunchedEffect(Unit) {
        if (hasMediaPermissions(context)) {
            hasPermission = true
            reload(true)
        } else {
            permissionLauncher.launch(mediaPermissions())
        }
    }

    val current = if (tab == 0) images else videos
    val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("图像与视频") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { reload(hasPermission) }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "刷新")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text(text = info, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    label = { Text("图片 (${images.size})") },
                    leadingIcon = { Icon(Icons.Filled.Build, contentDescription = null) }
                )
                FilterChip(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    label = { Text("视频 (${videos.size})") },
                    leadingIcon = { Icon(Icons.Filled.Build, contentDescription = null) }
                )
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { reload(hasPermission) }) {
                Icon(Icons.Filled.Refresh, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("刷新")
            }
            Spacer(Modifier.height(4.dp))

            if (!hasPermission) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.height(48.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("需要存储权限", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "授予存储权限后可以查看系统图片和视频",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { permissionLauncher.launch(mediaPermissions()) }) {
                        Text("授予权限")
                    }
                }
            } else if (current.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.height(48.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(if (tab == 0) "系统暂无图片" else "系统暂无视频", style = MaterialTheme.typography.bodyLarge)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(current) { item ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (item.type == "image") {
                                        val path = store.compressImage(item.uri)
                                        Toast.makeText(
                                            context,
                                            path?.let { "已压缩: $it" } ?: "压缩失败",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        selected = item
                                    }
                                },
                            colors = CardDefaults.cardColors()
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Row {
                                    Text("${item.sizeKb} KB", style = MaterialTheme.typography.bodySmall)
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        dateFmt.format(Date(item.addedAt * 1000L)),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selected?.let { item ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(item.name) },
            text = {
                Column {
                    Text("类型：${item.type}")
                    Text("大小：${item.sizeKb} KB")
                    Text("添加时间：${dateFmt.format(Date(item.addedAt * 1000L))}")
                    Text("URI：${item.uri}")
                }
            },
            confirmButton = { TextButton(onClick = { selected = null }) { Text("关闭") } }
        )
    }
}
