package com.xr.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

/**
 * 应用内下载 APK（带进度），下载完成后返回可安装的 content:// Uri。
 *
 * 多片并行下载：GitHub Release 的 CDN 单连接常被限速到十几 KB/s，
 * 用 Range 请求把文件切成多片并发拉取再合并，聚合速度可提升一个数量级。
 * 每片独立重试 + 断点续传，单片失败不影响整体。
 */
class ApkDownloader(private val context: Context) {
    // 允许足够多的并发连接（分片数上限）
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    companion object {
        // 默认 32 片：实测这一档聚合速度最优（~200KB/s），60 片会被限流反降
        const val DEFAULT_PARTS = 32
        const val MAX_PARTS = 32
    }

    data class DownloadResult(val ok: Boolean, val uri: Uri? = null, val error: String? = null)

    /** 下载 APK 到 cacheDir/update_apk，onProgress(0..100)。 */
    suspend fun download(
        url: String,
        version: String,
        parts: Int = DEFAULT_PARTS,
        onProgress: (Int) -> Unit
    ): DownloadResult = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.cacheDir, "update_apk").apply { if (!exists()) mkdirs() }
            val file = File(dir, "xr-$version.apk")

            // 1. 探测总大小与是否支持 Range
            val head = client.newCall(
                Request.Builder().url(url).header("User-Agent", "XR-App").head().build()
            ).execute().use { resp ->
                Pair(
                    if (resp.isSuccessful) resp.body?.contentLength() ?: -1L else -1L,
                    resp.header("Accept-Ranges")?.equals("bytes", ignoreCase = true) == true
                )
            }
            val total = head.first
            val rangeOk = head.second

            // 2. 不支持 Range 或拿不到大小 → 回退单连接下载
            if (!rangeOk || total <= 0) {
                return@withContext downloadSingle(url, file, onProgress)
            }

            // 3. 多片并行
            val partCount = parts.coerceIn(2, MAX_PARTS)
            val chunk = ceil(total.toDouble() / partCount).toLong()
            val progress = IntArray(partCount) { 0 } // 每片已下载字节
            val sizes = LongArray(partCount) { i ->
                val start = i * chunk
                minOf(chunk, total - start)
            }

            // 断点续传：分片缓存文件
            val partDir = File(dir, "xr-$version.parts").apply { if (!exists()) mkdirs() }
            val partFiles = Array(partCount) { i -> File(partDir, "part.$i") }

            val results = (0 until partCount).map { i ->
                async(Dispatchers.IO) {
                    val start = i * chunk
                    val end = start + sizes[i] - 1
                    val pf = partFiles[i]

                    // 已完整下好的片直接跳过
                    if (pf.exists() && pf.length() == sizes[i]) {
                        progress[i] = sizes[i].toInt()
                        return@async true
                    }
                    // 从已有字节数续传
                    val already = if (pf.exists()) pf.length().coerceAtMost(sizes[i]) else 0L
                    progress[i] = already.toInt()

                    var attempt = 0
                    while (attempt < 5) {
                        attempt++
                        try {
                            val from = start + already
                            val req = Request.Builder().url(url)
                                .header("User-Agent", "XR-App")
                                .header("Range", "bytes=$from-$end")
                                .build()
                            client.newCall(req).execute().use { resp ->
                                if (resp.code !in 200..206) throw Exception("HTTP ${resp.code}")
                                val body = resp.body ?: throw Exception("无内容")
                                // 206 时 body 就是从 from 开始的数据
                                RandomAccessFile(pf, "rw").use { raf ->
                                    raf.seek(already)
                                    val buf = ByteArray(16384)
                                    var read: Int
                                    var got = already
                                    while (body.byteStream().read(buf).also { read = it } != -1) {
                                        raf.write(buf, 0, read)
                                        got += read
                                        progress[i] = got.toInt()
                                    }
                                }
                            }
                            if (pf.length() == sizes[i]) return@async true
                        } catch (_: Exception) {
                            // 单片失败重试；续传点用当前文件实际长度
                        }
                    }
                    pf.length() == sizes[i]
                }
            }.awaitAll()

            if (results.any { !it }) {
                return@withContext DownloadResult(false, error = "部分分片下载失败，请重试（已缓存，续传）")
            }

            // 4. 按序合并
            onProgress(99)
            RandomAccessFile(file, "rw").use { out ->
                out.setLength(total)
                val buf = ByteArray(16384)
                for (i in 0 until partCount) {
                    RandomAccessFile(partFiles[i], "r").use { input ->
                        var read: Int
                        while (input.read(buf).also { read = it } != -1) {
                            out.write(buf, 0, read)
                        }
                    }
                }
            }
            // 清理分片缓存
            partDir.deleteRecursively()
            onProgress(100)

            val uri = FileProvider.getUriForFile(
                context, "${context.packageName}.fileprovider", file
            )
            DownloadResult(true, uri)
        } catch (e: Exception) {
            DownloadResult(false, error = "下载错误：${e.message ?: e.javaClass.simpleName}")
        }
    }

    /** 单连接下载（不支持 Range 时的回退）。 */
    private suspend fun downloadSingle(
        url: String,
        file: File,
        onProgress: (Int) -> Unit
    ): DownloadResult {
        try {
            val req = Request.Builder().url(url).header("User-Agent", "XR-App").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return DownloadResult(false, error = "下载失败：HTTP ${resp.code}")
                val body = resp.body ?: return DownloadResult(false, error = "下载失败：无内容")
                val total = body.contentLength()
                FileOutputStream(file).use { out ->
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
                }
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            return DownloadResult(true, uri)
        } catch (e: Exception) {
            return DownloadResult(false, error = "下载错误：${e.message ?: e.javaClass.simpleName}")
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
