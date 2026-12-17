# 08-AUTOMATION-POLICY.md — 自动同步、调度及持续维护规则

> 用途：定义 XR 的自动更新机制、后台任务与持续维护边界。

## 1. 应用内自动更新（已实现）

- `UpdateChecker.latest()` 启动检查 GitHub Releases latest（`kalom5760-art/XR`）
- `compareVersion()` 比较版本，有新版本 → `UpdateBanner` 顶部横幅
- `ApkDownloader.download()` 32 片并行 + 断点续传 + FileProvider 安装
- 关于页按钮：检查更新 → 下载安装 → 点击安装（就地变身，不多余按钮）
- **禁止**回到 `ACTION_VIEW(Uri.parse(apkUrl))`——那是系统 DownloadManager 反复重试的祸根（v0.1.4 及以前）

## 2. 分片下载参数

- 默认 32 片（`DEFAULT_PARTS=32`）
- 实测依据：单连接 12KB/s；8 片 180KB/s；32 片 204KB/s；60 片被限流反降到 33KB/s
- Range 请求用 HEAD 探测 `Accept-Ranges: bytes` 与 `Content-Length`，不支持则回退单连接
- 每片独立重试 5 次，分片缓存 `parts/part.N`，完成按序合并

## 3. 构建信息注入（已实现）

- build.gradle 注入 `BUILD_TIME` 到 BuildConfig，关于页显示
- 用途：用户可确认手机装的是不是最新包（避免"装了旧包却以为新包"）

## 4. 调度与后台

- 触发器 TriggerManager：定时/事件触发（如闹钟播报时间线）
- 屏幕智能体 ScreenAgent：读屏→决策→执行循环，最多 8 轮
- **不实现**无人值守的自动发布/自动提交（所有发布需用户授权）

## 5. 持续维护规则

- 每次改代码必须编译验证；UI 改动模拟器看渲染
- 未验证项如实记录到 `10-ACCEPTANCE-CRITERIA.md`，不擅自改状态为通过
- 参考项目（Soodok/Deepseek-Harness-Local-Android）的能力差距如实记录，不假装对齐
- 依赖的第三方包（Node/DSH）版本升级需重新算 SHA256 并校验

## 6. 网络与凭据

- 模型 API Key 由用户自填，不明文写日志/界面
- 所有下载 HTTPS；release 拉取用 `GH_TOKEN`（见 07）
