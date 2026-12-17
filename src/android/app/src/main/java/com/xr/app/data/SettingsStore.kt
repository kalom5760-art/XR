package com.xr.app.data

import android.content.Context
import android.content.SharedPreferences

/** 设置持久化：所有设置项的真实读写都走这里。 */
class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("xr_settings", Context.MODE_PRIVATE)

    fun getString(key: String, def: String = ""): String = prefs.getString(key, def) ?: def
    fun putString(key: String, value: String) = prefs.edit().putString(key, value).apply()

    fun getBool(key: String, def: Boolean = false): Boolean = prefs.getBoolean(key, def)
    fun putBool(key: String, value: Boolean) = prefs.edit().putBoolean(key, value).apply()

    fun getInt(key: String, def: Int = 0): Int = prefs.getInt(key, def)
    fun putInt(key: String, value: Int) = prefs.edit().putInt(key, value).apply()

    // ---- 语义化访问器 ----
    var theme: String
        get() = getString("theme", "跟随系统")
        set(value) = putString("theme", value)

    var fontScale: String
        get() = getString("font_scale", "标准")
        set(value) = putString("font_scale", value)

    var language: String
        get() = getString("language", "跟随系统")
        set(value) = putString("language", value)

    var model: String
        get() = getString("model", "Claude")
        set(value) = putString("model", value)

    var apiKey: String
        get() = getString("api_key", "")
        set(value) = putString("api_key", value)

    var baseUrl: String
        get() = getString("base_url", "https://api.openai.com/v1")
        set(value) = putString("base_url", value)

    var customModel: String
        get() = getString("custom_model", "")
        set(value) = putString("custom_model", value)

    /** GitHub 访问令牌：用于读取私有仓库的 Release（检查更新）。仅存本机。 */
    var githubToken: String
        get() = getString("github_token", "")
        set(value) = putString("github_token", value)

    var systemPrompt: String
        get() = getString("system_prompt", "")
        set(value) = putString("system_prompt", value)

    var toolPermission: String
        get() = getString("tool_permission", "完全权限")
        set(value) = putString("tool_permission", value)

    var searchMode: String
        get() = getString("search_mode", "默认")
        set(value) = putString("search_mode", value)

    /** Tavily 搜索 API Key（联网搜索用，仅存本机）。 */
    var searchApiKey: String
        get() = getString("search_api_key", "")
        set(value) = putString("search_api_key", value)

    /** 最近一次从服务端拉取的模型列表（JSON 数组缓存）。 */
    var modelListCache: String
        get() = getString("model_list_cache", "[]")
        set(value) = putString("model_list_cache", value)

    var voice: String
        get() = getString("voice", "系统")
        set(value) = putString("voice", value)

    var performance: String
        get() = getString("performance", "自动")
        set(value) = putString("performance", value)

    var memoryCount: Int
        get() = getInt("memory_count", 12)
        set(value) = putInt("memory_count", value)

    fun switchOn(key: String, def: Boolean = true): Boolean = getBool("switch_$key", def)
    fun setSwitch(key: String, value: Boolean) = putBool("switch_$key", value)

    // ---- 真实对话记忆（JSON 数组，持久化） ----
    var chatHistory: String
        get() = getString("chat_history", "[]")
        set(value) { putString("chat_history", value); putInt("memory_count", countMessages(value)) }

    private fun countMessages(json: String): Int {
        // 粗略按 "role" 出现次数统计消息条数
        return try { Regex("\"role\"").findAll(json).count() } catch (e: Exception) { 0 }
    }

    fun clearMemory() {
        putString("chat_history", "[]")
        putInt("memory_count", 0)
    }

    companion object {
        @Volatile private var INSTANCE: SettingsStore? = null
        fun get(context: Context): SettingsStore =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: SettingsStore(context.applicationContext).also { INSTANCE = it }
            }
    }
}
