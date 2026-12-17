package com.xr.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

/** 应用内下载 APK（带进度），下载完成后返回可安装的 content:// Uri。 */
class ApkDownloader(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    data class DownloadResult(val ok: Boolean, val uri: Uri? = null, val error: String? = null)

    /** 下载 APK 到 cacheDir/update_apk，onProgress(0..100)。 */
    suspend fun download(url: String, version: String, onProgress: (Int) -> Unit): DownloadResult =
        withContext(Dispatchers.IO) {
            try {
                val dir = File(context.cacheDir, "update_apk").apply { if (!exists()) mkdirs() }
                val file = File(dir, "xr-$version.apk")
                val req = Request.Builder().url(url).header("User-Agent", "XR-App").build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext DownloadResult(false, error = "下载失败：HTTP ${resp.code}")
                    }
                    val body = resp.body ?: return@withContext DownloadResult(false, error = "下载失败：无内容")
                    val total = body.contentLength()
                    val out = FileOutputStream(file)
                    val buf = ByteArray(8192)
                    var read: Int
                    var downloaded = 0L
                    var lastPct = -1
                    while (body.byteStream().read(buf).also { read = it } != -1) {
                        out.write(buf, 0, read)
                        downloaded += read
                        if (total > 0) {
                            val pct = (downloaded * 100 / total).toInt().coerceIn(0, 100)
                            if (pct != lastPct) { onProgress(pct); lastPct = pct }
                        }
                    }
                    out.flush(); out.close()
                    onProgress(100)
                }
                val uri = FileProvider.getUriForFile(
                    context, "${context.packageName}.fileprovider", file
                )
                DownloadResult(true, uri)
            } catch (e: Exception) {
                DownloadResult(false, error = "下载错误：${e.message ?: e.javaClass.simpleName}")
            }
        }

    /** 拉起系统安装器安装已下载的 APK。 */
    fun install(uri: Uri) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
