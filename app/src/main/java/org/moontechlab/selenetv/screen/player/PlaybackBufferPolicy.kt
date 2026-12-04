package org.moontechlab.selenetv.screen.player

/**
 * ExoPlayer 缓冲参数按直播/点播区分。
 *
 * 直播优先控制延迟，同时保留足够的前向数据吸收短时网络抖动；
 * 点播允许更深的缓存，降低长视频播放中途反复缓冲的概率。
 */
internal data class PlaybackBufferConfig(
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val bufferForPlaybackMs: Int,
    val bufferForPlaybackAfterRebufferMs: Int,
)

internal object PlaybackBufferPolicy {
    private val live = PlaybackBufferConfig(
        minBufferMs = 15_000,
        maxBufferMs = 45_000,
        bufferForPlaybackMs = 1_500,
        bufferForPlaybackAfterRebufferMs = 3_000,
    )

    private val vod = PlaybackBufferConfig(
        minBufferMs = 25_000,
        maxBufferMs = 60_000,
        bufferForPlaybackMs = 2_000,
        bufferForPlaybackAfterRebufferMs = 4_000,
    )

    fun forStream(isLiveStream: Boolean): PlaybackBufferConfig =
        if (isLiveStream) live else vod
}
