package com.xr.app.data

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * 引擎运行时管理器（自研）：声明式资产清单 + SHA256 校验的按需安装。
 *
 * 设计目标：App 内不打包几百 MB 的 Node/DSH，改为在引擎首次启动时
 * 按描述符下载并校验完整性，装进容器后即可用。
 *
 * 描述符 xr-runtime.json 结构：
 * {
 *   "schema": 1,
 *   "node": {"version":"22.22.0","url":"...","sha256":"...","bin":"bin/node"},
 *   "dsh":  {"version":"0.3.0-rc.3","url":"https://registry.npmjs.org/@deepseek-ai/dsh/-/dsh-0.3.0-rc.3.tgz"}
 * }
 */
class RuntimeManager(
    private val context: Context,
    private val rootfsDir: File = File(context.filesDir, "engine/rootfs")
) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    /** 下载暂存区（APK 外，供解压用）。 */
    private val runtimeDir: File get() = File(context.filesDir, "engine/runtime")

    data class RuntimeItem(
        val name: String,
        val version: String,
        val url: String,
        val sha256: String?,
        val installed: Boolean,
        val installedPath: String?
    )

    /** 读取运行时描述符（内置默认 + 用户可覆盖）。 */
    fun descriptor(): JSONObject {
        val default = """
            {
              "schema": 1,
              "node": {
                "version": "22.22.0",
                "url": "https://nodejs.org/dist/v22.22.0/node-v22.22.0-linux-arm64.tar.xz",
                "sha256": "",
                "installDir": "usr/local/lib/node"
              },
              "dsh": {
                "version": "0.3.0-rc.3",
                "url": "https://registry.npmjs.org/@deepseek-ai/dsh/-/dsh-0.3.0-rc.3.tgz",
                "sha256": "",
                "installDir": "usr/local/lib/node_modules/@deepseek-ai/dsh"
              }
            }
        """.trimIndent()
        return try {
            val txt = context.assets.open("engine/xr-runtime.json").use { it.readBytes().toString(Charsets.UTF_8) }
            JSONObject(txt)
        } catch (_: Exception) {
            JSONObject(default)
        }
    }

    /** 列出运行时组件与安装状态。 */
    fun items(): List<RuntimeItem> {
        val d = descriptor()
        val out = mutableListOf<RuntimeItem>()
        listOf("node", "dsh").forEach { key ->
            val o = d.optJSONObject(key) ?: return@forEach
            val name = o.optString("name", key)
            val dir = o.optString("installDir", "")
            // 真实判定：不是"目录存在"，而是"可执行文件真的在"
            val installed = dir.isNotBlank() && isReallyInstalled(key, dir)
            out.add(RuntimeItem(
                name = name,
                version = o.optString("version"),
                url = o.optString("url"),
                sha256 = o.optString("sha256").ifBlank { null },
                installed = installed,
                installedPath = if (installed) dir else null
            ))
        }
        return out
    }

    /**
     * 真实安装判定：
     *  - node：rootfs 内存在可执行的 bin/node
     *  - dsh ：rootfs 内 package.json 的 bin 字段指向的入口文件真实存在
     */
    private fun isReallyInstalled(key: String, dir: String): Boolean {
        val root = File(rootfsDir, dir)
        return when (key) {
            "node" -> {
                val bin = File(root, "bin/node")
                bin.exists() && bin.length() > 1_000_000L
            }
            "dsh" -> {
                val pkg = File(root, "package.json")
                if (!pkg.exists() || pkg.length() < 100L) return false
                // 按 package.json 的 bin 字段解析真实入口（npm 包入口不固定在 bin/ 目录）
                val entry = npmBinEntry(pkg) ?: return false
                val f = File(root, entry)
                f.exists() && f.length() > 100L
            }
            else -> root.exists()
        }
    }

    /** DSH 的 npm 依赖是否已装（node_modules 下有依赖目录）。 */
    fun dshDependenciesInstalled(): Boolean {
        val nm = File(rootfsDir, "usr/local/lib/node_modules")
        return nm.isDirectory && nm.listFiles()?.any { it.name != "@deepseek-ai" } == true
    }

    /** 从 package.json 解析 bin 入口路径（支持 "bin": "x" 与 "bin": {"name":"x"} 两种写法）。 */
    private fun npmBinEntry(pkgFile: File): String? {
        return try {
            val json = JSONObject(pkgFile.readText())
            val bin = json.optJSONObject("bin")
            if (bin != null) {
                val key = bin.keys().asSequence().firstOrNull()
                key?.let { bin.optString(it).takeIf { s -> s.isNotBlank() } }
            } else {
                json.optString("bin").takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) { null }
    }

    /** 下载并安装一个运行时组件（带 SHA256 校验），装进 rootfs。 */
    fun install(key: String, onProgress: (Int) -> Unit): Pair<Boolean, String> {
        val d = descriptor()
        val o = d.optJSONObject(key) ?: return false to "描述符中没有 $key"
        val url = o.optString("url")
        if (url.isBlank()) return false to "$key 未配置下载地址"
        val expected = o.optString("sha256").ifBlank { null }
        val installDir = o.optString("installDir", "usr/local/lib/$key")
        val version = o.optString("version")
        val target = File(rootfsDir, installDir)
        if (!rootfsDir.isDirectory) return false to "Ubuntu rootfs 尚未安装，请先安装引擎"
        try {
            runtimeDir.mkdirs()
            val tmp = File(runtimeDir, "$key.download")
            client.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) return false to "下载失败：HTTP ${resp.code}"
                val body = resp.body ?: return false to "下载失败：无内容"
                val total = body.contentLength()
                body.byteStream().use { input ->
                    tmp.outputStream().use { out ->
                        val buf = ByteArray(16384)
                        var read: Int
                        var got = 0L
                        var last = -1
                        while (input.read(buf).also { read = it } != -1) {
                            out.write(buf, 0, read)
                            got += read
                            if (total > 0) {
                                val pct = (got * 100 / total).toInt().coerceIn(0, 100)
                                if (pct != last) { onProgress(pct); last = pct }
                            }
                        }
                    }
                }
            }
            // 完整性校验
            if (expected != null) {
                val actual = sha256(tmp)
                if (!actual.equals(expected, ignoreCase = true)) {
                    tmp.delete()
                    return false to "完整性校验失败：期望 $expected，实际 $actual"
                }
            }
            // 解包到临时目录
            val stage = File(runtimeDir, "$key.stage")
            stage.deleteRecursively()
            stage.mkdirs()
            if (!unpack(tmp, stage)) {
                tmp.delete()
                return false to "解包失败（$key）"
            }
            tmp.delete()
            // 归档顶层目录：node 是 node-vX-linux-arm64/，npm 包是 package/
            val payload = File(stage, "package").takeIf { it.isDirectory }
                ?: stage.listFiles()?.firstOrNull { it.isDirectory }
                ?: stage
            // 落到最终位置
            target.deleteRecursively()
            target.parentFile?.mkdirs()
            if (payload != stage) {
                payload.renameTo(target)
            } else {
                stage.renameTo(target)
            }
            stage.deleteRecursively()
            onProgress(100)
            // 真实校验：装完必须真的有可执行文件
            if (!isReallyInstalled(key, installDir)) {
                return false to "$key 安装未完成"
            }
            return true to "$key $version 已安装"
        } catch (e: Exception) {
            return false to "安装失败：${e.javaClass.simpleName} - ${e.message}"
        }
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16384)
            while (true) {
                val r = input.read(buf)
                if (r < 0) break
                md.update(buf, 0, r)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** 解包 tar(.gz) 到目标目录。 */
    /** 解包 tar.gz 到目标目录（用共享解析器，支持 pax 与符号链接）。 */
    private fun unpack(archive: File, dest: File): Boolean {
        return try {
            val tar = File(archive.parentFile, archive.nameWithoutExtension + ".tar")
            java.io.FileInputStream(archive).use { fis ->
                java.util.zip.GZIPInputStream(fis).use { gz ->
                    tar.outputStream().use { out -> gz.copyTo(out, 128 * 1024) }
                }
            }
            TarExtractor.extract(tar, dest)
            tar.delete()
            true
        } catch (e: Exception) {
            false
        }
    }

    /** 纯 Kotlin 解析 tar（支持 GNU 长名与 POSIX pax 扩展）。 */
}
