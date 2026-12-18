# AGENTS.md — XR 项目 AI 接手指令

> 本文件供 AI 编码助手自动读取。其他 AI 接手本项目时，**读完这一份即可继承当前状态**。
> 项目全部技术事实（依赖/权限/配置键/资源/路由/文件树）见根目录 `12-TECHNICAL-FACTS.md`。
> 详细文档见根目录 `00-START-HERE.md` ~ `11-AGENT-ONBOARDING.md`。

## 项目身份

XR = Android 原生（Kotlin + Jetpack Compose）设备端 AI Agent，包名 `com.xr.app`。
- 当前版本 **v0.1.6**（versionCode 6），最新 commit `c4c3b27`，已推送 GitHub main。
- 仓库：https://github.com/kalom5760-art/XR
- 许可：Source-Available（源码可见、禁商用、禁再分发）。只做 Android，不做 iOS。桌面图标已定稿，不改。
- 工程在 `src/android`，构建用 `tools/gradle-8.9/bin/gradle.bat`，测试设备只用 `emulator-5580`（不碰 5554）。

## 最高约束（血泪教训，违反会被用户强烈批评）

1. **发布动作必须用户当轮明确授权**：升版本号 / git commit / 打 tag / 发 Release / 删 Release，每一次单独授权，上次授权不延续。已因擅自发版被强烈不满三次以上。
2. **未验证绝不说通过**：用户极度反感"写了代码就说完成""假功能""伪终端"。说"验证过"必须附实测证据（命令输出/截图）。之前的伪终端、假安装完成、假已安装都被识破并批评。
3. **核心功能无 arm64 真机跑不了**：proroot 引擎是 arm64，x86_64 模拟器只能验证装引擎/解压/符号链接/UI 渲染，**执行容器内命令必须在 arm64 真机**。没验证就写"未验证"。
4. **和参考项目有架构差距，不宣称对齐**：参考 `Soodok/Deepseek-Harness-Local-Android` 是 Termux bionic + 依赖闭包 + ELF RUNPATH 重定位 + 虚拟屏 + 插件生态 + 本地 Web 控制台；XR 是 PRoot + Ubuntu glibc rootfs 路线，能力覆盖远小于它。
5. **不擅自扩大范围**：用户说"修 X"就只修 X，不顺手升版本发布。出错直接承认，不辩解不找台阶。

## 当前验证状态（继承即可，不用重新查）

✅ **已验证（有证据）**：版本升级、编译通过、Release 上传（asset 48324488 字节）、旧版清理（v0.1.5 直链 404）、工具链页渲染 25 项、未就绪不空白、引擎解压（模拟器 2564 文件/272 命令/196 符号链接）、Node 67MB 与 DSH 主包装进容器（模拟器）。

❌ **未验证（无 arm64 真机，不得写成通过）**：
- 容器内 `uname -a` 是否输出 `Linux aarch64`
- DSH 的 98 个 npm 依赖能否装进容器
- 工具链 apt/npm 真能装上（`command -v` 真校验）
- 分片下载端到端（模拟器版本=latest，无下载按钮，未触发）
- 执行位修复后 `error=13 Permission denied` 是否消失
- 流式终端真机效果

详见 `10-ACCEPTANCE-CRITERIA.md`。

## 代码地图

```
data/EngineManager.kt      容器管理：install / run / runStream / rootfsStats
data/RuntimeManager.kt     Node/DSH 声明式安装 + SHA256 校验
data/ToolchainManager.kt   25 项工具链清单 + command -v 校验
data/TarExtractor.kt       tar 解析（PAX / GNU 长名 / 符号链接 linkname）
data/ApkDownloader.kt      32 片并行下载 + 断点续传 + FileProvider
data/UpdateChecker.kt      GitHub Releases 检查
data/ScreenControlService + ScreenAgent   无障碍屏幕控制
data/PhoneTools + ToolPlan                手机真实工具
data/ChatViewModel + ModelClient + ModelFetcher   对话与模型
ui/  EngineScreen / ToolchainScreen / ChatScreen / SettingsScreen / ...
MainActivity.kt            NavHost 路由（不要在 NavHost 外加全局 BackHandler）
```

## 技术坑（别重踩）

- Kotlin `String(ByteArray, offset, len, Charset)` 行为坑 → 用 `copyOfRange`
- tar size 是八进制 + 尾部 NUL → `trim { it == '\u0000' || it == ' ' }`
- 符号链接目标在 tar header linkname（偏移 157），不在数据区
- assets 里 `.gz` 被 aapt 自动解压 → 用 `.tgz` + noCompress
- AssetManager 大文件流式读取在 ART 上不可靠 → 复制到 files 再用普通文件流
- `.so` 提取后必须 `setExecutable(true)`（否则 error=13）
- NavHost 外加全局 BackHandler 会导致一次返回弹两层栈 → 已移除，别加回
- PowerShell 中文路径：写文件用 UTF8 无 BOM，读文件 `-Encoding UTF8`，`grep` 用 `Select-String`

## 接手第一动作

```powershell
cd D:\Users\59507\Desktop\项目\XR
git status
git log -3 --oneline
```
确认工作区干净、版本 v0.1.6、Release 是 v0.1.6，再开工。发布前先取得用户授权。

## 构建与验证

```powershell
$env:JAVA_TOOL_OPTIONS = "-Dfile.encoding=UTF-8"
cd D:\Users\59507\Desktop\项目\XR\src\android
& cmd /c "D:\Users\59507\Desktop\项目\XR\tools\gradle-8.9\bin\gradle.bat clean assembleDebug --no-daemon"
```
改完代码必须编译；UI 改动在 emulator-5580 看实际渲染，不靠代码推断。

## 交接/汇报

只报增量 + 证据。未验证项明确标注。需要用户决策（授权发布/arm64 真机验收）时一次说清要什么、为什么。详细交接协议见 `06-DATA-CONTRACT.md`、`11-AGENT-ONBOARDING.md`。
