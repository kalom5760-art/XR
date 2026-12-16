package com.xr.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 工具执行计划：把一个用户意图拆成多个可见步骤。
 * 每步有名字与真实耗时，逐步执行；UI 上先逐步展示，完成后压缩成可展开气泡。
 */
class ToolPlan(val context: Context) {

    data class Step(val name: String, val elapsedMs: Long, val ok: Boolean, val error: String? = null)
    data class PlanResult(
        val handled: Boolean,
        val steps: List<Step>,
        val finalAnswer: String
    )

    private val phone = PhoneTools(context)
    private val guard = PermissionGuard(SettingsStore.get(context))
    private val notifier = AppNotifier(context)
    private val sandbox = Sandbox(context)
    private val web = WebSearch(SettingsStore.get(context))

    /** 判断用户意图是否被本计划支持（无需模型）。 */
    fun supports(text: String): Boolean = planFor(text) != null

    /** 逐步执行一个意图；回调 onStep 在每步完成后调用（主线程safe）。 */
    suspend fun execute(
        text: String,
        onStep: (Step) -> Unit
    ): PlanResult = withContext(Dispatchers.IO) {
        val stepsDef = planFor(text) ?: return@withContext PlanResult(false, emptyList(), "")
        val results = mutableListOf<Step>()

        // 只记录真实动作步骤；耗时是真耗时，没有任何占位 { true } 步骤或下限垫高
        fun step(name: String, block: () -> Boolean): Boolean {
            val t0 = System.currentTimeMillis()
            val result = runCatching { block() }
            val ok = result.getOrDefault(false)
            val err = result.exceptionOrNull()?.message
            val elapsed = System.currentTimeMillis() - t0
            val s = Step(name, elapsed, ok, err)
            results.add(s)
            onStep(s)
            return ok
        }

        val answer: String
        when (stepsDef) {
            "vibrate" -> {
                val dur = extractSeconds(text) ?: 300L
                val durLabel = if (dur < 1000) "${dur}ms" else "${dur / 1000}s"
                val ok = step("调用振动器 $durLabel") {
                    if (!guard.allow("振动")) return@step false
                    phone.vibrate(dur); true
                }
                answer = if (ok) "已让设备振动 $durLabel。" else "振动失败：工具权限禁止或设备不支持。"
            }
            "flashlight" -> {
                val enable = !contains(text, "关闭", "关掉", "关灯", "off")
                val ok = step(if (enable) "打开手电筒" else "关闭手电筒") {
                    guard.allow("手电筒") && phone.toggleFlashlight(enable)
                }
                answer = if (ok) "手电筒已${if (enable) "打开" else "关闭"}。" else "手电筒操作失败：权限禁止或设备不支持。"
            }
            "clipboard_read" -> {
                var value: String? = null
                val ok = step("读取系统剪贴板") {
                    if (!guard.allow("剪贴板读取")) return@step false
                    value = phone.readClipboard(); true
                }
                answer = when {
                    !ok -> "读取剪贴板失败：工具权限禁止。"
                    value.isNullOrEmpty() -> "剪贴板是空的。"
                    else -> "剪贴板内容是：$value"
                }
            }
            "notify" -> {
                val ok = step("发送测试通知") {
                    guard.allow("通知") && notifier.test()
                }
                answer = if (ok) "已发送一条测试通知。" else "通知发送失败：权限未授予或系统拒绝。"
            }
            "shell" -> {
                val cmd = extractAfter(text, listOf("执行", "运行", "shell", "终端")) ?: text.trim()
                var out = ""
                val ok = step("执行命令 $cmd") {
                    val r = sandbox.run(cmd); out = r.output; r.ok
                }
                answer = if (ok) "命令执行完毕：\n$out" else "命令执行失败：$out"
            }
            "search" -> {
                val q = extractAfter(text, listOf("搜索", "搜一下", "查", "search")) ?: text.trim()
                // 先在协程里拿真实结果，再记录为一个真实步骤（耗时含实际请求）
                val t0 = System.currentTimeMillis()
                val snippets = web.searchContext(q)
                val elapsed = System.currentTimeMillis() - t0
                val ok = snippets.isNotBlank()
                val s = Step("请求 Tavily 搜索 API", elapsed, ok)
                results.add(s); onStep(s)
                answer = if (ok) snippets else "搜索失败：未配置 Tavily API Key 或网络不可用。请到「设置 → 联网搜索」填写 Key。"
            }
            "settings" -> {
                val ok = step("打开系统设置") { phone.openSettings(); true }
                answer = if (ok) "正在打开系统设置。" else "打开设置失败。"
            }
            else -> answer = "未识别的指令。"
        }

        PlanResult(true, results, answer)
    }

    private fun planFor(text: String): String? = when {
        has(text, "振动", "震动", "抖一下", "vibrate") -> "vibrate"
        has(text, "手电筒", "闪光灯", "开灯", "关灯", "flashlight", "torch") -> "flashlight"
        has(text, "读剪贴板", "读取剪贴板", "剪贴板内容", "clipboard") -> "clipboard_read"
        has(text, "发通知", "测试通知", "通知一下") -> "notify"
        has(text, "执行", "运行", "shell", "终端") ||
            text.trim().lowercase() in setOf("pwd", "ls", "date", "whoami") -> "shell"
        has(text, "搜索", "搜一下", "查一下", "search") -> "search"
        has(text, "打开设置", "系统设置", "去设置") -> "settings"
        else -> null
    }

    private fun has(text: String, vararg keys: String) = keys.any { text.contains(it, ignoreCase = true) }
    private fun contains(text: String, vararg keys: String) = has(text, *keys)
    private fun extractAfter(text: String, keys: List<String>): String? {
        for (k in keys) {
            val i = text.indexOf(k, ignoreCase = true)
            if (i >= 0) {
                val r = text.substring(i + k.length).trim(' ', '：', ':', '，', ',', '。')
                if (r.isNotBlank()) return r
            }
        }
        return null
    }
    private fun extractSeconds(text: String): Long? {
        Regex("(\\d+)\\s*秒").find(text)?.let { return (it.groupValues[1].toLongOrNull() ?: 1) * 1000L }
        // 中文数字：三秒钟 / 两秒 / 十秒
        val cn = mapOf('零' to 0, '一' to 1, '二' to 2, '两' to 2, '三' to 3, '四' to 4,
            '五' to 5, '六' to 6, '七' to 7, '八' to 8, '九' to 9, '十' to 10)
        Regex("([零一二两三四五六七八九十]+)\\s*秒").find(text)?.let { m ->
            val s = m.groupValues[1]
            val n = if (s.length == 1) cn[s[0]] else null
            if (n != null) return n * 1000L
        }
        return null
    }
}
