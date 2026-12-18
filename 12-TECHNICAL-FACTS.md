# 12-TECHNICAL-FACTS.md — 项目完整技术事实

> 用途：把 XR 项目的全部可核对技术事实集中在这里，其他 AI 读这一份 + AGENTS.md 即可继承，不必逐文件翻源码。
> 数据来源：直接读取源码（build.gradle.kts / AndroidManifest.xml / SettingsStore.kt 等），更新 2026-12-17 · v0.1.6。

## 1. 构建配置（src/android/app/build.gradle.kts）

| 项 | 值 |
|---|---|
| namespace / applicationId | com.xr.app |
| compileSdk / targetSdk / minSdk | 34 / 34 / 26 |
| versionCode / versionName | 6 / 0.1.6 |
| Java / Kotlin JVM target | 17 / 17 |
| Compose | enabled（compose-bom 2024.10.00） |
| BuildConfig 注入 | BUILD_TIME（构建时间戳）、BUILD_TYPE_LABEL（debug/release） |
| noCompress | `tgz`（引擎 rootfs 保持 gzip 原样） |
| 签名 | 未配置 release 签名；历史与现行发布均为 debug 签名 |

**依赖清单**：
- androidx.core:core-ktx 1.13.1
- androidx.lifecycle:lifecycle-runtime-ktx 2.8.6
- androidx.activity:activity-compose 1.9.3
- androidx.compose:compose-bom 2024.10.00（ui / ui-tooling-preview / material3）
- androidx.navigation:navigation-compose 2.7.7
- androidx.compose.material:material-icons-extended
- org.jetbrains.kotlinx:kotlinx-coroutines-android 1.8.1
- com.squareup.okhttp3:okhttp 4.12.0
- org.json:json 20240303
- debugImplementation: androidx.compose.ui:ui-tooling

## 2. AndroidManifest.xml 权限与组件

**权限**：
- INTERNET、ACCESS_NETWORK_STATE（网络）
- CAMERA、READ_EXTERNAL_STORAGE(maxSdk32)、READ_MEDIA_IMAGES、READ_MEDIA_VIDEO（媒体）
- VIBRATE、POST_NOTIFICATIONS、ACCESS_NOTIFICATION_POLICY（通知/振动）
- REQUEST_INSTALL_PACKAGES（应用内更新安装）

**`<queries>`**（Android 11+ 包可见性）：声明 MAIN/LAUNCHER intent，用于"按名字打开 App"功能。

**组件**：
- `ScreenControlService`（AccessibilityService，exported=false，BIND_ACCESSIBILITY_SERVICE 权限，配置 `@xml/screen_control_config`）——需用户在系统无障碍设置手动开启
- `FileProvider`（androidx.core.content.FileProvider，authorities `${applicationId}.fileprovider`，grantUriPermissions=true，配置 `@xml/file_paths`）——应用内更新安装用
- `MainActivity`（exported=true，intent-filter: MAIN/LAUNCHER + SEND text/plain）——系统分享面板入口

## 3. SharedPreferences 配置键（SettingsStore）

存储：`PreferenceKeys`（包名 + .preferences 之类，见源码）。键分两类：

**字符串键**（`getString`/`putString`）：
| 键 | 默认值 |
|---|---|
| theme | 跟随系统 |
| font_scale | 标准 |
| language | 跟随系统 |
| model | Claude |
| api_key | "" |
| base_url | https://api.openai.com/v1 |
| custom_model | "" |
| github_token | "" |
| system_prompt | "" |
| tool_permission | 完全权限 |
| search_mode | 默认 |
| search_api_key | "" |
| model_list_cache | [] |
| voice | 系统 |
| performance | 自动 |
| chat_history | [] |
| memory_count | 0（int） |

**开关键**（`switchOn(key)` 实际键为 `switch_$key`，默认 true）：
- 动效与过渡、后台运行、notification 等（以代码里 `switchOn("...")` 调用为准）

**API Key 处理**：api_key / base_url / custom_model 由用户自填，不明文写入日志或界面（安全要求）。

## 4. 资源文件

- `res/drawable/`：Phosphor 矢量图标（ic_ph_*.xml，36 个）+ 其他
- `res/mipmap-*/`：桌面图标（**已定稿，不改**）
- `res/values/` + `values-night/`：strings.xml / themes / 颜色
- `res/xml/`：
  - `file_paths.xml`——FileProvider 路径（external-cache-path 与 cache-path 的 update_apk/）
  - `screen_control_config.xml`——AccessibilityService 配置（canPerformGestures / canRetrieveWindowContent）
- `assets/engine/`：引擎资产（proroot 5 个 .so + ubuntu-base-arm64.tgz 28.55MB + xr-runtime.json）——**noCompress 保持原样**
- 无 res/raw（已删除，代码改用 assets 单一路径）

## 5. 导航路由（MainActivity NavHost）

startDestination = "chat"。路由：
`chat / settings / about / phonetools / skills / searchtest / media / triggers / sandbox / modelconfig / engine / toolchain / diagnostics / helpcommunity / privacy / screencontrol`

**关键约束**：不要在 NavHost 外加全局 BackHandler（会导致一次返回弹两层栈，已移除）。子页返回用 `navController.popBackStack()`，chat 页返回由 ChatScreen 的退出守卫处理。

## 6. 数据类契约（摘要）

| 类 | 关键字段/方法 |
|---|---|
| EngineManager | install / run / runStream / runWithEnv / rootfsStats / state / isArm64 |
| EngineState | installed, running, rootfsReady, detail |
| RootfsStats | ready, files, dirs, commands, hasBash, hasLoader |
| RuntimeManager | items() / install(key) / descriptor() / dshDependenciesInstalled() |
| RuntimeItem | name, version, url, sha256, installed, installedPath |
| ToolchainManager | tools / checkAll() / isInstalled(tool) |
| Tool | id, name, desc, group, installCmd, verifyCmd |
| ApkDownloader | download(url, version, parts, onProgress) / install(uri) |
| UpdateChecker.Release | version, notes, apkUrl, pageUrl |
| TermLine | text, color |

## 7. 文件树（关键源码）

```
src/android/app/src/main/java/com/xr/app/
  MainActivity.kt
  data/  ApkDownloader / AppNotifier / ChatViewModel / DeviceTools / EngineManager /
         MediaStore / ModelClient / ModelFetcher / PermissionGuard / PhoneTools /
         RuntimeManager / Sandbox / ScreenAgent / ScreenControlService /
         SettingsStore / SkillManager / TarExtractor / ToolchainManager /
         ToolPlan / TriggerManager / UpdateChecker / WebSearch
  ui/    AboutScreen / ChatScreen / ChatTopBar / Composer / DiagnosticsScreen /
         EngineScreen / HelpCommunityScreen / MediaScreen / MessageBubble /
         ModelConfigScreen / PhIcon / PhoneToolsScreen / PrivacyScreen /
         SandboxScreen / ScreenControlScreen / SearchTestScreen /
         SettingDetailScreen / SettingsScreen / SkillsScreen / ToolchainScreen /
         TriggersScreen / UpdateBanner / theme/Theme.kt
docs/  specs/ design/ IMPLEMENTATION.md LOCAL_SETUP.md
根目录  00-START-HERE.md ~ 12-TECHNICAL-FACTS.md（13 份交接文档）+ AGENTS.md
```

## 8. 构建命令

```powershell
$env:JAVA_TOOL_OPTIONS = "-Dfile.encoding=UTF-8"
cd D:\Users\59507\Desktop\项目\XR\src\android
& cmd /c "D:\Users\59507\Desktop\项目\XR\tools\gradle-8.9\bin\gradle.bat clean assembleDebug --no-daemon"
# 产物 app/build/outputs/apk/debug/app-debug.apk（约 46MB）
```

## 9. 数据来源与时效

以上全部来自 2026-12-17 对源码的直接读取（v0.1.6 / commit 6a24009）。变更源码后应同步更新本文件。
