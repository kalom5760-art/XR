package com.xr.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * 联网搜索：给对话注入搜索结果。
 * 优先使用 DuckDuckGo Instant Answer API（无需 key），结果为空时回退抓取 Bing 搜索页 HTML。
 * 仅依赖项目已有的 okhttp3、org.json、kotlinx.coroutines。
 */
class WebSearch {

    data class Result(
        val ok: Boolean,
        val snippets: String = "",
        val error: String? = null
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    /**
     * 执行搜索。全程运行在 Dispatchers.IO，任何异常都被捕获，不会向外抛出。
     */
    suspend fun search(query: String): Result = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext Result(false, error = "搜索词为空")

        val encoded = try {
            URLEncoder.encode(q, "UTF-8")
        } catch (e: Exception) {
            return@withContext Result(false, error = "参数编码失败：${e.message ?: e.javaClass.simpleName}")
        }

        // 1) DuckDuckGo Instant Answer API（无需 key）
        try {
            val url = "https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val snippets = parseDuckDuckGo(body)
                    if (snippets.isNotBlank()) {
                        return@withContext Result(true, snippets = snippets)
                    }
                }
            }
        } catch (e: Exception) {
            // 失败则继续走 Bing fallback
        }

        // 2) Bing 搜索页 HTML 兜底
        try {
            val url = "https://www.bing.com/search?q=$encoded"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "text/html")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result(false, error = "搜索失败：HTTP ${resp.code}")
                }
                val body = resp.body?.string().orEmpty()
                val snippets = parseBing(body)
                if (snippets.isNotBlank()) {
                    return@withContext Result(true, snippets = snippets)
                }
                return@withContext Result(false, error = "未找到相关结果")
            }
        } catch (e: Exception) {
            return@withContext Result(false, error = "网络错误：${e.message ?: e.javaClass.simpleName}")
        }
    }

    /**
     * 返回适合注入模型 prompt 的文本；失败返回空字符串。
     */
    suspend fun searchContext(query: String): String {
        val r = search(query)
        return if (r.ok && r.snippets.isNotBlank()) {
            "【联网搜索结果】\n${r.snippets}"
        } else {
            ""
        }
    }

    private fun parseDuckDuckGo(json: String): String {
        if (json.isBlank()) return ""
        val parts = mutableListOf<String>()
        try {
            val root = JSONObject(json)
            val abstractText = root.optString("AbstractText").trim()
            if (abstractText.isNotBlank()) parts.add(abstractText)

            val topics = root.optJSONArray("RelatedTopics")
            if (topics != null) {
                for (i in 0 until topics.length()) {
                    if (parts.size >= MAX_SNIPPETS) break
                    val item = topics.optJSONObject(i) ?: continue
                    val text = item.optString("Text").trim()
                    if (text.isNotBlank()) {
                        parts.add(text)
                    } else {
                        // 有些条目是分组，里面还有 Topics 子数组
                        val sub = item.optJSONArray("Topics")
                        if (sub != null) {
                            for (j in 0 until sub.length()) {
                                if (parts.size >= MAX_SNIPPETS) break
                                val s = sub.optJSONObject(j)?.optString("Text")?.trim().orEmpty()
                                if (s.isNotBlank()) parts.add(s)
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            return ""
        }
        return parts.take(MAX_SNIPPETS).joinToString("\n") { "- $it" }
    }

    private fun parseBing(html: String): String {
        if (html.isBlank()) return ""
        val parts = mutableListOf<String>()
        val pRegex = Regex("<p(?=[\\s>])[^>]*>([\\s\\S]*?)</p>", RegexOption.IGNORE_CASE)
        val h2Regex = Regex("<h2(?=[\\s>])[^>]*>([\\s\\S]*?)</h2>", RegexOption.IGNORE_CASE)

        fun collect(regex: Regex) {
            for (m in regex.findAll(html)) {
                if (parts.size >= MAX_SNIPPETS) break
                val text = stripTags(m.groupValues[1])
                if (text.length >= 12) parts.add(text)
            }
        }

        collect(pRegex)
        if (parts.isEmpty()) collect(h2Regex)
        return parts.take(MAX_SNIPPETS).joinToString("\n") { "- $it" }
    }

    private fun stripTags(raw: String): String {
        return raw
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    companion object {
        private const val USER_AGENT = "Mozilla/5.0 (Android; XR-App) WebSearch/1.0"
        private const val MAX_SNIPPETS = 5

        /** 无需额外配置（API 无 key）。 */
        fun isConfigured(): Boolean = true
    }
}
