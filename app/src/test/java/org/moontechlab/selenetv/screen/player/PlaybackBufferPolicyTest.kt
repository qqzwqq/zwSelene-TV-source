package org.moontechlab.selenetv.screen.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackBufferPolicyTest {
    @Test
    fun liveUsesLowerLatencyBufferThanVod() {
        val live = PlaybackBufferPolicy.forStream(isLiveStream = true)
        val vod = PlaybackBufferPolicy.forStream(isLiveStream = false)

        assertTrue(live.maxBufferMs < vod.maxBufferMs)
        assertTrue(live.minBufferMs < vod.minBufferMs)
        assertEquals(1_500, live.bufferForPlaybackMs)
        assertEquals(2_000, vod.bufferForPlaybackMs)
    }

    @Test
    fun bufferThresholdsAreInternallyConsistent() {
        listOf(true, false).forEach { isLive ->
            val config = PlaybackBufferPolicy.forStream(isLive)
            assertTrue(config.minBufferMs > 0)
            assertTrue(config.maxBufferMs >= config.minBufferMs)
            assertTrue(config.bufferForPlaybackMs in 1 until config.minBufferMs)
            assertTrue(config.bufferForPlaybackAfterRebufferMs in 1 until config.minBufferMs)
        }
    }
}
