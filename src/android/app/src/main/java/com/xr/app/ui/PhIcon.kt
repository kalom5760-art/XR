package com.xr.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

/**
 * Phosphor 图标（fill 风格）统一入口。
 * 全部来自 Phosphor Icons (MIT)，已转换为 VectorDrawable，矢量不糊。
 */
object PhIcons {
    val Play = com.xr.app.R.drawable.ic_ph_play
    val PlayCircle = com.xr.app.R.drawable.ic_ph_play_circle
    val Sparkle = com.xr.app.R.drawable.ic_ph_sparkle
    val ChatDots = com.xr.app.R.drawable.ic_ph_chat_circle_dots
    val Brain = com.xr.app.R.drawable.ic_ph_brain
    val Robot = com.xr.app.R.drawable.ic_ph_robot
    val Lightning = com.xr.app.R.drawable.ic_ph_lightning
    val Terminal = com.xr.app.R.drawable.ic_ph_terminal
    val Gear = com.xr.app.R.drawable.ic_ph_gear
    val Search = com.xr.app.R.drawable.ic_ph_magnifying_glass
    val Bell = com.xr.app.R.drawable.ic_ph_bell
    val Microphone = com.xr.app.R.drawable.ic_ph_microphone
    val Trash = com.xr.app.R.drawable.ic_ph_trash
    val Copy = com.xr.app.R.drawable.ic_ph_copy
    val Lock = com.xr.app.R.drawable.ic_ph_lock
    val Link = com.xr.app.R.drawable.ic_ph_link
    val Envelope = com.xr.app.R.drawable.ic_ph_envelope
    val MapPin = com.xr.app.R.drawable.ic_ph_map_pin
    val Sliders = com.xr.app.R.drawable.ic_ph_sliders_horizontal
    val Download = com.xr.app.R.drawable.ic_ph_download_simple
    val ArrowUp = com.xr.app.R.drawable.ic_ph_arrow_up
    val Plus = com.xr.app.R.drawable.ic_ph_plus
    val CheckCircle = com.xr.app.R.drawable.ic_ph_check_circle
    val Wrench = com.xr.app.R.drawable.ic_ph_wrench
    val List = com.xr.app.R.drawable.ic_ph_list
    val Image = com.xr.app.R.drawable.ic_ph_image
    val Film = com.xr.app.R.drawable.ic_ph_film_slate
    val Clock = com.xr.app.R.drawable.ic_ph_clock
    val Share = com.xr.app.R.drawable.ic_ph_share_network
    val Star = com.xr.app.R.drawable.ic_ph_star
    val FileText = com.xr.app.R.drawable.ic_ph_file_text
    val Funnel = com.xr.app.R.drawable.ic_ph_funnel
    val Warning = com.xr.app.R.drawable.ic_ph_warning_circle
    val Info = com.xr.app.R.drawable.ic_ph_info
    val Keyboard = com.xr.app.R.drawable.ic_ph_keyboard
}

/** 带按压缩放动效的 Phosphor 图标（点击时轻微缩小，回弹）。 */
@Composable
fun PhIcon(
    resId: Int,
    contentDescription: String?,
    tint: Color = Color.Unspecified,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 24.dp,
    animatePress: Boolean = true
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && animatePress) 0.86f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 700f),
        label = "pressScale"
    )
    Icon(
        painter = painterResource(resId),
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier
            .then(if (animatePress) Modifier.scale(scale) else Modifier)
            .size(size)
    )
}

/** Phosphor 矢量图标（ImageVector 版本）。 */
@Composable
fun PhVectorIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    tint: Color = Color.Unspecified,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 24.dp
) {
    Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.size(size)
    )
}
