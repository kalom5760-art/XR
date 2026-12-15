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

/** 真实模型客户端：走 OpenAI Chat Completions 兼容协议。
 *  Claude / Gemini / Lynkr 等只要提供 OpenAI 兼容端点 + Key 即可用。 */
class ModelClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    data class Message(val role: String, val content: String)
    data class Result(val ok: Boolean, val text: String, val error: String? = null)

    suspend fun chat(
        baseUrl: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<Message>,
        userText: String
    ): Result = withContext(Dispatchers.IO) {
        try {
            if (apiKey.isBlank()) {
                return@withContext Result(false, "", "尚未配置 API Key，请到设置里填写")
            }

            val messages = JSONArray()
            if (systemPrompt.isNotBlank()) {
                messages.put(JSONObject().put("role", "system").put("content", systemPrompt))
            }
            history.forEach { m ->
                messages.put(JSONObject().put("role", m.role).put("content", m.content))
            }
            messages.put(JSONObject().put("role", "user").put("content", userText))

            val body = JSONObject()
                .put("model", model)
                .put("messages", messages)
                .put("stream", false)
                .toString()

            val url = baseUrl.trim().trimEnd('/') + "/chat/completions"
            val request = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Content-Type", "application/json")
                .post(body.toRequestBody("application/json".toMediaType()))
                .build()

            val response = client.newCall(request).execute()
            val respBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                return@withContext Result(false, "", "HTTP ${response.code}: ${respBody.take(200)}")
            }

            val choices = JSONObject(respBody).optJSONArray("choices")
            val text = if (choices != null && choices.length() > 0) {
                choices.getJSONObject(0).optJSONObject("message")?.optString("content") ?: ""
            } else ""

            if (text.isBlank()) Result(false, "", "模型返回为空") else Result(true, text)
        } catch (e: Exception) {
            Result(false, "", "请求失败: ${e.message ?: e.javaClass.simpleName}")
        }
    }
}
