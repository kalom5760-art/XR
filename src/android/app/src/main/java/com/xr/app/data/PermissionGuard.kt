package com.xr.app.data

/** 工具权限真判断：把设置里的"工具权限"变成实际的行为约束。 */
class PermissionGuard(private val store: SettingsStore) {

    enum class Decision { ALLOW, ASK, DENY }

    /**
     * 判断某类工具是否可执行。
     * - 完全权限：全部允许
     * - 仅允许安全工具：只有 safe 类允许，危险类拒绝
     * - 全部询问：返回 ASK（调用方需提示用户确认，这里保守按拒绝处理并提示）
     */
    fun decide(tool: String, safe: Boolean): Decision = when (store.toolPermission) {
        "完全权限" -> Decision.ALLOW
        "仅允许安全工具" -> if (safe) Decision.ALLOW else Decision.DENY
        "全部询问" -> Decision.ASK
        else -> Decision.ALLOW
    }

    /** 危险工具清单（需要更严格权限）。 */
    fun isSensitive(tool: String): Boolean = tool in setOf("勿扰模式", "打开系统设置", "剪贴板读取")

    fun allow(tool: String): Boolean = decide(tool, !isSensitive(tool)) == Decision.ALLOW
}
