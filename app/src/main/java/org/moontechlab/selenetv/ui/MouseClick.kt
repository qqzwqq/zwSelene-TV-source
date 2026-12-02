package org.moontechlab.selenetv.ui

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

/**
 * 补齐 TV Surface 对普通鼠标点击的响应，同时保留组件原有的 D-pad 焦点与按键行为。
 */
fun Modifier.mouseClickable(onClick: () -> Unit): Modifier =
    pointerInput(onClick) {
        detectTapGestures(onTap = { onClick() })
    }
