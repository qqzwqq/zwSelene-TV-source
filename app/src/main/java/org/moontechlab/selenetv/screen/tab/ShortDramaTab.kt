package org.moontechlab.selenetv.screen.tab

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import org.moontechlab.selenetv.model.AggregatedSearchResult

/** 短剧专区复用已配置的资源站搜索能力，初次进入自动检索「短剧」。 */
@Composable
fun ShortDramaTab(
    focusRequester: FocusRequester = remember { FocusRequester() },
    scrollState: ScrollState = rememberScrollState(),
    onOpenDetail: (AggregatedSearchResult) -> Unit = {},
) {
    SearchTab(focusRequester = focusRequester, scrollState = scrollState, onOpenDetail = onOpenDetail, initialQuery = "短剧", onInitialQueryConsumed = {})
}