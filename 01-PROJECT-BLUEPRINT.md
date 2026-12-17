# 01-PROJECT-BLUEPRINT.md — 完整产品蓝图及建设范围

> 更新 2026-12-17 · 基于 v0.1.6 实际代码

## 1. 产品定位

XR = "Your private, on-device AI agent"。Android 原生设备端 AI Agent：把主流大模型接入原生移动体验，并给模型一台"跑在手机上的电脑"（Linux 容器 + 工具链 + 屏幕控制 + 设备集成）。

许可：Source-Available（源码可见、禁商用、禁再分发）。

## 2. 技术栈与边界

- Android 原生 Kotlin + Jetpack Compose，单模块 `app`
- minSdk 26 / targetSdk 34 / compileSdk 34
- 网络：OkHttp；JSON：org.json；协程：kotlinx.coroutines
- 容器：**PRoot**（proroot，arm64）+ **Ubuntu 24.04 arm64 rootfs**（assets 内 28.55MB .tgz）
- 不做 iOS / SwiftUI（用户明确只看 Android）

## 3. 功能地图（按实际代码）

### 3.1 对话与模型（ChatScreen / ChatViewModel / ModelClient / ModelFetcher）
- BYO 模型：用户填 API Key / baseUrl，支持 Claude/GPT/Gemini 等 OpenAI 兼容接口
- 模型页真实拉 `/models` 列表、搜索、选择；无模型时空态（不写死 gpt-4o-mini）
- 流式输出、消息气泡、系统提示词/人设
- 语音三档（设置里真生效）

### 3.2 本机引擎（EngineManager / RuntimeManager / TarExtractor / EngineScreen）
- PRoot 容器 + Ubuntu 24.04 rootfs，App 内解压安装（真实 2564 文件 / 272 命令 / 196 符号链接，模拟器验证）
- 声明式运行时：Node.js 22 + DSH 0.3.0-rc.3，带真实 SHA256 校验
- 真终端（v0.1.6）：流式输出、回车执行、历史翻页、常用命令、清屏
- 工具链页（v0.1.6）：19 系统工具 + 6 CLI，apt/npm 安装，装完 `command -v` 校验

### 3.3 手机操控（PhoneTools / PhoneToolsScreen / ToolPlan）
- 真实打开任意 App（queryIntentActivities + Manifest `<queries>`）
- 闹钟/计时器/亮度/音量/WiFi/蓝牙面板/拨号/短信/网页
- 权限守卫 PermissionGuard

### 3.4 屏幕智能体（ScreenControlService / ScreenAgent / ScreenControlScreen）
- AccessibilityService 真手势（tap/longPress/swipe/inputText/clickByText/goBack/goHome）+ 读屏控件树
- ScreenAgent 循环：读屏 → 模型决策 JSON action → 执行 → 再读屏（最多 8 轮），无模型降级文本匹配
- **注意**：这是抢真机屏幕的无障碍方案，与参考项目的"后台虚拟屏"不同层级

### 3.5 系统与更新
- 应用内自动更新（ApkDownloader：32 片并行 + 断点续传 + FileProvider 安装；UpdateChecker 查 GitHub Releases；UpdateBanner）
- 构建时间显示在关于页（确认装的是哪个包）
- 联网搜索（WebSearch）、技能系统（SkillManager）、触发器（TriggerManager）、媒体（MediaStore）

## 4. 建设范围（已做 / 未做）

| 领域 | 已做 | 未做 / 差距 |
|---|---|---|
| 引擎 | PRoot+Ubuntu 容器、Node/DSH、25 项工具链清单 | 容器内执行未在 arm64 真机验证；工具链 apt/npm 真装未验证 |
| 终端 | 流式/回车/历史（代码层） | 真机长命令效果未验证 |
| 屏幕控制 | 无障碍真手势 | 参考项目的后台虚拟屏未实现 |
| 插件生态 | 无 | 参考项目几十个插件开关 + 社区市场，XR 无 |
| 运行时路线 | Ubuntu glibc rootfs + 官方 glibc Node | 参考项目用 Termux bionic + 依赖闭包 + ELF RUNPATH 重定位，XR 未做 |
| 发布 | GitHub Releases + 分片下载 + 自动更新 | release 签名（当前 debug 签名） |

## 5. 已知问题

1. 容器内命令执行、工具链安装、分片下载端到端、执行位修复——均无 arm64 真机验证。
2. README.md 有过时描述（写 Alpine Linux / 沙箱化 shell，实际是 Ubuntu 24.04 / PRoot 容器），后续应更新。
3. 参考项目能力覆盖远大于 XR，不要声称对齐。

## 6. 下一步建议

按 `10-ACCEPTANCE-CRITERIA.md` 的未验证项，在 arm64 真机逐条验收：uname -a → DSH 装依赖 → 工具链装 Python。
