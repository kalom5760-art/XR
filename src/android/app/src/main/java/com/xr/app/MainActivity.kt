package com.xr.app

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import java.util.Locale
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.xr.app.data.SettingsStore
import com.xr.app.ui.AboutScreen
import com.xr.app.ui.ChatScreen
import com.xr.app.ui.DiagnosticsScreen
import com.xr.app.ui.UpdateBanner
import com.xr.app.ui.EngineScreen
import com.xr.app.ui.ToolchainScreen
import com.xr.app.ui.HelpCommunityScreen
import com.xr.app.ui.MediaScreen
import com.xr.app.ui.ModelConfigScreen
import com.xr.app.ui.PhoneToolsScreen
import com.xr.app.ui.PrivacyScreen
import com.xr.app.ui.SandboxScreen
import com.xr.app.ui.SearchTestScreen
import com.xr.app.ui.ScreenControlScreen
import com.xr.app.ui.SettingsScreen
import com.xr.app.ui.SkillsScreen
import com.xr.app.ui.TriggersScreen
import com.xr.app.ui.theme.XRTheme

private fun Context.setLocale(locale: Locale): Context {
    Locale.setDefault(locale)
    val res = resources
    val cfg = Configuration(res.configuration)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        cfg.setLocales(android.os.LocaleList(locale))
    } else {
        @Suppress("DEPRECATION")
        cfg.locale = locale
    }
    return createConfigurationContext(cfg)
}

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        // 语言真切换：按设置里的语言改变系统 Locale（跟随系统时不覆盖）
        val store = SettingsStore.get(newBase)
        val ctx = when (store.language) {
            "简体中文" -> newBase.setLocale(Locale.SIMPLIFIED_CHINESE)
            "English" -> newBase.setLocale(Locale.ENGLISH)
            else -> newBase
        }
        super.attachBaseContext(ctx)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 定时闹钟到点会拉起 App 并带提醒消息，读取后交给对话页显示
        val reminder = intent?.getStringExtra(com.xr.app.data.TriggerManager.EXTRA_MESSAGE)
        // 系统分享面板分享来的文本/链接
        val shared = if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            intent.getStringExtra(Intent.EXTRA_TEXT)
        } else null
        setContent { XRApp(initialReminder = reminder, sharedText = shared) }
    }
}

@Composable
fun XRApp(initialReminder: String? = null, sharedText: String? = null) {
    val context = LocalContext.current
    val store = remember { SettingsStore.get(context) }
    var themeRev by remember { mutableStateOf(0) }

    val darkTheme = when (store.theme) {
        "深色" -> true
        "浅色" -> false
        else -> isSystemInDarkTheme()
    }
    // 状态栏颜色跟随 App 内主题（深色主题覆盖系统浅色时也要变黑）
    val localContext = LocalContext.current
    androidx.compose.runtime.LaunchedEffect(darkTheme) {
        val activity = localContext as? android.app.Activity ?: return@LaunchedEffect
        val window = activity.window
        window.statusBarColor = if (darkTheme) Color.parseColor("#1E1E1E") else Color.WHITE
        androidx.core.view.WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = !darkTheme
        }
    }
    // themeRev 参与重组；读 store.theme 触发刷新
    androidx.compose.runtime.remember(themeRev) { darkTheme }

    // App 启动自动检查更新：发现新版本时显示顶部横幅
    var newVersion by remember { mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        runCatching {
            val r = com.xr.app.data.UpdateChecker().latest(store.githubToken)
            if (r.ok && r.release != null &&
                com.xr.app.data.compareVersion(r.release.version, com.xr.app.BuildConfig.VERSION_NAME) > 0
            ) {
                newVersion = r.release.version
            }
        }
    }

    XRTheme(darkTheme = darkTheme, motionEnabled = store.switchOn("动效与过渡", true)) {
        val navController = rememberNavController()
        val exitApp = { (context as? android.app.Activity)?.finish(); Unit }
        // 系统返回键交给 NavHost 默认处理：子页回上一级、根页交给 ChatScreen 的退出守卫。
        // 不要再在 NavHost 外面另加 BackHandler，否则会双重弹栈（一次返回跳过两级）。
        // 页面跳转：横向滑动推进（非淡入淡出）。前进新页从右入、旧页左出；返回反向。
        val slideSpec: FiniteAnimationSpec<IntOffset> = tween(280)
        Column(Modifier.fillMaxSize()) {
        if (newVersion != null) {
            UpdateBanner(version = newVersion!!) {
                navController.navigate(route = "about")
                newVersion = null
            }
        }
        NavHost(
            navController = navController,
            startDestination = "chat",
            enterTransition = {
                slideInHorizontally(animationSpec = slideSpec) { fullWidth -> fullWidth }
            },
            exitTransition = {
                slideOutHorizontally(animationSpec = slideSpec) { fullWidth -> -fullWidth / 3 }
            },
            popEnterTransition = {
                slideInHorizontally(animationSpec = slideSpec) { fullWidth -> -fullWidth / 3 }
            },
            popExitTransition = {
                slideOutHorizontally(animationSpec = slideSpec) { fullWidth -> fullWidth }
            }
        ) {
            composable("chat") {
                ChatScreen(
                    onSettings = { navController.navigate(route = "settings") },
                    onBack = exitApp,
                    reminderMessage = initialReminder,
                    sharedText = sharedText
                )
            }
            composable("settings") {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onThemeApplied = { themeRev++ },
                    onAbout = { navController.navigate(route = "about") },
                    onPhoneTools = { navController.navigate(route = "phonetools") },
                    onSkills = { navController.navigate(route = "skills") },
                    onSearchTest = { navController.navigate(route = "searchtest") },
                    onMedia = { navController.navigate(route = "media") },
                    onTriggers = { navController.navigate(route = "triggers") },
                    onSandbox = { navController.navigate(route = "sandbox") },
                    onModelConfig = { navController.navigate(route = "modelconfig") },
                    onEngine = { navController.navigate(route = "engine") },
                    onToolchain = { navController.navigate(route = "toolchain") },
                    onDiagnostics = { navController.navigate(route = "diagnostics") },
                    onHelpCommunity = { navController.navigate(route = "helpcommunity") },
                    onPrivacy = { navController.navigate(route = "privacy") },
                    onScreenControl = { navController.navigate(route = "screencontrol") }
                )
            }
            composable("about") { AboutScreen(onBack = { navController.popBackStack() }) }
            composable("phonetools") { PhoneToolsScreen(onBack = { navController.popBackStack() }) }
            composable("skills") { SkillsScreen(onBack = { navController.popBackStack() }) }
            composable("searchtest") { SearchTestScreen(onBack = { navController.popBackStack() }) }
            composable("media") { MediaScreen(onBack = { navController.popBackStack() }) }
            composable("triggers") { TriggersScreen(onBack = { navController.popBackStack() }) }
            composable("sandbox") { SandboxScreen(onBack = { navController.popBackStack() }) }
            composable("modelconfig") { ModelConfigScreen(onBack = { navController.popBackStack() }) }
            composable("engine") { EngineScreen(onBack = { navController.popBackStack() }) }
            composable("toolchain") { ToolchainScreen(onBack = { navController.popBackStack() }) }
            composable("diagnostics") { DiagnosticsScreen(onBack = { navController.popBackStack() }) }
            composable("helpcommunity") { HelpCommunityScreen(onBack = { navController.popBackStack() }) }
            composable("privacy") { PrivacyScreen(onBack = { navController.popBackStack() }) }
            composable("screencontrol") { ScreenControlScreen(onBack = { navController.popBackStack() }) }
        }
        } // Column
    }
}
