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

/**
 * 首页 Hero：保留 1.4.16 已验证有效的整幅背景图与单一点击区域，
 * 在其上叠加左侧影片信息/简介和右侧竖版海报。
 */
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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(292.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF08090B))
                .onFocusChanged { heroFocused = it.hasFocus }
                // 关键：保留 1.4.16 已在电视验证成功的单一整块点击区域，不在内部嵌套点击控件。
                .combinedClickable(
                    onClick = {
                        android.util.Log.d("HomeHeroSection", "Hero clicked: title=${current.title}, source=${current.source}, id=${current.id}")
                        onOpenDetail(current)
                    },
                    onLongClick = null,
                )
                .focusable(),
        ) {
            // 全屏横幅背景图必须保留，继续铺满整个推荐区域。
            CoverImage(
                rawUrl = current.cover,
                contentDescription = current.title,
                modifier = Modifier.fillMaxSize(),
                timeoutMs = 4500,
            )
            // 左侧加深、右侧渐隐，既保留背景图氛围，也保证文字清晰。
            Box(
                Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(
                        0.0f to Color(0xFF050608).copy(alpha = 0.96f),
                        0.42f to Color(0xFF050608).copy(alpha = 0.88f),
                        0.70f to Color(0xFF050608).copy(alpha = 0.48f),
                        1.0f to Color(0xFF050608).copy(alpha = 0.18f)
                    )
                )
            )

            Row(
                modifier = Modifier.fillMaxSize().padding(start = 30.dp, end = 28.dp, top = 18.dp, bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight().padding(end = 26.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        HeroMeta("为你推荐", Color(0xFFB8323D))
                        current.rate?.takeIf { it.isNotBlank() && it != "0.0" }?.let { HeroMeta("★ $it", Color(0xFF514323)) }
                        current.year.takeIf { it.isNotBlank() && it != "unknown" }?.let { HeroMeta(it, Color(0xFF303030)) }
                        if (current.totalEpisodes > 1) HeroMeta("${current.totalEpisodes} 集", Color(0xFF253C55))
                        HeroMeta(current.sourceName.ifBlank { "精选影片" }, Color(0xFF253C55))
                    }
                    Spacer(Modifier.height(15.dp))
                    Text(
                        current.title, color = Color.White, fontSize = 31.sp,
                        fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = summary ?: if (loadingSummary) "正在加载影片简介…" else "精选影片推荐，点击查看详情并选择可用播放源。",
                        color = Color(0xFFE0E0E0), fontSize = 14.sp, lineHeight = 21.sp,
                        maxLines = 4, overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(18.dp))
                    // 两个按钮保留截图中的视觉层次；整个 Hero 仍由同一个已验证点击区域响应。
                    Row(horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.CenterVertically) {
                        HeroActionVisual("▶  立即播放", true)
                        HeroActionVisual("ⓘ  查看详情", false)
                    }
                }

                // 右侧竖版海报独立展示，背景横幅仍在其后完整铺满。
                Box(
                    modifier = Modifier.width(164.dp).fillMaxHeight()
                        .clip(RoundedCornerShape(13.dp))
                        .background(Color(0xFF20242B))
                ) {
                    CoverImage(
                        rawUrl = current.cover,
                        contentDescription = "${current.title} 海报",
                        modifier = Modifier.fillMaxSize(),
                        timeoutMs = 4500,
                    )
                }
            }

            Row(
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                videos.take(8).forEachIndexed { index, _ ->
                    Box(
                        Modifier.width(if (index == selectedIndex) 20.dp else 6.dp).height(6.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (index == selectedIndex) Color(0xFFE64B55) else Color.White.copy(alpha = 0.55f))
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroActionVisual(label: String, primary: Boolean) {
    Box(
        Modifier.clip(RoundedCornerShape(11.dp))
            .background(if (primary) Color(0xFF4B4B4B).copy(alpha = 0.94f) else Color(0xFF292929).copy(alpha = 0.94f))
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun HeroMeta(text: String, color: Color) {
    Box(Modifier.clip(RoundedCornerShape(5.dp)).background(color).padding(horizontal = 9.dp, vertical = 5.dp)) {
        Text(text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
