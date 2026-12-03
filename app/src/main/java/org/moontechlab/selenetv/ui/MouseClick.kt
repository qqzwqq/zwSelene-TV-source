package org.moontechlab.selenetv.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.consume
import androidx.compose.ui.input.pointer.pointerInput

/**
 * 补齐 TV Surface 对普通鼠标点击的响应，同时保留组件原有的 D-pad 焦点与按键行为。
 */
fun Modifier.mouseClickable(onClick: () -> Unit): Modifier =
    pointerInput(onClick) {
        detectTapGestures(onTap = { onClick() })
    }

/**
 * 控制条淡出后仍留在组合树中，alpha=0 并不会自动关闭命中测试。
 * 隐藏期间由外层在 Initial pass 截获点击，避免透明按钮/胶囊吞掉点击；
 * 只处理指针事件，不注册 focusable 或 KeyEvent，不改变遥控器焦点链。
 */
fun Modifier.tvHiddenControlsShield(controlsVisible: Boolean, onTap: () -> Unit): Modifier =
    if (!controlsVisible) {
        pointerInput(controlsVisible, onTap) {
            awaitEachGesture {
                val down = awaitFirstDown(
                    requireUnconsumed = false,
                    pass = PointerEventPass.Initial,
                )
                down.consume()
                val up = waitForUpOrCancellation(pass = PointerEventPass.Initial)
                if (up != null) {
                    up.consume()
                    onTap()
                }
            }
        }
    } else {
        this
    }
