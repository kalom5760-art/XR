# 11-AGENT-ONBOARDING.md — 其他 Agent 接入及项目接管指南

> 用途：其他 AI / Agent 接手 XR 项目时，按本指南快速进入状态。**先读 00-START-HERE.md**。

## 1. 30 秒进入状态

```powershell
cd D:\Users\59507\Desktop\项目\XR
git status
git log -3 --oneline
Get-Content 00-START-HERE.md
```
当前：v0.1.6 / commit c6eaa66 / 工作区应干净 / 最新 Release v0.1.6。

## 2. 接手前必须接受的五条事实

1. **发布需用户当轮授权**——commit/tag/release/升版本，每次单独授权。擅自发版已致用户强烈不满多次。
2. **未验证不准说通过**——只有 arm64 真机能验证容器执行；模拟器只能验证装/解压/UI。见 `10-ACCEPTANCE-CRITERIA.md`。
3. **用户极度反感敷衍与假功能**——之前做过伪终端、假安装完成、假已安装，都被识破并强烈批评。诚实第一。
4. **测试设备 emulator-5580**，不碰 5554。桌面图标已定稿不改。只做 Android。
5. **和参考项目（Soodok/Deepseek-Harness-Local-Android）有架构差距**——它在 Termux bionic 路线 + 虚拟屏 + 插件生态，XR 是 PRoot+Ubuntu glibc 路线，不宣称对齐。

## 3. 代码地图

```
data/
  EngineManager.kt       容器管理（run/runStream/install/状态）
  RuntimeManager.kt      Node/DSH 声明式安装 + SHA256
  ToolchainManager.kt    25 项工具链清单 + command -v 校验
  TarExtractor.kt        tar 解析（PAX/GNU长名/符号链接linkname）
  ApkDownloader.kt       32 片并行下载 + FileProvider
  UpdateChecker.kt       GitHub Releases 检查
  ScreenControlService/Agent  无障碍屏幕控制
  PhoneTools/ToolPlan     手机真实工具
  ChatViewModel/ModelClient/ModelFetcher  对话与模型
ui/
  EngineScreen/ToolchainScreen/ChatScreen/SettingsScreen/...  Compose 页面
MainActivity.kt          NavHost 路由（注意：不要在 NavHost 外加 BackHandler）
```

## 4. 常见坑（血泪记录）

- Kotlin `String(ByteArray, offset, len, Charset)` 行为坑 → 用 `copyOfRange`
- tar size 是八进制 + 尾部 NUL → `trim { it == '\u0000' || it == ' ' }`
- 符号链接目标在 header linkname（157），不在数据区
- assets 里 `.gz` 被 aapt 自动解压 → 用 `.tgz` + noCompress
- AssetManager 大文件流式读取在 ART 上不可靠 → 复制到 files 再读
- `.so` 提取后必须 `setExecutable(true)`（error=13）
- NavHost 外加全局 BackHandler 会导致一次返回弹两层栈 → 已移除
- PowerShell 中文路径写文件用 UTF8 无 BOM；grep 用 Select-String

## 5. 交接检查清单

- [ ] 读 00 / 01 / 02 / 10 / 11
- [ ] `git status` 干净或有明确未提交说明
- [ ] 确认当前版本与 Release 一致
- [ ] 知道哪些项未验证（10 的第 3/4 节）
- [ ] 发布前取得用户授权
- [ ] 交付时写交接记录（当前状态 / 已验证 / 未验证 / 下一步）

## 6. 向用户汇报的正确姿态

- 给增量 + 证据，不给"大概/应该"
- 出错直接承认，不辩解、不找台阶
- 没新东西就少说，不刷进度
- 需要用户决策（授权/真机）时，一次说清"要什么、为什么"

## 7. 文档索引

全 12 份：00-START-HERE / 01-PROJECT-BLUEPRINT / 02-AGENTS / 03-CODEX-AUDIT-TASK / 04-WORKSPACE-BUILD-TASK / 05-MASTER-COORDINATION / 06-DATA-CONTRACT / 07-VERSION-GOVERNANCE / 08-AUTOMATION-POLICY / 09-BACKUP-CLEANUP-POLICY / 10-ACCEPTANCE-CRITERIA / 11-AGENT-ONBOARDING。
