package com.xr.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 输入区水滴形变：
 * - 静止态（未点击）：一整块大圆角面板，内含「输入框 + 按钮行(+ / 麦克风 发送)」——原始样子。
 * - 聚焦态（点击、键盘弹出）：+ 从面板里分离到左侧独立圆按钮，面板收窄成细长胶囊，麦克风进入胶囊右端——参照图的样子。
 * 两者用 spring 弹簧连续过渡，产生水滴拉伸/分离的流动感。
 */
@Composable
fun Composer(
    input: String,
    onInputChange: (String) -> Unit,
    enabled: Boolean,
    phoneControl: Boolean,
    fontSize: TextUnit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val canSend = enabled && input.isNotBlank()

    val dpSpring = spring<Dp>(dampingRatio = 0.6f, stiffness = 280f)
    val flSpring = spring<Float>(dampingRatio = 0.6f, stiffness = 280f)

    // 左槽：静止时宽度 0（+ 藏在面板内），聚焦时展开露出独立 + 圆按钮
    val leftSlot by animateDpAsState(if (focused) 58.dp else 0.dp, dpSpring, label = "leftSlot")
    val plusScale by animateFloatAsState(if (focused) 1f else 0f, flSpring, label = "plusScale")
    val plusAlpha by animateFloatAsState(if (focused) 1f else 0f, tween(180), label = "plusAlpha")

    // 面板：静止时高（两行），聚焦时收成胶囊
    val panelHeight by animateDpAsState(if (focused) 54.dp else 104.dp, dpSpring, label = "panelH")
    // 不透明面板色：避免半透明叠加时 TextField 区域透出更浅的块
    val panelColor = if (androidx.compose.foundation.isSystemInDarkTheme())
        Color(0xFF2A2A2C) else Color(0xFFEFEDF2)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // —— 分离出去的 + 圆按钮（聚焦态出现） ——
        Box(Modifier.width(leftSlot), contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier
                    .size(44.dp)
                    .scale(plusScale)
                    .alpha(plusAlpha),
                shape = CircleShape,
                color = panelColor,
                shadowElevation = 2.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Add, contentDescription = "添加",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Spacer(Modifier.width(if (focused) 8.dp else 0.dp))

        // —— 输入面板 ——
        Surface(
            modifier = Modifier
                .weight(1f)
                .height(panelHeight),
            shape = RoundedCornerShape(28.dp),
            color = panelColor,
            shadowElevation = 2.dp
        ) {
            Box {
                BasicTextField(
                    value = input,
                    onValueChange = onInputChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                        .onFocusChanged { focused = it.isFocused },
                    textStyle = TextStyle(fontSize = fontSize, color = MaterialTheme.colorScheme.onSurface),
                    maxLines = 3,
                    decorationBox = { innerTextField ->
                        if (input.isEmpty()) {
                            Text(
                                text = if (focused) "发送消息…" else "给 XR 发消息",
                                fontSize = fontSize,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        }
                        innerTextField()
                    }
                )

                // 静止态：底部按钮行（+ / 麦克风 发送）
                androidx.compose.animation.AnimatedVisibility(
                    visible = !focused,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    enter = fadeIn(tween(180)) + scaleIn(flSpring),
                    exit = fadeOut(tween(120)) + scaleOut(flSpring)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {}, enabled = phoneControl, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Rounded.Add, contentDescription = "添加")
                        }
                        IconButton(onClick = {}, modifier = Modifier.size(44.dp)) {
                            Text("/", fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = {}, enabled = phoneControl, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Rounded.Mic, contentDescription = "麦克风")
                        }
                        IconButton(
                            onClick = onSend,
                            enabled = canSend,
                            modifier = Modifier.size(44.dp).clip(CircleShape),
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = Color.White,
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            )
                        ) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "发送")
                        }
                    }
                }

                // 聚焦态：麦克风进入胶囊右端；有文字时换成发送箭头
                androidx.compose.animation.AnimatedVisibility(
                    visible = focused && !canSend,
                    modifier = Modifier.align(Alignment.CenterEnd),
                    enter = fadeIn(tween(180)) + scaleIn(flSpring),
                    exit = fadeOut(tween(120)) + scaleOut(flSpring)
                ) {
                    IconButton(onClick = {}, enabled = phoneControl, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Rounded.Mic, contentDescription = "麦克风",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = focused && canSend,
                    modifier = Modifier.align(Alignment.CenterEnd),
                    enter = fadeIn(tween(180)) + scaleIn(flSpring),
                    exit = fadeOut(tween(120)) + scaleOut(flSpring)
                ) {
                    IconButton(
                        onClick = onSend,
                        modifier = Modifier.size(40.dp).clip(CircleShape),
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "发送")
                    }
                }
            }
        }
    }
}
