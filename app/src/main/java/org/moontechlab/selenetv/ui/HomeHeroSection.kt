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
import kotlinx.coroutines.delay
import org.moontechlab.selenetv.model.VideoInfo

/** 首页大幅推荐位：自动轮播，支持鼠标点击与遥控器左右键。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeHeroSection(
    videos: List<VideoInfo>,
    onPlay: (VideoInfo) -> Unit,
    onOpenDetail: (VideoInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (videos.isEmpty()) return
    var selectedIndex by remember(videos) { mutableIntStateOf(0) }
    val current = videos[selectedIndex.coerceIn(videos.indices)]
    var heroFocused by remember { mutableStateOf(false) }
    LaunchedEffect(videos, selectedIndex) {
        if (videos.size > 1) { delay(6500); selectedIndex = (selectedIndex + 1) % videos.size }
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
                .height(258.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(if (heroFocused) Color(0xFF293B52) else Color(0xFF202B3B))
                .onFocusChanged { heroFocused = it.isFocused }
                .combinedClickable(
                    onClick = {
                        android.util.Log.d("HomeHeroSection", "Hero clicked: title=${current.title}, source=${current.source}, id=${current.id}")
                        onOpenDetail(current)
                    },
                    onLongClick = null,
                )
                .focusable(),
        ) {
            Box(
                modifier = Modifier.fillMaxWidth().height(258.dp)
                    .background(Color(0xFF17202D))
            ) {
                // 首页 Hero 之前只有渐变底色，没有实际海报组件；现在显示当前推荐影片封面。
                CoverImage(
                    rawUrl = current.cover,
                    contentDescription = current.title,
                    modifier = Modifier.fillMaxSize(),
                    timeoutMs = 4500,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xFF17202D),
                                    Color(0xFF17202D).copy(alpha = 0.94f),
                                    Color(0xFF17202D).copy(alpha = 0.52f),
                                    Color.Transparent,
                                )
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 34.dp, end = 30.dp, top = 24.dp, bottom = 22.dp)
                ) {
                Column(modifier = Modifier.align(Alignment.CenterStart).fillMaxWidth(0.64f), verticalArrangement = Arrangement.Center) {
                    Text("为你推荐  ·  " + (selectedIndex + 1) + "/" + videos.size, color = Color(0xFF8FC7FF), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    Text(current.title, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(9.dp))
                    val metadata = listOfNotNull(
                        current.year.takeIf { it.isNotBlank() && it != "unknown" },
                        current.rate?.takeIf { it.isNotBlank() }?.let { "评分 " + it },
                        if (current.totalEpisodes > 1) current.totalEpisodes.toString() + " 集" else null,
                        current.sourceName.takeIf { it.isNotBlank() },
                    ).joinToString("  ·  ")
                    Text(metadata, color = Color.White.copy(alpha = 0.72f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(20.dp))
                    // 整张推荐横幅统一响应点击，避免 TV Surface 内嵌套多个可点击 Surface
                    // 在部分电视遥控器/鼠标事件分发下互相拦截，导致点击看似无效。
                    Box(
                        modifier = Modifier
                            .background(Color(0xFF4A9EFF), RoundedCornerShape(8.dp))
                            .padding(horizontal = 20.dp, vertical = 10.dp)
                    ) {
                        Text(
                            "▶  进入详情 · 选择播放源",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    }
                }
                Row(modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    videos.take(8).forEachIndexed { index, _ ->
                        Box(Modifier.width(if (index == selectedIndex) 20.dp else 6.dp).height(6.dp)
                            .background(if (index == selectedIndex) Color(0xFF72B7FF) else Color.White.copy(alpha = 0.35f), RoundedCornerShape(99.dp)))
                    }
                }
                }
            }
        }
    }