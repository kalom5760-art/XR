package com.xr.app.data

import android.content.Context
import java.io.File
import java.util.concurrent.TimeUnit

data class ShellResult(val ok: Boolean, val output: String)

class Sandbox(context: Context) {
    val rootDir: File = File(context.filesDir, "sandbox").apply { if (!exists()) mkdirs() }

    private val allowedCommands = listOf(
        "echo", "pwd", "ls", "cat", "head", "wc", "mkdir", "touch",
        "date", "whoami", "uname", "printf"
    )

    fun run(command: String): ShellResult {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return ShellResult(false, "命令为空")
        val first = trimmed.substringBefore(' ').substringBefore('\t')
        if (first !in allowedCommands) {
            return ShellResult(false, "命令不在允许列表")
        }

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
            ShellResult(exitedOk, output)
        } catch (t: Throwable) {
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
