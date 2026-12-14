package com.ttandev.wenttoschool.widget

import android.content.res.Resources
import android.util.TypedValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * 将期望的逻辑字号（dp 基准）换算为不受系统字体缩放（含 Android 14+ 非线性 FontScaleConverter）
 * 撑爆的 sp：直接用系统实时 DisplayMetrics 反向二分求解，确保即使系统字体调到最大，
 * 渲染出的物理像素也严格等于目标 dp。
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
