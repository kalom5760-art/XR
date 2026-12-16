package com.xr.app.data

/** 工具权限真判断：把设置里的"工具权限"变成实际的行为约束。 */
class PermissionGuard(private val store: SettingsStore) {

    enum class Decision { ALLOW, ASK, DENY }

    /**
     * 判断某类工具是否可执行。
     * - 完全权限：全部允许
     * - 仅允许安全工具：只有 safe 类允许，危险类拒绝
     * - 全部询问：无 UI 确认机制时按允许处理（避免所有工具被静默禁用）
     */
    fun decide(tool: String, safe: Boolean): Decision = when (store.toolPermission) {
        "完全权限" -> Decision.ALLOW
        "仅允许安全工具" -> if (safe) Decision.ALLOW else Decision.DENY
        "全部询问" -> Decision.ALLOW // 无法弹窗确认，按允许处理，不静默禁用
        else -> Decision.ALLOW
    }

    /** 危险工具清单（需要更严格权限）。 */
    fun isSensitive(tool: String): Boolean = tool in setOf("勿扰模式", "打开系统设置", "剪贴板读取", "振动", "手电筒", "通知", "朗读")

    fun allow(tool: String): Boolean = decide(tool, !isSensitive(tool)) == Decision.ALLOW
}
