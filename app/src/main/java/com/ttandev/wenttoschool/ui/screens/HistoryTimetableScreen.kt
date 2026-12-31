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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ttandev.wenttoschool.academic.AcademicStore
import com.ttandev.wenttoschool.academic.AcademicUiState
import com.ttandev.wenttoschool.academic.ClassSlot
import com.ttandev.wenttoschool.academic.HistoryTimetable
import com.ttandev.wenttoschool.academic.JwxtDropOption
import com.ttandev.wenttoschool.academic.PeriodSchedule
import com.ttandev.wenttoschool.ui.theme.GlassOptionOverlay
import com.ttandev.wenttoschool.ui.theme.IosGlassTopBar
import com.ttandev.wenttoschool.ui.theme.LiquidGlassPill
import com.ttandev.wenttoschool.ui.theme.LocalWtsColors
import com.ttandev.wenttoschool.ui.theme.Text
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiHorizontalDivider
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.Text as MochiText
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

@Composable
fun HistoryTimetableScreen(
    store: AcademicStore,
    state: AcademicUiState,
    onOpenLogin: () -> Unit,
    onBack: () -> Unit,
    bottomBarPadding: PaddingValues
) {
    val colors = LocalWtsColors.current
    val scope = rememberCoroutineScope()
    val localBackdrop = rememberMochiBackdrop()

    var terms by remember { mutableStateOf<List<JwxtDropOption>>(emptyList()) }
    var selectedTerm by remember { mutableStateOf<JwxtDropOption?>(null) }
    var timetable by remember { mutableStateOf<HistoryTimetable?>(null) }
    var loadingTerms by remember { mutableStateOf(state.isLoggedIn) }
    var loadingTimetable by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var reloadToken by remember { mutableIntStateOf(0) }
    var weekMenuExpanded by remember { mutableStateOf(false) }
    var termMenuExpanded by remember { mutableStateOf(false) }
    var termAnchor by remember { mutableStateOf<Rect?>(null) }
    var rootBounds by remember { mutableStateOf(Rect.Zero) }
    var inspectedSlot by remember { mutableStateOf<ClassSlot?>(null) }

    LaunchedEffect(state.isLoggedIn, state.savedUsername, reloadToken) {
        if (!state.isLoggedIn) {
            terms = emptyList()
            selectedTerm = null
            timetable = null
            errorMessage = null
            loadingTerms = false
            loadingTimetable = false
            return@LaunchedEffect
        }
        loadingTerms = true
        loadingTimetable = false
        errorMessage = null
        selectedTerm = null
        timetable = null
        val result = store.fetchHistoryTimetableTerms()
        result.onSuccess { all ->
            val currentCode = "${state.timetable?.xn.orEmpty()}${state.timetable?.xq.orEmpty()}"
            val currentTerm = state.timetable?.term.orEmpty()
            val historyTerms = all
                .filter { option ->
                    val isCurrent = (currentCode.isNotEmpty() && option.code == currentCode) ||
                        (currentTerm.isNotEmpty() && option.name == currentTerm)
                    !isCurrent
                }
                .sortedByDescending { it.code }
            terms = historyTerms
            loadingTerms = false
            if (historyTerms.isEmpty()) {
                errorMessage = "暂无历史学期课表"
            } else {
                selectedTerm = historyTerms.first()
            }
        }.onFailure { error ->
            loadingTerms = false
            terms = emptyList()
            errorMessage = error.message ?: "获取历史学期失败"
        }
    }

    LaunchedEffect(selectedTerm) {
        val term = selectedTerm ?: return@LaunchedEffect
        loadingTimetable = true
        errorMessage = null
        timetable = null
        val requestedCode = term.code
        val result = store.fetchHistoryTimetable(term.code, term.name)
        if (selectedTerm?.code != requestedCode) return@LaunchedEffect
        result.onSuccess { data ->
            timetable = data
            loadingTimetable = false
            weekMenuExpanded = false
        }.onFailure { error ->
            errorMessage = error.message ?: "获取历史课表失败"
            timetable = null
            loadingTimetable = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
            .onGloballyPositioned { rootBounds = it.boundsInRoot() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .mochiBackdropSource(localBackdrop)
        ) {
            IosGlassTopBar(title = "历史课表", onBack = onBack)

            when {
                !state.isLoggedIn -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = colors.accentBlue,
                                modifier = Modifier.size(52.dp)
                            )
                            Text("尚未登录教务账号", color = colors.primaryText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            Text("登录后可查询以往学期课表", color = colors.secondaryText, fontSize = 14.sp, textAlign = TextAlign.Center)
                            MochiButton(onClick = onOpenLogin) {
                                MochiText("登录教务账号")
                            }
                        }
                    }
                }
                timetable == null && (loadingTerms || (state.isLoggedIn && errorMessage == null)) -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            MochiActivityIndicator(size = 26.dp, color = colors.accentBlue)
                            Text(
                                text = if (loadingTerms || terms.isEmpty()) "正在查询历史学期…" else "正在加载历史课表…",
                                color = colors.secondaryText,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
                timetable == null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = colors.secondaryText,
                                modifier = Modifier.size(46.dp)
                            )
                            Text(
                                text = if (errorMessage == "暂无历史学期课表") "暂无历史学期课表" else "查询失败",
                                color = colors.primaryText,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = errorMessage ?: "教务系统暂无可查询的历史学期课表",
                                color = colors.secondaryText,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )
                            MochiButton(onClick = { reloadToken++ }) {
                                MochiText("重试")
                            }
                        }
                    }
                }
                else -> {
                    val history = timetable!!
                    val pagerState = key(history.termCode) {
                        rememberPagerState(
                            initialPage = 0,
                            pageCount = { history.totalWeeks.coerceAtLeast(1) }
                        )
                    }
                    val selectedWeek = (pagerState.currentPage + 1).coerceIn(1, history.totalWeeks)
                    val palette = remember(history) { IosCoursePalette(history.slots) }
                    val dayLabels = listOf("一", "二", "三", "四", "五", "六", "日")
                    val maxPeriod = history.maxPeriod
                    val rowHeight = 54.dp

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidGlassPill(
                            onClick = { termMenuExpanded = !termMenuExpanded },
                            shape = CircleShape
                        ) {
                            Row(
                                modifier = Modifier
                                    .onGloballyPositioned { termAnchor = it.boundsInRoot() }
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedTerm?.name ?: "选择学期",
                                    color = colors.primaryText,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 200.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "切换学期",
                                    tint = colors.primaryText,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        LiquidGlassPill(
                            onClick = { weekMenuExpanded = !weekMenuExpanded },
                            shape = CircleShape
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "第 $selectedWeek 周",
                                    color = colors.primaryText,
                                    fontSize = 14.sp,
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

                    Box(modifier = Modifier.fillMaxSize()) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            val week = page + 1
                            val weekSlots = remember(history, week) { history.slotsInWeek(week) }
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 42.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    for (d in 0 until 7) {
                                        Text(
                                            text = dayLabels[d],
                                            color = colors.secondaryText,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                MochiHorizontalDivider(
                                    color = colors.separator.copy(alpha = 0.45f),
                                    thickness = 0.5.dp
                                )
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
                                            val daySlots = weekSlots.filter { it.day == day }
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(rowHeight * maxPeriod)
                                                    .padding(horizontal = 1.5.dp)
                                            ) {
                                                for (course in daySlots) {
                                                    val topOffset = rowHeight * (course.startPeriod - 1)
                                                    val cardHeight = rowHeight * course.length - 3.dp
                                                    val bgColor = palette.colorFor(course.name, colors.isDark)
                                                    val displayName = course.name
                                                    val displayRoom = course.room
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
                                                                color = Color.White,
                                                                fontSize = nameFontSize,
                                                                fontWeight = FontWeight.SemiBold,
                                                                lineHeight = nameLineHeight,
                                                                maxLines = if (course.length == 1) 2 else 7,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            if (displayRoom.isNotEmpty()) {
                                                                Text(
                                                                    text = displayRoom,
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
                        androidx.compose.animation.AnimatedVisibility(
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
                                .padding(top = 8.dp, end = 14.dp)
                        ) {
                            MochiSurface(
                                shape = MochiRoundedRectangle(22.dp),
                                color = if (colors.isDark) Color(0xF71E1E22) else Color(0xFCFFFFFF),
                                modifier = Modifier.width(276.dp)
                            ) {
                                val rows = (1..history.totalWeeks).chunked(5)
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
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(40.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(
                                                            if (isSelected) colors.accentBlue
                                                            else if (colors.isDark) Color(0x24FFFFFF)
                                                            else Color(0x12000000)
                                                        )
                                                        .clickable {
                                                            weekMenuExpanded = false
                                                            scope.launch { pagerState.animateScrollToPage(w - 1) }
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = "$w",
                                                        color = if (isSelected) Color.White else colors.primaryText,
                                                        fontSize = 15.sp,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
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
            }
        }

        GlassOptionOverlay(
            expanded = termMenuExpanded && terms.isNotEmpty(),
            anchorInRoot = termAnchor,
            rootBounds = rootBounds,
            backdrop = localBackdrop,
            options = terms.map { it.name },
            selectedIndex = terms.indexOfFirst { it.code == selectedTerm?.code },
            onSelect = { index ->
                termMenuExpanded = false
                selectedTerm = terms.getOrNull(index)
            },
            onDismiss = { termMenuExpanded = false }
        )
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
