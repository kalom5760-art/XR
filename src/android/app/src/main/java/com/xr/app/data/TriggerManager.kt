package com.xr.app.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.xr.app.MainActivity
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** 一条触发器配置。type 取 "定时" 或 "分享"。 */
data class Trigger(
    val id: String,
    val type: String,
    val enabled: Boolean,
    val config: String
)

/**
 * 触发配置持久化 + 定时闹钟调度。
 * 列表以 JSON 字符串存入 SharedPreferences（xr_triggers）。
 * 所有对外方法都有 try-catch 兜底，不向 UI 抛异常。
 */
class TriggerManager(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val alarmManager: AlarmManager? =
        try {
            appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        } catch (_: Exception) {
            null
        }

    /** 最近一次 add 生成的 id，供调用方紧接着调度闹钟使用。 */
    var lastAddedId: String? = null
        private set

    fun list(): List<Trigger> {
        return try {
            val raw = prefs.getString(KEY_TRIGGERS, "[]") ?: "[]"
            val arr = JSONArray(raw)
            val result = mutableListOf<Trigger>()
            for (i in 0 until arr.length()) {
                try {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optString("id", "")
                    if (id.isNotBlank()) {
                        result.add(
                            Trigger(
                                id = id,
                                type = obj.optString("type", ""),
                                enabled = obj.optBoolean("enabled", true),
                                config = obj.optString("config", "")
                            )
                        )
                    }
                } catch (_: Exception) {
                    // 单条损坏跳过，不影响其余条目
                }
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun add(type: String, config: String): Boolean {
        return try {
            val id = UUID.randomUUID().toString()
            val arr = JSONArray(prefs.getString(KEY_TRIGGERS, "[]") ?: "[]")
            val obj = JSONObject().apply {
                put("id", id)
                put("type", type)
                put("enabled", true)
                put("config", config)
            }
            arr.put(obj)
            prefs.edit().putString(KEY_TRIGGERS, arr.toString()).apply()
            lastAddedId = id
            true
        } catch (_: Exception) {
            false
        }
    }

    fun remove(id: String): Boolean {
        return try {
            val arr = JSONArray(prefs.getString(KEY_TRIGGERS, "[]") ?: "[]")
            val kept = JSONArray()
            var removed = false
            for (i in 0 until arr.length()) {
                try {
                    val obj = arr.getJSONObject(i)
                    if (obj.optString("id", "") == id) {
                        removed = true
                    } else {
                        kept.put(obj)
                    }
                } catch (_: Exception) {
                    // 跳过损坏条目
                }
            }
            if (removed) {
                prefs.edit().putString(KEY_TRIGGERS, kept.toString()).apply()
            }
            removed
        } catch (_: Exception) {
            false
        }
    }

    fun setEnabled(id: String, enabled: Boolean) {
        try {
            val arr = JSONArray(prefs.getString(KEY_TRIGGERS, "[]") ?: "[]")
            var changed = false
            for (i in 0 until arr.length()) {
                try {
                    val obj = arr.getJSONObject(i)
                    if (obj.optString("id", "") == id) {
                        obj.put("enabled", enabled)
                        arr.put(i, obj)
                        changed = true
                        break
                    }
                } catch (_: Exception) {
                    // 跳过损坏条目
                }
            }
            if (changed) {
                prefs.edit().putString(KEY_TRIGGERS, arr.toString()).apply()
            }
        } catch (_: Exception) {
            // 静默失败
        }
    }

    /** 设置一次性闹钟；到点通过 PendingIntent 启动 MainActivity 并带上 message extra。 */
    fun scheduleAlarm(id: String, delayMinutes: Int, message: String) {
        try {
            val am = alarmManager ?: return
            val intent = Intent(appContext, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(EXTRA_MESSAGE, message)
                putExtra(EXTRA_TRIGGER_ID, id)
            }
            val pi = PendingIntent.getActivity(
                appContext,
                requestCodeOf(id),
                intent,
                pendingIntentFlags()
            )
            val safeMinutes = if (delayMinutes > 0) delayMinutes else 1
            val triggerAt = System.currentTimeMillis() + safeMinutes.toLong() * 60_000L
            am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        } catch (_: Exception) {
            // 闹钟设置失败不影响触发器本身的持久化
        }
    }

    fun cancelAlarm(id: String) {
        try {
            val am = alarmManager ?: return
            val intent = Intent(appContext, MainActivity::class.java)
            val pi = PendingIntent.getActivity(
                appContext,
                requestCodeOf(id),
                intent,
                pendingIntentFlags()
            )
            am.cancel(pi)
            pi.cancel()
        } catch (_: Exception) {
            // 静默失败
        }
    }

    private fun requestCodeOf(id: String): Int = try {
        id.hashCode()
    } catch (_: Exception) {
        0
    }

    private fun pendingIntentFlags(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
    }

    private companion object {
        const val PREFS_NAME = "xr_triggers"
        const val KEY_TRIGGERS = "triggers"
        const val EXTRA_MESSAGE = "xr_trigger_message"
        const val EXTRA_TRIGGER_ID = "xr_trigger_id"
    }
}
