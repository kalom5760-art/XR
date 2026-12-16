package com.xr.app.data

import android.content.Context
import android.content.ClipData
import android.content.ClipboardManager
import android.app.NotificationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.speech.tts.TextToSpeech
import android.widget.Toast
import java.util.Locale

/** 真实设备能力：手电筒、勿扰、剪贴板、网络、TTS。 */
class DeviceTools(private val context: Context) {

    private var tts: TextToSpeech? = null

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun copyToClipboard(text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText("XR", text))
        Toast.makeText(context, "已复制到剪贴板", Toast.LENGTH_SHORT).show()
    }

    fun isDndEnabled(): Boolean = try {
        // 真正的勿扰由 NotificationManager 的 interruption filter 表示
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm != null && nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
    } catch (_: Exception) {
        false
    }

    /** 按语音档位设置语速/音调：系统=1.0，轻量=1.25 偏快，高质=0.9 沉稳。 */
    private fun applyVoiceProfile(profile: String) {
        when (profile) {
            "轻量" -> { tts?.setSpeechRate(1.25f); tts?.setPitch(1.05f) }
            "高质" -> { tts?.setSpeechRate(0.9f); tts?.setPitch(0.95f) }
            else -> { tts?.setSpeechRate(1.0f); tts?.setPitch(1.0f) }
        }
    }

    fun speak(text: String, profile: String = "系统") {
        if (tts == null) {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.setLanguage(Locale.CHINESE)
                    applyVoiceProfile(profile)
                    tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "xr_tts")
                }
            }
        } else {
            applyVoiceProfile(profile)
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "xr_tts")
        }
    }

    fun shutdown() { tts?.shutdown(); tts = null }
}
