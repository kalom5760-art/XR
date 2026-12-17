# 03-CODEX-AUDIT-TASK.md — 全量审计职能执行任务书

> 用途：当需要对 XR 做一次全量代码/功能审计时，按本任务书执行。

## 1. 审计目标

对 XR 当前版本（v0.1.6）做覆盖式审计：真实性（有无假功能）、完整性（声明 vs 实现）、可维护性、安全性、发布规范性。

## 2. 审计清单

### 2.1 真实性审计（最高优先）
逐项核对"声称的能力"是否有真实代码与实测证据：

| 检查项 | 方法 | 已知状态 |
|---|---|---|
| 容器命令执行 | 查 EngineManager.run/runStream 是否真的起进程；查真机验证记录 | 代码存在，无 arm64 真机验证 |
| Node/DSH 安装判定 | 查 isReallyInstalled 是否只判目录存在 | 已改为校验可执行文件/入口 |
| 工具链安装 | 查 ToolchainManager.installCmd / verifyCmd | 装完 command -v 校验；真机未验证 |
| 终端是否伪终端 | 查 runStream 是否流式、回车是否接 ImeAction | v0.1.6 已改；真机未验证 |
| 更新下载 | 查是否还有 ACTION_VIEW(Uri.parse(apkUrl)) | 已改 FileProvider + OkHttp |
| 屏幕控制 | 查 ScreenControlService 是否真调 AccessibilityService API | 代码存在；真机未验证 |
| 版本号 | BuildConfig 与 gradle 是否一致 | 一致（6 / 0.1.6） |

发现"假功能"立即记录到审计报告，不掩盖。

### 2.2 编译与结构
- gradle clean assembleDebug 必须通过
- 无未使用 import / 死函数残留（历史上有过 processTarBytes/extractTar 死函数，已清理）
- Manifest 权限与 `<queries>` 与代码调用匹配

### 2.3 安全性
- API Key 不明文写日志/界面
- FileProvider authorities 与 file_paths.xml 匹配
- AccessibilityService 声明与权限说明完整
- 网络请求 HTTPS

### 2.4 发布规范
- 版本号 / tag / Release 一致（见 07）
- 旧 Release 清理（见 09）
- 验收状态如实（见 10）

## 3. 输出

审计报告需包含：发现的问题清单（按严重度）、每项证据（文件:行 / 命令输出）、未验证项、修复建议。禁止"未发现问题"这种无证据结论。
