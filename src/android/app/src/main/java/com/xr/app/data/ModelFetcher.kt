package com.xr.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * 从 OpenAI 兼容端点真实拉取可用模型列表：GET {baseUrl}/models。
 * 返回模型 id 列表；失败时带明确错误，不写死任何模型。
 */
class ModelFetcher {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    data class FetchResult(
        val ok: Boolean,
        val models: List<String> = emptyList(),
        val error: String? = null
    )

    suspend fun fetch(baseUrl: String, apiKey: String): FetchResult = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank()) return@withContext FetchResult(false, error = "请先填写接口地址")
        if (apiKey.isBlank()) return@withContext FetchResult(false, error = "请先填写 API Key")
        try {
            val url = baseUrl.trim().trimEnd('/') + "/models"
            val req = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Accept", "application/json")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext FetchResult(false, error = "HTTP ${resp.code}: ${body.take(160)}")
                }
                val root = JSONObject(body)
                val arr: JSONArray? = root.optJSONArray("data")
                if (arr == null) return@withContext FetchResult(false, error = "响应中无 data 字段")
                val models = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.optString("id")?.let { id ->
                        if (id.isNotBlank()) models.add(id)
                    }
                }
                models.sort()
                if (models.isEmpty()) FetchResult(false, error = "服务返回了空模型列表")
                else FetchResult(true, models)
            }
        } catch (e: Exception) {
            FetchResult(false, error = "连接失败：${e.message ?: e.javaClass.simpleName}")
        }
    }
}
