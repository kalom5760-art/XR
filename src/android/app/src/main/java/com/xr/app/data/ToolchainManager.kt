package com.xr.app.data

import android.content.Context

/**
 * 工具链管理器：声明式工具清单，装进 Ubuntu 容器，装完校验命令可用、PATH 直接生效。
 *
 * 对标"系统工具链(Termux) + 扩展中心(CLI)"的实现，但走 Ubuntu glibc rootfs 路线：
 *  - 系统工具：容器里 apt install（Ubuntu 24.04 arm64 官方源齐全）
 *  - CLI 扩展：容器里 npm install -g（用已装的 Node）
 * 每项带 installCmd / verifyCmd，安装后真的跑一次 command -v 校验，不是"目录存在就算装好"。
 */
class ToolchainManager(
    private val context: Context,
    private val engine: EngineManager
) {
    data class Tool(
        val id: String,
        val name: String,
        val desc: String,
        val group: Group,
        val installCmd: String,
        val verifyCmd: String
    )

    enum class Group(val label: String) {
        SYSTEM("系统工具链"),
        CLI("扩展中心 · CLI 工具")
    }

    /** 声明式清单：19 项系统工具 + 6 项 CLI 扩展。 */
    val tools: List<Tool> = listOf(
        // ---- 系统工具链（apt）----
        Tool("python3", "Python 3", "脚本与数据处理", Group.SYSTEM,
            "export DEBIAN_FRONTEND=noninteractive; apt-get update -qq && apt-get install -y -qq python3", "command -v python3"),
        Tool("golang", "Go", "编译 Go 程序", Group.SYSTEM,
            "export DEBIAN_FRONTEND=noninteractive; apt-get install -y -qq golang-go", "command -v go"),
        Tool("rustc", "Rust", "cargo 工具链", Group.SYSTEM,
            "export DEBIAN_FRONTEND=noninteractive; apt-get install -y -qq rustc cargo", "command -v cargo"),
        Tool("clang", "Clang", "C/C++ 编译器", Group.SYSTEM,
            "export DEBIAN_FRONTEND=noninteractive; apt-get install -y -qq clang", "command -v clang"),
        Tool("jdk17", "OpenJDK 17", "Java 运行时与 javac", Group.SYSTEM,
            "export DEBIAN_FRONTEND=noninteractive; apt-get install -y -qq openjdk-17-jdk-headless", "command -v javac"),
        Tool("git", "Git", "版本控制", Group.SYSTEM,
            "export DEBIAN_FRONTEND=noninteractive; apt-get install -y -qq git", "command -v git"),
        Tool("ruby", "Ruby", "Ruby 解释器", Group.SYSTEM,
            "export DEBIAN_FRONTEND=noninteractive; apt-get install -y -qq ruby", "command -v ruby"),
        Tool("php", "PHP", "PHP 解释器", Group.SYSTEM,
            "export DEBIAN_FRONTEND=noninteractive; apt-get install -y -qq php-cli", "command -v php"),
        Tool("perl", "Perl", "Perl 解释器", Group.SYSTEM,
            "export DEBIAN_FRONTEND=noninteractive; apt-get install -y -qq perl", "command -v perl"),
        Tool("lua", "Lua 5.4", "轻量脚本语言", Group.SYSTEM,
            "export DEBIAN_FRONTEND=noninteractive; apt-get install -y -qq lua5.4", "command -v lua5.4"),
        Tool("sqlite", "SQLite", "数据库命令行", Group.SYSTEM,
            "export DEBIAN_FRONTEND=noninteractive; apt-get install -y -qq sqlite3", "command -v sqlite3"),
        Tool("ffmpeg", "FFmpeg", "音视频处理", Group.SYSTEM,
            "export DEBIAN_FRONTEND=noninteractive; apt-get install -y -qq ffmpeg", "command -v ffmpeg"),
        Tool("adb", "ADB", "adb / fastboot", Group.SYSTEM,
            "export DEBIAN_FRONTEND=noninteractive; apt-get install -y -qq adb fastboot", "command -v adb"),
        Tool("vim", "Vim", "终端编辑器", Group.SYSTEM,
            "export DEBIAN_FRONTEND=noninteractive; apt-get install -y -qq vim-tiny", "command -v vim"),
        Tool("nano", "nano", "轻量编辑器", Group.SYSTEM,
            "export DEBIAN_FRONTEND=noninteractive; apt-get install -y -qq nano", "command -v nano"),
        Tool("tmux", "tmux", "终端复用", Group.SYSTEM,
            "export DEBIAN_FRONTEND=noninteractive; apt-get install -y -qq tmux", "command -v tmux"),
        Tool("make", "make", "构建工具", Group.SYSTEM,
            "export DEBIAN_FRONTEND=noninteractive; apt-get install -y -qq make", "command -v make"),
        Tool("curl", "curl", "网络请求", Group.SYSTEM,
            "export DEBIAN_FRONTEND=noninteractive; apt-get install -y -qq curl ca-certificates", "command -v curl"),
        Tool("openssh", "OpenSSH", "ssh 客户端", Group.SYSTEM,
            "export DEBIAN_FRONTEND=noninteractive; apt-get install -y -qq openssh-client", "command -v ssh"),

        // ---- CLI 扩展（npm -g）----
        Tool("typescript", "typescript", "tsc 编译器", Group.CLI,
            "npm install -g typescript", "command -v tsc"),
        Tool("tsx", "tsx", "直接运行 TypeScript", Group.CLI,
            "npm install -g tsx", "command -v tsx"),
        Tool("prettier", "prettier", "代码格式化", Group.CLI,
            "npm install -g prettier", "command -v prettier"),
        Tool("eslint", "eslint", "JS/TS 静态检查", Group.CLI,
            "npm install -g eslint", "command -v eslint"),
        Tool("httpserver", "http-server", "静态文件服务器", Group.CLI,
            "npm install -g http-server", "command -v http-server"),
        Tool("nodemon", "nodemon", "文件变更自动重启", Group.CLI,
            "npm install -g nodemon", "command -v nodemon")
    )

    /** 真实校验某个工具是否可用（在容器里跑 command -v）。 */
    fun isInstalled(tool: Tool): Boolean {
        if (!engine.isInstalled() || !engine.isRootfsReady()) return false
        val (ok, out) = engine.runWithEnv(tool.verifyCmd, emptyMap())
        return ok && out.trim().isNotBlank()
    }

    /** 批量校验：一次性跑多条 command -v，返回 id->已安装。避免逐项起进程太慢。 */
    fun checkAll(): Map<String, Boolean> {
        if (!engine.isInstalled() || !engine.isRootfsReady()) return tools.associate { it.id to false }
        val result = tools.associate { it.id to false }.toMutableMap()
        // 每条命令输出 "id:PATH"，空则未安装
        val script = tools.joinToString("; ") { t ->
            "printf '%s:' '${t.id}'; ${t.verifyCmd} 2>/dev/null || true; printf '\\n'"
        }
        val (ok, out) = engine.runWithEnv(script, emptyMap())
        if (!ok) return result
        out.lines().forEach { line ->
            val parts = line.split(":", limit = 2)
            if (parts.size == 2 && parts[1].trim().isNotBlank()) {
                result[parts[0].trim()] = true
            }
        }
        return result
    }
}
