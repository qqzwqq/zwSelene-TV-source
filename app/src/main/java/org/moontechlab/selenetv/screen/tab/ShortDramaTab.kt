package org.moontechlab.selenetv.screen.tab

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import kotlinx.coroutines.launch
import org.moontechlab.selenetv.model.ShortDrama
import org.moontechlab.selenetv.model.toVideoInfo
import org.moontechlab.selenetv.service.ShortDramaService
import org.moontechlab.selenetv.ui.VideoCardSource
import org.moontechlab.selenetv.ui.grid.GRID_CARD_WIDTH
import org.moontechlab.selenetv.ui.grid.GRID_COLUMNS
import org.moontechlab.selenetv.ui.grid.GRID_PAGE_LIMIT
import org.moontechlab.selenetv.ui.grid.GridFilterRow
import org.moontechlab.selenetv.ui.grid.MediaGridScaffold

/**
 * 短剧页只使用红果 short_play 推荐接口，避免多 CMS 源混合造成标题、封面和播放地址错配。
 */
@Composable
fun ShortDramaTab(
    focusRequester: FocusRequester,
    scrollState: ScrollState,
    onDramaClick: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val horizontalPadding = maxOf(
        20f,
        (configuration.screenWidthDp - GRID_CARD_WIDTH * GRID_COLUMNS) / 2f
    ).dp
    val sourceFocusRequester = remember { FocusRequester() }

    var dramas by remember { mutableStateOf<List<ShortDrama>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var offset by remember { mutableIntStateOf(0) }
    var hasMore by remember { mutableStateOf(true) }

    fun loadData(reset: Boolean = false) {
        if (isLoading || (!reset && !hasMore)) return
        val requestOffset = if (reset) 0 else offset
        scope.launch {
            isLoading = true
            errorMessage = null
            try {
                val result = ShortDramaService.getRecommendations(
                    offset = requestOffset,
                    limit = GRID_PAGE_LIMIT,
                )
                dramas = if (reset) result else (dramas + result).distinctBy { it.id }
                offset = requestOffset + result.size
                hasMore = result.size >= GRID_PAGE_LIMIT
            } catch (e: Exception) {
                errorMessage = e.message ?: "红果短剧加载失败"
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        loadData(reset = true)
    }

    MediaGridScaffold(
        items = dramas,
        isLoading = isLoading,
        errorMessage = errorMessage,
        scrollState = scrollState,
        horizontalPadding = horizontalPadding,
        cardGap = 28.dp,
        contentFocusRequester = focusRequester,
        resetKey = Unit,
        itemToVideoInfo = { it.toVideoInfo() },
        itemToSource = { VideoCardSource.SOURCE },
        onItemClick = { onDramaClick(it.id) },
        onRetry = { loadData(reset = true) },
        onLoadMore = { loadData() },
        onContentNavigateUp = { sourceFocusRequester.requestFocus() },
        filterSection = {
            GridFilterRow(label = "来源") {
                Row {
                    Box(
                        modifier = Modifier
                            .focusRequester(sourceFocusRequester)
                            .focusable()
                    ) {
                        Text(text = "红果短剧 · 官方推荐")
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(text = "单一来源，不混合其它资源站")
                }
            }
        },
    )
}
