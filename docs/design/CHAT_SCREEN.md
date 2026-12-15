# XR 对话页 · 设计定稿

## 依据

用户 2026-12-15 提供 OpenMinis 聊天页截图，指定"页面就先定这样"。参考图存于 `reference/chat-screen.jpg`。

## 保留的骨架

- 顶部：返回箭头 / 居中标题 `XR` / 更多按钮
- 模型选择器：绿点（在线）+ 模型名 + 下拉箭头 + 副标题
- 中部：大面积留白，单焦点是对话
- 底部：圆角输入区 + `+` / `/` / 麦克风 / 发送键，位于拇指区

## 做的三处最小修正（可随时删）

1. 输入框引导文案用"给 XR 发消息"，不用截图里那句"长按回复的任意位置，可全选并复制"（那是消息长按提示，不是输入引导）。
2. 空对话区加一句极淡的"有什么可以帮你？"，解决首次打开无引导的问题。
3. 模型标题去掉重复的 "complexity routing"，副标题改为"OpenAI · 自动路由"，避免术语与冗余。

## 品牌落点

- 发送键用 Logo 主橙 `#E48744`，是整屏唯一强调色，呼应品牌又不喧宾夺主。
- 采用 Material 3 主题（color roles），深色为独立一等公民方案。

## 验证记录（模拟器 1080×2400）

| 项 | 结果 |
|---|---|
| 编译 | BUILD SUCCESSFUL |
| 浅色 | `screenshot-chat.png` — 与骨架一致 |
| 深色 | `screenshot-chat-dark.png` — 状态栏随深色（修复了写死白底的问题） |
| 字体 1.3× | `screenshot-font-large.png` — 无溢出、无截断 |

截图由 `adb shell screencap` 在 emulator-5554 采集；字体设置已恢复默认 1.0。

## 实现位置

`src/android/app/src/main/java/com/xr/app/ui/ChatScreen.kt`
