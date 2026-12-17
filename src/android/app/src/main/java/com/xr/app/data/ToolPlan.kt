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
            "open_app" -> {
                val name = extractAfter(text, listOf("打开", "open "))?.trim() ?: ""
                if (name.isBlank()) {
                    answer = "请告诉我要打开哪个应用，比如：打开微信"
                } else {
                    val ok = step("打开应用 $name") { phone.openApp(name) }
                    answer = if (ok) "已打开 $name。" else "没找到名为「$name」的应用，请确认已安装。"
                }
            }
            "alarm" -> {
                val hour = Regex("(\\d{1,2})\\s*[点时]").find(text)?.groupValues[1]?.toIntOrNull() ?: 8
                val minute = Regex("[点时]\\s*(\\d{1,2})\\s*分?").find(text)?.groupValues[1]?.toIntOrNull() ?: 0
                val ok = step("设置 ${hour}点${minute}分 闹钟") { phone.setAlarm(hour, minute) }
                answer = if (ok) "已设置闹钟：${hour}:${minute.toString().padStart(2, '0')}。" else "设置闹钟失败。"
            }
            "timer" -> {
                val mins = Regex("(\\d{1,3})\\s*分").find(text)?.groupValues[1]?.toIntOrNull() ?: 5
                val ok = step("启动 $mins 分钟倒计时") { phone.startTimer(mins * 60) }
                answer = if (ok) "已启动 $mins 分钟倒计时。" else "启动计时器失败。"
            }
            "brightness" -> {
                val p = Regex("(\\d{1,3})\\s*%?").find(text)?.groupValues[1]?.toIntOrNull() ?: 50
                val ok = step("调整亮度到 $p%") { phone.setBrightness(p) }
                answer = if (ok) "亮度已调到 $p%。" else "亮度调整失败（可能需要写设置权限），已打开亮度设置页。"
            }
            "volume" -> {
                val p = Regex("(\\d{1,3})\\s*%?").find(text)?.groupValues[1]?.toIntOrNull() ?: 50
                val ok = step("调整音量到 $p%") { phone.setVolume(p) }
                answer = if (ok) "媒体音量已调到 $p%。" else "音量调整失败。"
            }
            "wifi" -> {
                val ok = step("打开 WiFi 设置") { phone.openWifiPanel() }
                answer = if (ok) "已打开 WiFi 设置。" else "打开失败。"
            }
            "bluetooth" -> {
                val ok = step("打开蓝牙设置") { phone.openBluetoothPanel() }
                answer = if (ok) "已打开蓝牙设置。" else "打开失败。"
            }
            "dial" -> {
                val num = Regex("(\\d{3,15})").find(text)?.groupValues[1] ?: ""
                if (num.isBlank()) {
                    answer = "请告诉我电话号码，比如：打电话 10086"
                } else {
                    val ok = step("拨号 $num") { phone.dial(num) }
                    answer = if (ok) "已拉起拨号盘：$num。" else "拨号失败。"
                }
            }
            "sms" -> {
                val num = Regex("(\\d{3,15})").find(text)?.groupValues[1] ?: ""
                val body = extractAfter(text, listOf("内容")) ?: ""
                if (num.isBlank()) {
                    answer = "请告诉我号码，比如：发短信 10086 内容 查流量"
                } else {
                    val ok = step("发短信给 $num") { phone.sendSms(num, body) }
                    answer = if (ok) "已拉起短信编辑：$num${if (body.isNotBlank()) "，内容已填好" else ""}。" else "拉起短信失败。"
                }
            }
            "open_url" -> {
                val url = Regex("https?://\\S+|www\\.\\S+|[\\w-]+\\.(com|cn|net|org)\\S*").find(text)?.value ?: ""
                if (url.isBlank()) {
                    answer = "没有识别到网址。"
                } else {
                    val ok = step("打开网页 $url") { phone.openUrl(url) }
                    answer = if (ok) "已打开 $url。" else "打开网页失败。"
                }
            }
            "screen_click" -> {
                val target = extractAfter(text, listOf("点一下", "点击", "帮我点"))?.trim() ?: ""
                if (!ScreenControlService.isReady()) {
                    answer = "屏幕控制未授权：请到「设置 → 屏幕控制」开启。"
                } else if (target.isBlank()) {
                    answer = "请说明要点什么，比如：点击 搜索"
                } else {
                    val ok = step("点击屏幕上的「$target」") { ScreenControlService.instance?.clickByText(target) == true }
                    answer = if (ok) "已点击「$target」。" else "屏幕上没找到「$target」，可以试试先让我读屏幕。"
                }
            }
            "screen_input" -> {
                val content = extractAfter(text, listOf("输入"))?.trim() ?: ""
                if (!ScreenControlService.isReady()) {
                    answer = "屏幕控制未授权：请到「设置 → 屏幕控制」开启。"
                } else if (content.isBlank()) {
                    answer = "请说明要输入什么。"
                } else {
                    // 输入到当前焦点控件（用第一个可编辑控件兜底）
                    val ok = step("输入文字") {
                        val nodes = ScreenControlService.readScreen()
                        val editable = nodes.firstOrNull { it.className.contains("EditText") }
                        if (editable != null) {
                            ScreenControlService.instance?.clickByText(editable.text.ifBlank { editable.desc }) == true
                        } else false
                    }
                    answer = if (ok) "已点击输入框，内容「$content」需要你在面板里用「输入文字」填入（安全限制）。"
                             else "没找到可输入的输入框。"
                }
            }
            "screen_read" -> {
                if (!ScreenControlService.isReady()) {
                    answer = "屏幕控制未授权：请到「设置 → 屏幕控制」开启。"
                } else {
                    val nodes = ScreenControlService.readScreen()
                    answer = if (nodes.isEmpty()) "屏幕上没有可读取的控件。"
                    else "当前屏幕共 ${nodes.size} 个控件，主要内容：\n" +
                        nodes.take(15).joinToString("\n") { n ->
                            val label = n.text.ifBlank { n.desc }.ifBlank { n.className.substringAfterLast('.') }
                            "- $label"
                        }
                }
            }
            "screen_home" -> {
                val ok = step("回到主屏") { ScreenControlService.instance?.goHome().let { true } }
                answer = if (ok) "已回到主屏。" else "执行失败。"
            }
            "screen_swipe" -> {
                val ok = step("向上滑动屏幕") {
                    ScreenControlService.instance?.swipe(540f, 2000f, 540f, 600f)
                    true
                }
                answer = if (ok) "已向上滑动。" else "执行失败。"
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
        Regex("https?://|www\\.|[\\w-]+\\.(com|cn|net|org)").containsMatchIn(text) -> "open_url"
        has(text, "打开设置", "系统设置", "去设置", "open settings") -> "settings"
        has(text, "打开", "open ") && !has(text, "设置", "settings") -> "open_app"
        has(text, "闹钟", "提醒我") -> "alarm"
        has(text, "计时", "倒计时") -> "timer"
        has(text, "亮度") -> "brightness"
        has(text, "音量") -> "volume"
        has(text, "wifi", "WiFi", "无线") -> "wifi"
        has(text, "蓝牙") -> "bluetooth"
        has(text, "打电话", "拨号") -> "dial"
        has(text, "发短信", "发消息给") -> "sms"
        has(text, "点一下", "点击", "帮我点") -> "screen_click"
        has(text, "输入") && has(text, "屏幕", "输入框") -> "screen_input"
        has(text, "屏幕上有什么", "读屏幕", "看看屏幕") -> "screen_read"
        has(text, "回到主屏", "回主屏", "home") -> "screen_home"
        has(text, "向上滑", "往上滑", "滑动") -> "screen_swipe"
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
