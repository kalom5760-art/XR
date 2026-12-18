# 00-START-HERE.md — 操作指南

> 其他 AI / 开发者接手本项目，**先读这一份**，再按需查其他文档。
> 项目：XR（Android 设备端 AI Agent） · 当前版本 v0.1.6 · 更新于 2026-12-17

---

## 1. 一句话了解项目

XR 是 Android 原生（Kotlin + Jetpack Compose）的设备端 AI Agent：自带模型（BYO API Key）、屏幕控制、手机工具、联网搜索、技能系统、以及一个在手机上跑的 Ubuntu 容器（PRoot）作为"真终端 + 工具链底座"。

- 包名 `com.xr.app`，minSdk 26 / targetSdk 34 / compileSdk 34
- 仓库：https://github.com/kalom5760-art/XR
- 许可：**Source-Available**（源码可见、禁商用、禁再分发）——见 LICENSE
- 当前发布：v0.1.6（versionCode 6）

## 2. 最重要的事实（接手前必读，避免踩坑）

1. **发布动作必须用户明确授权**。升级版本号、git commit、打 tag、发 Release、删旧 Release，每一次都要用户当轮明确说"授权/发布/提交"。此前因擅自发版被用户强烈不满过多次。**不要自作主张。**
2. **不要虚构成果**。用户极度反感"写了代码就说完成"。说"验证过"必须给出实测证据（命令输出/截图）；没在 arm64 真机跑过的，明确写"未验证"。
3. **核心功能只有 arm64 真机能验证**。容器内命令执行（proroot 是 arm64），x86_64 模拟器只能验证"装引擎/解压/建符号链接/UI 渲染"，**跑不了命令**。没有真机就如实标注未验证。
4. **测试只用 emulator-5580**（Pixel_7_Pro）。不要碰 emulator-5554（别人的机器）。
5. **桌面图标已定稿**，不要改。
6. PowerShell 里路径含中文，写文件用 `[System.IO.File]::WriteAllText($p,$c,[System.Text.UTF8Encoding]::new($false))`，读文件用 `-Encoding UTF8`，否则毁文件。`grep` 不可用，用 `Select-String`。

## 3. 当前哪些验证过、哪些没有

✅ 有实测证据：版本升级、编译、Release 上传、旧版清理（404）、工具链页 UI 渲染 25 项、未就绪不空白、引擎下载解压文件统计、Node/DSH 装进容器（均在模拟器）。

❌ 未验证（无 arm64 真机）：容器内 `uname -a`、工具链 apt/npm 真能装上、分片下载端到端、执行位修复后 error=13 是否消失、流式终端真机效果。

详见 `10-ACCEPTANCE-CRITERIA.md`。

## 4. 怎么构建

```powershell
$tools = "D:\Users\59507\Desktop\项目\XR\tools"
$proj  = "D:\Users\59507\Desktop\项目\XR\src\android"
$env:JAVA_TOOL_OPTIONS = "-Dfile.encoding=UTF-8"
Set-Location $proj
& cmd /c "`"$tools\gradle-8.9\bin\gradle.bat`" assembleDebug --no-daemon"
```
产物：`src/android/app/build/outputs/apk/debug/app-debug.apk`

## 5. 怎么继续工作

- 接手后先 `git status` + `git log -3` 看当前状态
- 功能现状见 `01-PROJECT-BLUEPRINT.md`
- 要发布走 `07-VERSION-GOVERNANCE.md`，**先取得用户授权**
- 要验收走 `10-ACCEPTANCE-CRITERIA.md`，未验证项不要写成通过
- 要交接给下一个 AI 走 `11-AGENT-ONBOARDING.md`

## 6. 和参考项目的差距（诚实记录）

参考项目 `Soodok/Deepseek-Harness-Local-Android` 是完整发行版：Termux bionic 运行时 + 依赖闭包 + ELF RUNPATH 重定位 + 虚拟屏 + 几十个插件开关 + 本地 Web 控制台。XR 是 PRoot + Ubuntu glibc rootfs 路线，能力覆盖远小于参考项目。不要声称"已对齐"。

## 7. 文档索引

| 文档 | 用途 |
|---|---|
| 00-START-HERE.md | 本文件，操作指南 |
| 01-PROJECT-BLUEPRINT.md | 产品蓝图与建设范围 |
| 02-AGENTS.md | Agent 协作与执行规范 |
| 03-CODEX-AUDIT-TASK.md | 全量审计任务书 |
| 04-WORKSPACE-BUILD-TASK.md | 工作台搭建任务书 |
| 05-MASTER-COORDINATION.md | 主控协调指令 |
| 06-DATA-CONTRACT.md | 数据结构与交接协议 |
| 07-VERSION-GOVERNANCE.md | GitHub/版本/发布规范 |
| 08-AUTOMATION-POLICY.md | 自动同步与维护规则 |
| 09-BACKUP-CLEANUP-POLICY.md | 备份恢复与冗余清理 |
| 10-ACCEPTANCE-CRITERIA.md | 功能验收标准 |
| 11-AGENT-ONBOARDING.md | 其他 AI 接入指南 |
| 12-TECHNICAL-FACTS.md | 项目完整技术事实（依赖/权限/配置键/资源/路由/文件树） |
