package com.xr.app.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * 屏幕智能体：用户说人话任务（"帮我打开微信"），
 * 循环执行 [读屏 → 模型决策下一步 → 执行手势 → 验证]，最多 8 轮。
 *
 * 决策模型用 ModelClient（OpenAI 兼容，复用用户配置的 Key/端点）。
 * 没配模型时降级为纯文本匹配模式（能点按钮、打开 App，但不会推理）。
 */
class ScreenAgent(
    private val modelClient: ModelClient,
    private val store: SettingsStore
) {

    data class AgentStep(val name: String, val elapsedMs: Long, val ok: Boolean, val detail: String = "")
    data class AgentResult(val ok: Boolean, val steps: List<AgentStep>, val finalMessage: String)

    companion object {
        private const val SYSTEM_PROMPT = """你是一个手机屏幕自动化智能体。你会看到当前屏幕上的可交互控件列表（带编号、文本、坐标）。
根据用户的任务，决定下一步动作，只输出一个 JSON 对象，不要输出任何其他内容：
{"action":"tap","target":"控件文本或编号"} —— 点击对应控件
{"action":"input","target":"控件文本","content":"要输入的文字"} —— 向输入框输入
{"action":"swipe_up"} —— 向上滑动屏幕
{"action":"back"} —— 按返回键
{"action":"home"} —— 回到主屏
{"action":"done","summary":"任务完成情况"} —— 任务已完成
{"action":"fail","summary":"失败原因"} —— 无法完成
规则：
- target 用屏幕列表里出现的原文，或编号（如 #3）
- 一次只输出一个动作，等执行结果后再决定
- 任务完成立即输出 done，不要多余操作"""
    }

    /** 执行用户任务。onStep 每步回调（UI 展示用）。 */
    suspend fun run(
        task: String,
        onStep: (AgentStep) -> Unit
    ): AgentResult {
        val steps = mutableListOf<AgentStep>()
        val t0 = System.currentTimeMillis()

        fun record(name: String, ok: Boolean, detail: String = "") {
            val s = AgentStep(name, System.currentTimeMillis() - t0, ok, detail)
            steps.add(s)
            onStep(s)
        }

        if (!ScreenControlService.isReady()) {
            record("检查服务", false)
            return AgentResult(false, steps, "屏幕控制未授权：请到「设置 → 屏幕控制」开启后重试。")
        }

        // 1. 读屏
        var nodes = ScreenControlService.readScreen()
        record("读取屏幕（${nodes.size} 个控件）", nodes.isNotEmpty())

        if (nodes.isEmpty()) {
            return AgentResult(false, steps, "屏幕上没有可交互的控件，无法开始。")
        }

        // 2. 决策循环
        val useModel = store.apiKey.isNotBlank() && store.customModel.isNotBlank()
        repeat(8) { round ->
            val decision: JSONObject = if (useModel) {
                val screenText = formatScreen(nodes)
                val result = modelClient.chat(
                    baseUrl = store.baseUrl,
                    apiKey = store.apiKey,
                    model = store.customModel,
                    systemPrompt = SYSTEM_PROMPT,
                    history = emptyList(),
                    userText = "任务：$task\n\n当前屏幕（第 ${round + 1} 轮）：\n$screenText"
                )
                if (!result.ok) {
                    record("模型决策", false, result.error ?: "")
                    return AgentResult(false, steps, "模型调用失败：${result.error}。可在「设置→模型」检查配置。")
                }
                parseDecision(result.text)
            } else {
                // 降级：纯文本匹配模式
                fallbackDecision(task, nodes)
            }

            when (decision.optString("action")) {
                "tap" -> {
                    val target = decision.optString("target")
                    val ok = doTap(target, nodes)
                    record("点击「${target.take(12)}」", ok)
                    if (!ok && round == 7) return AgentResult(false, steps, "连续点击失败，任务中止。")
                    kotlinx.coroutines.delay(600)
                    nodes = ScreenControlService.readScreen()
                }
                "input" -> {
                    val target = decision.optString("target")
                    val content = decision.optString("content")
                    val ok = ScreenControlService.instance?.inputText(target, content) == true
                    record("输入「${content.take(10)}」", ok)
                    kotlinx.coroutines.delay(400)
                    nodes = ScreenControlService.readScreen()
                }
                "swipe_up" -> {
                    ScreenControlService.instance?.swipe(540f, 2000f, 540f, 600f)
                    record("向上滑动", true)
                    kotlinx.coroutines.delay(600)
                    nodes = ScreenControlService.readScreen()
                }
                "back" -> {
                    ScreenControlService.instance?.goBack()
                    record("按返回", true)
                    kotlinx.coroutines.delay(600)
                    nodes = ScreenControlService.readScreen()
                }
                "home" -> {
                    ScreenControlService.instance?.goHome()
                    record("回到主屏", true)
                    kotlinx.coroutines.delay(800)
                    nodes = ScreenControlService.readScreen()
                }
                "done" -> {
                    record("任务完成", true)
                    return AgentResult(true, steps, decision.optString("summary").ifBlank { "任务已完成。" })
                }
                "fail" -> {
                    record("任务失败", false)
                    return AgentResult(false, steps, decision.optString("summary").ifBlank { "无法完成任务。" })
                }
                else -> {
                    record("无法解析决策", false)
                    return AgentResult(false, steps, "模型返回了无法理解的指令，任务中止。")
                }
            }
        }

        return AgentResult(false, steps, "执行了 8 轮仍未完成任务，已停止。")
    }

    private fun formatScreen(nodes: List<ScreenControlService.Companion.ScreenNode>): String {
        return nodes.take(40).mapIndexed { i, n ->
            val label = n.text.ifBlank { n.desc }.ifBlank { n.className.substringAfterLast('.') }
            val tag = if (n.clickable) "可点" else "显示"
            "#${i} [$tag] \"$label\" 坐标(${n.bounds.centerX()},${n.bounds.centerY()})"
        }.joinToString("\n")
    }

    private fun parseDecision(text: String): JSONObject {
        return try {
            // 模型可能带 ```json 包裹，剥掉
            val cleaned = text.trim()
                .removePrefix("```json").removePrefix("```")
                .removeSuffix("```").trim()
            JSONObject(cleaned)
        } catch (e: Exception) {
            JSONObject().put("action", "unknown")
        }
    }

    /** 无模型时的降级决策：纯文本匹配（打开App / 点击 / 返回）。 */
    private fun fallbackDecision(task: String, nodes: List<ScreenControlService.Companion.ScreenNode>): JSONObject {
        // 任务里有明确要点的文字？直接点它
        for (n in nodes) {
            val label = n.text.ifBlank { n.desc }
            if (label.isNotBlank() && task.contains(label, ignoreCase = true) && n.clickable) {
                return JSONObject().put("action", "tap").put("target", label)
            }
        }
        // 任务像"打开xx"且屏幕上没有 → 回主屏（桌面有图标）
        if (task.contains("打开") || task.contains("open")) {
            return JSONObject().put("action", "home")
        }
        return JSONObject().put("action", "fail").put("summary", "降级模式无法理解此任务（未配置模型时只能点击屏幕上与任务文字匹配的控件）。")
    }

    /** 执行点击：优先按文本找，找不到解析 #N 编号坐标点。 */
    private suspend fun doTap(target: String, nodes: List<ScreenControlService.Companion.ScreenNode>): Boolean {
        if (ScreenControlService.instance?.clickByText(target) == true) return true
        // 编号模式 #3
        val idx = target.removePrefix("#").toIntOrNull()
        if (idx != null && idx in nodes.indices) {
            val r = nodes[idx].bounds
            ScreenControlService.instance?.tap(r.exactCenterX(), r.exactCenterY())
            return true
        }
        return false
    }
}
