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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Icon
import com.ttandev.wenttoschool.ui.theme.Text
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiHorizontalDivider
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.shape.MochiRoundedRectangle
import com.ttandev.wenttoschool.academic.AcademicUiState
import com.ttandev.wenttoschool.academic.ExamEntry
import com.ttandev.wenttoschool.academic.GradeCourse
import com.ttandev.wenttoschool.academic.GradeTerm
import com.ttandev.wenttoschool.ui.theme.GlassPillBadge
import com.ttandev.wenttoschool.ui.theme.InsetGroupedSection
import com.ttandev.wenttoschool.ui.theme.IosGlassTopBar
import com.ttandev.wenttoschool.ui.theme.LiquidGlassBox
import com.ttandev.wenttoschool.ui.theme.LiquidGlassPill
import com.ttandev.wenttoschool.ui.theme.LocalWtsColors

private enum class GradeCategoryFilter(val label: String) {
    ALL("全部"),
    PUBLIC("公共课"),
    MAJOR("专业课"),
    REQUIRED("必修"),
    ELECTIVE("选修")
}

private enum class GradeSortMode(val label: String) {
    DEFAULT("默认顺序"),
    SCORE_DESC("成绩从高到低"),
    SCORE_ASC("成绩从低到高"),
    CREDIT_DESC("学分从高到低")
}

@Composable
fun GradesScreen(
    state: AcademicUiState,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    onShowToast: (String) -> Unit = {}
) {
    val colors = LocalWtsColors.current
    val grades = state.grades
    var selectedTerm by remember { mutableStateOf("全部") }
    var selectedCategory by remember { mutableStateOf(GradeCategoryFilter.ALL) }
    var sortMode by remember { mutableStateOf(GradeSortMode.DEFAULT) }
    var onlyFailed by remember { mutableStateOf(false) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var termMenuExpanded by remember { mutableStateOf(false) }
    var selectedCourse by remember { mutableStateOf<GradeCourse?>(null) }
    var refreshToastPending by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (state.grades == null && state.isLoggedIn && !state.isRefreshingGrades) {
            onRefresh()
        }
    }

    LaunchedEffect(state.isRefreshingGrades) {
        if (!state.isRefreshingGrades && refreshToastPending) {
            refreshToastPending = false
            onShowToast("学业成绩已刷新")
        }
    }

    val termOptions = remember(grades) {
        if (grades == null) listOf("全部") else listOf("全部") + grades.terms.reversed().map { it.name }
    }

    val filteredTerms = remember(grades, selectedTerm, selectedCategory, sortMode, onlyFailed) {
        if (grades == null) return@remember emptyList<GradeTerm>()
        val base = if (selectedTerm == "全部") grades.terms.reversed() else grades.terms.filter { it.name == selectedTerm }
        base.mapNotNull { term ->
            val filtered = term.courses.filter { c ->
                if (onlyFailed && c.isPassing) return@filter false
                when (selectedCategory) {
                    GradeCategoryFilter.ALL -> true
                    GradeCategoryFilter.PUBLIC -> c.category.contains("公共")
                    GradeCategoryFilter.MAJOR -> c.category.contains("专业")
                    GradeCategoryFilter.REQUIRED -> c.category.contains("必修")
                    GradeCategoryFilter.ELECTIVE -> c.category.contains("选修") || c.category.contains("限选") || c.category.contains("任选")
                }
            }
            val sorted = when (sortMode) {
                GradeSortMode.DEFAULT -> filtered
                GradeSortMode.SCORE_DESC -> filtered.sortedByDescending { it.scoreValue ?: -1.0 }
                GradeSortMode.SCORE_ASC -> filtered.sortedBy { it.scoreValue ?: 999.0 }
                GradeSortMode.CREDIT_DESC -> filtered.sortedByDescending { it.credit }
            }
            if (sorted.isEmpty()) null else GradeTerm(name = term.name, courses = sorted, summary = term.summary)
        }
    }

    val hasActiveSortOrFail = onlyFailed || sortMode != GradeSortMode.DEFAULT
    val localBackdrop = rememberMochiBackdrop()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .mochiBackdropSource(localBackdrop)
        ) {
            IosGlassTopBar(
                title = "学业成绩",
                onBack = onBack,
                trailing = {
                    if (grades != null) {
                        LiquidGlassPill(
                            onClick = { sortMenuExpanded = !sortMenuExpanded },
                            shape = CircleShape
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            ) {
                                if (hasActiveSortOrFail) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(colors.accentBlue)
                                    )
                                }
                                Text(
                                    text = "排序",
                                    color = if (hasActiveSortOrFail) colors.accentBlue else colors.primaryText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    LiquidGlassPill(
                        onClick = {
                            if (!state.isRefreshingGrades) {
                                refreshToastPending = true
                                onRefresh()
                            }
                        },
                        modifier = Modifier.size(40.dp)
                    ) {
                        if (state.isRefreshingGrades) {
                            MochiActivityIndicator(size = 16.dp, color = colors.accentBlue)
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = colors.accentBlue, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            )

            if (grades == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (state.isRefreshingGrades) "正在同步学业成绩…" else "暂无学业成绩，点击右上角刷新",
                        color = colors.secondaryText
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    grades.primarySummary?.let { summary ->
                        item {
                            MochiSurface(shape = MochiRoundedRectangle(24.dp), color = colors.cardBackground, modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    SummaryStat("平均绩点", "%.2f".format(summary.gpa))
                                    SummaryStat("加权平均", "%.2f".format(summary.weighted))
                                    SummaryStat("已获学分", "%.1f".format(summary.earnedCredits))
                                    SummaryStat("总门数", "${summary.totalCourses}")
                                }
                            }
                        }
                    }

                    // 学期筛选（展开式液态玻璃菜单）+ 课程类别筛选
                    item {
                        MochiSurface(shape = MochiRoundedRectangle(24.dp), color = colors.cardBackground, modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            sortMenuExpanded = false
                                            termMenuExpanded = !termMenuExpanded
                                        }
                                        .padding(horizontal = 16.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "学期",
                                        color = colors.primaryText,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = selectedTerm,
                                        color = colors.accentBlue,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.UnfoldMore,
                                        contentDescription = "选择学期",
                                        tint = colors.accentBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                MochiHorizontalDivider(
                                    color = colors.separator,
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    GradeCategoryFilter.entries.forEach { cat ->
                                        FilterChipPill(
                                            label = cat.label,
                                            selected = selectedCategory == cat,
                                            onClick = { selectedCategory = cat }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (filteredTerms.isEmpty()) {
                        item {
                            MochiSurface(shape = MochiRoundedRectangle(24.dp), color = colors.cardBackground, modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("当前筛选条件下没有课程成绩", color = colors.secondaryText, fontSize = 14.sp)
                                }
                            }
                        }
                    } else {
                        items(filteredTerms, key = { it.id }) { term ->
                            InsetGroupedSection(title = "${term.name} · ${term.courses.size} 门") {
                                term.courses.forEachIndexed { idx, course ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { selectedCourse = course }
                                            .padding(horizontal = 18.dp, vertical = 13.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(course.name, color = colors.primaryText, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                            Text(
                                                "${course.majorCategory} · ${course.credit} 学分 · 绩点 ${"%.2f".format(course.gpa)}",
                                                color = colors.secondaryText,
                                                fontSize = 12.sp
                                            )
                                        }
                                        Text(
                                            text = course.displayScore,
                                            color = if (course.isPassing) colors.accentBlue else colors.accentRed,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (idx < term.courses.lastIndex) {
                                        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(0.5.dp).background(colors.separator))
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(100.dp)) }
                }
            }
        }

        // 右上角自定义液态玻璃排序与筛选浮窗（零原生 DropdownMenu）
        if (sortMenuExpanded || termMenuExpanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        sortMenuExpanded = false
                        termMenuExpanded = false
                    }
            )
        }
        // 学期展开菜单（与右上角排序菜单共用同款自定义液态玻璃组件）
        AnimatedVisibility(
            visible = termMenuExpanded,
            enter = fadeIn(tween(130)) + scaleIn(
                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
                initialScale = 0.88f,
                transformOrigin = TransformOrigin(1f, 0f)
            ),
            exit = fadeOut(tween(110)) + scaleOut(
                animationSpec = tween(110),
                targetScale = 0.9f,
                transformOrigin = TransformOrigin(1f, 0f)
            ),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 215.dp, end = 24.dp)
        ) {
            LiquidGlassBox(
                backdrop = localBackdrop,
                cornerRadius = 22.dp,
                modifier = Modifier.width(230.dp)
            ) {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    termOptions.forEachIndexed { idx, termName ->
                        val active = selectedTerm == termName
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedTerm = termName
                                    termMenuExpanded = false
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = termName,
                                color = if (active) colors.accentBlue else colors.primaryText,
                                fontSize = 14.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (active) {
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = colors.accentBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (idx < termOptions.lastIndex) {
                            MochiHorizontalDivider(
                                color = colors.separator,
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = sortMenuExpanded,
            enter = fadeIn(tween(130)) + scaleIn(
                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
                initialScale = 0.88f,
                transformOrigin = TransformOrigin(1f, 0f)
            ),
            exit = fadeOut(tween(110)) + scaleOut(
                animationSpec = tween(110),
                targetScale = 0.9f,
                transformOrigin = TransformOrigin(1f, 0f)
            ),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 104.dp, end = 16.dp)
        ) {
            LiquidGlassBox(
                backdrop = localBackdrop,
                cornerRadius = 22.dp,
                modifier = Modifier.width(210.dp)
            ) {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    GradeSortMode.entries.forEachIndexed { idx, mode ->
                        val active = sortMode == mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    sortMode = mode
                                    sortMenuExpanded = false
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = mode.label,
                                color = if (active) colors.accentBlue else colors.primaryText,
                                fontSize = 15.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.weight(1f)
                            )
                            if (active) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = colors.accentBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (idx < GradeSortMode.entries.lastIndex) {
                            MochiHorizontalDivider(
                                color = colors.separator,
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }
                    }
                    MochiHorizontalDivider(
                        color = colors.separator,
                        thickness = 1.dp,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onlyFailed = !onlyFailed
                                sortMenuExpanded = false
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "只看不及格",
                            color = if (onlyFailed) colors.accentRed else colors.primaryText,
                            fontSize = 15.sp,
                            fontWeight = if (onlyFailed) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.weight(1f)
                        )
                        if (onlyFailed) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = colors.accentRed,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        selectedCourse?.let { c ->
            MochiDialog(
                visible = true,
                onDismissRequest = { selectedCourse = null },
                title = c.name,
                dismissOnOutsideTap = true,
                actions = persistentListOf(
                    MochiDialogAction(label = "关闭", role = MochiDialogActionRole.Cancel)
                ),
                content = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DetailInfoRow("成绩", c.displayScore)
                        DetailInfoRow("绩点", "%.2f".format(c.gpa))
                        DetailInfoRow("学分绩点", "%.2f".format(c.creditGpa))
                        DetailInfoRow("学分", "${c.credit}")
                        DetailInfoRow("已获学分", "${c.earnedCredit}")
                        if (c.hours > 0) DetailInfoRow("总学时", "${c.hours}")
                        if (c.code.isNotBlank()) DetailInfoRow("课程代码", c.code)
                        if (c.termName.isNotBlank()) DetailInfoRow("开课学期", c.termName)
                        if (c.category.isNotBlank()) DetailInfoRow("课程类别", c.category)
                        if (c.nature.isNotBlank()) DetailInfoRow("课程性质", c.nature)
                        if (c.examType.isNotBlank()) DetailInfoRow("考核方式", c.examType)
                        if (c.acquireType.isNotBlank()) DetailInfoRow("取得方式", c.acquireType)
                        if (c.note.isNotBlank()) DetailInfoRow("备注", c.note)
                    }
                }
            )
        }
    }
}

@Composable
private fun DetailInfoRow(label: String, value: String) {
    val colors = LocalWtsColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(label, color = colors.secondaryText, fontSize = 13.sp)
        Text(
            text = value,
            color = colors.primaryText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    MochiChip(
        label = label,
        selected = selected,
        onClick = onClick
    )
}

@Composable
private fun SummaryStat(label: String, value: String) {
    val colors = LocalWtsColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = colors.accentBlue, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(label, color = colors.secondaryText, fontSize = 12.sp)
    }
}

@Composable
fun ExamsScreen(
    state: AcademicUiState,
    onRefresh: (termCode: String?) -> Unit,
    onBack: () -> Unit,
    onShowToast: (String) -> Unit = {}
) {
    val colors = LocalWtsColors.current
    val schedule = state.exams
    var selectedTermCode by remember(schedule) {
        mutableStateOf(schedule?.latestTerm?.xnxq ?: schedule?.availableTerms?.firstOrNull()?.code)
    }
    var termMenuExpanded by remember { mutableStateOf(false) }
    var selectedExam by remember { mutableStateOf<ExamEntry?>(null) }
    var refreshToastPending by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (state.exams == null && state.isLoggedIn && !state.isRefreshingExams) {
            onRefresh(null)
        }
    }

    LaunchedEffect(state.isRefreshingExams) {
        if (!state.isRefreshingExams && refreshToastPending) {
            refreshToastPending = false
            onShowToast("考试安排已刷新")
        }
    }

    val localBackdrop = rememberMochiBackdrop()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .mochiBackdropSource(localBackdrop)
        ) {
            IosGlassTopBar(
                title = "考试安排",
                onBack = onBack,
                trailing = {
                    if (schedule != null && schedule.availableTerms.size > 1) {
                        LiquidGlassPill(
                            onClick = { termMenuExpanded = !termMenuExpanded },
                            shape = CircleShape
                        ) {
                            Text(
                                text = "学期",
                                color = colors.accentBlue,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }
                    LiquidGlassPill(
                        onClick = {
                            if (!state.isRefreshingExams) {
                                refreshToastPending = true
                                onRefresh(selectedTermCode)
                            }
                        },
                        modifier = Modifier.size(40.dp)
                    ) {
                        if (state.isRefreshingExams) {
                            MochiActivityIndicator(size = 16.dp, color = colors.accentBlue)
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = colors.accentBlue, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            )

            val currentTerm = selectedTermCode?.let { schedule?.term(it) } ?: schedule?.latestTerm
            val entries = currentTerm?.allEntriesSorted.orEmpty()

            if (entries.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (state.isRefreshingExams) "正在查询考试安排…" else "当前学期暂未发布考试安排",
                        color = colors.secondaryText
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Text(currentTerm?.termName.orEmpty(), color = colors.secondaryText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp))
                    }
                    items(entries, key = { it.id }) { exam ->
                        val days = exam.daysUntil()
                        val finished = exam.isFinished()
                        val badgeText = when {
                            finished -> "已结束"
                            days == null -> exam.roundName
                            days == 0 -> "今天"
                            days > 0 -> "${days}天后"
                            else -> "已结束"
                        }
                        val badgeTint = when {
                            finished -> colors.secondaryText
                            days != null && days <= 3 -> colors.accentRed
                            else -> colors.accentBlue
                        }

                        MochiSurface(
                            onClick = { selectedExam = exam },
                            shape = MochiRoundedRectangle(20.dp),
                            color = colors.cardBackground,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = exam.courseName,
                                        color = colors.primaryText,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    GlassPillBadge(badgeText, badgeTint)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.AccessTime, contentDescription = null, tint = colors.secondaryText, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(exam.formattedTimeLine, color = colors.secondaryText, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = colors.secondaryText, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(6.dp))
                                    val seatText = exam.seat?.let { " · 座位 $it" } ?: " · 座位未公布"
                                    Text(exam.formattedLocation + seatText, color = colors.secondaryText, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(100.dp)) }
                }
            }
        }

        // 液态玻璃学期切换浮窗
        if (schedule != null && schedule.availableTerms.size > 1) {
            if (termMenuExpanded) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { termMenuExpanded = false }
                )
            }
            AnimatedVisibility(
                visible = termMenuExpanded,
                enter = scaleIn(
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
                    initialScale = 0.88f,
                    transformOrigin = TransformOrigin(0.92f, 0f)
                ) + fadeIn(tween(150)),
                exit = scaleOut(
                    animationSpec = tween(130),
                    targetScale = 0.90f,
                    transformOrigin = TransformOrigin(0.92f, 0f)
                ) + fadeOut(tween(110)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 98.dp, end = 16.dp)
            ) {
                LiquidGlassBox(
                    backdrop = localBackdrop,
                    cornerRadius = 18.dp,
                    modifier = Modifier.width(230.dp)
                ) {
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        schedule.availableTerms.forEachIndexed { idx, opt ->
                            val selected = selectedTermCode == opt.code
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        termMenuExpanded = false
                                        selectedTermCode = opt.code
                                        if (schedule.term(opt.code) == null) {
                                            refreshToastPending = true
                                            onRefresh(opt.code)
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = opt.name,
                                    color = if (selected) colors.accentBlue else colors.primaryText,
                                    fontSize = 14.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected) {
                                    Spacer(Modifier.width(8.dp))
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (idx < schedule.availableTerms.lastIndex) {
                                MochiHorizontalDivider(
                                    color = colors.separator,
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        selectedExam?.let { e ->
            MochiDialog(
                visible = true,
                onDismissRequest = { selectedExam = null },
                title = e.courseName,
                dismissOnOutsideTap = true,
                actions = persistentListOf(
                    MochiDialogAction(label = "关闭", role = MochiDialogActionRole.Cancel)
                ),
                content = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (e.roundName.isNotBlank()) DetailInfoRow("考试轮次", e.roundName)
                        DetailInfoRow("考试时间", e.formattedTimeLine)
                        if (e.rawTime.isNotBlank() && e.rawTime != e.formattedTimeLine) {
                            DetailInfoRow("原始时间", e.rawTime)
                        }
                        DetailInfoRow("考场地点", e.formattedLocation)
                        DetailInfoRow("座位号", e.seat ?: "未公布")
                        if (e.credit > 0) DetailInfoRow("学分", "${e.credit}")
                        if (e.courseCode.isNotBlank()) DetailInfoRow("课程代码", e.courseCode)
                        if (e.campus.isNotBlank()) DetailInfoRow("校区", e.campus)
                        if (e.building.isNotBlank()) DetailInfoRow("教学楼", e.building)
                        if (e.room.isNotBlank()) DetailInfoRow("考场教室", e.room)
                    }
                }
            )
        }
    }
}
