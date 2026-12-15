package com.xr.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFE48744),
    secondary = Color(0xFF65AAA6),
    background = Color(0xFF121212),
    surface = Color(0xFF1E1E1E)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFFE48744),
    secondary = Color(0xFF65AAA6),
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFFFFFFF)
)

/** 字号档位 → 全局缩放系数（用于设置页字号真正生效）。 */
object FontSizes {
    const val 小 = 0.85f
    const val 标准 = 1.0f
    const val 大 = 1.15f
    const val 特大 = 1.3f

    fun scaleOf(label: String): Float = when (label) {
        "小" -> 小
        "大" -> 大
        "特大" -> 特大
        else -> 标准
    }
}

/** 动效开关：false 时各组件应以瞬时/无动画响应。 */
val LocalMotionEnabled = compositionLocalOf { true }

@Composable
fun XRTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    motionEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    androidx.compose.runtime.CompositionLocalProvider(LocalMotionEnabled provides motionEnabled) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
