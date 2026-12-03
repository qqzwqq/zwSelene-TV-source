package org.moontechlab.selenetv.model

/** 红果短剧目录条目：元数据来自官方公开分类页/榜单页。 */
data class ShortDrama(
    val id: String,
    val title: String,
    val cover: String,
    val episodeCount: Int = 0,
    val description: String = "",
    val heat: String = "",
    val tags: String = "",
    val rank: Int? = null,
)

fun ShortDrama.toVideoInfo(): VideoInfo = VideoInfo(
    id = id,
    source = "hongguo",
    title = title,
    sourceName = "精品短剧",
    year = "",
    cover = cover,
    index = 0,
    totalEpisodes = episodeCount.coerceAtLeast(1),
    playTime = 0L,
    totalTime = 0L,
    saveTime = System.currentTimeMillis(),
    searchTitle = title,
)
