package com.xr.app.data

import android.content.Context

/**
 * 对话 → 工具调用链：识别用户在对话里说出的工具意图，调用真实设备能力，
 * 把执行结果回灌给对话（用户能直接看到"做了什么"）。
 *
 * 这就是"从对话面板调用能力"的入口：不再需要手动进设置页点按钮。
 */
class ToolDispatcher(context: Context) {

    data class ToolResult(val handled: Boolean, val message: String)

    private val phone = PhoneTools(context)
    private val guard = PermissionGuard(SettingsStore.get(context))
    private val notifier = AppNotifier(context)
    private val sandbox = Sandbox(context)

    /** 尝试处理用户指令；返回 handled=true 表示已本地执行（无需再问模型）。 */
    fun handle(text: String): ToolResult {
        val t = text.trim()

        // 振动
        if (matches(t, "振动", "震动", "抖一下", "vibrate")) {
            if (!guard.allow("振动")) return ToolResult(true, "振动被工具权限禁止")
            phone.vibrate(300L)
            return ToolResult(true, "已让设备振动 300 毫秒。")
        }

        // 手电筒
        if (matches(t, "手电筒", "闪光灯", "打开灯", "关闭灯", "开灯", "关灯", "flashlight", "torch")) {
            val enable = !containsAny(t, "关闭", "关掉", "关灯", "off", "关闭手电")
            if (!guard.allow("手电筒")) return ToolResult(true, "手电筒被工具权限禁止")
            val ok = phone.toggleFlashlight(enable)
            return ToolResult(true, if (ok) "手电筒已${if (enable) "打开" else "关闭"}。" else "手电筒操作失败：设备不支持或无相机权限。")
        }

        // 读剪贴板
        if (matches(t, "读剪贴板", "读取剪贴板", "剪贴板内容", "粘贴的内容", "clipboard")) {
            if (!guard.allow("剪贴板读取")) return ToolResult(true, "读取剪贴板被工具权限禁止")
            val v = phone.readClipboard()
            return ToolResult(true, if (v.isNullOrEmpty()) "剪贴板是空的。" else "剪贴板内容是：$v")
        }

        // 复制到剪贴板：复制 xxx / 把 xxx 复制到剪贴板
        if (containsAny(t, "复制到剪贴板", "复制这段话", "复制内容", "copy to clipboard")) {
            if (!guard.allow("剪贴板")) return ToolResult(true, "复制被工具权限禁止")
            val payload = extractAfter(t, listOf("复制到剪贴板", "复制内容", "复制这段话")) ?: t
            phone.copy(payload)
            return ToolResult(true, "已复制到剪贴板：$payload")
        }

        // 勿扰
        if (matches(t, "勿扰", "免打扰", "静音模式", "dnd")) {
            if (!guard.allow("勿扰模式")) return ToolResult(true, "勿扰模式被工具权限禁止")
            val enable = !containsAny(t, "关闭", "取消", "关掉", "off")
            val ok = phone.setDnd(enable)
            return ToolResult(true, if (ok) "勿扰模式已${if (enable) "开启" else "关闭"}。" else "勿扰切换失败：需要通知使用权，请到系统设置授权。")
        }

        // TTS 朗读
        if (matches(t, "朗读", "念出来", "读出来", "说一遍", "tts")) {
            val payload = extractAfter(t, listOf("朗读", "念出来", "读出来", "说一遍")) ?: "这是 XR 的语音朗读测试。"
            phone.speak(payload)
            return ToolResult(true, "正在朗读：$payload")
        }

        // 测试通知
        if (matches(t, "发通知", "测试通知", "发条通知", "通知一下")) {
            if (!guard.allow("通知")) return ToolResult(true, "通知被工具权限禁止")
            val ok = notifier.test()
            return ToolResult(true, if (ok) "已发送一条测试通知。" else "通知发送失败，请检查通知权限。")
        }

        // 沙箱命令：执行 pwd / 运行 ls / 直接 pwd / ls
        val directCommands = setOf("pwd", "ls", "date", "whoami", "uname", "uname -a", "echo hello")
        val cmd = extractAfter(t, listOf("执行", "运行", "shell", "终端"))?.trim()
            ?: if (directCommands.any { t.equals(it, ignoreCase = true) }) t else null
        if (cmd != null && cmd.isNotBlank()) {
            val r = sandbox.run(cmd)
            return ToolResult(true, if (r.ok) "命令执行完毕：\n${r.output}" else "命令执行失败：${r.output}")
        }

        // 打开系统设置
        if (matches(t, "打开设置", "系统设置", "去设置")) {
            phone.openSettings()
            return ToolResult(true, "正在打开系统设置。")
        }

        return ToolResult(false, "")
    }

    fun shutdown() { phone.shutdown() }

    private fun matches(text: String, vararg keys: String): Boolean =
        keys.any { text.equals(it, ignoreCase = true) || text.contains(it, ignoreCase = true) }

    private fun containsAny(text: String, vararg keys: String): Boolean =
        keys.any { text.contains(it, ignoreCase = true) }

    private fun extractAfter(text: String, keys: List<String>): String? {
        for (k in keys) {
            val i = text.indexOf(k, ignoreCase = true)
            if (i >= 0) {
                val rest = text.substring(i + k.length).trim(' ', '：', ':', '，', ',', '。')
                if (rest.isNotBlank()) return rest
            }
        }
        return null
    }
}
