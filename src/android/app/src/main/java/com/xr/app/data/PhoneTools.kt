package com.xr.app.data

import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * 真实设备能力封装：手电筒、振动、勿扰、剪贴板、系统设置、TTS。
 * 所有方法都做异常保护，失败时返回安全值，不向外抛异常。
 */
class PhoneTools(private val context: Context) {

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    /** 用 camera2 打开/关闭手电筒；成功返回 true。 */
    fun toggleFlashlight(enable: Boolean): Boolean {
        return try {
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                ?: return false
            val cameraId = manager.cameraIdList.firstOrNull { id ->
                try {
                    manager.getCameraCharacteristics(id)
                        .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                } catch (e: Exception) {
                    false
                }
            } ?: return false
            manager.setTorchMode(cameraId, enable)
            true
        } catch (e: Exception) {
            false
        }
    }

    /** 让设备振动指定毫秒数。 */
    fun vibrate(ms: Long) {
        try {
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                ?: return
            val duration = if (ms > 0) ms else 1L
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(duration)
            }
        } catch (e: Exception) {
            // 振动失败不影响调用方
        }
    }

    /**
     * 切换勿扰模式。需要 ACCESS_NOTIFICATION_POLICY（通知使用权），
     * 未授权时返回 false，不抛异常。
     */
    fun setDnd(enable: Boolean): Boolean {
        return try {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return false
            if (!manager.isNotificationPolicyAccessGranted) return false
            val filter = if (enable) {
                NotificationManager.INTERRUPTION_FILTER_NONE
            } else {
                NotificationManager.INTERRUPTION_FILTER_ALL
            }
            manager.setInterruptionFilter(filter)
            true
        } catch (e: Exception) {
            false
        }
    }

    /** 写文本到剪贴板。 */
    fun copy(text: String) {
        try {
            val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return
            manager.setPrimaryClip(ClipData.newPlainText("XR", text))
        } catch (e: Exception) {
            // 剪贴板不可用时静默失败
        }
    }

    /** 读剪贴板文本；为空或不可读时返回 null。 */
    fun readClipboard(): String? {
        return try {
            val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return null
            val clip = manager.primaryClip ?: return null
            if (clip.itemCount > 0) clip.getItemAt(0).text?.toString() else null
        } catch (e: Exception) {
            null
        }
    }

    /** 跳转系统设置页。 */
    fun openSettings() {
        try {
            val intent = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            // 无可用 Activity 时忽略
        }
    }

    // ==== 真实手机控制能力 ====

    /** 按名字打开任意 App：查系统已装应用列表匹配名字，命中即拉起。 */
    fun openApp(appName: String): Boolean {
        return try {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val apps = pm.queryIntentActivities(intent, 0)
            val target = apps.firstOrNull { info ->
                val label = info.loadLabel(pm)?.toString() ?: ""
                label.equals(appName, ignoreCase = true) || label.contains(appName, ignoreCase = true)
            } ?: return false
            val launch = pm.getLaunchIntentForPackage(target.activityInfo.packageName) ?: return false
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
            true
        } catch (e: Exception) {
            false
        }
    }

    /** 列出可打开的常用 App 名（供对话提示）。 */
    fun listApps(): List<String> {
        return try {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(intent, 0)
                .mapNotNull { it.loadLabel(pm)?.toString() }
                .filter { it.isNotBlank() }
                .distinct()
                .sorted()
        } catch (e: Exception) {
            emptyList()
        }
    }

    /** 设置闹钟：调系统时钟 App，to点响铃。 */
    fun setAlarm(hour: Int, minute: Int, label: String = "XR 闹钟"): Boolean {
        return try {
            val intent = Intent(android.provider.AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(android.provider.AlarmClock.EXTRA_HOUR, hour)
                putExtra(android.provider.AlarmClock.EXTRA_MINUTES, minute)
                putExtra(android.provider.AlarmClock.EXTRA_MESSAGE, label)
                putExtra(android.provider.AlarmClock.EXTRA_SKIP_UI, true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }

    /** 设置倒计时（分钟）。 */
    fun startTimer(seconds: Int, label: String = "XR 计时"): Boolean {
        return try {
            val intent = Intent(android.provider.AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(android.provider.AlarmClock.EXTRA_LENGTH, seconds)
                putExtra(android.provider.AlarmClock.EXTRA_MESSAGE, label)
                putExtra(android.provider.AlarmClock.EXTRA_SKIP_UI, true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }

    /** 调整系统亮度（0-255，写入系统 Setting 需要写权限，失败时跳亮度设置页）。 */
    fun setBrightness(percent: Int): Boolean {
        return try {
            val p = percent.coerceIn(0, 100)
            val val255 = p * 255 / 100
            val ok = Settings.System.putInt(
                context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, val255
            )
            if (!ok) { openBrightnessSettings(); false } else true
        } catch (e: Exception) {
            openBrightnessSettings()
            false
        }
    }

    private fun openBrightnessSettings() {
        try {
            context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) { }
    }

    /** 调整媒体音量。 */
    fun setVolume(percent: Int): Boolean {
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager ?: return false
            val p = percent.coerceIn(0, 100)
            val max = am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)
            am.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, max * p / 100, 0)
            true
        } catch (e: Exception) {
            false
        }
    }

    /** 打开 WiFi 设置面板。 */
    fun openWifiPanel(): Boolean {
        return try {
            context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: Exception) { false }
    }

    /** 打开蓝牙设置面板。 */
    fun openBluetoothPanel(): Boolean {
        return try {
            context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: Exception) { false }
    }

    /** 拨打电话（拉起拨号盘，不直接拨出）。 */
    fun dial(phone: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (e: Exception) { false }
    }

    /** 发短信（拉起短信编辑）。 */
    fun sendSms(phone: String, body: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phone")).apply {
                putExtra("sms_body", body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) { false }
    }

    /** 打开网页。 */
    fun openUrl(url: String): Boolean {
        return try {
            val full = if (!url.startsWith("http")) "https://$url" else url
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(full)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (e: Exception) { false }
    }

    /** 中文朗读；首次调用会异步初始化 TTS，就绪后自动朗读。 */
    fun speak(text: String) {
        try {
            if (tts == null) {
                ttsReady = false
                tts = TextToSpeech(context.applicationContext) { status ->
                    if (status == TextToSpeech.SUCCESS) {
                        val result = tts?.setLanguage(Locale.CHINESE)
                        ttsReady = result != TextToSpeech.LANG_MISSING_DATA &&
                                result != TextToSpeech.LANG_NOT_SUPPORTED
                        if (ttsReady) {
                            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "xr_tts")
                        }
                    } else {
                        ttsReady = false
                    }
                }
            } else if (ttsReady) {
                tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "xr_tts")
            }
        } catch (e: Exception) {
            // 朗读失败不影响调用方
        }
    }

    /** TTS 引擎是否已就绪可用。 */
    fun ttsAvailable(): Boolean {
        return try {
            tts != null && ttsReady
        } catch (e: Exception) {
            false
        }
    }

    /** 释放 TTS 资源，页面销毁时调用。 */
    fun shutdown() {
        try {
            tts?.shutdown()
        } catch (e: Exception) {
            // 忽略
        } finally {
            tts = null
            ttsReady = false
        }
    }
}
