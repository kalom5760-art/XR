# XR Android 本地开发环境

本项目只需要 Android 端，使用原生 Kotlin。以下环境与构建流程已实测通过（BUILD SUCCESSFUL）。

## 环境（已就绪）

- **JDK**：17（`C:\Program Files\Microsoft\jdk-17.0.21.103-hotspot`）
- **Android SDK**：`C:\Android\Sdk`（platform 34、build-tools 34、NDK 28 已装）
- **Gradle**：`tools/gradle-8.9`（随项目提供，无需系统安装）
- **Kotlin 编译器**：由 Gradle 的 Kotlin 插件在编译时自动拉取（Kotlin 2.0.21），无需手动安装 `kotlinc`

依赖已配置阿里云 Maven 镜像（`settings.gradle.kts`），首次拉依赖较快。

## 构建 APK

直接用项目根目录的 wrapper（已指向本地 Gradle，不联网下载发行版）：

```powershell
cd "D:\Users\59507\Desktop\项目\XR\src\android"
.\gradlew.bat assembleDebug
```

产物：

```
src/android/app/build/outputs/apk/debug/app-debug.apk
```

实测结果：APK 9.16 MB，包名 `com.xr.app`，versionName `0.1.0`，应用名 `XR`，launch activity `com.xr.app.MainActivity`。

## 若需要命令行直接调用 Gradle

```powershell
$env:PATH = "D:\Users\59507\Desktop\项目\XR\tools\gradle-8.9\bin;" + $env:PATH
gradle -version
```

## 说明

- 中文路径（Desktop\项目）编译：已在 `gradle.properties` 加 `android.overridePathCheck=true` 通过 AGP 路径检查。
- 注意：老版 `aapt.exe` 不支持中文路径，校验 APK 时需先复制到纯英文临时路径。
- iOS 端已按需求忽略，后续只维护 Android。

## 包名与版本

- 应用名：XR
- applicationId：`com.xr.app`
- versionName：`0.1.0`（versionCode 1）

## 图标

图标由 `scripts/build_branding.py` 从 `assets/branding/app_icon.png` 生成，
已同步到 `src/android/app/src/main/res/mipmap-*`。
