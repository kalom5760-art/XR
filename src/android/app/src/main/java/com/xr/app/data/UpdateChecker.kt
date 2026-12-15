package com.xr.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * 检查更新：版本随仓库 kalom5760-art/XR 走。
 * 读 GitHub Releases API 的最新 release；私有仓库需 token。
 */
class UpdateChecker {

    companion object {
        const val REPO_OWNER = "kalom5760-art"
        const val REPO_NAME = "XR"
        const val REPO_URL = "https://github.com/kalom5760-art/XR"
    }

    data class Release(
        val version: String,
        val notes: String,
        val apkUrl: String?,
        val pageUrl: String
    )

    data class Result(val ok: Boolean, val release: Release? = null, val error: String? = null)

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun latest(token: String): Result = withContext(Dispatchers.IO) {
        try {
            val url = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
            val b = Request.Builder().url(url)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "XR-App")
            if (token.isNotBlank()) b.header("Authorization", "Bearer $token")
            val resp = client.newCall(b.build()).execute()
            val body = resp.body?.string().orEmpty()
            when {
                resp.code == 404 -> return@withContext Result(false, error = "仓库暂无 Release，当前已是最新或尚未发布版本")
                resp.code == 401 -> return@withContext Result(false, error = "访问受限，请稍后重试")
                !resp.isSuccessful -> return@withContext Result(false, error = "检查失败：HTTP ${resp.code}")
            }
            val o = JSONObject(body)
            val tag = o.optString("tag_name").trim().trimStart('v')
            if (tag.isBlank()) return@withContext Result(false, error = "仓库暂无 Release")
            val notes = o.optString("body").ifBlank { "暂无更新说明" }
            var apkUrl: String? = null
            val assets = o.optJSONArray("assets")
            if (assets != null) for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.optString("name").endsWith(".apk")) {
                    apkUrl = a.optString("browser_download_url")
                    break
                }
            }
            Result(true, Release(tag, notes, apkUrl, o.optString("html_url").ifBlank { REPO_URL }))
        } catch (e: Exception) {
            Result(false, error = "网络错误：${e.message ?: e.javaClass.simpleName}")
        }
    }
}

/** 版本比较：a > b 返回正数。支持 0.1.0 这种三段式。 */
fun compareVersion(a: String, b: String): Int {
    val pa = a.trim().trimStart('v').split('.').map { it.toIntOrNull() ?: 0 }
    val pb = b.trim().trimStart('v').split('.').map { it.toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(pa.size, pb.size)) {
        val x = pa.getOrElse(i) { 0 }
        val y = pb.getOrElse(i) { 0 }
        if (x != y) return x - y
    }
    return 0
}
