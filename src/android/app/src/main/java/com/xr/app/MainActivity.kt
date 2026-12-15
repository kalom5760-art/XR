package com.xr.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import com.xr.app.ui.PhoneToolsScreen
import com.xr.app.ui.SearchTestScreen
import com.xr.app.ui.SettingsScreen
import com.xr.app.ui.SkillsScreen
import com.xr.app.ui.theme.XRTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { XRApp() }
    }
}

@Composable
fun XRApp() {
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

    XRTheme(darkTheme = darkTheme) {
        val navController = rememberNavController()
        NavHost(navController = navController, startDestination = "chat") {
            composable("chat") {
                ChatScreen(onSettings = { navController.navigate(route = "settings") })
            }
            composable("settings") {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onThemeApplied = { themeRev++ },
                    onAbout = { navController.navigate(route = "about") },
                    onPhoneTools = { navController.navigate(route = "phonetools") },
                    onSkills = { navController.navigate(route = "skills") },
                    onSearchTest = { navController.navigate(route = "searchtest") }
                )
            }
            composable("about") { AboutScreen(onBack = { navController.popBackStack() }) }
            composable("phonetools") { PhoneToolsScreen(onBack = { navController.popBackStack() }) }
            composable("skills") { SkillsScreen(onBack = { navController.popBackStack() }) }
            composable("searchtest") { SearchTestScreen(onBack = { navController.popBackStack() }) }
        }
    }
}
