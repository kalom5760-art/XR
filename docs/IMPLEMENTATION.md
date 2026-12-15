# XR 功能实现状态（真实，不含占位声明）

本文件如实区分「真实现」与「仍占位」，便于继续开发。

## 一、已真实实现（代码 + 真机验证）

### 对话核心
- **模型客户端** `data/ModelClient.kt`：OkHttp 走 OpenAI Chat Completions 兼容协议，真实发 HTTP POST、解析 `choices[0].message.content`。支持自定义 baseUrl / apiKey / model。Claude、Gemini 提供 OpenAI 兼容端点即可用。
- **对话状态** `data/ChatViewModel.kt`：消息列表、思考态、历史注入、错误分支、持久化到 SharedPreferences。
- **真实对话记忆**：消息以 JSON 存 `chat_history`，条数由内容真实计算；`记忆管理→清空`真清空（真机验证 12→0）。
- **系统提示词**：设置里编辑后，`send()` 时作为 `system` 消息注入请求。
- **聊天页** `ui/ChatScreen.kt`：真实消息气泡、发送、思考中、空态、模型名从设置读。
- **真机验证**：无 Key 发送 → 用户消息上屏 + 助手回复红色错误「尚未配置 API Key」、不崩（在 emulator-5580 实测）。mock OpenAI 端点在宿主机验证返回格式可被正确解析。成功回复端到端只差一个真实 Key/端点填入。

### 设置（真实生效部分）
- **持久化**：`data/SettingsStore.kt`，全部设置 SharedPreferences 落盘，重启不丢（模型选 Claude 重启后仍在，已验证）。
- **主题**：跟随系统/浅色/深色真切换，`XRTheme` + 状态栏颜色同步（深色截图已验证）。
- **对话字号**：设置档位 → `FontSizes.scaleOf` → 聊天页与输入框文字真实缩放。
- **单选**：模型/工具权限/联网搜索/主题/字号/语言/语音/性能选中即存、返回即显示。
- **文本**：API 密钥、接口地址、模型标识、系统提示词真实编辑保存。
- **开关**：手机操控/动效/通知/后台运行真实持久化；手机操控开关真实控制聊天页添加/语音按钮启用状态。
- **搜索**：设置输入实时过滤条目（已验证）。
- **详情页**：单选/文本/信息三种形态，页面内状态切换（已消除早前导航崩溃）。
- **系统跳转**：系统权限跳应用详情，通知开关跳系统通知设置。

### 设备能力（真实读取/执行）
- `data/DeviceTools.kt`：网络连通性、勿扰状态、技能目录计数（读 filesDir/skills）、剪贴板写入、TTS 朗读。
- 诊断页显示真实网络状态、勿扰状态、存储路径；技能页显示真实技能数；语音非「关闭」时助手回复真实 TTS 朗读。

## 二、仍是占位 / 未实现（不冒充实现）

- **手机操控的实际动作**：目前开关只控制聊天页两个按钮的启用/禁用，按钮点了仍是空操作。真正的设备操控（读写日历/健康/蓝牙等）未实现。
- **联网搜索**：仅有网络状态读取，模型回复不带实时搜索结果。
- **图像与视频 / 触发配置 / Linux 沙箱详情页**：仍是说明文字（准备中），无实际功能。
- **技能加载**：只统计目录数量，没有真正解析/执行 SKILL.md。
- **语音输入**：麦克风按钮未接 SpeechRecognizer，仅 TTS 输出已实现。
- **模型自动路由（Lynkr Auto）**：当前固定用 customModel，无复杂度路由算法。
- **通知开关**：持久化 + 跳系统设置，但 App 自身未发通知。

## 三、要让占位变真功能的顺序

1. 用户在设置填入真实 Key + 端点 → 端到端真实对话点亮（代码已就绪）。
2. SpeechRecognizer 接语音输入；Calendar/Health 等接设备工具。
3. 搜索 API 接联网搜索；沙箱（iSH/PRoot）接入。
4. SKILL.md 解析器与执行器。

## 四、关键文件
- `data/SettingsStore.kt` / `data/ModelClient.kt` / `data/ChatViewModel.kt` / `data/DeviceTools.kt`
- `ui/ChatScreen.kt` / `ui/SettingsScreen.kt` / `ui/theme/Theme.kt`
- `MainActivity.kt`（Navigation + 主题/状态栏控制）
- `scripts/mock_llm.py`（本地验证 OpenAI 兼容链路用）
