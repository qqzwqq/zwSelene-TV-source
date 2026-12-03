package org.moontechlab.selenetv.screen.tab

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import kotlinx.coroutines.launch
import org.moontechlab.selenetv.model.ShortDrama
import org.moontechlab.selenetv.model.toVideoInfo
import org.moontechlab.selenetv.service.ShortDramaPage
import org.moontechlab.selenetv.service.ShortDramaService
import org.moontechlab.selenetv.ui.VideoCard
import org.moontechlab.selenetv.ui.VideoCardSource
import org.moontechlab.selenetv.ui.VideoCardStyle

private val shortDramaNavItems = listOf(
    "home" to "首页",
    "movies" to "电影",
    "series" to "剧集",
    "anime" to "动漫",
    "show" to "综艺",
    "shortdrama" to "短剧",
    "live" to "直播",
    "settings" to "设置",
)

private val shortDramaCategories = listOf(
    "all" to "全部",
    "comic-drama" to "漫剧",
    "ai-drama" to "AI剧",
)

private val shortDramaBoards = listOf(
    "hot-drama" to "总热播榜",
    "hot-real-drama" to "真人剧榜",
    "hot-comic-drama" to "漫剧榜",
    "hot-ai-drama" to "AI剧榜",
)

@Composable
fun ShortDramaTab(
    focusRequester: FocusRequester,
    scrollState: ScrollState,
    onDramaClick: (String) -> Unit,
    onNavigateTab: (String) -> Unit,
) {
    var selectedCategory by remember { mutableStateOf("all") }
    var selectedBoard by remember { mutableStateOf("hot-drama") }
    var activeMode by remember { mutableStateOf("rank") }
    var dramas by remember { mutableStateOf<List<ShortDrama>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var page by remember { mutableIntStateOf(1) }
    var hasMore by remember { mutableStateOf(false) }
    var requestToken by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val navScroll = rememberScrollState()

    suspend fun loadPage(reset: Boolean) {
        if (isLoading && !reset) return
        val ticket = ++requestToken
        val requestPage = if (reset) 1 else page + 1
        isLoading = true
        errorMessage = null
        try {
            val result: ShortDramaPage = if (activeMode == "rank") {
                ShortDramaService.ranking(selectedBoard, requestPage)
            } else {
                ShortDramaService.category(selectedCategory, requestPage)
            }
            if (ticket == requestToken) {
                dramas = if (reset) result.items else (dramas + result.items).distinctBy { it.id }
                page = requestPage
                hasMore = result.hasMore
            }
        } catch (error: Exception) {
            if (ticket == requestToken) {
                errorMessage = error.message ?: "短剧加载失败，请稍后重试"
            }
        } finally {
            if (ticket == requestToken) isLoading = false
        }
    }

    LaunchedEffect(activeMode, selectedCategory, selectedBoard) {
        loadPage(reset = true)
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF090B10))
    ) {
        Column(
            modifier = Modifier
                .width(142.dp)
                .fillMaxHeight()
                .background(Color(0xFF080A0E))
                .verticalScroll(navScroll)
                .padding(horizontal = 12.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            shortDramaNavItems.forEach { (id, label) ->
                ShortDramaNavItem(
                    label = label,
                    selected = id == "shortdrama",
                    onClick = { onNavigateTab(id) },
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(scrollState)
                .padding(start = 34.dp, end = 44.dp, top = 32.dp, bottom = 44.dp),
        ) {
            Text(
                text = "短剧",
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(22.dp))

            ShortDramaFilterRow(
                title = "分类",
                selected = if (activeMode == "category") selectedCategory else "",
                options = shortDramaCategories,
                focusRequester = focusRequester,
                onSelected = { category ->
                    selectedCategory = category
                    activeMode = "category"
                },
            )
            Spacer(Modifier.height(14.dp))
            ShortDramaFilterRow(
                title = "排行",
                selected = if (activeMode == "rank") selectedBoard else "",
                options = shortDramaBoards,
                onSelected = { board ->
                    selectedBoard = board
                    activeMode = "rank"
                },
            )
            Spacer(Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (activeMode == "rank") {
                        shortDramaBoards.firstOrNull { it.first == selectedBoard }?.second ?: "短剧推荐"
                    } else {
                        shortDramaCategories.firstOrNull { it.first == selectedCategory }?.second ?: "短剧推荐"
                    },
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (isLoading) {
                    androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color(0xFFE85B68),
                        strokeWidth = 2.dp,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))

            if (errorMessage != null && dramas.isEmpty()) {
                Text(
                    text = errorMessage.orEmpty(),
                    color = Color(0xFFFF8A8A),
                    fontSize = 15.sp,
                )
                Spacer(Modifier.height(12.dp))
                ShortDramaActionChip("重新加载") { scope.launch { loadPage(reset = true) } }
            } else if (dramas.isEmpty() && isLoading) {
                Text("正在加载红果短剧…", color = Color.LightGray, fontSize = 15.sp)
            } else if (dramas.isEmpty()) {
                Text("暂时没有短剧数据", color = Color.LightGray, fontSize = 15.sp)
            } else {
                dramas.chunked(6).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        row.forEach { drama ->
                            VideoCard(
                                videoInfo = drama.toVideoInfo(),
                                from = VideoCardSource.SEARCH,
                                onClick = { onDramaClick(drama.id) },
                                style = VideoCardStyle.LARGE,
                            )
                        }
                        if (row.size < 6) {
                            repeat(6 - row.size) {
                                Spacer(Modifier.width(120.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
                if (errorMessage != null) {
                    Text(errorMessage.orEmpty(), color = Color(0xFFFF8A8A), fontSize = 13.sp)
                }
                if (hasMore) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        ShortDramaActionChip("加载更多") {
                            scope.launch { loadPage(reset = false) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortDramaFilterRow(
    title: String,
    selected: String,
    options: List<Pair<String, String>>,
    focusRequester: FocusRequester? = null,
    onSelected: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = Color(0xFFB7BEC9),
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(54.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            options.forEachIndexed { index, option ->
                ShortDramaChip(
                    label = option.second,
                    selected = selected == option.first,
                    modifier = if (index == 0 && focusRequester != null) {
                        Modifier.focusRequester(focusRequester)
                    } else Modifier,
                    onClick = { onSelected(option.first) },
                )
            }
        }
    }
}

@Composable
private fun ShortDramaChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick,
        modifier = modifier.onFocusChanged { focused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(18.dp)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) Color(0xFF3B222B) else Color(0xFF171B23),
            focusedContainerColor = Color(0xFFE85B68),
        ),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 17.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                color = if (focused || selected) Color.White else Color(0xFFB7BEC9),
                fontSize = 14.sp,
                fontWeight = if (selected || focused) FontWeight.SemiBold else FontWeight.Normal,
            )
        }
    }
}

@Composable
private fun ShortDramaNavItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .onFocusChanged { focused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(12.dp)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) Color(0xFF3B222B) else Color.Transparent,
            focusedContainerColor = Color(0xFFE85B68),
        ),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = label,
                color = if (selected || focused) Color.White else Color(0xFFB7BEC9),
                fontSize = 15.sp,
                fontWeight = if (selected || focused) FontWeight.SemiBold else FontWeight.Normal,
            )
        }
    }
}

@Composable
private fun ShortDramaActionChip(label: String, onClick: () -> Unit) {
    ShortDramaChip(label = label, selected = false, onClick = onClick)
}
