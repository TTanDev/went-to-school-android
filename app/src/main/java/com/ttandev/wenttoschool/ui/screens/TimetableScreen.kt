package com.ttandev.wenttoschool.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.ttandev.wenttoschool.academic.AcademicUiState
import com.ttandev.wenttoschool.academic.ClassSlot
import com.ttandev.wenttoschool.academic.PeriodSchedule
import com.ttandev.wenttoschool.ui.theme.LiquidGlassBox
import com.ttandev.wenttoschool.ui.theme.LiquidGlassPill
import com.ttandev.wenttoschool.ui.theme.LocalWtsColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * 与 iOS TimetableView.swift 完全一致的课程配色算法：
 * - 按全学期去重并排序后的课名分配序号
 * - 12 色相步进 × 互质步长 5 + 奇偶明暗双档，保证不同课程既不撞色，相邻色相也明暗错开
 */
private class IosCoursePalette(slots: List<ClassSlot>) {
    private val indexByName: Map<String, Int> = slots
        .map { it.name }
        .distinct()
        .sorted()
        .withIndex()
        .associate { (idx, name) -> name to idx }

    fun colorFor(name: String, isDark: Boolean): Color {
        val index = indexByName[name] ?: 0
        val slot = (index * 5) % 12
        val round = index / 12
        val hueDeg = ((slot / 12.0 + 0.02) * 360.0).toFloat() % 360f
        val isLightTone = index % 2 == 0
        val baseBrightness = if (isDark) {
            if (isLightTone) 0.72f else 0.46f
        } else {
            if (isLightTone) 0.92f else 0.62f
        }
        val brightness = (baseBrightness - round * 0.06f).coerceAtLeast(0.28f)
        val saturation = if (isLightTone) 0.52f else 0.86f
        return Color.hsv(hue = hueDeg, saturation = saturation, value = brightness)
    }
}

@Composable
fun TimetableScreen(
    state: AcademicUiState,
    backdrop: Backdrop?,
    onRefresh: () -> Unit,
    onOpenLogin: () -> Unit,
    bottomBarPadding: PaddingValues
) {
    val colors = LocalWtsColors.current
    val timetable = state.timetable
    val today = LocalDate.now()
    val currentWeek = remember(timetable) {
        timetable?.weekOf(today)?.coerceIn(1, timetable.totalWeeks) ?: 1
    }
    val totalWeeks = timetable?.totalWeeks ?: 16
    val pagerState = rememberPagerState(
        initialPage = (currentWeek - 1).coerceIn(0, (totalWeeks - 1).coerceAtLeast(0)),
        pageCount = { totalWeeks }
    )
    val scope = rememberCoroutineScope()
    val selectedWeek = pagerState.currentPage + 1
    var weekMenuExpanded by remember { mutableStateOf(false) }
    var inspectedSlot by remember { mutableStateOf<ClassSlot?>(null) }

    val pageBg = if (colors.isDark) Color(0xFF000000) else Color(0xFFFFFFFF)
    // 独立的兄弟级 localBackdrop，仅挂载在底层内容 Column 上，绝不与外层 backdrop 形成自引用递归
    val localBackdrop = rememberLayerBackdrop()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(localBackdrop)
        ) {
            // 顶部同行布局：左侧大标题「课表」，右侧悬浮液态玻璃周次切换胶囊（「第 14 周 ⌄」）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "课表",
                    color = colors.primaryText,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (timetable != null) {
                    LiquidGlassPill(
                        onClick = { weekMenuExpanded = !weekMenuExpanded },
                        shape = CircleShape
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "第 $selectedWeek 周",
                                color = colors.primaryText,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.UnfoldMore,
                                contentDescription = "切换周次",
                                tint = colors.primaryText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (timetable == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(56.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("尚未导入教务课表", color = colors.primaryText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Text("登录广西制造工程职业技术学院教务系统后即可同步整学期课表、成绩与考试安排。", color = colors.secondaryText, fontSize = 14.sp)
                        Spacer(Modifier.height(20.dp))
                        Button(onClick = onOpenLogin, shape = CircleShape) {
                            Text("登录教务系统")
                        }
                    }
                }
            } else {

        val dayLabels = listOf("一", "二", "三", "四", "五", "六", "日")
        val dateFmt = DateTimeFormatter.ofPattern("MM-dd")
        val maxPeriod = timetable.maxPeriod
        val rowHeight = 54.dp
        val palette = remember(timetable) { IosCoursePalette(timetable.slots) }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val week = page + 1
            val monday = timetable.monday(week)
            val weekSlots = remember(timetable, week) { timetable.slotsInWeek(week) }

            Column(modifier = Modifier.fillMaxSize()) {
                // 星期与日期表头
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 42.dp, end = 4.dp, top = 8.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (d in 0 until 7) {
                        val dayDate = monday.plusDays(d.toLong())
                        val isToday = dayDate == today
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = dayLabels[d],
                                color = if (isToday) colors.accentBlue else colors.secondaryText,
                                fontSize = 13.sp,
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (isToday) "今天" else dayDate.format(dateFmt),
                                color = if (isToday) colors.accentBlue else colors.secondaryText,
                                fontSize = 11.sp,
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }

                HorizontalDivider(color = colors.separator.copy(alpha = 0.45f), thickness = 0.5.dp)

                // 课表网格（内容延伸至悬浮液态玻璃底栏下方，消除底部白块）
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(end = 4.dp, bottom = bottomBarPadding.calculateBottomPadding() + 12.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(start = 42.dp)) {
                        for (p in 1..maxPeriod) {
                            Box(modifier = Modifier.fillMaxWidth().height(rowHeight)) {
                                HorizontalDivider(
                                    color = colors.separator.copy(alpha = 0.35f),
                                    thickness = 0.5.dp,
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                )
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.width(42.dp)) {
                            for (p in 1..maxPeriod) {
                                val slot = PeriodSchedule.slot(p)
                                Box(
                                    modifier = Modifier
                                        .height(rowHeight)
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    if (slot != null) {
                                        Text(
                                            text = slot.startLabel,
                                            color = colors.secondaryText.copy(alpha = 0.78f),
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                        }

                        for (day in 1..7) {
                            val dayDate = monday.plusDays((day - 1).toLong())
                            val isTodayCol = dayDate == today
                            val daySlots = weekSlots.filter { it.day == day }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(rowHeight * maxPeriod)
                                    .background(
                                        if (isTodayCol) colors.accentBlue.copy(alpha = if (colors.isDark) 0.08f else 0.04f)
                                        else Color.Transparent
                                    )
                                    .padding(horizontal = 1.5.dp)
                            ) {
                                for (course in daySlots) {
                                    val topOffset = rowHeight * (course.startPeriod - 1)
                                    val cardHeight = rowHeight * course.length - 3.dp
                                    val bgColor = palette.colorFor(course.name, colors.isDark)
                                    // 对齐 iOS CourseBlock：紧凑行高 + 按字数缩放，完整展示长课名与完整教室号
                                    val nameFontSize = when {
                                        course.length == 1 -> if (course.name.length > 8) 8.sp else 9.sp
                                        course.name.length > 14 -> 8.5.sp
                                        course.name.length > 10 -> 9.5.sp
                                        else -> 10.5.sp
                                    }
                                    val nameLineHeight = when {
                                        course.length == 1 -> 9.5.sp
                                        course.name.length > 14 -> 10.sp
                                        course.name.length > 10 -> 11.sp
                                        else -> 12.sp
                                    }
                                    Box(
                                        modifier = Modifier
                                            .padding(top = topOffset + 1.5.dp)
                                            .fillMaxWidth()
                                            .height(cardHeight)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(bgColor)
                                            .clickable { inspectedSlot = course }
                                            .padding(horizontal = 3.dp, vertical = 2.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(1.5.dp)) {
                                            Text(
                                                text = course.name,
                                                color = Color.White,
                                                fontSize = nameFontSize,
                                                fontWeight = FontWeight.SemiBold,
                                                lineHeight = nameLineHeight,
                                                maxLines = if (course.length == 1) 2 else 7,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (course.room.isNotEmpty()) {
                                                Text(
                                                    text = course.room,
                                                    color = Color.White.copy(alpha = 0.92f),
                                                    fontSize = 7.5.sp,
                                                    lineHeight = 9.sp,
                                                    maxLines = 3,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (course.length >= 3 && course.teacher.isNotEmpty()) {
                                                Text(
                                                    text = course.teacher,
                                                    color = Color.White.copy(alpha = 0.85f),
                                                    fontSize = 7.5.sp,
                                                    lineHeight = 9.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }
        }

        // 自定义 iOS 26 液态玻璃 5 列周次网格浮窗（1:1 复刻 IMG_3710）
        if (timetable != null) {
            if (weekMenuExpanded) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { weekMenuExpanded = false }
                )
            }
            AnimatedVisibility(
                visible = weekMenuExpanded,
                enter = scaleIn(
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
                    initialScale = 0.88f,
                    transformOrigin = TransformOrigin(0.92f, 0f)
                ) + fadeIn(tween(150)),
                exit = scaleOut(
                    animationSpec = tween(140),
                    targetScale = 0.90f,
                    transformOrigin = TransformOrigin(0.92f, 0f)
                ) + fadeOut(tween(120)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 64.dp, end = 14.dp)
            ) {
                // 实色高对比底，避免透出底层多彩课程格子影响选择效率
                androidx.compose.material3.Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = if (colors.isDark) Color(0xF71E1E22) else Color(0xFCFFFFFF),
                    shadowElevation = 14.dp,
                    border = androidx.compose.foundation.BorderStroke(
                        0.8.dp,
                        if (colors.isDark) Color(0x33FFFFFF) else Color(0x1A000000)
                    ),
                    modifier = Modifier.width(276.dp)
                ) {
                    val rows = (1..timetable.totalWeeks).chunked(5)
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rows.forEach { rowWeeks ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowWeeks.forEach { w ->
                                    val isSelected = w == selectedWeek
                                    val isCurrent = w == currentWeek
                                    val tileBg = when {
                                        isSelected -> colors.accentBlue
                                        isCurrent -> colors.accentBlue.copy(alpha = 0.14f)
                                        colors.isDark -> Color(0x24FFFFFF)
                                        else -> Color(0x12000000)
                                    }
                                    val tileText = when {
                                        isSelected -> Color.White
                                        isCurrent -> colors.accentBlue
                                        else -> colors.primaryText
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(tileBg)
                                            .then(
                                                if (isCurrent && !isSelected) Modifier.border(
                                                    1.dp,
                                                    colors.accentBlue.copy(alpha = 0.55f),
                                                    RoundedCornerShape(10.dp)
                                                ) else Modifier
                                            )
                                            .clickable {
                                                weekMenuExpanded = false
                                                scope.launch { pagerState.animateScrollToPage(w - 1) }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$w",
                                            color = tileText,
                                            fontSize = 15.sp,
                                            fontWeight = if (isSelected || isCurrent) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                                repeat(5 - rowWeeks.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    inspectedSlot?.let { slot ->
        AlertDialog(
            onDismissRequest = { inspectedSlot = null },
            title = { Text(slot.name, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("时间：第 ${slot.startPeriod}-${slot.endPeriod} 节（${PeriodSchedule.range(slot.startPeriod, slot.endPeriod)}）")
                    if (slot.room.isNotEmpty()) Text("教室：${slot.room}")
                    if (slot.teacher.isNotEmpty()) Text("教师：${slot.teacher}")
                    Text("周次：第 ${slot.weeksLabel} 周")
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectedSlot = null }) { Text("关闭") }
            }
        )
    }
}
