package org.moontechlab.selenetv.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import kotlinx.coroutines.delay
import org.moontechlab.selenetv.util.getImageUrlCandidatesSync

/**
 * 封面缺失 / 加载失败时的兜底:自适应填满父级,衬在卡片现有深色背景上居中显示一个手绘
 * 「图片」图标(圆角框 + 太阳 + 山)+ 「暂无封面」文字。自身不画背景,沿用调用方卡片底色。
 */
@Composable
fun NoCoverPlaceholder(modifier: Modifier = Modifier) {
    val tint = Color.White.copy(alpha = 0.32f)
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(modifier = Modifier.size(34.dp)) {
            val w = size.width
            val h = size.height
            val sw = w * 0.06f
            drawRoundRect(
                color = tint,
                topLeft = Offset(sw, sw),
                size = Size(w - 2 * sw, h - 2 * sw),
                cornerRadius = CornerRadius(w * 0.12f),
                style = Stroke(width = sw),
            )
            drawCircle(color = tint, radius = w * 0.10f, center = Offset(w * 0.34f, h * 0.36f))
            val mountain = Path().apply {
                moveTo(w * 0.20f, h * 0.74f)
                lineTo(w * 0.46f, h * 0.50f)
                lineTo(w * 0.62f, h * 0.66f)
                lineTo(w * 0.80f, h * 0.46f)
                lineTo(w * 0.80f, h * 0.74f)
                close()
            }
            drawPath(mountain, color = tint)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = "暂无封面", color = tint, fontSize = 12.sp, fontWeight = FontWeight.W500)
    }
}

/**
 * 卡片封面图：豆瓣图片按用户设置的首选地址加载；失败或超时后自动切换腾讯、阿里云及官方 CDN。
 * 每个地址单独计时，避免某条线路连接挂起时整张卡片一直空白。
 */
@Composable
fun CoverImage(
    rawUrl: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    timeoutMs: Long = 4000,
) {
    val candidates = remember(rawUrl) { getImageUrlCandidatesSync(rawUrl) }
    if (candidates.isEmpty()) {
        NoCoverPlaceholder(modifier)
        return
    }

    var candidateIndex by remember(candidates) { mutableIntStateOf(0) }
    var state by remember(candidateIndex) {
        mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty)
    }
    var timedOut by remember(candidateIndex) { mutableStateOf(false) }
    val isLastCandidate = candidateIndex >= candidates.lastIndex

    LaunchedEffect(candidateIndex) {
        delay(timeoutMs)
        if (state !is AsyncImagePainter.State.Success && candidateIndex < candidates.lastIndex) {
            candidateIndex++
        } else if (state !is AsyncImagePainter.State.Success) {
            timedOut = true
        }
    }

    Box(modifier) {
        AsyncImage(
            model = candidates[candidateIndex],
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            onState = { newState ->
                state = newState
                if (newState is AsyncImagePainter.State.Success) timedOut = false
                if (newState is AsyncImagePainter.State.Error && candidateIndex < candidates.lastIndex) {
                    candidateIndex++
                }
            },
        )
        if (isLastCandidate && (state is AsyncImagePainter.State.Error || timedOut)) {
            NoCoverPlaceholder(Modifier.fillMaxSize())
        }
    }
}
