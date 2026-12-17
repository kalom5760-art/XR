package com.xr.app.data

import android.content.Context
import android.os.Build
import java.io.File

/**
 * 本机引擎管理器：基于 PRoot 容器（proroot）在手机上运行真 Ubuntu。
 *
 * 架构（自研，对齐 DSHA 同源路线但不复制其实现）：
 *  1. 内核层：proroot（免 root 的 glibc 用户空间）
 *  2. 运行时层：声明式运行时描述符 + SHA256 校验的按需下载（Node / DSH）
 *  3. 编排层：启动 / 停止 / 状态 / 日志（本类）
 */
class EngineManager(private val context: Context) {

    companion object {
        const val REPO_OWNER = "kalom5760-art"
        const val REPO_NAME = "XR"
        const val ENGINE_PORT = 3080
    }

    data class EngineState(
        val installed: Boolean,
        val running: Boolean,
        val rootfsReady: Boolean,
        val detail: String
    )

    private val engineDir: File = File(context.filesDir, "engine")
    private val rootfsDir: File = File(engineDir, "rootfs")
    private val binDir: File = File(engineDir, "bin")
    private val logFile: File = File(engineDir, "engine.log")

    private var proc: Process? = null

    fun isArm64(): Boolean = Build.SUPPORTED_ABIS.firstOrNull() == "arm64-v8a"

    /** rootfs 目录（运行时组件装到这里）。 */
    fun rootfsPath(): File = rootfsDir

    fun isInstalled(): Boolean =
        binDir.isDirectory && File(binDir, "libproroot.so").exists() &&
            File(binDir, "libproroot-stub-loader.so").exists()

    fun isRootfsReady(): Boolean = rootfsStats().ready

    /** 真实统计 rootfs 内容（不依赖容易失效的符号链接）。 */
    data class RootfsStats(
        val ready: Boolean,
        val files: Int,
        val dirs: Int,
        val commands: Int,
        val hasBash: Boolean,
        val hasLoader: Boolean
    )

    fun rootfsStats(): RootfsStats {
        if (!rootfsDir.isDirectory) return RootfsStats(false, 0, 0, 0, false, false)
        var files = 0
        var dirs = 0
        var commands = 0
        var hasBash = false
        val stack = ArrayDeque<File>()
        stack.addLast(rootfsDir)
        var guard = 0
        while (stack.isNotEmpty() && guard < 20000) {
            guard++
            val d = stack.removeLast()
            val kids = try { d.listFiles() } catch (_: Exception) { null } ?: continue
            for (k in kids) {
                val isLink = try { java.nio.file.Files.isSymbolicLink(k.toPath()) } catch (_: Exception) { false }
                if (isLink) continue
                if (k.isDirectory) { dirs++; stack.addLast(k) }
                else {
                    files++
                    if (k.name == "bash") hasBash = true
                    if (k.parentFile?.name == "bin") commands++
                }
            }
        }
        val loader = File(rootfsDir, "usr/lib/aarch64-linux-gnu/ld-linux-aarch64.so.1").exists()
        // 判定标准：至少有 bash、100+ 命令、1000+ 文件
        val ready = hasBash && commands >= 100 && files >= 1000
        return RootfsStats(ready, files, dirs, commands, hasBash, loader)
    }

    fun state(): EngineState {
        val running = proc?.isAlive == true
        val st = rootfsStats()
        return EngineState(
            installed = isInstalled(),
            running = running,
            rootfsReady = st.ready,
            detail = when {
                !isArm64() -> "当前设备 ${Build.SUPPORTED_ABIS.firstOrNull()}：可安装，但容器执行需 arm64-v8a"
                !isInstalled() -> "未安装"
                !st.ready && st.files == 0 -> "未安装"
                !st.ready -> "安装未完成，点击重试"
                running -> "运行中"
                else -> "已就绪"
            }
        )
    }

    /** 安装引擎二进制 + 解压 rootfs。幂等。 */
    fun install(): Pair<Boolean, String> {
        try {
            // proroot 运行时（5 个 so，自带 stub-loader，无需额外 loader）
            val soFiles = listOf(
                "libproroot.so", "libproroot-runtime.so", "libproroot-linker.so",
                "libproroot-bridge.so", "libproroot-stub-loader.so"
            )
            binDir.mkdirs()
            soFiles.forEach { name ->
                val f = File(binDir, name)
                if (!f.exists() || f.length() < 1000L) {
                    context.assets.open("engine/$name").use { input ->
                        f.writeBytes(input.readBytes())
                    }
                }
                // 关键：proroot.so 要当可执行文件启动，必须有执行位。
                // writeBytes 不会设置执行位，已安装的用户也要在这里补上。
                f.setExecutable(true, false)
                f.setReadable(true, false)
            }
            // 验证执行位真的设上了
            val launcher = File(binDir, "libproroot.so")
            if (!launcher.canExecute()) {
                return false to "引擎二进制无执行权限，请卸载重装"
            }
        } catch (e: Exception) {
            return false to "引擎二进制提取失败：${e.message}"
        }
        // 2. Ubuntu rootfs
        if (!isRootfsReady()) {
            try {
                rootfsDir.mkdirs()
                // rootfs 从 assets/engine/*.tgz 读取（APK 内为 stored，noCompress）
                val staged = File(engineDir, "ubuntu-base-arm64.tgz")
                if (!staged.exists() || staged.length() < 10_000_000L) {
                    context.assets.open("engine/ubuntu-base-arm64.tgz").use { input ->
                        staged.outputStream().use { out -> input.copyTo(out, 64 * 1024) }
                    }
                }
                // 校验暂存文件确实是 gzip
                val head = ByteArray(2)
                java.io.FileInputStream(staged).use { it.read(head, 0, 2) }
                if (head[0] != 0x1f.toByte() || head[1] != 0x8b.toByte()) {
                    return false to "rootfs 资源字节异常（gzip 头 ${head[0]}, ${head[1]}）"
                }
                // 解压：直接对磁盘上的 staged 文件做 GZIP 解压（不涉及 assets 流）
                val tarFile = File(engineDir, "rootfs.tar")
                if (!tarFile.exists() || tarFile.length() < 100_000_000L) {
                    try {
                        java.io.FileInputStream(staged).use { fis ->
                            java.util.zip.GZIPInputStream(fis).use { gz ->
                                tarFile.outputStream().use { out -> gz.copyTo(out, 256 * 1024) }
                            }
                        }
                    } catch (e: Exception) {
                        return false to "gzip 解压失败：${e.javaClass.simpleName} - ${e.message}"
                    }
                }
                extractTarFromFile(tarFile, rootfsDir)
                // 保留 tar 便于排查（下次安装会复用）
                fixRootfsLayout()
            } catch (e: Exception) {
                return false to "rootfs 解压失败：${e.javaClass.simpleName} - ${e.message}"
            }
        }
        // 真实校验：解压后必须真的有内容，否则报真实原因
        val st = rootfsStats()
        if (!st.ready) {
            return false to "安装未完成，请重试"
        }
        return true to "引擎已安装"
    }

    /** Ubuntu 合并 /usr 布局的符号链接修正（部分链接在解压时可能缺失）。 */
    private fun fixRootfsLayout() {
        fun symlink(target: String, link: String) {
            try {
                val l = File(rootfsDir, link)
                l.parentFile?.mkdirs()
                if (l.exists() && !java.nio.file.Files.isSymbolicLink(l.toPath())) {
                    // 已存在为普通文件/目录：删掉重建
                    if (l.isDirectory) l.deleteRecursively() else l.delete()
                }
                if (!l.exists()) {
                    java.nio.file.Files.createSymbolicLink(
                        l.toPath(), java.nio.file.Paths.get(target)
                    )
                }
            } catch (_: Exception) { }
        }
        // Ubuntu 合并 /usr：bin/lib/lib64/sbin -> usr/*
        symlink("usr/bin", "bin")
        symlink("usr/lib", "lib")
        symlink("usr/sbin", "sbin")
        // Ubuntu 没有 usr/lib64：/lib64 指向架构库目录（相对 usr/ 解析，故用 lib/...）
        symlink("lib/aarch64-linux-gnu", "usr/lib64")
        symlink("usr/lib64", "lib64")
        // rootfs 需要的运行时目录
        listOf("root", "tmp", "proc", "dev", "sys", "run", "var/log", "var/tmp", "home/user").forEach {
            File(rootfsDir, it).mkdirs()
        }
        // glibc 加载器：aarch64 用 ld-linux-aarch64.so.1
        listOf("usr/lib64/ld-linux-aarch64.so.1", "lib64/ld-linux-aarch64.so.1").forEach { p ->
            try {
                val f = File(rootfsDir, p)
                if (!f.exists()) {
                    f.parentFile?.mkdirs()
                    val real = File(rootfsDir, "usr/lib/aarch64-linux-gnu/ld-linux-aarch64.so.1")
                    if (real.exists()) {
                        java.nio.file.Files.createSymbolicLink(f.toPath(), real.toPath())
                    }
                }
            } catch (_: Exception) { }
        }
    }

    /** 纯 Kotlin 解析 tar 归档。 */
    /**
     * 用 RandomAccessFile 精确按偏移读取 tar 条目。
     * 流式读取在 ART 上会出现边界差异导致错位，这里显式控制偏移最稳。
     */
    /** 用共享的 tar 解析器解压（PAX / GNU 长名 / 符号链接 linkname 全支持）。 */
    private fun extractTarFromFile(tarFile: File, dest: File): Int =
        TarExtractor.extract(tarFile, dest)

    /**
     * 流式执行：每读到一行就回调 onLine，命令结束后回调 onDone(exitCode)。
     * 用于终端实时输出（长命令如 npm install 能看到进度）。
     */
    fun runStream(
        command: String,
        onLine: (String) -> Unit,
        onDone: (Boolean) -> Unit
    ) {
        if (!isInstalled() || !isRootfsReady()) {
            onLine("引擎未安装或就绪"); onDone(false); return
        }
        if (!isArm64()) {
            onLine("容器执行仅支持 arm64-v8a"); onDone(false); return
        }
        try {
            val launcher = File(binDir, "libproroot.so")
            if (!launcher.canExecute()) {
                listOf("libproroot.so", "libproroot-runtime.so", "libproroot-linker.so",
                    "libproroot-bridge.so", "libproroot-stub-loader.so").forEach {
                    File(binDir, it).setExecutable(true, false)
                }
                if (!launcher.canExecute()) {
                    onLine("引擎二进制无执行权限，请卸载重装"); onDone(false); return
                }
            }
            val cmds = listOf(
                launcher.absolutePath, "-r", rootfsDir.absolutePath,
                "-0", "--link2symlink", "-w", "/", "/bin/sh", "-c", command
            )
            val builder = ProcessBuilder(cmds)
            builder.directory(rootfsDir)
            builder.redirectErrorStream(true)
            builder.environment()["PROROOT_TMP_DIR"] = engineDir.absolutePath
            builder.environment()["HOME"] = "/root"
            builder.environment()["PATH"] =
                "/usr/local/lib/node/bin:/usr/local/bin:/usr/bin:/bin:/usr/local/sbin:/usr/sbin:/sbin"
            builder.environment()["TMPDIR"] = "/tmp"
            val p = builder.start()
            // 逐行读取，实时回调
            p.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.forEach { onLine(it) }
            }
            p.waitFor()
            onDone(p.exitValue() == 0)
        } catch (e: Exception) {
            onLine("执行失败：${e.message ?: e.javaClass.simpleName}")
            onDone(false)
        }
    }

    /** 在容器内执行一条命令，返回 (成功, 输出)。 */
    fun run(command: String): Pair<Boolean, String> = runWithEnv(command, emptyMap())

    /** 在容器内执行命令，可注入额外环境变量（如 PATH / HOME）。 */
    fun runWithEnv(command: String, extraEnv: Map<String, String>): Pair<Boolean, String> {
        if (!isInstalled() || !isRootfsReady()) return false to "引擎未安装或就绪"
        if (!isArm64()) return false to "容器执行仅支持 arm64-v8a（当前 ${Build.SUPPORTED_ABIS.firstOrNull()}）"
        return try {
            val launcher = File(binDir, "libproroot.so")
            // 老版本安装时漏设了执行位（error=13 Permission denied），这里每次执行前兜底修复
            if (!launcher.canExecute()) {
                listOf("libproroot.so", "libproroot-runtime.so", "libproroot-linker.so",
                    "libproroot-bridge.so", "libproroot-stub-loader.so").forEach {
                    File(binDir, it).setExecutable(true, false)
                }
                if (!launcher.canExecute()) return false to "引擎二进制无执行权限，请卸载重装"
            }
            // proroot 用法：-r rootfs  -0 伪 root  --link2symlink  -w 工作目录  命令
            val cmds = listOf(
                launcher.absolutePath,
                "-r", rootfsDir.absolutePath,
                "-0", "--link2symlink",
                "-w", "/",
                "/bin/sh", "-c", command
            )
            val builder = ProcessBuilder(cmds)
            builder.directory(rootfsDir)
            builder.redirectErrorStream(true)
            builder.environment()["PROROOT_TMP_DIR"] = engineDir.absolutePath
            // 容器内常用环境：PATH 指向装好的 Node，HOME 指向可写目录
            builder.environment()["HOME"] = "/root"
            builder.environment()["PATH"] =
                "/usr/local/lib/node/bin:/usr/local/bin:/usr/bin:/bin:/usr/local/sbin:/usr/sbin:/sbin"
            builder.environment()["TMPDIR"] = "/tmp"
            extraEnv.forEach { (k, v) -> builder.environment()[k] = v }
            val p = builder.start()
            val out = p.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            p.waitFor(120, java.util.concurrent.TimeUnit.SECONDS)
            if (!p.isAlive) p.destroyForcibly()
            true to out.take(16000)
        } catch (e: Exception) {
            false to "执行失败：${e.javaClass.simpleName} - ${e.message}"
        }
    }

    /** 在容器内安装 DSH 的 npm 依赖（需要容器可执行，arm64）。 */
    fun installDshDependencies(onProgress: (String) -> Unit): Pair<Boolean, String> {
        val dshDir = File(rootfsDir, "usr/local/lib/node_modules/@deepseek-ai/dsh")
        if (!dshDir.isDirectory) return false to "DSH 主包尚未安装"
        onProgress("正在容器内执行 npm install（98 个依赖，首次较慢）…")
        val (ok, out) = runWithEnv(
            "cd /usr/local/lib/node_modules/@deepseek-ai/dsh && " +
                "/usr/local/lib/node/bin/npm install --omit=dev --no-audit --no-fund --loglevel=error",
            mapOf("npm_config_cache" to "/root/.npm")
        )
        return if (ok && !out.contains("ERR!")) true to "依赖安装完成"
        else false to "依赖安装失败：\n${out.take(2000)}"
    }

    /** 最近日志（真实命令输出）。 */
    fun logs(): List<String> = try {
        if (!logFile.exists()) emptyList()
        else logFile.readLines().takeLast(100)
    } catch (_: Exception) { emptyList() }

    fun appendLog(line: String) {
        try {
            logFile.appendText(line + "\n")
        } catch (_: Exception) { }
    }

    /** 清空运行日志。 */
    fun clearLogs() {
        try {
            if (logFile.exists()) logFile.writeText("")
        } catch (_: Exception) { }
    }
}
