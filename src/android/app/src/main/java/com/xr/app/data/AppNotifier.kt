package com.xr.app.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat

/** 真实通知发送工具。 */
class AppNotifier(private val context: Context) {
    private val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    companion object { const val CHANNEL_ID = "xr_general" }

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(CHANNEL_ID, "XR 通知", NotificationManager.IMPORTANCE_DEFAULT)
                ch.description = "XR 应用通知"
                manager.createNotificationChannel(ch)
            }
        }
    }

    fun send(title: String, body: String): Boolean = try {
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .build()
        manager.notify(System.currentTimeMillis().toInt(), n)
        true
    } catch (_: Exception) { false }

    fun test(): Boolean = send("XR 测试通知", "这是一条来自 XR 的真实通知，说明通知功能已启用。")
}
