package org.moontechlab.selenetv.model

/**
 * 红果短剧推荐条目。短剧栏目固定使用红果 short_play 接口，不与 CMS 搜索源混合。
 */
data class ShortDrama(
    val id: String,
    val title: String,
    val cover: String,
    val episodeCount: Int = 0,
    val score: Double = 0.0,
    val description: String = "",
    val categoryName: String = "短剧",
)

fun ShortDrama.toVideoInfo(): VideoInfo = VideoInfo(
    id = id,
    source = "hongguo",
    title = title,
    sourceName = "红果短剧",
    year = "",
    cover = cover,
    index = 0,
    totalEpisodes = episodeCount.coerceAtLeast(1),
    playTime = 0L,
    totalTime = 0L,
    saveTime = System.currentTimeMillis(),
    searchTitle = title,
)
