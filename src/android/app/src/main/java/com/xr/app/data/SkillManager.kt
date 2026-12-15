package com.xr.app.data

import android.content.Context
import java.io.File

/** 一条技能信息：name/description 来自 SKILL.md frontmatter，path 为技能目录绝对路径。 */
data class SkillInfo(
    val name: String,
    val description: String,
    val path: String,
    val hasScript: Boolean
)

/**
 * 本机技能管理：技能根目录为 filesDir/skills。
 * 只识别根目录下一级、包含 SKILL.md 的文件夹。
 */
class SkillManager(context: Context) {
    private val skillsDir: File = File(context.applicationContext.filesDir, "skills").apply {
        try {
            if (!exists()) mkdirs()
        } catch (_: Exception) {
            // 目录创建失败时，后续每个方法仍各自兜底，不向外抛异常
        }
    }

    fun list(): List<SkillInfo> {
        return try {
            val dirs = skillsDir.listFiles { f -> f.isDirectory && File(f, SKILL_FILE).isFile }
                ?: return emptyList()
            dirs.mapNotNull { dir ->
                try {
                    val parsed = parseSkillMd(dir)
                    SkillInfo(
                        name = parsed.first,
                        description = parsed.second,
                        path = dir.absolutePath,
                        hasScript = hasScript(dir)
                    )
                } catch (_: Exception) {
                    null
                }
            }.sortedBy { it.name.lowercase() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** 创建示例技能；任何异常都转成 false，保证调用方不崩。 */
    fun createSample(): Boolean {
        return try {
            val dir = File(skillsDir, "hello")
            if (!dir.exists() && !dir.mkdirs()) {
                false
            } else {
                val md = File(dir, SKILL_FILE)
                if (md.exists()) {
                    true
                } else {
                    val content = listOf(
                        "---",
                        "name: hello",
                        "description: 示例技能",
                        "---",
                        "",
                        "# Hello Skill",
                        "",
                        "这是一个 XR 示例技能，可直接删除或替换。",
                        "",
                        "用法：在对话里提到 hello 即可引用本技能。"
                    ).joinToString("\n")
                    md.writeText(content, Charsets.UTF_8)
                    true
                }
            }
        } catch (_: Exception) {
            false
        }
    }

    /** 删除指定技能目录（递归）。folderName 只能是 skills 根目录下的一级文件夹名。 */
    fun delete(folderName: String): Boolean {
        return try {
            val safeName = safeFolderName(folderName) ?: return false
            val root = skillsDir.canonicalFile
            val target = File(root, safeName).canonicalFile
            if (!target.exists() || !target.isDirectory || target == root) {
                false
            } else if (!target.path.startsWith(root.path + File.separator)) {
                false
            } else {
                target.deleteRecursively()
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * 从本地路径导入技能。
     * - 文件夹且含 SKILL.md：整目录复制进 skills 目录；
     * - 单个 SKILL.md 文件：复制到以其父目录命名的技能文件夹中。
     */
    fun importFrom(sourcePath: String): Boolean {
        if (sourcePath.isBlank()) return false
        return try {
            val source = File(sourcePath)
            val root = skillsDir.canonicalFile

            when {
                source.isDirectory && File(source, SKILL_FILE).isFile -> {
                    val safeName = safeFolderName(source.name)
                    if (safeName == null) {
                        false
                    } else {
                        val target = File(root, safeName)
                        if (target.exists() && !target.deleteRecursively()) {
                            false
                        } else {
                            source.copyRecursively(target, overwrite = true)
                        }
                    }
                }

                source.isFile && source.name.equals(SKILL_FILE, ignoreCase = true) -> {
                    val parentName = source.parentFile?.name
                    val safeName = safeFolderName(parentName ?: "imported_skill")
                    if (safeName == null) {
                        false
                    } else {
                        val targetDir = File(root, safeName)
                        if (!targetDir.exists() && !targetDir.mkdirs()) {
                            false
                        } else {
                            try {
                                source.copyTo(File(targetDir, SKILL_FILE), overwrite = true)
                                true
                            } catch (_: Exception) {
                                false
                            }
                        }
                    }
                }

                else -> false
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun parseSkillMd(dir: File): Pair<String, String> {
        val lines = try {
            File(dir, SKILL_FILE).readLines(Charsets.UTF_8)
        } catch (_: Exception) {
            emptyList()
        }

        var name: String? = null
        var description: String? = null

        if (lines.firstOrNull()?.trim() == FRONTMATTER) {
            var i = 1
            while (i < lines.size) {
                val line = lines[i].trim()
                if (line == FRONTMATTER) break
                val parts = line.split(':', limit = 2)
                if (parts.size == 2) {
                    when (parts[0].trim().lowercase()) {
                        "name" -> name = cleanValue(parts[1])
                        "description" -> description = cleanValue(parts[1])
                    }
                }
                i++
            }
        }

        val finalName = name?.takeIf { it.isNotBlank() } ?: dir.name
        val firstContentLine = lines.firstOrNull {
            it.isNotBlank() && it.trim() != FRONTMATTER
        }?.let { cleanValue(it) } ?: ""
        val finalDescription = description?.takeIf { it.isNotBlank() } ?: firstContentLine
        return finalName to finalDescription
    }

    private fun cleanValue(raw: String): String =
        raw.trim().trim('"', '\'').trim()

    private fun hasScript(dir: File): Boolean {
        return try {
            dir.walkTopDown().any { f ->
                f.isFile && f.extension.lowercase() in SCRIPT_EXTENSIONS
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun safeFolderName(name: String): String? {
        val trimmed = name.trim()
        if (trimmed.isBlank() || trimmed == "." || trimmed == "..") return null
        if (trimmed.contains('/') || trimmed.contains('\\')) return null
        return trimmed
    }

    private companion object {
        const val SKILL_FILE = "SKILL.md"
        const val FRONTMATTER = "---"
        val SCRIPT_EXTENSIONS = setOf("py", "js", "sh")
    }
}
