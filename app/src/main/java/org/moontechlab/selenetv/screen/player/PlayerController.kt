package org.moontechlab.selenetv.screen.player

import android.content.Context
import androidx.annotation.MainThread
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import org.moontechlab.selenetv.service.AppDataService
import org.moontechlab.selenetv.service.MediaHttp

/**
 * 封装 ExoPlayer，实现 VideoPlayer。位置/时长用毫秒。位置由调用方周期 [syncProgress] 拉取。
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class PlayerController(
    context: Context,
    dataSourceFactory: androidx.media3.datasource.DataSource.Factory = MediaHttp.dataSourceFactory,
    decodeMode: AppDataService.DecodeMode = AppDataService.DecodeMode.HARDWARE,
    isLiveStream: Boolean = false,
) : VideoPlayer {

    private val bufferConfig = PlaybackBufferPolicy.forStream(isLiveStream)
    private val loadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            bufferConfig.minBufferMs,
            bufferConfig.maxBufferMs,
            bufferConfig.bufferForPlaybackMs,
            bufferConfig.bufferForPlaybackAfterRebufferMs,
        )
        .setPrioritizeTimeOverSizeThresholds(true)
        .build()

    private val exo: ExoPlayer = ExoPlayer.Builder(context)
        .setLoadControl(loadControl)
        .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
        .apply {
            // 软解：用把系统软件解码器排前的 RenderersFactory；硬解保持默认。
            if (decodeMode == AppDataService.DecodeMode.SOFTWARE) {
                setRenderersFactory(object : DefaultRenderersFactory(context) {
                    override fun buildVideoRenderers(
                        ctx: Context,
                        extensionRendererMode: Int,
                        mediaCodecSelector: androidx.media3.exoplayer.mediacodec.MediaCodecSelector,
                        enableDecoderFallback: Boolean,
                        eventHandler: android.os.Handler,
                        eventListener: androidx.media3.exoplayer.video.VideoRendererEventListener,
                        allowedVideoJoiningTimeMs: Long,
                        out: ArrayList<androidx.media3.exoplayer.Renderer>,
                    ) {
                        super.buildVideoRenderers(
                            ctx, extensionRendererMode, SoftwareFirstSelector,
                            enableDecoderFallback, eventHandler, eventListener,
                            allowedVideoJoiningTimeMs, out,
                        )
                    }
                })
            }
        }
        .build()

    override var positionMs by mutableLongStateOf(0L); private set
    override var durationMs by mutableLongStateOf(0L); private set
    override var bufferedMs by mutableLongStateOf(0L); private set
    override var isPlaying by mutableStateOf(false); private set
    override var isBuffering by mutableStateOf(false); private set
    override var error by mutableStateOf<String?>(null); private set
    override var hasStarted by mutableStateOf(false); private set
    override var onEnded: () -> Unit = {}
    override var speed: Float = 1f
        set(value) {
            field = value
            exo.setPlaybackSpeed(value)
        }

    private var playerView: PlayerView? = null

    override var resizeMode: VideoResizeMode = VideoResizeMode.FIT
        set(value) {
            field = value
            playerView?.resizeMode = exoResizeMode(value)
        }

    private fun exoResizeMode(mode: VideoResizeMode): Int = when (mode) {
        VideoResizeMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        VideoResizeMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        VideoResizeMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    }

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
        override fun onPlaybackStateChanged(state: Int) {
            isBuffering = state == Player.STATE_BUFFERING
            if (state == Player.STATE_READY) { hasStarted = true; val d = exo.duration; if (d > 0) durationMs = d }
            if (state == Player.STATE_ENDED) onEnded()
        }
        override fun onPlayerError(e: PlaybackException) { error = e.errorCodeName }
    }

    init { exo.addListener(listener) }

    @MainThread
    override fun load(url: String, startMs: Long, playWhenReady: Boolean) {
        error = null
        hasStarted = false
        exo.setMediaItem(MediaItem.fromUri(url))
        exo.prepare()
        if (startMs > 0) exo.seekTo(startMs)
        exo.playWhenReady = playWhenReady
        syncProgress()
    }

    @MainThread
    override fun seekTo(ms: Long) { exo.seekTo(ms.coerceAtLeast(0)); syncProgress() }

    @MainThread
    override fun togglePlay() { exo.playWhenReady = !exo.playWhenReady }

    @MainThread
    override fun pause() { exo.playWhenReady = false }

    @MainThread
    override fun seekToLiveEdge() { exo.seekToDefaultPosition() }

    @MainThread
    override fun syncProgress() {
        positionMs = exo.currentPosition.coerceAtLeast(0)
        bufferedMs = exo.bufferedPosition.coerceAtLeast(0)
        val d = exo.duration
        if (d > 0) durationMs = d
    }

    @MainThread
    override fun release() {
        exo.removeListener(listener)
        exo.release()
    }

    @Composable
    override fun VideoSurface(modifier: Modifier, onUserInteraction: () -> Unit, onSecondaryClick: () -> Unit) {
        // texture_view 背景的 PlayerView：视频随覆盖层一起淡出（见 R.layout.player_view_texture）。
        AndroidView(
            factory = { ctx ->
                (android.view.LayoutInflater.from(ctx)
                    .inflate(org.moontechlab.selenetv.R.layout.player_view_texture, null) as PlayerView)
                    .apply {
                        useController = false
                        // 视频层只观察鼠标/触摸，不消费左键序列；右键在 DOWN 与 GenericMotion
                        // 两种设备上报路径间去重，释放时明确复位，避免连续右键只响应一次。
                        isClickable = false
                        var lastSecondaryEventTime = Long.MIN_VALUE
                        var lastSecondaryDeviceId = -1
                        var primaryPressed = false
                        fun dispatchSecondary(event: android.view.MotionEvent) {
                            val duplicate = event.deviceId == lastSecondaryDeviceId &&
                                kotlin.math.abs(event.eventTime - lastSecondaryEventTime) <= 60L
                            if (!duplicate) {
                                lastSecondaryEventTime = event.eventTime
                                lastSecondaryDeviceId = event.deviceId
                                onSecondaryClick()
                            }
                        }
                        setOnTouchListener { _, event ->
                            when (event.actionMasked) {
                                android.view.MotionEvent.ACTION_DOWN -> {
                                    val secondary = event.buttonState and android.view.MotionEvent.BUTTON_SECONDARY != 0
                                    if (secondary) {
                                        dispatchSecondary(event)
                                        true
                                    } else {
                                        if (!primaryPressed) {
                                            primaryPressed = true
                                            onUserInteraction()
                                        }
                                        false
                                    }
                                }
                                android.view.MotionEvent.ACTION_UP,
                                android.view.MotionEvent.ACTION_CANCEL -> {
                                    primaryPressed = false
                                    false
                                }
                                else -> false
                            }
                        }
                        setOnGenericMotionListener { _, event ->
                            when (event.actionMasked) {
                                android.view.MotionEvent.ACTION_BUTTON_PRESS -> {
                                    when {
                                        event.actionButton == android.view.MotionEvent.BUTTON_SECONDARY ||
                                            (event.actionButton == 0 &&
                                                (event.buttonState and android.view.MotionEvent.BUTTON_SECONDARY) != 0) -> {
                                            dispatchSecondary(event)
                                            true
                                        }
                                        event.actionButton == android.view.MotionEvent.BUTTON_PRIMARY ||
                                            (event.actionButton == 0 &&
                                                (event.buttonState and android.view.MotionEvent.BUTTON_PRIMARY) != 0) -> {
                                            if (!primaryPressed) {
                                                primaryPressed = true
                                                onUserInteraction()
                                            }
                                            false
                                        }
                                        else -> false
                                    }
                                }
                                android.view.MotionEvent.ACTION_BUTTON_RELEASE -> {
                                    if (event.actionButton == android.view.MotionEvent.BUTTON_PRIMARY ||
                                        (event.buttonState and android.view.MotionEvent.BUTTON_PRIMARY) == 0) {
                                        primaryPressed = false
                                    }
                                    false
                                }
                                else -> false
                            }
                        }
                        player = exo
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        resizeMode = exoResizeMode(this@PlayerController.resizeMode)
                    }
                    .also { playerView = it }
            },
            onRelease = { playerView = null },
            modifier = modifier,
        )
    }
}
