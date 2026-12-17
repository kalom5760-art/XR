package com.xr.app.data

import java.io.File
import java.io.RandomAccessFile

/**
 * 纯 Kotlin 的 tar 解析器（供引擎 rootfs 与运行时包共用）。
 *
 * 支持：
 *  - ustar / POSIX pax（Ubuntu 官方 rootfs 是 pax 格式）
 *  - GNU 长名扩展（typeflag 'L'）与长链接（typeflag 'K'）
 *  - 符号链接目标取自 header 的 linkname 字段（偏移 157），数据区仅作备选
 *  - size 字段按八进制解析，且裁掉尾部 NUL/空格
 *
 * 用 RandomAccessFile 精确按偏移读取，避免流式读取在不同 ART 版本上的边界差异。
 */
object TarExtractor {

    /** 从 tar 文件解析并落盘到 dest。返回处理条目数。 */
    fun extract(tarFile: File, dest: File): Int {
        var count = 0
        RandomAccessFile(tarFile, "r").use { raf ->
            val header = ByteArray(512)
            var paxPath: String? = null
            var paxLink: String? = null
            var pendingName: String? = null
            var pendingLink: String? = null
            while (true) {
                val read = try { raf.read(header) } catch (_: Exception) { -1 }
                if (read < 512) break
                var zero = 0
                while (zero < 512 && header[zero].toInt() == 0) zero++
                if (zero == 512) break

                val typeFlag = header[156].toInt() and 0xff
                val sizeStr = String(header.copyOfRange(124, 136), Charsets.US_ASCII)
                    .trim { it == '\u0000' || it == ' ' }
                val size = try { java.lang.Long.parseLong(sizeStr, 8) } catch (_: Exception) { 0L }

                val bodyStart = raf.filePointer
                val body = ByteArray(size.coerceAtMost((1024L * 1024 * 64)).toInt())
                var got = 0
                while (got < body.size) {
                    val n = raf.read(body, got, body.size - got)
                    if (n < 0) break
                    got += n
                }
                // 跳到数据区末尾并按 512 对齐
                raf.seek(bodyStart + size)
                val pad = ((512 - (size % 512)) % 512).toInt()
                if (pad > 0) raf.seek(raf.filePointer + pad)

                // pax 扩展头：path / linkpath 作用于下一个条目
                if (typeFlag == 'x'.code || typeFlag == 'g'.code) {
                    val txt = String(body.copyOfRange(0, body.size), Charsets.UTF_8)
                    txt.split("\n").forEach { line ->
                        val sp = line.indexOf(' ')
                        if (sp > 0) {
                            val kv = line.substring(sp + 1).trim()
                            val eq = kv.indexOf('=')
                            if (eq > 0) {
                                val key = kv.substring(0, eq)
                                val v = kv.substring(eq + 1)
                                if (key == "path") paxPath = v
                                else if (key == "linkpath") paxLink = v
                            }
                        }
                    }
                    continue
                }
                // GNU 长名 / 长链接
                if (typeFlag == 'L'.code || typeFlag == 'K'.code) {
                    val txt = String(body.copyOfRange(0, body.size), Charsets.UTF_8).trim('\u0000')
                    if (typeFlag == 'L'.code) pendingName = txt else pendingLink = txt
                    continue
                }

                var end = 0
                while (end < 100 && header[end].toInt() != 0) end++
                var name = String(header.copyOfRange(0, end), Charsets.UTF_8).trim()
                if (paxPath != null) { name = paxPath; paxPath = null }
                else if (pendingName != null) { name = pendingName; pendingName = null }
                if (name.isEmpty()) continue

                val isDir = typeFlag == '5'.code || name.endsWith("/")
                val isSymlink = typeFlag == '2'.code
                val outFile = File(dest, name)
                count++
                if (isDir) {
                    outFile.mkdirs()
                } else if (isSymlink) {
                    // 目标在 header 的 linkname 字段（157..257），数据区仅作备选
                    var target = String(header.copyOfRange(157, 257), Charsets.UTF_8)
                        .trim { it == '\u0000' || it == ' ' }
                    if (target.isEmpty()) {
                        target = String(body.copyOfRange(0, body.size), Charsets.UTF_8).trim('\u0000')
                    }
                    if (paxLink != null) { target = paxLink; paxLink = null }
                    else if (pendingLink != null) { target = pendingLink; pendingLink = null }
                    try {
                        outFile.parentFile?.mkdirs()
                        if (outFile.exists() || java.nio.file.Files.isSymbolicLink(outFile.toPath())) {
                            java.nio.file.Files.deleteIfExists(outFile.toPath())
                        }
                        if (target.isNotEmpty()) {
                            java.nio.file.Files.createSymbolicLink(
                                outFile.toPath(), java.nio.file.Paths.get(target)
                            )
                        }
                    } catch (_: Exception) { }
                } else {
                    outFile.parentFile?.mkdirs()
                    outFile.writeBytes(body)
                    outFile.setExecutable(true, false)
                }
            }
        }
        return count
    }
}
