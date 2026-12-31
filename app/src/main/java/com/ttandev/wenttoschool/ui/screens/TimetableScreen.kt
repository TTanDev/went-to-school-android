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
import androidx.compose.material3.Icon
import com.ttandev.wenttoschool.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import ui.feice.mochi.effect.glass.MochiBackdrop
import ui.feice.mochi.basic.MochiHorizontalDivider
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import com.ttandev.wenttoschool.academic.AcademicUiState
import com.ttandev.wenttoschool.academic.ClassSlot
import com.ttandev.wenttoschool.academic.PeriodSchedule
import com.ttandev.wenttoschool.academic.isLightForCourseText
import com.ttandev.wenttoschool.ui.theme.LiquidGlassBox
import com.ttandev.wenttoschool.ui.theme.LiquidGlassPill
import com.ttandev.wenttoschool.ui.theme.LocalWtsColors
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.Text as MochiText
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * 课程配色算法：
 * - 按全学期去重并排序后的课名分配序号
 * - 12 色相步进 × 互质步长 5 + 奇偶明暗双档，避免撞色并让相邻色相明暗错开
 */
class IosCoursePalette(slots: List<ClassSlot>) {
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
    backdrop: MochiBackdrop?,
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
    val totalWeeks = (timetable?.totalWeeks ?: 16).coerceAtLeast(1)
    // 首次登录或切换学期时重建 PagerState，让 initialPage 取新的当前周；
    // 同一学期内保留用户手动选择的周次，切 Tab 回来也能恢复
    val pagerState = key(timetable?.term, timetable?.firstMondayEpochDay) {
        rememberPagerState(
            initialPage = (currentWeek - 1).coerceIn(0, (totalWeeks - 1).coerceAtLeast(0)),
            pageCount = { totalWeeks }
        )
    }
    val scope = rememberCoroutineScope()
    val selectedWeek = (pagerState.currentPage + 1).coerceIn(1, totalWeeks)
    var autoWeekKey by rememberSaveable { mutableStateOf("") }

    // 首次登录或换学期时自动跳到当前周；同一学期内普通刷新、切 Tab 不覆盖手动选择
    LaunchedEffect(timetable?.term, timetable?.firstMondayEpochDay) {
        if (timetable == null) {
            autoWeekKey = ""
            return@LaunchedEffect
        }
        val key = "${timetable.term}|${timetable.firstMondayEpochDay}"
        if (key != autoWeekKey) {
            autoWeekKey = key
            val target = (currentWeek - 1).coerceIn(0, (totalWeeks - 1).coerceAtLeast(0))
            if (pagerState.currentPage != target) {
                pagerState.scrollToPage(target)
            }
        }
    }

    // 同一学期课表刷新后总周数变少时，避免停留在不存在的周次
    LaunchedEffect(timetable?.term, timetable?.firstMondayEpochDay, totalWeeks) {
        if (timetable == null) return@LaunchedEffect
        val maxPage = (totalWeeks - 1).coerceAtLeast(0)
        if (pagerState.currentPage > maxPage) {
            pagerState.scrollToPage(maxPage)
        }
    }
    var weekMenuExpanded by remember { mutableStateOf(false) }
    var inspectedSlot by remember { mutableStateOf<ClassSlot?>(null) }

    val pageBg = if (colors.isDark) Color(0xFF000000) else Color(0xFFFFFFFF)
    // 独立的兄弟级 localBackdrop，仅挂载在底层内容 Column 上，绝不与外层 backdrop 形成自引用递归
    val localBackdrop = rememberMochiBackdrop()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .mochiBackdropSource(localBackdrop)
        ) {
            // 顶部同行布局：左侧大标题「课表」，右侧悬浮液态玻璃周次切换胶囊（「第 14 周 ⌄」）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MochiText(
                    text = "课表",
                    color = colors.primaryText,
                    style = MochiTheme.textStyles.largeTitle,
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
                        MochiButton(onClick = onOpenLogin) {
                            MochiText("登录教务系统")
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

                MochiHorizontalDivider(color = colors.separator.copy(alpha = 0.45f), thickness = 0.5.dp)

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
                                MochiHorizontalDivider(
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
                                    val custom = state.courseCustomizations[course.name]
                                    val customColor = custom?.colorArgb?.let { Color(it) }
                                    val bgColor = customColor ?: palette.colorFor(course.name, colors.isDark)
                                    val textColor = if (customColor != null && customColor.isLightForCourseText()) {
                                        Color(0xFF111111)
                                    } else {
                                        Color.White
                                    }
                                    val displayName = custom?.displayName?.takeIf { it.isNotBlank() } ?: course.name
                                    val displayRoom = custom?.roomAliasFor(course.room)?.takeIf { it.isNotBlank() } ?: course.room
                                    // 紧凑行高 + 按字数缩放，尽量完整展示长课名与教室号
                                    val nameFontSize = when {
                                        course.length == 1 -> if (displayName.length > 8) 8.sp else 9.sp
                                        displayName.length > 14 -> 8.5.sp
                                        displayName.length > 10 -> 9.5.sp
                                        else -> 10.5.sp
                                    }
                                    val nameLineHeight = when {
                                        course.length == 1 -> 9.5.sp
                                        displayName.length > 14 -> 10.sp
                                        displayName.length > 10 -> 11.sp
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
                                                text = displayName,
                                                color = textColor,
                                                fontSize = nameFontSize,
                                                fontWeight = FontWeight.SemiBold,
                                                lineHeight = nameLineHeight,
                                                maxLines = if (course.length == 1) 2 else 7,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (displayRoom.isNotEmpty()) {
                                                Text(
                                                    text = displayRoom,
                                                    color = textColor.copy(alpha = 0.92f),
                                                    fontSize = 7.5.sp,
                                                    lineHeight = 9.sp,
                                                    maxLines = 3,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (course.length >= 3 && course.teacher.isNotEmpty()) {
                                                Text(
                                                    text = course.teacher,
                                                    color = textColor.copy(alpha = 0.85f),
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

        // 5 列液态玻璃周次网格浮窗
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
                MochiSurface(
                    shape = MochiRoundedRectangle(22.dp),
                    color = if (colors.isDark) Color(0xF71E1E22) else Color(0xFCFFFFFF),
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
        MochiDialog(
            visible = true,
            onDismissRequest = { inspectedSlot = null },
            title = slot.name,
            actions = persistentListOf(
                MochiDialogAction("关闭", MochiDialogActionRole.Cancel)
            )
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MochiText(
                    text = "时间：第 ${slot.startPeriod}-${slot.endPeriod} 节（${PeriodSchedule.range(slot.startPeriod, slot.endPeriod)}）",
                    style = MochiTheme.textStyles.subhead,
                    color = MochiTheme.colorScheme.onSurfaceVariant
                )
                if (slot.room.isNotEmpty()) {
                    MochiText(
                        text = "教室：${slot.room}",
                        style = MochiTheme.textStyles.subhead,
                        color = MochiTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (slot.teacher.isNotEmpty()) {
                    MochiText(
                        text = "教师：${slot.teacher}",
                        style = MochiTheme.textStyles.subhead,
                        color = MochiTheme.colorScheme.onSurfaceVariant
                    )
                }
                MochiText(
                    text = "周次：第 ${slot.weeksLabel} 周",
                    style = MochiTheme.textStyles.subhead,
                    color = MochiTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
