package com.xr.app.data

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * 屏幕控制服务：基于 AccessibilityService 的真实手机自动化。
 *
 * 能力：
 * - 点击/长按/滑动/输入文字/返回键（真实手势，dispatchGesture）
 * - 抓取当前屏幕控件树（文本 + 坐标 + 可点击性），供 AI 理解屏幕
 *
 * 授权：用户需在系统"无障碍"设置里手动开启本服务（Android 硬性要求）。
 */
class ScreenControlService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: ScreenControlService? = null
            private set

        fun isReady(): Boolean = instance != null

        const val ACTION_OPEN_SETTINGS = "com.xr.app.OPEN_ACCESSIBILITY_SETTINGS"

        data class ScreenNode(
            val text: String,
            val desc: String,
            val className: String,
            val clickable: Boolean,
            val bounds: Rect
        )

        /** 抓取当前屏幕的可交互控件（最多 80 个，按屏幕位置排序）。 */
        fun readScreen(): List<ScreenNode> {
            val svc = instance ?: return emptyList()
            val root = svc.rootInActiveWindow ?: return emptyList()
            val nodes = mutableListOf<ScreenNode>()
            fun walk(node: AccessibilityNodeInfo, depth: Int) {
                if (nodes.size >= 80 || depth > 20) return
                val text = node.text?.toString() ?: ""
                val desc = node.contentDescription?.toString() ?: ""
                if ((text.isNotBlank() || desc.isNotBlank() || node.isClickable) && node.isVisibleToUser) {
                    val r = Rect()
                    node.getBoundsInScreen(r)
                    if (r.width() > 0 && r.height() > 0) {
                        nodes.add(ScreenNode(text, desc, node.className?.toString() ?: "", node.isClickable, r))
                    }
                }
                for (i in 0 until node.childCount) {
                    node.getChild(i)?.let { walk(it, depth + 1) }
                }
            }
            walk(root, 0)
            return nodes.sortedWith(compareBy({ it.bounds.top }, { it.bounds.left }))
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) { /* 手势模式无需监听事件 */ }

    override fun onInterrupt() { /* no-op */ }

    /** 执行一个手势回调包装。 */
    private fun dispatch(shape: GestureDescription.StrokeDescription, onDone: (() -> Unit)? = null) {
        val cb = object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) { onDone?.invoke() }
            override fun onCancelled(gestureDescription: GestureDescription?) { onDone?.invoke() }
        }
        dispatchGesture(GestureDescription.Builder().addStroke(shape).build(), cb, null)
    }

    /** 点击屏幕坐标。 */
    fun tap(x: Float, y: Float, onDone: (() -> Unit)? = null) {
        val path = Path().apply { moveTo(x, y) }
        dispatch(
            GestureDescription.StrokeDescription(path, 0, 60),
            onDone
        )
    }

    /** 长按坐标（默认 600ms）。 */
    fun longPress(x: Float, y: Float, onDone: (() -> Unit)? = null) {
        val path = Path().apply { moveTo(x, y) }
        dispatch(
            GestureDescription.StrokeDescription(path, 0, 600),
            onDone
        )
    }

    /** 从 (x1,y1) 滑到 (x2,y2)，默认 300ms。 */
    fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Long = 300, onDone: (() -> Unit)? = null) {
        val path = Path().apply {
            moveTo(x1, y1)
            lineTo(x2, y2)
        }
        dispatch(
            GestureDescription.StrokeDescription(path, 0, durationMs),
            onDone
        )
    }

    /** 向指定文本的控件输入文字；找不到控件返回 false。 */
    fun inputText(targetText: String, content: String): Boolean {
        val svc = instance ?: return false
        val root = svc.rootInActiveWindow ?: return false
        val nodes = root.findAccessibilityNodeInfosByText(targetText)
        val node = nodes?.firstOrNull { it.isEditable } ?: nodes?.firstOrNull { it.isFocusable }
            ?: return false
        val args = android.os.Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, content)
        }
        return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    /** 点击含指定文本的控件。 */
    fun clickByText(targetText: String): Boolean {
        val svc = instance ?: return false
        val root = svc.rootInActiveWindow ?: return false
        val nodes = root.findAccessibilityNodeInfosByText(targetText)
        val node = nodes?.firstOrNull { it.isClickable }
            ?: nodes?.firstOrNull()?.let { n ->
                // 控件本身不可点击时点它的中心
                val r = Rect(); n.getBoundsInScreen(r)
                if (!r.isEmpty) {
                    tap(r.exactCenterX(), r.exactCenterY())
                    return true
                }
                null
            }
            ?: return false
        return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    /** 按返回键。 */
    fun goBack(onDone: (() -> Unit)? = null) {
        performGlobalAction(GLOBAL_ACTION_BACK)
        onDone?.invoke()
    }

    /** 回到主屏。 */
    fun goHome() {
        performGlobalAction(GLOBAL_ACTION_HOME)
    }

    /** 打开通知栏。 */
    fun openNotifications() {
        performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
    }

    /** 打开本 App 的无障碍授权设置页。 */
    fun openPermissionSettings(context: android.content.Context) {
        context.startActivity(
            Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
