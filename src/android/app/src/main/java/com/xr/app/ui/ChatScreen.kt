package com.xr.app.ui

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xr.app.data.ChatViewModel
import com.xr.app.data.DeviceTools
import com.xr.app.data.SettingsStore
import com.xr.app.ui.theme.FontSizes
import com.xr.app.ui.theme.XRTheme

@Composable
fun ChatScreen(
    onSettings: () -> Unit = {},
    onBack: () -> Unit = {},
    reminderMessage: String? = null,
    sharedText: String? = null
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val store = remember { SettingsStore.get(context) }
    val deviceTools = remember { DeviceTools(context) }
    val vm = remember { ChatViewModel(store, deviceTools) }
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf(sharedText ?: "") }
    var modelLabel by remember { mutableStateOf(store.customModel.ifEmpty { "暂无模型" }) }
    val fontSize = (16 * FontSizes.scaleOf(store.fontScale)).sp
    val listState = rememberLazyListState()

    // 退出守卫：有未发送内容 / 正在生成时，返回键先弹确认，避免误触丢失。
    // 只在聊天页（本 composable 活跃）注册，子页的返回完全交给 NavHost，不会双重弹栈。
    val hasPending = input.isNotBlank() || vm.isThinking
    var showExitConfirm by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(enabled = true) {
        if (hasPending) showExitConfirm = true else onBack()
    }
    val requestExit = {
        if (hasPending) showExitConfirm = true else onBack()
    }
    if (showExitConfirm) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("退出 XR？") },
            text = { Text(if (vm.isThinking) "正在生成回答，退出将中断本次回答。" else "输入框里还有未发送的内容。") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showExitConfirm = false; onBack() }) {
                    Text("退出")
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showExitConfirm = false }) {
                    Text("取消")
                }
            }
        )
    }

    LaunchedEffect(Unit) {
        vm.bind(scope)
        vm.attachPlan(com.xr.app.data.ToolPlan(context))
        // 把本机技能摘要注入对话，让模型知道有哪些技能可用
        val skillList = com.xr.app.data.SkillManager(context).list()
        if (skillList.isNotEmpty()) {
            vm.skillsContext = "【本机可用技能】\n" + skillList.joinToString("\n") {
                "- ${it.name}：${it.description}" + if (it.hasScript) "（含可执行脚本）" else ""
            }
        }
        vm.load()
        // 定时闹钟到点：把提醒消息作为一条系统消息显示出来
        if (!reminderMessage.isNullOrBlank()) {
            vm.showReminder("⏰ 定时提醒：$reminderMessage")
        }
    }

    // 键盘收起检测：键盘从"显示"变"隐藏"时主动清除焦点，输入区恢复静止态
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    var wasImeVisible by remember { mutableStateOf(false) }
    LaunchedEffect(imeVisible) {
        if (wasImeVisible && !imeVisible) focusManager.clearFocus()
        wasImeVisible = imeVisible
    }

    // 后台运行设置真生效：关闭时，App 退到后台立即停止 TTS 朗读
    androidx.compose.runtime.DisposableEffect(Unit) {
        val owner = context as? androidx.lifecycle.LifecycleOwner
        val observer = object : androidx.lifecycle.DefaultLifecycleObserver {
            override fun onStop(owner: androidx.lifecycle.LifecycleOwner) {
                if (!store.switchOn("后台运行", true)) deviceTools.shutdown()
            }
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose { owner?.lifecycle?.removeObserver(observer); deviceTools.shutdown() }
    }

    fun refreshModel() { modelLabel = store.customModel.ifEmpty { "暂无模型" } }

    // 标题与副标题跟随用户填写的模型标识与接口
    val subtitle = runCatching {
        val host = java.net.URI(store.baseUrl).host ?: ""
        host
    }.getOrDefault("") .let { if (it.isBlank()) "自带模型" else it }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
        ) {
            // 包一层：点击顶部栏/消息区的空白处清除输入焦点，键盘收回、输入区恢复静止态
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { focusManager.clearFocus() })
                    }
            ) {
            Column(Modifier.fillMaxSize()) {
            ChatTopBar(
                model = modelLabel,
                subtitle = subtitle,
                onSettings = { refreshModel(); onSettings() },
                fontSize = fontSize
            )

            if (vm.messages.isEmpty() && !vm.isThinking) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "有什么可以帮你？",
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f),
                        fontSize = fontSize,
                        fontWeight = FontWeight.Light,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LaunchedEffect(vm.messages.size) {
                    if (vm.messages.isNotEmpty()) listState.animateScrollToItem(vm.messages.size - 1)
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
                ) {
                    items(vm.messages) { m ->
                        MessageBubble(
                            role = m.role,
                            text = m.text,
                            isError = m.isError,
                            thinking = vm.isThinking && m.text.isBlank() && m.steps.isEmpty(),
                            fontSize = fontSize,
                            steps = m.steps,
                            stepsRunning = m.stepsRunning,
                            answer = m.answer
                        )
                    }
                }
            }
            } // Column
            } // Box (点击空白清焦点)

            // imePadding 只作用于输入区：键盘弹出时只压缩这里，发送键保持在键盘上方可见可点
            Composer(
                input = input,
                onInputChange = { input = it },
                fontSize = fontSize,
                enabled = !vm.isThinking,
                phoneControl = store.switchOn("手机操控", true),
                onSend = {
                    val text = input
                    input = ""
                    vm.refreshFromStore()
                    vm.send(text)
                },
                modifier = Modifier.imePadding()
            )
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun ChatScreenPreview() { XRTheme { ChatScreen() } }
