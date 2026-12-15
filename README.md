# XR

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
[![Platforms](https://img.shields.io/badge/Platforms-iOS%20%7C%20Android-lightgrey.svg)](#platforms)

**Your private, on-device AI agent.**

XR 是一款跨平台（iOS / Android）的设备端 AI Agent 应用。它把 Claude、GPT、Gemini 等主流大模型接入原生移动体验，并给模型一台"真正的电脑"——在设备上运行的完整 Linux shell、浏览器自动化、可扩展技能、持久记忆和深度系统集成。

**完全免费、完全开源。**

产品理念：在 AI 时代，技术设计与代码不再是产品的护城河；最好的 Agent 来自与使用者的紧密反馈循环——用户的期待与反馈，才是让产品收敛成型的力量。

## 它能做什么

| | |
|---|---|
| **自带模型（BYO Model）** | 通过自己的 API Key 或账号登录接入 Claude、GPT、Gemini 等模型 |
| **真实 Linux Shell** | 设备端运行沙箱化 Alpine Linux，Agent 可安装包、运行脚本、操作真实文件 |
| **设备集成** | 健康、日历、提醒、通讯录、HomeKit、蓝牙、剪贴板、媒体、闹钟等作为工具暴露给 Agent |
| **浏览器自动化** | Agent 可代替你浏览网页、交互、抓取信息 |
| **技能与记忆** | 可扩展 Skills，跨会话持久记忆 |
| **工作区（Workspaces）** | 用 `xr://workspace/` 地址组织独立上下文 |
| **原生卸载（Native offloads）** | 繁重或平台特定工作交给原生代码，而非沙箱处理 |

## 典型使用场景

- **拍一张食物照片，自动记录营养**——识别菜品、估算热量与营养成分，写入健康应用
- **醒来就听你的时间线**——快捷指令触发 XR 抓取 X 时间线、生成摘要、合成语音并作为闹钟播放
- **把群聊变成任务**——从 Telegram 群提取 bug 与待办、去重，归入提醒事项
- **挂载 Obsidian 库**——作为普通工作区研究、整理并写回 Markdown 笔记
- **分享即日程**——通过系统分享面板把网页或消息交给 XR，自动创建含时间地点的日历事件

## Skills 机制

Skill 是一个含 `SKILL.md` 的文件夹——指令、可选脚本、引用与资源。请求命中时按需加载：元数据常驻上下文用于触发，正文与资源只在真正使用时才载入。

XR 有自己的工具系统，但不要求专为它写 Skill：**为 Claude、Codex、OpenClaw、Hermes Agent 编写的 Skill 通常可直接在 XR 中运行**。适配 XR 工具的 Skill 能直接调用 Linux shell、设备集成与原生卸载，因此运行效果更好。

## 平台

- **iOS**：Swift / SwiftUI，含分享、小组件、文件提供扩展；沙箱基于 iSH
- **Android**：Kotlin / Compose + JNI；沙箱基于 PRoot
- 底层依赖（iSH、PRoot、FFmpeg、LAME、rclone、Alpine rootfs）从源码构建

## 项目结构

```
src/ios/          iOS 应用（Swift / SwiftUI）+ 扩展
src/android/      Android 应用（Kotlin / Compose）+ JNI 原生代码
src/shared/       双平台共享资源
assets/branding/  品牌母版（app_icon.png / app_logo.svg）
assets/android/   Android 各密度图标
assets/ios/       iOS AppIcon.appiconset
docs/specs/       架构与接口规格
scripts/          构建与开发者工具
```

## 品牌资源

应用图标与矢量 Logo 位于 `assets/branding/`。全套平台图标由 `scripts/build_branding.py` 从 2048×2048 母版生成：

```sh
python scripts/build_branding.py
```

## 许可证

XR 基于 GNU General Public License v3.0 发布。

## 致谢

XR 站在大量开源项目的肩膀上。沙箱核心：iSH（iOS 上的 Linux 用户态模拟）、PRoot（Android 上的用户态 chroot）、Alpine Linux（minirootfs）。媒体与文本：FFmpeg、LAME、cppjieba、KaTeX。完整清单见 THIRD_PARTY_LICENSES.md。
