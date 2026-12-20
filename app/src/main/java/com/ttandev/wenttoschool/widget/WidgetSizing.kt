package com.ttandev.wenttoschool.widget

import android.content.res.Resources
import android.util.TypedValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * 把期望的逻辑字号（dp 基准）换算成不受系统字体缩放撑爆的 sp。
 * Android 14+ 的 FontScaleConverter 走了非线性曲线，直接除以 fontScale 会算偏，
 * 干脆拿实时 DisplayMetrics 二分反推，就算系统字体拉满也能把小组件稳稳钉在目标 dp。
 */
@Composable
internal fun fixedSp(dpSize: Float): TextUnit {
    val sysMetrics = Resources.getSystem().displayMetrics
    val targetPx = dpSize * sysMetrics.density
    var lo = dpSize * 0.25f
    var hi = dpSize * 1.5f
    repeat(12) {
        val mid = (lo + hi) * 0.5f
        val renderedPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, mid, sysMetrics)
        if (renderedPx > targetPx) hi = mid else lo = mid
    }
    return ((lo + hi) * 0.5f).sp
}

/**
 * 按文本的视觉宽度单位（粗体 ASCII 约 0.68，汉字约 1.12）估算在 availWidthDp 内不截断的最大字号。
 */
internal fun fitTextSizeDp(
    text: String,
    availWidthDp: Float,
    minDp: Float,
    maxDp: Float
): Float {
    val units = text.sumOf { ch -> if (ch.code < 128) 0.68 else 1.12 }
        .toFloat()
        .coerceAtLeast(3.2f)
    return (availWidthDp / units).coerceIn(minDp, maxDp)
}
