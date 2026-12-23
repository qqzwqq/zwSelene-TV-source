package org.moontechlab.selenetv.screen.player

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import org.moontechlab.selenetv.ui.mouseClickable
import org.moontechlab.selenetv.ui.tvHiddenControlsShield
import kotlinx.coroutines.delay
import org.moontechlab.selenetv.model.LiveChannel
import org.moontechlab.selenetv.service.MediaHttp

private const val LIVE_AUTO_HIDE_MS = 5_000L
// 二次返回退出的确认窗口：首按弹 toast，窗口内再按才退出
private const val LIVE_BACK_EXIT_WINDOW_MS = 2_000L
// 实测可用源（如 CCTV-1 慢源）首帧可能要 ~12s，阈值留足余量避免对慢源误报无响应
private const val LIVE_STALL_TIMEOUT_MS = 18_000L
private val LiveGreen = Color(0xFF4CAF50)

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun LivePlayerScreen(launch: LiveLaunch, onExit: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val controller: VideoPlayer = remember { PlayerFactory.create(context, launch.source.ua) }

    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    var currentChannel by remember { mutableStateOf(launch.channel) }
    var lineIndex by remember { mutableIntStateOf(0) }
    var aspectOpen by remember { mutableStateOf(false) }
    var resizeMode by remember { mutableStateOf(VideoResizeMode.FIT) }
    LaunchedEffect(resizeMode) { controller.resizeMode = resizeMode }
    var routesOpen by remember { mutableStateOf(false) }
    val routeFocus = remember { FocusRequester() }
    var controlsVisible by remember { mutableStateOf(true) }
    var panelOpen by remember { mutableStateOf(false) }
    var stalled by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableIntStateOf(0) }
    // 频道网格（LazyHorizontalGrid）困焦：网格内向上 requestFocus 回标签栏恒失败，需清焦解困后
    // 从网格外回交焦点。详见 PlayerScreen 的同名处理（与点播选集/换源同一根因）。
    var routeContentUpToTab by remember { mutableStateOf(false) }

    val osdFocus = remember { FocusRequester() }
    val panelTabFocus = remember { FocusRequester() }
    val isPlaying = controller.isPlaying

    fun wake() {
        controlsVisible = true
        interactionTick++
    }

    fun togglePlay() {
        if (!controller.isPlaying) {
            controller.seekToLiveEdge()
        }
        controller.togglePlay()
        wake()
    }

    fun openPanel() {
        controlsVisible = true
        panelOpen = true
    }

    fun pickChannel(channel: LiveChannel) {
        currentChannel = channel
        lineIndex = 0
        routesOpen = false
        stalled = false
        controller.load(channel.url, 0)
        panelOpen = false
        wake()
    }

    LaunchedEffect(Unit) {
        controller.load(currentChannel.url, 0)
    }

    LaunchedEffect(Unit) {
        while (true) {
            controller.syncProgress()
            delay(500)
        }
    }

    fun pickRoute(index: Int) {
        lineIndex = index
        stalled = false
        routesOpen = false
        controller.load(currentChannel.urls[index], 0)
        wake()
    }

    LaunchedEffect(routesOpen, aspectOpen) {
        if (routesOpen || aspectOpen) routeFocus.requestFocus()
        else runCatching { osdFocus.requestFocus() }
    }

    LaunchedEffect(controller.error, lineIndex, currentChannel) {
        if (controller.error != null) {
            if (lineIndex + 1 < currentChannel.urls.size) {
                pickRoute(lineIndex + 1)
                return@LaunchedEffect
            }
            controlsVisible = true
            panelOpen = true
        }
    }

    LaunchedEffect(controller.isBuffering, controller.isPlaying, currentChannel, lineIndex) {
        stalled = false
        if (controller.isBuffering && !controller.isPlaying) {
            delay(LIVE_STALL_TIMEOUT_MS)
            if (controller.isBuffering && !controller.isPlaying && controller.error == null) {
                if (lineIndex + 1 < currentChannel.urls.size) {
                    pickRoute(lineIndex + 1)
                    return@LaunchedEffect
                }
                stalled = true
                controlsVisible = true
                panelOpen = true
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { controller.release() }
    }

    // 播放/缓冲期间保持屏幕常亮，防止机器进入休眠/屏保；离开直播页后恢复系统息屏超时
    val keepScreenOnView = LocalView.current
    val keepScreenOn = controller.isPlaying || controller.isBuffering
    DisposableEffect(keepScreenOn) {
        keepScreenOnView.keepScreenOn = keepScreenOn
        onDispose { keepScreenOnView.keepScreenOn = false }
    }

    LaunchedEffect(controlsVisible, isPlaying, panelOpen, routesOpen, aspectOpen, interactionTick) {
        if (controlsVisible && isPlaying && !panelOpen && !routesOpen && !aspectOpen) {
            delay(LIVE_AUTO_HIDE_MS)
            controlsVisible = false
        }
    }

    LaunchedEffect(Unit) {
        repeat(8) {
            delay(70)
            try { osdFocus.requestFocus() } catch (_: Exception) {}
        }
    }

    // 面板每次收起（BACK / 选台 / 上滑等任意路径）后，确定性把焦点交回 OSD。
    // 单次同步 requestFocus 会被「面板焦点项被移除→焦点孤立→下层 LiveTab 的 focusRestorer 抢焦」
    // 盖过，故连续重试数帧，确保焦点留在覆盖层而非穿透到下层直播 Tab。
    LaunchedEffect(panelOpen) {
        if (panelOpen) return@LaunchedEffect
        repeat(6) {
            try { osdFocus.requestFocus() } catch (_: Exception) {}
            delay(40)
        }
    }

    // 频道网格按「上」回标签栏：清焦已让焦点离开 Lazy 容器，期间抑制 OSD「收面板」；
    // 从容器外把焦点重试交回标签栏，落定后解除抑制。
    LaunchedEffect(routeContentUpToTab) {
        if (!routeContentUpToTab) return@LaunchedEffect
        var landed = false
        repeat(5) {
            delay(16)
            if (!landed && runCatching { panelTabFocus.requestFocus() }.getOrDefault(false)) landed = true
        }
        routeContentUpToTab = false
    }

    // BACK 优先级（互斥）：① 面板开 → 收面板；② 控制条可见 → 仅隐藏控制条；
    // ③ 控制条已隐藏 → 二次确认退出（首按弹 toast，窗口内再按才退出）。
    var backExitArmed by remember { mutableStateOf(false) }
    LaunchedEffect(backExitArmed) {
        if (backExitArmed) {
            delay(LIVE_BACK_EXIT_WINDOW_MS)
            backExitArmed = false
        }
    }
    BackHandler(enabled = panelOpen) { panelOpen = false }
    BackHandler(enabled = !panelOpen && controlsVisible) { controlsVisible = false }
    BackHandler(enabled = !panelOpen && !controlsVisible) {
        if (backExitArmed) onExit() else backExitArmed = true
    }

    BackHandler(enabled = routesOpen || aspectOpen) { routesOpen = false; aspectOpen = false; wake() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusGroup()
            // 焦点陷阱：禁止任何方向把焦点带出播放页覆盖层、穿透到下层直播 Tab
            .focusProperties { exit = { FocusRequester.Cancel } },
    ) {
        val mouseBackDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    controller.VideoSurface(
        Modifier.fillMaxSize(),
        // 直播画面左键直接切换暂停/播放；togglePlay 内部会同步唤出控制栏。
        onUserInteraction = { togglePlay() },
        onSecondaryClick = { mouseBackDispatcher?.onBackPressed() },
    )

        val dim by animateFloatAsState(if (panelOpen) 0.5f else 0f, tween(280), label = "live_dim")
        if (dim > 0f) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
        }

        if (controller.isBuffering) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    // 比详情页全屏加载更轻的径向压暗：播放画面在后，短暂缓冲不喧宾夺主
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.25f),
                                Color.Black.copy(alpha = 0.50f),
                            ),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    org.moontechlab.selenetv.ui.MoonSpinner(size = 104.dp)
                    Text(
                        text = "正在缓冲",
                        color = Color.White.copy(alpha = 0.45f),
                        fontSize = 12.sp,
                        letterSpacing = 6.sp,
                    )
                }
            }
        }

        if (controller.error != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xCC000000))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text(
                    text = "频道播放失败，请选择其他频道",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.W600,
                )
            }
        }

        if (stalled && controller.error == null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xCC000000))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text(
                    text = "频道无响应，请尝试其他频道",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.W600,
                )
            }
        }

        val ctrlAlpha by animateFloatAsState(
            targetValue = if (controlsVisible) 1f else 0f,
            animationSpec = tween(if (controlsVisible) 220 else 280),
            label = "live_ctrl_alpha",
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .animateContentSize(animationSpec = tween(280)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    // alpha=0 的控制层仍参与命中测试；隐藏时优先截获点击并唤醒控制条。
                    .tvHiddenControlsShield(controlsVisible) { wake() }
                    .graphicsLayer { alpha = ctrlAlpha }
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.5f to Color(0x99000000),
                            1f to Color(0xCC000000),
                        ),
                    )
                    .padding(start = 56.dp, end = 56.dp, top = 80.dp, bottom = if (panelOpen) 2.dp else 18.dp),
            ) {
                Column {
                    LiveOsd(
                        channelName = currentChannel.name,
                        controlsVisible = controlsVisible,
                        focusRequester = osdFocus,
                        // 频道网格「上」回标签栏的中转期间，OSD 可能短暂获焦——此时不收面板。
                        onFocused = { if (!routeContentUpToTab) panelOpen = false },
                        onWake = { wake() },
                        onToggle = { togglePlay() },
                        onOpenPanel = { openPanel() },
                        routeLabel = "${lineIndex + 1}/${currentChannel.urls.size}",
                        onOpenAspect = { routesOpen = false; aspectOpen = true; panelOpen = false; wake() },
                        onOpenRoutes = if (currentChannel.urls.size > 1) ({ aspectOpen = false; routesOpen = true; panelOpen = false; wake() }) else null,
                    )
                    if (!panelOpen) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { openPanel() }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.35f),
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "频道列表", color = Color.White.copy(alpha = 0.35f), fontSize = 11.sp)
                        }
                    }
                }
            }

            if (panelOpen) {
                LiveChannelPanel(
                    groups = launch.groups,
                    currentChannelId = currentChannel.id,
                    userAgent = MediaHttp.resolveLiveUa(launch.source.ua),
                    onPickChannel = ::pickChannel,
                    osdFocus = osdFocus,
                    activeTabFocus = panelTabFocus,
                    onContentExitUp = {
                        // 顺序要紧：先置抑制标志再清焦（clearFocus 同步把焦点丢给 OSD 并触发 onFocused）
                        routeContentUpToTab = true
                        focusManager.clearFocus(force = true)
                    },
                )
            }
        }

        if (routesOpen || aspectOpen) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 24.dp, bottom = 70.dp)
                    .width(220.dp)
                    .heightIn(max = 280.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xB8202833))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Text(
                    text = if (aspectOpen) "画面比例" else "选择直播线路",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.W700,
                    modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
                )
                androidx.compose.foundation.lazy.LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    items(if (aspectOpen) 3 else currentChannel.urls.size) { index ->
                        val selected = if (aspectOpen) index == resizeMode.ordinal else index == lineIndex
                        val choose = { if (aspectOpen) { resizeMode = VideoResizeMode.values()[index]; aspectOpen = false; wake() } else pickRoute(index) }
                        var itemFocused by remember(index) { mutableStateOf(false) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Color.White.copy(
                                        alpha = when {
                                            selected -> 0.22f
                                            itemFocused -> 0.16f
                                            else -> 0.07f
                                        },
                                    ),
                                )
                                .border(
                                    1.dp,
                                    Color.White.copy(
                                        alpha = if (selected || itemFocused) 0.48f else 0.12f,
                                    ),
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable { choose() }
                                .mouseClickable { choose() }
                                .onFocusChanged { itemFocused = it.isFocused }
                                .onKeyEvent { event ->
                                    if (event.type == KeyEventType.KeyDown &&
                                        (event.key == Key.DirectionCenter || event.key == Key.Enter ||
                                            event.key == Key.NumPadEnter)
                                    ) {
                                        choose()
                                        true
                                    } else {
                                        false
                                    }
                                }
                                .then(if (index == 0) Modifier.focusRequester(routeFocus) else Modifier)
                                .focusable()
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (aspectOpen) listOf("适应", "铺满", "拉伸")[index] else "线路 ${index + 1}",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.W700 else FontWeight.W500,
                            )
                            if (selected) {
                                Text("✓", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.W800)
                            }
                        }
                    }
                }
            }
        }

        // 二次返回退出提示（自绘，不用系统 Toast）
        BackExitHint(
            visible = backExitArmed,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 130.dp),
        )
    }
}

@Composable
private fun LiveOsd(
    channelName: String,
    controlsVisible: Boolean,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    onWake: () -> Unit,
    onToggle: () -> Unit,
    onOpenPanel: () -> Unit,
    routeLabel: String,
    onOpenAspect: () -> Unit,
    onOpenRoutes: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .focusRequester(focusRequester)
            .onFocusChanged { if (it.isFocused) onFocused() }
            .focusProperties { up = FocusRequester.Cancel }
            // TV Surface 的 D-pad 处理不等于普通指针点击；显式补充鼠标/触屏点击。
            .mouseClickable { if (controlsVisible) onToggle() else onWake() }
            .onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                // 返回键一律交给 BackHandler 处理：不在此唤醒控制条，否则会与「隐藏/退出」逻辑打架
                if (e.key == Key.Back) return@onKeyEvent false
                if (!controlsVisible) {
                    if (e.key == Key.DirectionCenter || e.key == Key.Enter || e.key == Key.NumPadEnter) {
                        onToggle()
                    } else {
                        onWake()
                    }
                    return@onKeyEvent true
                }
                when (e.key) {
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        onToggle()
                        true
                    }
                    Key.DirectionRight -> {
                        onOpenAspect(); true
                    }
                    Key.DirectionLeft -> {
                        if (onOpenRoutes != null) { onOpenRoutes(); true } else false
                    }
                    Key.DirectionDown -> {
                        onOpenPanel()
                        true
                    }
                    else -> {
                        onWake()
                        false
                    }
                }
            }
            .focusable(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = channelName,
            color = Color.White,
            fontSize = 30.sp,
            fontWeight = FontWeight.W700,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(22.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.10f))
                    .padding(horizontal = 13.dp, vertical = 7.dp),
            ) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(LiveGreen))
                Text(text = "LIVE", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.W800)
            }
            Row(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.10f))
                    .clickable { onOpenAspect() }
                    .mouseClickable { onOpenAspect() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.AspectRatio,
                    contentDescription = "画面比例",
                    tint = Color.White,
                    modifier = Modifier.size(21.dp),
                )
            }
            if (onOpenRoutes != null) {
                var routesFocused by remember { mutableStateOf(false) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = if (routesFocused) 0.22f else 0.10f))
                        .then(
                            if (routesFocused) Modifier.border(
                                1.dp,
                                Color.White.copy(alpha = 0.85f),
                                RoundedCornerShape(999.dp),
                            ) else Modifier.border(
                                1.dp,
                                Color.White.copy(alpha = 0.18f),
                                RoundedCornerShape(999.dp),
                            ),
                        )
                        .clickable { onOpenRoutes() }
                        .mouseClickable { onOpenRoutes() }
                        .onFocusChanged { routesFocused = it.isFocused }
                        .onKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown &&
                                (event.key == Key.DirectionCenter || event.key == Key.Enter ||
                                    event.key == Key.NumPadEnter)
                            ) {
                                onOpenRoutes()
                                true
                            } else {
                                false
                            }
                        }
                        .focusable()
                        .padding(horizontal = 13.dp, vertical = 7.dp),
                ) {
                    Text(text = "⇄", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.W600)
                    Text(
                        text = routeLabel,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.W700,
                    )
                }
            }
        }
    }
}
