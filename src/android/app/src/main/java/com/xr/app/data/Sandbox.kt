package com.xr.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class ShellResult(val ok: Boolean, val output: String)
data class CommandLog(val time: String, val command: String, val ok: Boolean, val elapsedMs: Long)

class Sandbox(private val appContext: Context) {
    val rootDir: File = File(appContext.filesDir, "sandbox").apply { if (!exists()) mkdirs() }

    private val logPrefs = appContext.getSharedPreferences("xr_sandbox_log", Context.MODE_PRIVATE)
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    /** 真实命令历史（最近 50 条），从本地持久化读取。 */
    fun logs(): List<CommandLog> = try {
        val arr = JSONArray(logPrefs.getString("logs", "[]") ?: "[]")
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            CommandLog(
                o.optString("time"), o.optString("command"),
                o.optBoolean("ok"), o.optLong("elapsed")
            )
        }.reversed()
    } catch (_: Exception) { emptyList() }

    fun clearLogs() { logPrefs.edit().putString("logs", "[]").apply() }

    private fun appendLog(cmd: String, ok: Boolean, elapsed: Long) {
        try {
            val arr = JSONArray(logPrefs.getString("logs", "[]") ?: "[]")
            arr.put(JSONObject().put("time", timeFmt.format(Date()))
                .put("command", cmd).put("ok", ok).put("elapsed", elapsed))
            // 只留最近 50 条
            val keep = JSONArray()
            for (i in maxOf(0, arr.length() - 50) until arr.length()) keep.put(arr.get(i))
            logPrefs.edit().putString("logs", keep.toString()).apply()
        } catch (_: Exception) { }
    }

    private val allowedCommands = listOf(
        "echo", "pwd", "ls", "cat", "head", "wc", "mkdir", "touch",
        "date", "whoami", "uname", "printf"
    )

    fun run(command: String): ShellResult {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return ShellResult(false, "命令为空")
        val first = trimmed.substringBefore(' ').substringBefore('\t')
        if (first !in allowedCommands) {
            appendLog(trimmed, false, 0)
            return ShellResult(false, "命令不在允许列表")
        }
        val t0 = System.currentTimeMillis()

        return try {
            val builder = ProcessBuilder("/system/bin/sh", "-c", trimmed)
            builder.directory(rootDir)
            builder.redirectErrorStream(false)
            val process = builder.start()
            val stdout = StringBuilder()
            val stderr = StringBuilder()
            val outThread = Thread { process.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }.let { stdout.append(it) } }
            val errThread = Thread { process.errorStream.bufferedReader(Charsets.UTF_8).use { it.readText() }.let { stderr.append(it) } }
            outThread.start()
            errThread.start()

            val finished = try {
                process.waitFor(5, TimeUnit.SECONDS)
            } finally {
                if (process.isAlive) process.destroyForcibly()
            }
            outThread.join(1000)
            errThread.join(1000)

            val exitedOk = finished && runCatching { process.exitValue() }.getOrDefault(-1) == 0
            val output = buildString {
                if (stdout.isNotEmpty()) append(stdout.toString())
                if (stderr.isNotEmpty()) {
                    if (isNotEmpty()) append('\n')
                    append("[stderr] ").append(stderr.toString())
                }
                if (!finished) append("\n[超时] 命令执行超过 5 秒，已强制终止")
            }.ifEmpty { "(无输出)" }
            appendLog(trimmed, exitedOk, System.currentTimeMillis() - t0)
            ShellResult(exitedOk, output)
        } catch (t: Throwable) {
            appendLog(trimmed, false, System.currentTimeMillis() - t0)
            ShellResult(false, "执行失败：${t.message ?: t::class.java.simpleName}")
        }
    }

    fun listFiles(): List<String> = try {
        rootDir.listFiles()?.filter { it.isFile }?.map { it.name }?.sorted() ?: emptyList()
    } catch (t: Throwable) {
        emptyList()
    }

    fun readFile(name: String): String? {
        if (!isValidName(name)) return null
        return try {
            val file = File(rootDir, name)
            if (!file.isFile) null else file.readText(Charsets.UTF_8)
        } catch (t: Throwable) {
            null
        }
    }

    fun writeFile(name: String, content: String): Boolean {
        if (!isValidName(name)) return false
        return try {
            File(rootDir, name).writeText(content, Charsets.UTF_8)
            true
        } catch (t: Throwable) {
            false
        }
    }

    fun info(): String = "路径：${rootDir.absolutePath} · 可用命令：${allowedCommands.size} 个（${allowedCommands.joinToString(" ")}）"

    private fun isValidName(name: String): Boolean =
        name.isNotBlank() && !name.contains('/') && !name.contains('\\') && !name.contains("..")
}
