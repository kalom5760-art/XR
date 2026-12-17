# 06-DATA-CONTRACT.md — 统一数据结构及交接协议

> 用途：定义 XR 关键数据结构与跨模块/跨 Agent 交接时的数据协议。

## 1. 版本与构建数据

```kotlin
// build.gradle.kts
versionCode = 6
versionName = "0.1.6"
// BuildConfig: BUILD_TIME = "yyyy-MM-dd HH:mm:ss"
```
关于页显示 `versionName` + BUILD_TIME，用于确认安装包版本。

## 2. 引擎状态数据（EngineManager）

```kotlin
EngineState(installed: Boolean, running: Boolean, rootfsReady: Boolean, detail: String)
RootfsStats(ready: Boolean, files: Int, dirs: Int, commands: Int, hasBash: Boolean, hasLoader: Boolean)
```
- `rootfsReady` 判定标准：bash 存在 + 100+ 命令 + 1000+ 文件（不依赖 os-release 符号链接）
- 终端一行：`TermLine(text: String, color: Color)`

## 3. 运行时/工具链清单（声明式）

```json
// assets/engine/xr-runtime.json
{ "node": { "version", "url", "sha256", "installDir" },
  "dsh":  { "version", "url", "sha256", "installDir" } }
```
```kotlin
Tool(id, name, desc, group, installCmd, verifyCmd)
Group: SYSTEM | CLI
```
- 安装判定必须 `command -v` 真校验，不是目录存在
- SHA256 必须真实值，校验不过就失败

## 4. 命令执行协议

```kotlin
run(command): Pair<Boolean, String>                    // 一次性输出
runStream(command, onLine: (String)->Unit, onDone: (Boolean)->Unit)  // 流式
runWithEnv(command, extraEnv)                         // 带环境变量
```
容器执行前提：`isInstalled() && isRootfsReady() && isArm64()`。

## 5. 更新与下载

```kotlin
UpdateChecker.Release(version, notes, apkUrl, pageUrl)
ApkDownloader.DownloadResult(ok, uri, error)   // uri 为 FileProvider content://
```
下载的 APK 落到 `cacheDir/update_apk`，分片缓存 `cacheDir/update_apk/xr-<ver>.parts/`。

## 6. 交接协议（跨 Agent）

交接必须包含：
1. `git status` / `git log -3` 快照
2. 当前版本号与安装包构建时间
3. 已验证 / 未验证清单（引用 10）
4. 工作区未提交改动列表
5. 下一步建议 + 需用户授权的事项

禁止用"应该可以""大概完成"这类模糊表述——要么给证据，要么标未验证。
