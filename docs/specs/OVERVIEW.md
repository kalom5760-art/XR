# XR 产品定位与架构概览

## 一、定位

XR 与 OpenMinis 定位一致：**跨平台、设备端、私有的 AI Agent**。

- 面向 iOS 与 Android 的原生应用
- 用户自带模型（BYO Model）：Claude / GPT / Gemini 等，通过 API Key 或账号登录
- 给 Agent 一台"真正的电脑"：设备端 Linux 沙箱 + 浏览器自动化 + 设备工具 + 持久记忆
- 免费、开源（GPLv3）

## 二、核心能力层

```
┌─────────────────────────────────────────────┐
│              对话 / Agent UI                │  SwiftUI · Compose
├─────────────────────────────────────────────┤
│        工具编排层 (Tool Orchestrator)        │  意图 → 工具调用 → 结果回灌
├──────────────┬──────────────┬───────────────┤
│ Linux 沙箱   │ 浏览器自动化  │ 设备集成工具   │
│ Alpine + iSH │ WebView/引擎 │ 健康/日历/提醒 │
│ / PRoot      │              │ 蓝牙/HomeKit… │
├──────────────┴──────────────┴───────────────┤
│     Skills（SKILL.md）  +  持久记忆          │
├─────────────────────────────────────────────┤
│  模型适配层：Claude / GPT / Gemini / 自定义   │
└─────────────────────────────────────────────┘
```

## 三、关键设计原则

1. **设备端优先**：沙箱在设备上运行，文件与状态尽量留在本地。
2. **模型可替换**：模型适配层抽象，用户自带密钥，避免绑定单一厂商。
3. **Skill 即插即用**：兼容 Claude / Codex / OpenClaw / Hermes 的 SKILL.md 约定，元数据常驻、正文按需加载。
4. **原生卸载**：重型或平台特定任务交给原生代码，沙箱只负责通用计算。
5. **工作区隔离**：`xr://workspace/` 地址组织独立上下文，避免会话串味。

## 四、沙箱技术路线

- **iOS**：iSH（Linux 用户态模拟）+ Alpine minirootfs
- **Android**：PRoot（用户态 chroot）+ Alpine minirootfs
- 底层依赖（iSH / PRoot / FFmpeg / LAME / rclone / rootfs）从源码构建，不提交二进制

## 五、工程目录

| 路径 | 说明 |
|---|---|
| `src/ios/` | iOS 应用（Swift / SwiftUI）与扩展 |
| `src/android/` | Android 应用（Kotlin / Compose）与 JNI |
| `src/shared/` | 双平台共享资源 |
| `assets/branding/` | 品牌母版（app_icon.png / app_logo.svg） |
| `assets/android/`、`assets/ios/` | 平台图标生成产物 |
| `docs/specs/` | 架构与接口规格 |
| `scripts/build_branding.py` | 图标生成脚本 |

## 六、软件包命名

- 应用显示名：**XR**
- Android applicationId / namespace：`com.xr.app`
- iOS Bundle Display Name：`XR`，Bundle Identifier 建议 `com.xr.app`
- ABI 与产品名统一为 XR，不混用其他名称
