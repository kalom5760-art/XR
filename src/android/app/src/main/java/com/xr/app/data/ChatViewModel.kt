package com.xr.app.data

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import com.xr.app.data.DeviceTools
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** 对话状态：真实消息列表 + 持久化 + 调模型。 */
class ChatViewModel(private val store: SettingsStore, private val tools: DeviceTools? = null) {
    // 对话→工具调用链：由 ToolPlan 逐步执行真实设备能力
    private var toolPlan: ToolPlan? = null
    fun attachPlan(p: ToolPlan) { toolPlan = p }

    // 本机技能摘要，由 ChatScreen 从 SkillManager 加载后注入 system prompt
    var skillsContext: String = ""

    data class UiMessage(
        val role: String,
        val text: String,
        val isError: Boolean = false,
        val steps: List<ToolPlan.Step> = emptyList(),
        val stepsRunning: Boolean = false,
        val answer: String = ""
    )

    val messages = mutableStateListOf<UiMessage>()
    var isThinking = false

    private val modelClient = ModelClient()
    private val webSearch = WebSearch(store)
    private var scope: CoroutineScope? = null

    fun bind(scope: CoroutineScope) { this.scope = scope }

    fun load() {
        runCatching {
            val arr = JSONArray(store.chatHistory)
            messages.clear()
            // 性能设置真生效：省电模式只加载最近 10 条历史，减少内存与渲染开销
            val limit = when (store.performance) {
                "省电" -> 10
                "性能" -> Int.MAX_VALUE
                else -> 50 // 自动
            }
            val start = maxOf(0, arr.length() - limit)
            for (i in start until arr.length()) {
                val o = arr.getJSONObject(i)
                messages.add(UiMessage(o.optString("role"), o.optString("content")))
            }
        }
    }

    fun send(text: String, onDone: () -> Unit = {}) {
        val trimmed = text.trim()
        if (trimmed.isBlank() || isThinking) return

        messages.add(UiMessage("user", trimmed))
        persist()

        // 对话→工具：命中本地工具意图时，显示"思考中"→逐步执行步骤→折叠成气泡
        val plan = toolPlan
        if (plan != null && plan.supports(trimmed)) {
            isThinking = true
            val idx = messages.size
            messages.add(UiMessage("assistant", "", steps = emptyList(), stepsRunning = true))
            scope?.launch(Dispatchers.Main) {
                val collected = mutableListOf<ToolPlan.Step>()
                val result = plan.execute(trimmed) { s ->
                    collected.add(s)
                    // 逐步刷新：每完成一步，更新这条消息的步骤列表
                    if (idx < messages.size) {
                        messages[idx] = messages[idx].copy(steps = collected.toList(), stepsRunning = true)
                    }
                }
                if (idx < messages.size) {
                    messages[idx] = messages[idx].copy(
                        text = result.finalAnswer,
                        steps = result.steps,
                        stepsRunning = false,
                        answer = result.finalAnswer
                    )
                }
                isThinking = false
                persist()
                onDone()
            }
            return
        }

        // 没配置模型标识时不发请求，明确提示用户
        if (store.customModel.isBlank()) {
            messages.add(UiMessage("assistant", "请先到「设置 → 模型」填写模型标识。", isError = true))
            persist()
            onDone()
            return
        }

        val historySnapshot = messages.filter { !it.isError && it.text.isNotBlank() }
            .map { ModelClient.Message(it.role, it.text) }

        isThinking = true
        messages.add(UiMessage("assistant", "", isError = false)) // 占位，显示"思考中"

        scope?.launch(Dispatchers.Main) {
            val model = resolveModel(store)

            // 注入本机技能摘要 + 联网搜索上下文
            val effectiveSystem = StringBuilder(store.systemPrompt)
            if (skillsContext.isNotBlank()) {
                effectiveSystem.append("\n\n").append(skillsContext)
            }
            if (shouldSearch(trimmed)) {
                val ctx = webSearch.searchContext(trimmed)
                if (ctx.isNotBlank()) effectiveSystem.append("\n\n").append(ctx)
            }

            val result = modelClient.chat(
                baseUrl = resolveBaseUrl(store, store.model),
                apiKey = store.apiKey,
                model = model,
                systemPrompt = effectiveSystem.toString(),
                history = historySnapshot.dropLast(1), // 占位回复不算历史
                userText = trimmed
            )
            // 移除占位
            if (messages.isNotEmpty() && messages.last().text.isBlank()) messages.removeAt(messages.lastIndex)

            if (result.ok) {
                messages.add(UiMessage("assistant", result.text))
                // 语音朗读：设置里语音非"关闭"时朗读回复
                if (store.voice != "关闭") tools?.speak(result.text, store.voice)
            } else {
                messages.add(UiMessage("assistant", result.error ?: "出错了", isError = true))
            }
            isThinking = false
            persist()
            onDone()
        }
    }

    /** 显示定时闹钟提醒（到点由 MainActivity 传入）。 */
    fun showReminder(text: String) {
        messages.add(UiMessage("assistant", text))
    }

    fun clear() {
        messages.clear()
        store.clearMemory()
    }

    fun refreshFromStore() {
        // 记忆被外部清空后同步
        if (store.memoryCount == 0 && messages.isNotEmpty()) messages.clear()
    }

    private fun persist() {
        val arr = JSONArray()
        messages.filter { !it.isError && it.text.isNotBlank() }.forEach { m ->
            arr.put(JSONObject().put("role", m.role).put("content", m.text))
        }
        store.chatHistory = arr.toString()
    }

    /** 是否对本次提问联网搜索。 */
    private fun shouldSearch(text: String): Boolean {
        return when (store.searchMode) {
            "始终开启" -> true
            "始终关闭" -> false
            else -> { // 默认：命中搜索意图才搜
                val kw = listOf("搜索", "查", "新闻", "最新", "今天", "天气", "多少钱", "怎么样", "?", "？", "搜一下", "查找", "谁是", "什么时候")
                kw.any { text.contains(it, ignoreCase = true) }
            }
        }
    }

    // 完全由用户在设置里填的端点与模型标识决定（BYO：自带模型）
    private fun resolveBaseUrl(store: SettingsStore, model: String): String =
        store.baseUrl.ifBlank { "https://api.openai.com/v1" }

    private fun resolveModel(store: SettingsStore): String = store.customModel.trim()
}
