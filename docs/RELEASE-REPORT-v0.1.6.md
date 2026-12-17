# XR v0.1.6 发布报告

> 报告类型：版本发布 + 验收状态
> 关联规范：07-VERSION-GOVERNANCE / 09-BACKUP-CLEANUP-POLICY / 10-ACCEPTANCE-CRITERIA
> 生成时间：2026-12-17

---

## 1. 发布摘要

| 项 | 值 |
|---|---|
| 版本 | v0.1.6（versionCode 6） |
| 提交 | `c6eaa66` |
| tag | `v0.1.6` |
| Release | https://github.com/kalom5760-art/XR/releases/tag/v0.1.6 |
| 产物 | `app-debug.apk`，48324488 字节（46.1MB） |
| 构建时间 | 2026-12-17 21:47:36 |
| 构建类型 | debug（项目未配置 release 签名，沿用既有方式） |

**结论**：版本已提交、已打 tag、已推送、已发 Release、已清理旧 Release。**但功能验收未全部完成**——见第 4 节，部分项只在模拟器验证、核心的容器执行未在 arm64 真机跑通。

---

## 2. 版本与发布治理（07）

已执行动作：

1. `build.gradle.kts` 版本从 0.1.5 → 0.1.6（code 5 → 6）
2. `git add -A` + `git commit`（c6eaa66）
3. `git tag -a v0.1.6`
4. `git push origin main` → `2d33ee1..c6eaa66`
5. `git push origin v0.1.6` → `[new tag]`
6. `gh release create v0.1.6 --target main` + 上传 APK
7. 验证：`gh release view` 确认 asset 48324488 字节、state=uploaded，与本地构建一致

旧版本清理见第 5 节。

---

## 3. 本次变更内容

### 3.1 新增：工具链页（设置 → 引擎 → 工具链）

- 声明式清单：19 项系统工具 + 6 项 CLI 扩展
  - 系统（apt）：Python 3 / Go / Rust / Clang / OpenJDK 17 / Git / Ruby / PHP / Perl / Lua 5.4 / SQLite / FFmpeg / ADB / Vim / nano / tmux / make / curl / OpenSSH
  - CLI（npm -g）：typescript / tsx / prettier / eslint / http-server / nodemon
- 安装走容器内 `apt-get` / `npm install -g`
- 装完用 `command -v` 真实校验命令可用性（非"目录存在即成功"）
- 批量校验：进页面一次跑完所有 `command -v`，标记已装/未装
- 流式输出安装日志

### 3.2 终端升级（v0.1.5 是伪终端）

| 能力 | v0.1.5 | v0.1.6 |
|---|---|---|
| 执行方式 | 等全部跑完一次性输出 | 流式，逐行追加 |
| 触发 | 只能点按钮 | 回车键 + 按钮 |
| 历史 | 存了但不可用 | ↑ 上一条 / ↓ 下一条 |
| 长命令 | 无进度 | npm install 可见实时输出 |

### 3.3 修复

- **执行位**（error=13）：提取 `.so` 后 `setExecutable(true)`，`run/runStream` 执行前兜底补权限。这是 arm64 真机才暴露的 bug——模拟器 x86_64 跑不了 proroot，永远测不到
- **分片下载**：`ApkDownloader` 改 32 片并行 + 断点续传 + 单片 5 次重试，绕开 GitHub CDN 单连接限速（实测单连接 12KB/s，32 片聚合约 204KB/s，60 片反降到 33KB/s 被限流）
- **工具链页空白**：未就绪时 `return@Column` 跳过整个列表 → 改为显示提示 + 照常列出工具、禁用安装按钮
- **返回导航**（v0.1.5）：移除 NavHost 外多余的全局 BackHandler（此前一次返回弹两层栈）

---

## 4. 验收标准对照（10）

**诚实原则**：以下"已验证"均有实测证据；"未验证"明确标注，不冒充通过。

| 验收项 | 状态 | 证据 / 限制 |
|---|---|---|
| 版本号升级为 0.1.6 | ✅ 已验证 | BuildConfig.java: VERSION_CODE=6, VERSION_NAME=0.1.6 |
| 编译通过 | ✅ 已验证 | gradle assembleDebug 成功，无编译错误 |
| Release 发布 | ✅ 已验证 | gh release view 确认 asset 48324488 字节、state=uploaded |
| 旧 Release 清理 | ✅ 已验证 | v0.1.5 直链 HTTP 404 |
| 工具链页渲染、列出 25 项 | ✅ 已验证 | 模拟器 uiautomator 抓到 Python/Go/Rust/Clang 等条目 + 安装按钮 |
| 工具链页未就绪不空白 | ✅ 已验证 | 修复前后对比：修复前只有提示，修复后列表完整 |
| 引擎安装 + rootfs 解压 | ⚠️ 仅模拟器 | x86_64 模拟器实测 2564 文件 / 272 命令 / 196 符号链接 |
| Node.js 22 装进容器 | ⚠️ 仅模拟器 | 实测 bin/node 67MB 存在、SHA256 校验通过 |
| DSH 主包装进容器 | ⚠️ 仅模拟器 | 实测 package.json + lib/bin.js 存在 |
| 容器内执行 `uname -a` | ❌ 未验证 | proroot 是 arm64，模拟器 x86_64 跑不了；**只有 arm64 真机能证明** |
| 工具链 apt/npm 安装真能装上 | ❌ 未验证 | 同上，依赖容器命令执行 |
| 分片下载端到端 | ❌ 未验证 | 单连接 Range 请求验证过（206）、curl 模拟 32 片验证过速度；APK 内完整链路未在真机触发（模拟器版本=latest，无下载按钮） |
| 执行位修复后 error=13 消失 | ❌ 未验证 | 代码已修 + 编译通过；真机截图曾报此错，修复后未在真机复测 |
| 流式终端真机效果 | ❌ 未验证 | 逻辑写完、编译通过；模拟器无 arm64 容器，无法跑真实长命令 |

---

## 5. 备份与冗余清理（09）

**已删除**：
- Release `v0.1.5`（apk 直链已 404，杜绝旧链接反复下载）
- 重复的 rootfs 资源：原先存了三份（根目录 assets/engine、app assets、res/raw 各 28.55MB），现只保留 app assets 一份 → APK 从 75MB 降到 46.1MB
- 过程性文件：候选图标稿、一次性探索脚本（加入 .gitignore）

**已保留**：
- git tag v0.1.1 / v0.1.3 / v0.1.4 / v0.1.5 / v0.1.6（历史记录）
- res/raw 相关容错代码已移除（改用 assets 单一路径）

---

## 6. 遗留问题与下一步

**最高优先级**：arm64 真机验收。以下三项只有真机能证明，建议按顺序：

1. 装 v0.1.6 → 引擎页装引擎 → 终端 `uname -a` → 出 `Linux aarch64` 即证明容器真跑起来
2. 引擎页装 DSH 点"装依赖" → 验证 98 个依赖的 npm install 能否在容器内完成
3. 工具链页装 Python 3 → 验证 `command -v python3` 真校验

若任一项失败，把终端报错原文记录，定位修复。

**已知差距（未追平）**：
- 参考项目（Soodok/Deepseek-Harness-Local-Android）是完整发行版：Termux bionic 运行时 + 依赖闭包 + ELF RUNPATH 重定位 + 虚拟屏 + 几十个插件开关 + 本地 Web 控制台。本项目是 Proroot + Ubuntu glibc rootfs 路线，架构不同、能力覆盖远小于参考项目。
- 本项目 Node 用官方 glibc 版（配 Ubuntu glibc rootfs），参考项目明确指出其选 Termux bionic 版是因为"官方 linux-arm64 是 glibc 链接，在 bionic 上无法直接运行"——两条路线前提不同。

---

## 7. 一句话结论

**v0.1.6 已完成发布流程并清理旧版；代码层变更可编译、Release 已上线、模拟器可验证的部分已验证；但容器命令执行、工具链安装、分片下载端到端三项，因只有 x86_64 模拟器、无 arm64 真机，尚未验证，不声称通过。**
