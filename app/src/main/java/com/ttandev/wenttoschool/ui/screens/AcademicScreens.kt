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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.ttandev.wenttoschool.academic.AcademicUiState
import com.ttandev.wenttoschool.ui.theme.GlassPillBadge
import com.ttandev.wenttoschool.ui.theme.InsetGroupedSection
import com.ttandev.wenttoschool.ui.theme.IosGlassTopBar
import com.ttandev.wenttoschool.ui.theme.LiquidGlassBox
import com.ttandev.wenttoschool.ui.theme.LiquidGlassPill
import com.ttandev.wenttoschool.ui.theme.LocalWtsColors

@Composable
fun GradesScreen(
    state: AcademicUiState,
    onRefresh: () -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalWtsColors.current
    LaunchedEffect(Unit) {
        if (state.grades == null && state.isLoggedIn && !state.isRefreshingGrades) {
            onRefresh()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        IosGlassTopBar(
            title = "学业成绩",
            onBack = onBack,
            trailing = {
                LiquidGlassPill(
                    onClick = { if (!state.isRefreshingGrades) onRefresh() },
                    modifier = Modifier.size(40.dp)
                ) {
                    if (state.isRefreshingGrades) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = colors.accentBlue, modifier = Modifier.size(20.dp))
                    }
                }
            }
        )

        val grades = state.grades
        if (grades == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (state.isRefreshingGrades) "正在同步学业成绩…" else "暂无学业成绩，点击右上角刷新",
                    color = colors.secondaryText
                )
            }
            return
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            grades.primarySummary?.let { summary ->
                item {
                    Surface(shape = RoundedCornerShape(24.dp), color = colors.cardBackground, modifier = Modifier.fillMaxWidth()) {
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

            items(grades.terms.reversed(), key = { it.id }) { term ->
                InsetGroupedSection(title = term.name) {
                    term.courses.forEachIndexed { idx, course ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 13.dp),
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
            item { Spacer(Modifier.height(100.dp)) }
        }
    }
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
    onBack: () -> Unit
) {
    val colors = LocalWtsColors.current
    val schedule = state.exams
    var selectedTermCode by remember(schedule) {
        mutableStateOf(schedule?.latestTerm?.xnxq ?: schedule?.availableTerms?.firstOrNull()?.code)
    }
    var termMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (state.exams == null && state.isLoggedIn && !state.isRefreshingExams) {
            onRefresh(null)
        }
    }

    val localBackdrop = rememberLayerBackdrop()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(localBackdrop)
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
                        onClick = { if (!state.isRefreshingExams) onRefresh(selectedTermCode) },
                        modifier = Modifier.size(40.dp)
                    ) {
                        if (state.isRefreshingExams) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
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

                        Surface(shape = RoundedCornerShape(20.dp), color = colors.cardBackground, modifier = Modifier.fillMaxWidth()) {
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

        // 自定义 iOS 26 液态玻璃学期切换浮窗（与外观主题菜单同款样式）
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
                    shape = RoundedCornerShape(18.dp),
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
                                        if (schedule.term(opt.code) == null) onRefresh(opt.code)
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
                                HorizontalDivider(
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
    }
}
