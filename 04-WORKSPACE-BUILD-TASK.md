# 04-WORKSPACE-BUILD-TASK.md — 工作台搭建职能执行任务书

> 用途：新环境接手 XR 时，按本任务书搭好开发/验证工作台。

## 1. 环境与路径

| 项 | 值 |
|---|---|
| 项目根 | `D:\Users\59507\Desktop\项目\XR` |
| Android 工程 | `src/android` |
| Gradle | `tools/gradle-8.9\bin\gradle.bat`（tools/ 不入库） |
| Android SDK | `C:\Android\Sdk` |
| adb | `C:\Android\Sdk\platform-tools\adb.exe` |
| 测试设备 | `emulator-5580`（Pixel_7_Pro，x86_64）——**不要碰 5554** |

## 2. 搭建步骤

1. 确认 JDK 17 + Android SDK 34 可用
2. 确认 `tools/gradle-8.9` 存在（缺失需重新获取，不入 git）
3. PowerShell 编码：写文件用 UTF8 无 BOM；读文件 `-Encoding UTF8`；`grep` 用 `Select-String`
4. 跑一次干净构建：
   ```powershell
   $env:JAVA_TOOL_OPTIONS="-Dfile.encoding=UTF-8"
   cd D:\Users\59507\Desktop\项目\XR\src\android
   & cmd /c "D:\Users\59507\Desktop\项目\XR\tools\gradle-8.9\bin\gradle.bat clean assembleDebug --no-daemon"
   ```
5. 确认产物 `app/build/outputs/apk/debug/app-debug.apk`（当前约 46MB，含 28.55MB 引擎资产）
6. 装到 emulator-5580 做 UI 冒烟：设置 → 引擎 → 本机引擎 / 工具链，确认页面渲染

## 3. 验证边界（必须知道）

- 模拟器是 x86_64；proroot 引擎是 arm64 → **模拟器跑不了容器内命令**
- 模拟器可验证：UI 渲染、安装引擎（解压 rootfs、建符号链接、文件统计）、Node/DSH 装进容器
- 模拟器不可验证：`uname -a`、工具链 apt/npm 安装、流式终端真机效果、执行位修复后 error=13
- 需要这些验证必须有 arm64 真机（用户负责提供）

## 4. 常见坑

- PowerShell 中文路径 + 引号嵌套易出错，复杂替换写 `.py` 脚本执行
- `String(ByteArray, offset, len, Charset)` 在 Kotlin 里构造行为与 Java 不同，用 `copyOfRange`
- tar size 字段是八进制且尾部带 NUL，trim 要 `trim { it == '\u0000' || it == ' ' }`
- 符号链接目标在 header linkname（偏移 157），不在数据区
- assets 里 `.gz` 会被 aapt 自动解压；用 `.tgz` + noCompress 保持 gzip 原样
- AssetManager 大文件流式读取在 ART 上不可靠，先复制到 files 再用普通文件流
