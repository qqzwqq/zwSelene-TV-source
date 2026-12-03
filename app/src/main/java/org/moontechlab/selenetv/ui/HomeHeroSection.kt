package org.moontechlab.selenetv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import org.moontechlab.selenetv.model.VideoInfo
import org.moontechlab.selenetv.service.ApiResponse
import org.moontechlab.selenetv.service.DoubanService

/** 首页电影推荐：左侧影片信息与简介，右侧完整竖版海报，支持遥控器和鼠标。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeHeroSection(
    videos: List<VideoInfo>,
    onPlay: (VideoInfo) -> Unit,
    onOpenDetail: (VideoInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (videos.isEmpty()) return
    val context = LocalContext.current
    val doubanService = remember { DoubanService.getInstance(context) }
    var selectedIndex by remember(videos) { mutableIntStateOf(0) }
    val current = videos[selectedIndex.coerceIn(videos.indices)]
    var heroFocused by remember { mutableStateOf(false) }
    var summary by remember(current.id) { mutableStateOf<String?>(null) }
    var loadingSummary by remember(current.id) { mutableStateOf(false) }

    LaunchedEffect(videos, selectedIndex, heroFocused) {
        if (videos.size > 1 && !heroFocused) {
            delay(6500)
            selectedIndex = (selectedIndex + 1) % videos.size
        }
    }
    LaunchedEffect(current.id, current.doubanId) {
        summary = null
        val doubanId = current.doubanId
        if (!doubanId.isNullOrBlank()) {
            loadingSummary = true
            when (val result = doubanService.getDoubanDetails(doubanId)) {
                is ApiResponse.Success -> summary = result.data.summary?.trim()?.takeIf { it.isNotBlank() }
                is ApiResponse.Error -> android.util.Log.w("HomeHeroSection", "推荐简介加载失败: ${result.message}")
            }
            loadingSummary = false
        }
    }

    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 35.dp, vertical = 10.dp)
            .focusGroup().onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> { selectedIndex = (selectedIndex - 1 + videos.size) % videos.size; true }
                    Key.DirectionRight -> { selectedIndex = (selectedIndex + 1) % videos.size; true }
                    else -> false
                }
            }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(292.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF08090B))
                .onFocusChanged { heroFocused = it.hasFocus }
                .padding(start = 28.dp, end = 28.dp, top = 20.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight().padding(end = 28.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                    MetaPill("为你推荐", Color(0xFFB8323D))
                    current.rate?.takeIf { it.isNotBlank() && it != "0.0" }?.let { MetaPill("★ $it", Color(0xFF5A4A24)) }
                    current.year.takeIf { it.isNotBlank() && it != "unknown" }?.let { MetaPill(it, Color(0xFF292929)) }
                    if (current.totalEpisodes > 1) MetaPill("${current.totalEpisodes} 集", Color(0xFF253C55))
                    MetaPill(current.sourceName.ifBlank { "精选影片" }, Color(0xFF253C55))
                }
                Spacer(Modifier.height(17.dp))
                Text(
                    current.title, color = Color.White, fontSize = 31.sp,
                    fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = summary ?: if (loadingSummary) "正在加载影片简介…" else "精选影片推荐，点击查看详情，选择可用播放源。",
                    color = Color(0xFFD0D0D0), fontSize = 14.sp, lineHeight = 21.sp,
                    maxLines = 4, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(19.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    HeroActionButton(
                        label = "▶  立即播放",
                        focusedColor = Color(0xFF5B5B5B),
                        onClick = {
                            android.util.Log.d("HomeHeroSection", "Hero play clicked: ${current.title}, ${current.source}, ${current.id}")
                            onPlay(current)
                        }
                    )
                    HeroActionButton(
                        label = "ⓘ  查看详情",
                        focusedColor = Color(0xFF343434),
                        onClick = {
                            android.util.Log.d("HomeHeroSection", "Hero detail clicked: ${current.title}, ${current.source}, ${current.id}")
                            onOpenDetail(current)
                        }
                    )
                }
            }

            // 竖版海报独立显示，Fit 保留完整画面；海报本身也可点击进入详情。
            Box(
                modifier = Modifier.width(166.dp).fillMaxHeight()
                    .clip(RoundedCornerShape(13.dp))
                    .background(Color(0xFF20242B))
                    .combinedClickable(
                        onClick = {
                            android.util.Log.d("HomeHeroSection", "Hero poster clicked: ${current.title}, ${current.id}")
                            onOpenDetail(current)
                        },
                        onLongClick = null
                    )
                    .focusable()
            ) {
                CoverImage(
                    rawUrl = current.cover,
                    contentDescription = current.title,
                    modifier = Modifier.fillMaxSize(),
                    timeoutMs = 4500,
                )
                if (heroFocused) {
                    Box(Modifier.fillMaxSize().background(Color.Transparent))
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 9.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            videos.take(8).forEachIndexed { index, _ ->
                Box(
                    Modifier.padding(horizontal = 3.dp).width(if (index == selectedIndex) 19.dp else 6.dp)
                        .height(6.dp).clip(RoundedCornerShape(99.dp))
                        .background(if (index == selectedIndex) Color(0xFFE64B55) else Color.White.copy(alpha = 0.42f))
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HeroActionButton(
    label: String,
    focusedColor: Color,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier.clip(RoundedCornerShape(12.dp))
            .background(if (focused) focusedColor else Color(0xFF292929))
            .onFocusChanged { focused = it.isFocused }
            .combinedClickable(
                onClick = {
                    android.util.Log.d("HomeHeroSection", "Hero action button clicked: $label")
                    onClick()
                },
                onLongClick = null
            )
            .focusable()
            .padding(horizontal = 19.dp, vertical = 11.dp)
    ) {
        Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MetaPill(text: String, color: Color) {
    Box(
        Modifier.clip(RoundedCornerShape(5.dp)).background(color)
            .padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        Text(text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
