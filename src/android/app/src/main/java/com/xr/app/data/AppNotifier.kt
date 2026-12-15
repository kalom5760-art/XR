package com.xr.app.data

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/** 真实通知发送工具。 */
class AppNotifier(private val context: Context) {
    private val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    companion object {
        const val CHANNEL_ID = "xr_general"

        /** 系统总开关：通知是否被用户授权/未被屏蔽。 */
        fun isEnabled(context: Context): Boolean =
            NotificationManagerCompat.from(context).areNotificationsEnabled()

        /** Android 13+ 的 POST_NOTIFICATIONS 运行时权限。 */
        fun hasPostPermission(context: Context): Boolean =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }

        private fun canNotify(context: Context): Boolean =
            isEnabled(context) && hasPostPermission(context)
    }

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing != null && existing.importance != NotificationManager.IMPORTANCE_HIGH) {
                manager.deleteNotificationChannel(CHANNEL_ID)
            }
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(CHANNEL_ID, "XR 通知", NotificationManager.IMPORTANCE_HIGH)
                ch.description = "XR 重要通知"
                ch.enableVibration(true)
                ch.setSound(Settings.System.DEFAULT_NOTIFICATION_URI, Notification.AUDIO_ATTRIBUTES_DEFAULT)
                manager.createNotificationChannel(ch)
            }
        }
    }

    fun send(title: String, body: String): Boolean {
        if (!canNotify(context)) return false
        return try {
            val n = NotificationCompat.Builder(context, CHANNEL_ID)
                .setChannelId(CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build()
            manager.notify(System.currentTimeMillis().toInt(), n)
            true
        } catch (_: Exception) { false }
    }

    fun test(): Boolean {
        if (!canNotify(context)) return false
        return send("XR 测试通知", "这是一条来自 XR 的真实通知，说明通知功能已启用。")
    }
}
