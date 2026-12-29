package com.ttandev.wenttoschool.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import com.ttandev.wenttoschool.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ttandev.wenttoschool.shower.BillDTO
import com.ttandev.wenttoschool.shower.ChargeEstimator
import com.ttandev.wenttoschool.shower.DailySpendPoint
import com.ttandev.wenttoschool.shower.ShowerStore
import com.ttandev.wenttoschool.shower.ShowerUiState
import com.ttandev.wenttoschool.shower.SpendingAnalytics
import com.ttandev.wenttoschool.shower.TrendRange
import com.ttandev.wenttoschool.ui.theme.InsetGroupedSection
import ui.feice.mochi.basic.MochiActivityIndicator
import com.ttandev.wenttoschool.ui.theme.IosGlassTopBar
import com.ttandev.wenttoschool.ui.theme.LiquidGlassPill
import com.ttandev.wenttoschool.ui.theme.LocalWtsColors
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter

/**
 * 内嵌在生活页「洗刷刷」卡片展开区里的消费趋势面板。
 */
@Composable
fun SpendingTrendInlineContent(bills: List<BillDTO>) {
    val colors = LocalWtsColors.current
    var range by remember { mutableStateOf(TrendRange.LAST_7_DAYS) }
    var isBar by remember { mutableStateOf(false) }
    var selectedIndex by remember { mutableStateOf<Int?>(null) }

    val summary = remember(bills, range) {
        SpendingAnalytics.summarize(bills, range)
    }
    val estimatedRate = remember(bills) {
        ChargeEstimator.estimate(bills)
    }
    val dateFmt = remember { DateTimeFormatter.ofPattern("M/d") }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            TrendMetric("总消费", "¥%.2f".format(summary.total), Modifier.weight(1f))
            TrendMetric("消费次数", "${summary.count} 次", Modifier.weight(1f))
            TrendMetric("单次平均", "¥%.2f".format(summary.average), Modifier.weight(1f))
            TrendMetric(
                "预估扣费",
                estimatedRate?.let { "¥%.2f/min".format(it.perMinute) } ?: "—",
                Modifier.weight(1.1f),
                valueColor = colors.accentBlue
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val detailText = selectedIndex?.let { idx ->
                summary.points.getOrNull(idx)?.let { p ->
                    "${p.date.format(dateFmt)}  ¥%.2f · ${p.count}次".format(p.amount)
                }
            } ?: "每日明细"
            Text(
                text = detailText,
                color = if (selectedIndex == null) colors.secondaryText else colors.primaryText,
                fontSize = 12.sp,
                fontWeight = if (selectedIndex == null) FontWeight.Normal else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1.1f)
            )
            TrendSegmented(
                options = listOf("7天", "本月"),
                selectedIndex = if (range == TrendRange.LAST_7_DAYS) 0 else 1,
                onSelect = { idx ->
                    range = if (idx == 0) TrendRange.LAST_7_DAYS else TrendRange.THIS_MONTH
                    selectedIndex = null
                },
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            TrendSegmented(
                options = listOf("柱形", "折线"),
                selectedIndex = if (isBar) 0 else 1,
                onSelect = { idx -> isBar = (idx == 0) },
                modifier = Modifier.weight(1f)
            )
        }

        TrendCanvasChart(
            points = summary.points,
            isBar = isBar,
            selectedIndex = selectedIndex,
            accent = colors.accentBlue,
            cardBg = colors.cardBackground,
            onSelect = { selectedIndex = it }
        )

        val axisIds = remember(summary.points.size) {
            SpendingAnalytics.axisIndices(summary.points.size)
        }
        if (axisIds.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                axisIds.forEach { idx ->
                    Text(
                        text = summary.points[idx].date.format(dateFmt),
                        color = colors.secondaryText,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}

@Composable
fun SpendingTrendScreen(
    store: ShowerStore,
    state: ShowerUiState,
    onBack: () -> Unit,
    onShowToast: (String) -> Unit = {}
) {
    val colors = LocalWtsColors.current
    val scope = rememberCoroutineScope()
    var range by remember { mutableStateOf(TrendRange.LAST_7_DAYS) }
    var isBar by remember { mutableStateOf(false) }
    var selectedIndex by remember { mutableStateOf<Int?>(null) }
    var refreshToastPending by remember { mutableStateOf(false) }

    LaunchedEffect(state.isRefreshing) {
        if (!state.isRefreshing && refreshToastPending) {
            refreshToastPending = false
            onShowToast("消费趋势已刷新")
        }
    }

    val summary = remember(state.bills, range) {
        SpendingAnalytics.summarize(state.bills, range)
    }
    val estimatedRate = remember(state.bills) {
        ChargeEstimator.estimate(state.bills)
    }
    val dateFmt = remember { DateTimeFormatter.ofPattern("M/d") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        IosGlassTopBar(
            title = "消费趋势",
            onBack = onBack,
            trailing = {
                LiquidGlassPill(
                    onClick = {
                        refreshToastPending = true
                        scope.launch { store.refreshAll() }
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    if (state.isRefreshing) {
                        MochiActivityIndicator(size = 16.dp, color = colors.accentBlue)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = colors.accentBlue, modifier = Modifier.size(20.dp))
                    }
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            InsetGroupedSection {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 四项核心指标
                    Row(modifier = Modifier.fillMaxWidth()) {
                        TrendMetric("总消费", "¥%.2f".format(summary.total), Modifier.weight(1f))
                        TrendMetric("消费次数", "${summary.count} 次", Modifier.weight(1f))
                        TrendMetric("单次平均", "¥%.2f".format(summary.average), Modifier.weight(1f))
                        TrendMetric(
                            "预估扣费",
                            estimatedRate?.let { "¥%.2f/min".format(it.perMinute) } ?: "—",
                            Modifier.weight(1.1f),
                            valueColor = colors.accentBlue
                        )
                    }

                    // 选中点明细 + 时间范围/图表类型切换
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val detailText = selectedIndex?.let { idx ->
                            summary.points.getOrNull(idx)?.let { p ->
                                "${p.date.format(dateFmt)}  ¥%.2f · ${p.count}次".format(p.amount)
                            }
                        } ?: "每日明细"
                        Text(
                            text = detailText,
                            color = if (selectedIndex == null) colors.secondaryText else colors.primaryText,
                            fontSize = 12.sp,
                            fontWeight = if (selectedIndex == null) FontWeight.Normal else FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1.1f)
                        )
                        TrendSegmented(
                            options = listOf("7天", "本月"),
                            selectedIndex = if (range == TrendRange.LAST_7_DAYS) 0 else 1,
                            onSelect = { idx ->
                                range = if (idx == 0) TrendRange.LAST_7_DAYS else TrendRange.THIS_MONTH
                                selectedIndex = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(6.dp))
                        TrendSegmented(
                            options = listOf("柱形", "折线"),
                            selectedIndex = if (isBar) 0 else 1,
                            onSelect = { idx -> isBar = (idx == 0) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // 手绘 Canvas 折线 / 柱状图（支持点击选点）
                    TrendCanvasChart(
                        points = summary.points,
                        isBar = isBar,
                        selectedIndex = selectedIndex,
                        accent = colors.accentBlue,
                        cardBg = colors.cardBackground,
                        onSelect = { selectedIndex = it }
                    )

                    // 横轴日期标签
                    val axisIds = remember(summary.points.size) {
                        SpendingAnalytics.axisIndices(summary.points.size)
                    }
                    if (axisIds.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            axisIds.forEach { idx ->
                                Text(
                                    text = summary.points[idx].date.format(dateFmt),
                                    color = colors.secondaryText,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(100.dp))
        }
    }
}

@Composable
private fun TrendMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = LocalWtsColors.current.primaryText
) {
    val colors = LocalWtsColors.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, color = colors.secondaryText, fontSize = 11.sp, maxLines = 1)
        Text(value, color = valueColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TrendSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalWtsColors.current
    Row(modifier = modifier.height(30.dp)) {
        options.forEachIndexed { idx, label ->
            val active = idx == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) colors.accentBlue.copy(alpha = 0.14f) else Color.Transparent)
                    .clickable { onSelect(idx) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (active) colors.accentBlue else colors.secondaryText,
                    fontSize = 11.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
private fun TrendCanvasChart(
    points: List<DailySpendPoint>,
    isBar: Boolean,
    selectedIndex: Int?,
    accent: Color,
    cardBg: Color,
    onSelect: (Int) -> Unit
) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
            .pointerInput(points) {
                detectTapGestures { offset ->
                    if (points.isEmpty()) return@detectTapGestures
                    val idx = ((offset.x / size.width) * points.size)
                        .toInt()
                        .coerceIn(0, points.lastIndex)
                    onSelect(idx)
                }
            }
    ) {
        if (points.isEmpty()) return@Canvas
        val topInset = 12.dp.toPx()
        val bottomInset = 10.dp.toPx()
        val bottom = size.height - bottomInset
        val usable = (bottom - topInset).coerceAtLeast(1f)
        val maxAmount = (points.maxOfOrNull { it.amount } ?: 1.0).coerceAtLeast(1.0)
        val barWidth = (size.width / points.size.toFloat()) * 0.56f
        val inset = if (isBar) maxOf(barWidth / 2f, 6.dp.toPx()) else 6.dp.toPx()

        fun pointOffset(i: Int): Offset {
            val x = if (points.size <= 1) size.width / 2f
            else inset + (i.toFloat() / (points.size - 1).toFloat()) * (size.width - inset * 2f)
            val ratio = (points[i].amount / maxAmount).toFloat()
            val y = bottom - usable * ratio
            return Offset(x, y)
        }

        if (isBar) {
            points.indices.forEach { i ->
                val p = pointOffset(i)
                val selected = i == selectedIndex
                drawRoundRect(
                    color = accent.copy(alpha = if (selected) 1f else 0.72f),
                    topLeft = Offset(p.x - barWidth / 2f, p.y),
                    size = Size(barWidth, (bottom - p.y).coerceAtLeast(2f)),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
            }
        } else {
            val linePath = Path()
            val areaPath = Path()
            points.indices.forEach { i ->
                val p = pointOffset(i)
                if (i == 0) {
                    linePath.moveTo(p.x, p.y)
                    areaPath.moveTo(p.x, bottom)
                    areaPath.lineTo(p.x, p.y)
                } else {
                    linePath.lineTo(p.x, p.y)
                    areaPath.lineTo(p.x, p.y)
                }
            }
            val last = pointOffset(points.lastIndex)
            areaPath.lineTo(last.x, bottom)
            areaPath.close()

            drawPath(areaPath, color = accent.copy(alpha = 0.12f))
            drawPath(
                linePath,
                color = accent,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            points.indices.forEach { i ->
                val p = pointOffset(i)
                val selected = i == selectedIndex
                val r = if (selected) 5.dp.toPx() else 3.dp.toPx()
                drawCircle(color = accent, radius = r, center = p)
                if (selected) {
                    drawCircle(color = cardBg, radius = 2.dp.toPx(), center = p)
                }
            }
        }
    }
}
