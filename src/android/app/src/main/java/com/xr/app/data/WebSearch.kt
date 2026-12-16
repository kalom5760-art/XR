package com.xr.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * 联网搜索：基于 Tavily Search API（真正的搜索服务，返回结构化 title/url/content）。
 *
 * API Key 由用户在「设置 → 联网搜索」里配置，存 SettingsStore。
 * 未配置 key 时明确返回错误，不降级到爬网页 HTML（那是不可靠的假搜索）。
 *
 * 接口（已实测确认）：
 *   POST https://api.tavily.com/search
 *   Body {"api_key":..,"query":..,"search_depth":"basic","max_results":5}
 *   响应 {"results":[{"title":..,"url":..,"content":..}],"answer":..}
 */
class WebSearch(private val store: SettingsStore) {

    data class Item(val title: String, val url: String, val content: String)
    data class Result(val ok: Boolean, val items: List<Item> = emptyList(), val answer: String = "", val error: String? = null)

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun search(query: String): Result = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext Result(false, error = "搜索词为空")

        val key = store.searchApiKey.trim()
        if (key.isEmpty()) {
            return@withContext Result(false, error = "未配置搜索 API Key，请到「设置 → 联网搜索」填写 Tavily API Key")
        }

        try {
            val json = JSONObject()
                .put("api_key", key)
                .put("query", q)
                .put("search_depth", "basic")
                .put("max_results", 5)
                .put("include_answer", true)
            val body = json.toString().toRequestBody("application/json".toMediaType())
            val req = Request.Builder()
                .url("https://api.tavily.com/search")
                .post(body)
                .header("User-Agent", "XR-App/1.0")
                .build()

            client.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val msg = runCatching {
                        JSONObject(text).optString("message").ifBlank { "HTTP ${resp.code}" }
                    }.getOrDefault("HTTP ${resp.code}")
                    return@withContext Result(false, error = "搜索失败：$msg")
                }
                val root = JSONObject(text)
                val items = mutableListOf<Item>()
                root.optJSONArray("results")?.let { arr: JSONArray ->
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        items.add(Item(
                            o.optString("title"),
                            o.optString("url"),
                            o.optString("content")
                        ))
                    }
                }
                val answer = root.optString("answer")
                if (items.isEmpty() && answer.isBlank()) {
                    return@withContext Result(false, error = "未找到相关结果")
                }
                Result(true, items, answer)
            }
        } catch (e: Exception) {
            Result(false, error = "网络错误：${e.message ?: e.javaClass.simpleName}")
        }
    }

    /** 拼成注入模型的结构化上下文：标题 + 链接 + 摘要。 */
    suspend fun searchContext(query: String): String {
        val r = search(query)
        if (!r.ok) return ""
        val sb = StringBuilder("【联网搜索结果】\n")
        if (r.answer.isNotBlank()) sb.append("摘要：${r.answer}\n")
        r.items.forEachIndexed { i, it ->
            sb.append("${i + 1}. ${it.title}\n   ${it.url}\n   ${it.content.take(400)}\n")
        }
        return sb.toString()
    }
}
