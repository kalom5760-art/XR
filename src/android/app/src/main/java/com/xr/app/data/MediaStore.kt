package com.xr.app.data

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.MediaStore as AndroidMediaStore
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MediaStore(private val context: Context) {

    data class MediaItem(
        val uri: String,
        val name: String,
        val sizeKb: Long,
        val type: String,
        val addedAt: Long
    )

    private val resolver: ContentResolver
        get() = context.contentResolver

    fun listImages(): List<MediaItem> = queryMedia(
        uri = AndroidMediaStore.Images.Media.EXTERNAL_CONTENT_URI,
        type = "image"
    )

    fun listVideos(): List<MediaItem> = queryMedia(
        uri = AndroidMediaStore.Video.Media.EXTERNAL_CONTENT_URI,
        type = "video"
    )

    private fun queryMedia(uri: Uri, type: String): List<MediaItem> {
        val projection = arrayOf(
            AndroidMediaStore.MediaColumns._ID,
            AndroidMediaStore.MediaColumns.DISPLAY_NAME,
            AndroidMediaStore.MediaColumns.SIZE,
            AndroidMediaStore.MediaColumns.DATE_ADDED
        )
        val sortOrder = "${AndroidMediaStore.MediaColumns.DATE_ADDED} DESC"
        val result = mutableListOf<MediaItem>()

        try {
            resolver.query(uri, projection, null, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(AndroidMediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndex(AndroidMediaStore.MediaColumns.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndex(AndroidMediaStore.MediaColumns.SIZE)
                val dateCol = cursor.getColumnIndex(AndroidMediaStore.MediaColumns.DATE_ADDED)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val name = if (nameCol >= 0) cursor.getString(nameCol) ?: "$type-$id" else "$type-$id"
                    val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    val date = if (dateCol >= 0) cursor.getLong(dateCol) else 0L
                    result.add(
                        MediaItem(
                            uri = Uri.withAppendedPath(uri, id.toString()).toString(),
                            name = name,
                            sizeKb = size / 1024L,
                            type = type,
                            addedAt = date
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            // 权限被拒绝：区别于“无文件”，UI 应在查询前申请存储/媒体权限。
        } catch (_: Exception) {
            // MediaStore may be unavailable on some devices; return whatever was collected.
        }
        return result
    }

    fun compressImage(uriString: String, maxPx: Int = 1280): String? {
        return try {
            val sourceUri = Uri.parse(uriString)
            val original = decodeSampledBitmap(sourceUri, maxPx, maxPx) ?: return null

            val ratio = minOf(maxPx.toFloat() / original.width, maxPx.toFloat() / original.height, 1f)
            val targetW = maxOf(1, (original.width * ratio).toInt())
            val targetH = maxOf(1, (original.height * ratio).toInt())
            val scaled = if (targetW != original.width || targetH != original.height) {
                Bitmap.createScaledBitmap(original, targetW, targetH, true)
            } else {
                original
            }

            val outFile = File(context.cacheDir, "compressed_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
                out.flush()
            }
            if (scaled !== original) scaled.recycle()
            original.recycle()
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeSampledBitmap(uri: Uri, reqW: Int, reqH: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        var w = bounds.outWidth
        var h = bounds.outHeight
        while (w > reqW || h > reqH) {
            sample *= 2
            w = bounds.outWidth / sample
            h = bounds.outHeight / sample
        }

        val decode = BitmapFactory.Options().apply { inSampleSize = sample }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decode) }
    }

    fun getInfo(): String {
        val images = listImages()
        val videos = listVideos()
        val cacheBytes = cacheSize(context.cacheDir)
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val newest = (images + videos).maxByOrNull { it.addedAt }?.addedAt
        val newestText = if (newest != null && newest > 0)
            fmt.format(Date(newest * 1000L)) else "无"
        return "图片 ${images.size} 张 · 视频 ${videos.size} 个 · 缓存 ${cacheBytes / 1024L} KB · 最近更新 $newestText"
    }

    private fun cacheSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var total = 0L
        dir.listFiles()?.forEach { f ->
            total += if (f.isDirectory) cacheSize(f) else f.length()
        }
        return total
    }
}
