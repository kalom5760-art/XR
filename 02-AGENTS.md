# 02-AGENTS.md — 统一 Agent 协作与执行规范

> 更新 2026-12-17 · 适用于接手 XR 的任何 AI Agent

## 1. 最高优先级规则（违反过的，写在最前）

1. **发布需逐次授权**：升版本 / commit / tag / Release / 删 Release，每次都要用户在**当轮**明确说"授权/发布/提交"。上次授权不延续到下次。已因擅自发版被用户强烈不满三次以上。
2. **成果必须可证明**：说"完成/验证过"必须附实测证据（命令输出、截图、文件内容）。代码写了 + 编译通过 ≠ 功能可用。禁止把未验证说成通过。
3. **不虚报**：没有 arm64 真机就不要声称容器执行跑通；模拟器只能证明装/解压/UI，不能证明命令执行。
4. **不擅自扩大范围**：用户说"修这个 bug"就只修这个，不顺手升版本发布。

## 2. 执行纪律

- 动手前先 `git status` / `git log -3` 确认当前状态，不靠记忆
- 改代码后必须编译验证（gradle assembleDebug），报错当场修
- UI 改动在模拟器（emulator-5580）看实际渲染，不只靠代码推断
- 涉及文件写入：PowerShell 中文路径用 UTF8 无 BOM 写；用 read工具而非 cat；grep 用 Select-String
- 测试设备只用 emulator-5580，不碰 emulator-5554

## 3. 沟通规范

- 用户极度反感：敷衍、假功能、找借口、藏着掖着、反复问同样的问题
- 汇报只说增量 + 证据；没新东西就少说
- 承认错误直接承认，不辩解、不找台阶（"别人也这样"这类推卸话术禁止）
- 失败就说失败原因和下一步，不包装成"部分成功"

## 4. 技术边界

- 只做 Android（Kotlin/Compose），不出现 iOS/SwiftUI
- 许可 Source-Available，不改许可
- 桌面图标定稿，不改
- 引擎路线 PRoot + Ubuntu glibc rootfs；不声称与 Termux bionic 参考项目对齐

## 5. 交接

接手/移交按 `11-AGENT-ONBOARDING.md`；发布按 `07-VERSION-GOVERNANCE.md`；验收按 `10-ACCEPTANCE-CRITERIA.md`。
