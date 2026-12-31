package com.ttandev.wenttoschool.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shower
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import com.ttandev.wenttoschool.ui.theme.Text
import com.ttandev.wenttoschool.ui.theme.WtsIcons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ttandev.wenttoschool.academic.AcademicUiState
import com.ttandev.wenttoschool.ecard.EcardQueryMode
import com.ttandev.wenttoschool.ecard.EcardUiState
import com.ttandev.wenttoschool.ecard.ElectricityHistoryPoint
import com.ttandev.wenttoschool.shower.ShowerUiState
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import com.ttandev.wenttoschool.ui.theme.GlassPillBadge
import com.ttandev.wenttoschool.ui.theme.InsetGroupedRow
import com.ttandev.wenttoschool.ui.theme.InsetGroupedSection
import com.ttandev.wenttoschool.ui.theme.LocalWtsColors
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDialogTextField
import ui.feice.mochi.basic.MochiHorizontalDivider
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiRefreshIndicator
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.Text as MochiText
import ui.feice.mochi.basic.mochiRefreshHold
import ui.feice.mochi.basic.rememberMochiRefreshState
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay

@Composable
fun LifeScreen(
    academicState: AcademicUiState,
    showerState: ShowerUiState,
    ecardState: EcardUiState,
    onRefreshAll: suspend () -> Unit = {},
    onRefreshShower: () -> Unit,
    onOpenQuzhiLogin: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenBills: () -> Unit,
    onOpenSpendingTrend: () -> Unit,
    onOpenEcardLogin: () -> Unit,
    onOpenEcardMode: () -> Unit,
    onRefreshEcard: () -> Unit,
    onUpdateEcardRoom: (String) -> Unit,
    onOpenGrades: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenEmptyClassroom: () -> Unit,
    onOpenHistoryTimetable: () -> Unit,
    onOpenActiveShower: () -> Unit,
    onStopShower: () -> Unit,
    scrollToElectricityTrigger: Int = 0,
    consumedScrollToElectricityTrigger: Int = 0,
    onMarkScrollToElectricityConsumed: (Int) -> Unit = {},
    bottomBarPadding: PaddingValues,
    onShowToast: (String) -> Unit = {}
) {
    val colors = LocalWtsColors.current
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    var isPullRefreshing by remember { mutableStateOf(false) }
    var electricitySectionY by remember { mutableIntStateOf(0) }
    var showRoomDialog by remember { mutableStateOf(false) }
    var roomDraft by remember { mutableStateOf("") }
    var showerRefreshToastPending by remember { mutableStateOf(false) }
    var ecardRefreshToastPending by remember { mutableStateOf(false) }

    LaunchedEffect(showerState.isRefreshing) {
        if (!showerState.isRefreshing && showerRefreshToastPending) {
            showerRefreshToastPending = false
            onShowToast("趣智校园余额已刷新")
        }
    }

    LaunchedEffect(ecardState.isLoading) {
        if (!ecardState.isLoading && ecardRefreshToastPending) {
            ecardRefreshToastPending = false
            onShowToast("宿舍电费已刷新")
        }
    }

    LaunchedEffect(scrollToElectricityTrigger) {
        if (scrollToElectricityTrigger > consumedScrollToElectricityTrigger) {
            onMarkScrollToElectricityConsumed(scrollToElectricityTrigger)
            delay(140)
            scrollState.animateScrollTo(
                value = (electricitySectionY - 40).coerceAtLeast(0),
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
            )
        }
    }

    val gradesSubtitle = remember(academicState.grades) {
        val summary = academicState.grades?.primarySummary
        if (summary != null) {
            "绩点 %.2f · 加权 %.2f · 已获 %.1f 学分".format(summary.gpa, summary.weighted, summary.earnedCredits)
        } else {
            "查询入学以来各学期成绩与绩点"
        }
    }

    val examsSubtitle = remember(academicState.exams) {
        val term = academicState.exams?.latestTerm
        if (term != null) {
            val entries = term.allEntriesSorted
            val allDone = entries.isNotEmpty() && entries.all { it.isFinished() }
            val suffix = if (allDone) "（已结束）" else ""
            "${term.termName} · 共 ${entries.size} 门$suffix"
        } else {
            "查看本学期考试时间、地点与座位"
        }
    }

    val overscroll = rememberMochiOverscrollEffect()
    val refreshState = rememberMochiRefreshState(
        overscroll = overscroll,
        onRefresh = {
            if (!isPullRefreshing) {
                isPullRefreshing = true
                try {
                    onRefreshAll()
                    onShowToast("已刷新")
                } finally {
                    isPullRefreshing = false
                }
            }
        }
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .mochiRefreshHold(refreshState)
                .verticalScroll(state = scrollState, overscrollEffect = overscroll)
                .padding(horizontal = 16.dp)
                .padding(top = 18.dp, bottom = bottomBarPadding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
        MochiText(
            text = "生活",
            color = colors.primaryText,
            style = MochiTheme.textStyles.largeTitle
        )

        // 正在用水实时卡片
        showerState.activeOrder?.let { order ->
            var elapsed by remember(order.startedAtMillis) { mutableIntStateOf(order.elapsedSeconds()) }
            LaunchedEffect(order.startedAtMillis) {
                while (true) {
                    elapsed = order.elapsedSeconds()
                    delay(1000)
                }
            }
            MochiSurface(
                shape = MochiRoundedRectangle(24.dp),
                color = colors.accentBlue,
                onClick = onOpenActiveShower,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("正在用水", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                        Text(order.device.displayName, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "%02d:%02d".format(elapsed / 60, elapsed % 60),
                            color = Color.White,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    MochiButton(
                        onClick = onStopShower,
                        enabled = !showerState.isStopping,
                        colors = MochiButtonDefaults.colors(MochiButtonStyle.Filled)
                            .copy(container = Color.White, content = colors.accentRed)
                    ) {
                        Icon(Icons.Rounded.StopCircle, contentDescription = null, tint = colors.accentRed, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        MochiText(
                            text = if (showerState.isStopping) "关闭中…" else "结束用水",
                            style = MochiTheme.textStyles.body.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        }

        // 校园洗浴卡片（仅展示趣智校园余额）
        InsetGroupedSection(title = "校园洗浴") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(colors.accentBlue.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Shower, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("洗刷刷", color = colors.primaryText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("趣智校园余额", color = colors.secondaryText, fontSize = 13.sp)
                    }
                    if (showerState.unpaidBills.isNotEmpty()) {
                        GlassPillBadge("${showerState.unpaidBills.size} 笔待补扣", colors.accentOrange)
                    }
                }

                if (!showerState.isLoggedIn) {
                    Text(
                        text = "登录后查看实时余额、按需扫描开关热水器与查账单",
                        color = colors.secondaryText,
                        fontSize = 13.sp
                    )
                    MochiButton(
                        onClick = onOpenQuzhiLogin,
                        colors = MochiButtonDefaults.colors(MochiButtonStyle.Filled)
                            .copy(container = Color(0xFF1F6AF2), content = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        MochiText("登录趣智校园", style = MochiTheme.textStyles.body.copy(fontWeight = FontWeight.SemiBold))
                    }
                } else {
                    Column(
                        modifier = Modifier.clickable {
                            showerRefreshToastPending = true
                            onRefreshShower()
                        },
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = showerState.walletBalance?.let { "¥ %.2f".format(it) } ?: "¥ --",
                            color = colors.primaryText,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = if (showerState.isRefreshing) "正在刷新趣智校园实时余额…" else "来自趣智校园账户的实时余额",
                            color = colors.secondaryText,
                            fontSize = 13.sp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MochiButton(
                            onClick = onOpenDevices,
                            style = MochiButtonStyle.Filled,
                            colors = MochiButtonDefaults.colors(MochiButtonStyle.Filled)
                                .copy(container = Color(0xFF1F6AF2), content = Color.White),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            MochiText("使用设备", style = MochiTheme.textStyles.body.copy(fontWeight = FontWeight.SemiBold))
                        }

                        MochiButton(
                            onClick = onOpenBills,
                            style = MochiButtonStyle.Tonal,
                            colors = MochiButtonDefaults.colors(MochiButtonStyle.Tonal).copy(
                                container = colors.accentBlue.copy(alpha = if (colors.isDark) 0.22f else 0.12f),
                                content = Color(0xFF1F6AF2)
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ReceiptLong, contentDescription = null, tint = Color(0xFF1F6AF2), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            MochiText("消费账单", style = MochiTheme.textStyles.body.copy(fontWeight = FontWeight.SemiBold))
                        }
                    }

                    if (showerState.showSpendingTrend) {
                        var spendingTrendExpanded by remember { mutableStateOf(false) }
                        MochiHorizontalDivider(color = colors.separator, thickness = 0.5.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { spendingTrendExpanded = !spendingTrendExpanded }
                                .padding(top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ShowChart, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("消费趋势", color = colors.primaryText, fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                            Icon(
                                if (spendingTrendExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = colors.secondaryText.copy(alpha = 0.7f)
                            )
                        }
                        if (spendingTrendExpanded) {
                            SpendingTrendInlineContent(bills = showerState.bills)
                        }
                    }
                }
            }
        }

        // 宿舍电费卡片（缴费一卡通 / 免登录公共查询，位于校园洗浴下方）
        val publicMode = ecardState.queryMode == EcardQueryMode.PUBLIC
        val electricityActive = publicMode || ecardState.isLoggedIn
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { electricitySectionY = it.positionInParent().y.toInt() }
        ) {
            InsetGroupedSection(title = "宿舍电费") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(colors.accentOrange.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("⚡", fontSize = 22.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("宿舍电费", color = colors.primaryText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        val sub = when {
                            publicMode && ecardState.roomNo.isEmpty() -> "免登录查询 · 尚未设置宿舍号"
                            publicMode -> "免登录查询 · 宿舍 ${ecardState.roomNo}"
                            ecardState.isLoggedIn && ecardState.roomNo.isEmpty() -> "尚未设置宿舍号"
                            ecardState.isLoggedIn -> "宿舍 ${ecardState.roomNo}"
                            else -> "直连学校缴费一卡通，随时查看宿舍剩余电量"
                        }
                        Text(sub, color = colors.secondaryText, fontSize = 13.sp, maxLines = 2)
                    }
                    if (electricityActive) {
                        MochiIconButton(
                            onClick = {
                                if (ecardState.roomNo.isEmpty()) {
                                    roomDraft = ""
                                    showRoomDialog = true
                                } else {
                                    ecardRefreshToastPending = true
                                    onRefreshEcard()
                                }
                            },
                            enabled = !ecardState.isLoading,
                            style = MochiButtonStyle.Tonal,
                            colors = MochiButtonDefaults.colors(MochiButtonStyle.Tonal).copy(
                                container = colors.accentOrange.copy(alpha = if (colors.isDark) 0.22f else 0.12f),
                                content = colors.accentOrange
                            ),
                            size = 36.dp
                        ) {
                            if (ecardState.isLoading) {
                                MochiActivityIndicator(size = 16.dp, color = colors.accentOrange)
                            } else {
                                Icon(
                                    Icons.Rounded.Refresh,
                                    contentDescription = "刷新电量",
                                    tint = colors.accentOrange,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (!electricityActive) {
                    MochiButton(
                        onClick = onOpenEcardLogin,
                        colors = MochiButtonDefaults.colors(MochiButtonStyle.Filled)
                            .copy(container = colors.accentOrange, content = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        MochiText("登录缴费一卡通系统", style = MochiTheme.textStyles.body.copy(fontWeight = FontWeight.SemiBold))
                    }
                } else {
                    val updatedLabel = remember(ecardState.reading?.updatedAtMillis) {
                        val ms = ecardState.reading?.updatedAtMillis ?: return@remember null
                        "上次查询：" + SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(Date(ms))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = ecardState.reading?.remainingText ?: "-- 度",
                                color = colors.primaryText,
                                fontSize = 34.sp,
                                fontWeight = FontWeight.Black
                            )
                            ecardState.deltaText?.let { delta ->
                                Spacer(Modifier.width(5.dp))
                                Text(delta, color = colors.secondaryText, fontSize = 12.sp)
                            }
                        }
                        val needEndpoint = publicMode && !ecardState.publicEndpointReady && ecardState.errorMessage == null
                        val hintText = ecardState.errorMessage
                            ?: if (needEndpoint) "请先在「缴费一卡通 → 免登录」获取查询接口"
                            else updatedLabel
                            ?: if (ecardState.roomNo.isEmpty()) "点击右上角设置宿舍号（也可在「账号管理」切换）" else "点击右上角刷新按钮查询电量"
                        Text(
                            text = hintText,
                            color = if (ecardState.errorMessage != null) colors.accentRed else colors.secondaryText,
                            fontSize = 13.sp,
                            modifier = if (ecardState.roomNo.isEmpty() || needEndpoint) {
                                Modifier.clickable {
                                    if (ecardState.roomNo.isEmpty()) {
                                        roomDraft = ""
                                        showRoomDialog = true
                                    } else {
                                        onOpenEcardMode()
                                    }
                                }
                            } else Modifier
                        )
                    }

                    val roomHistory = remember(ecardState.historyByRoom, ecardState.roomNo) {
                        ecardState.historyForRoom(ecardState.roomNo)
                    }
                    if (roomHistory.isNotEmpty()) {
                        var ecardTrendExpanded by remember { mutableStateOf(false) }
                        MochiHorizontalDivider(color = colors.separator, thickness = 0.5.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { ecardTrendExpanded = !ecardTrendExpanded }
                                .padding(top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ShowChart, contentDescription = null, tint = colors.accentOrange, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("电费趋势", color = colors.primaryText, fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                            Icon(
                                if (ecardTrendExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = colors.secondaryText.copy(alpha = 0.7f)
                            )
                        }
                        if (ecardTrendExpanded) {
                            ElectricityTrendChart(records = roomHistory)
                        }
                    }
                }
            }
        }
        }

        // 学业服务卡片
        InsetGroupedSection(title = "学业服务") {
            InsetGroupedRow(
                title = "学业成绩",
                subtitle = gradesSubtitle,
                icon = Icons.Rounded.School,
                iconTint = colors.accentPurple,
                iconInSoftTile = true,
                onClick = onOpenGrades
            )
            InsetGroupedRow(
                title = "考试安排",
                subtitle = examsSubtitle,
                icon = Icons.AutoMirrored.Rounded.Assignment,
                iconTint = colors.accentOrange,
                iconInSoftTile = true,
                showDivider = true,
                onClick = onOpenExams
            )
            InsetGroupedRow(
                title = "查空教室",
                subtitle = "按校区、楼房、教室查看空闲节次",
                icon = WtsIcons.Building,
                iconTint = colors.accentGreen,
                iconInSoftTile = true,
                showDivider = true,
                onClick = onOpenEmptyClassroom
            )
            InsetGroupedRow(
                title = "历史课表",
                subtitle = if (academicState.isLoggedIn) "查询以往学期课表" else "登录教务账号后可查询历史课表",
                icon = WtsIcons.History,
                iconTint = colors.accentBlue,
                iconInSoftTile = true,
                showDivider = false,
                onClick = onOpenHistoryTimetable
            )
        }
        }
        MochiRefreshIndicator(
            state = refreshState,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }

    if (showRoomDialog) {
        MochiDialog(
            visible = true,
            onDismissRequest = { showRoomDialog = false },
            title = "设置宿舍号",
            actions = persistentListOf(
                MochiDialogAction(
                    label = "查询",
                    role = MochiDialogActionRole.Primary,
                    enabled = roomDraft.isNotBlank()
                ) {
                    val r = roomDraft.trim()
                    showRoomDialog = false
                    if (r.isNotEmpty()) onUpdateEcardRoom(r)
                },
                MochiDialogAction("取消", MochiDialogActionRole.Cancel)
            )
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MochiText(
                    text = "请输入宿舍楼栋与房间号，例如 1-101",
                    style = MochiTheme.textStyles.footnote,
                    color = MochiTheme.colorScheme.onSurfaceVariant
                )
                MochiDialogTextField(
                    value = roomDraft,
                    onValueChange = { roomDraft = it },
                    placeholder = "如 1-101",
                    autoFocus = false
                )
            }
        }
    }
}

private data class ElectricityPlotPoint(
    val xFraction: Float,
    val value: Double,
    val axisLabel: String,
    val detailLabel: String
)

private data class ElectricityChartData(
    val points: List<ElectricityPlotPoint>,
    val rangeSubtitle: String
)

@Composable
private fun ElectricityTrendChart(records: List<ElectricityHistoryPoint>) {
    val colors = LocalWtsColors.current
    val accent = colors.accentOrange
    var selectedIndex by remember(records) { mutableStateOf<Int?>(null) }

    val chartData = remember(records) {
        val sorted = records.filter { it.value.isFinite() }.sortedBy { it.recordedAtMillis }
        val latest = sorted.lastOrNull()
        if (latest == null) {
            ElectricityChartData(emptyList(), "近 7 天余额变化")
        } else {
            val zone = ZoneId.systemDefault()
            val dateFmt = DateTimeFormatter.ofPattern("M/d")
            val timeFmt = DateTimeFormatter.ofPattern("HH:mm")
            val lastDay = Instant.ofEpochMilli(latest.recordedAtMillis).atZone(zone).toLocalDate()
            val windowStart = lastDay.minusDays(6)

            val inWindow = sorted.filter {
                val d = Instant.ofEpochMilli(it.recordedAtMillis).atZone(zone).toLocalDate()
                !d.isBefore(windowStart) && !d.isAfter(lastDay)
            }
            val grouped = inWindow.groupBy {
                Instant.ofEpochMilli(it.recordedAtMillis).atZone(zone).toLocalDate()
            }
            val days = grouped.keys.sorted()

            if (days.size == 1) {
                val onlyDay = days.first()
                val dayRecs = grouped[onlyDay].orEmpty().sortedBy { it.recordedAtMillis }
                val total = dayRecs.size
                val pts = dayRecs.mapIndexed { idx, rec ->
                    val zdt = Instant.ofEpochMilli(rec.recordedAtMillis).atZone(zone)
                    val frac = if (total <= 1) 0f else idx.toFloat() / (total - 1).toFloat()
                    ElectricityPlotPoint(
                        xFraction = frac,
                        value = rec.value,
                        axisLabel = zdt.format(timeFmt),
                        detailLabel = "${zdt.format(dateFmt)} ${zdt.format(timeFmt)}"
                    )
                }
                ElectricityChartData(pts, "${onlyDay.format(dateFmt)} 查询记录（${dayRecs.size} 次）")
            } else {
                val firstDay = days.first()
                val pts = days.mapNotNull { day ->
                    val lastRec = grouped[day]?.maxByOrNull { it.recordedAtMillis } ?: return@mapNotNull null
                    val slot = ChronoUnit.DAYS.between(firstDay, day).toInt().coerceIn(0, 6)
                    ElectricityPlotPoint(
                        xFraction = slot.toFloat() / 6f,
                        value = lastRec.value,
                        axisLabel = day.format(dateFmt),
                        detailLabel = day.format(dateFmt)
                    )
                }
                ElectricityChartData(pts, "近 7 天余额变化（每日末次）")
            }
        }
    }

    if (chartData.points.isEmpty()) return

    val detailText = selectedIndex?.let { idx ->
        chartData.points.getOrNull(idx)?.let { p ->
            String.format(Locale.CHINA, "%s  %.2f 度", p.detailLabel, p.value)
        }
    } ?: chartData.rangeSubtitle

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = detailText,
                color = if (selectedIndex == null) colors.secondaryText else colors.primaryText,
                fontSize = 12.sp,
                fontWeight = if (selectedIndex == null) FontWeight.Normal else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            chartData.points.lastOrNull()?.let { last ->
                Text(
                    text = String.format(Locale.CHINA, "%.2f 度", last.value),
                    color = accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        val points = chartData.points
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        val inset = 6.dp.toPx()
                        val usableW = (size.width - inset * 2f).coerceAtLeast(1f)
                        var bestIdx = 0
                        var bestDist = Float.MAX_VALUE
                        points.forEachIndexed { i, pt ->
                            val px = inset + pt.xFraction * usableW
                            val d = abs(offset.x - px)
                            if (d < bestDist) {
                                bestDist = d
                                bestIdx = i
                            }
                        }
                        selectedIndex = bestIdx
                    }
                }
        ) {
            val topInset = 10.dp.toPx()
            val bottomInset = 10.dp.toPx()
            val bottom = size.height - bottomInset
            val usable = (bottom - topInset).coerceAtLeast(1f)
            val inset = 6.dp.toPx()
            val usableW = (size.width - inset * 2f).coerceAtLeast(1f)

            val rawMin = points.minOf { it.value }
            val rawMax = points.maxOf { it.value }
            val (minY, maxY) = if (abs(rawMax - rawMin) < 0.01) {
                0.0 to maxOf(rawMax * 1.35, 1.0)
            } else {
                val pad = maxOf((rawMax - rawMin) * 0.2, 0.5)
                maxOf(0.0, rawMin - pad) to (rawMax + pad)
            }
            val spanY = (maxY - minY).coerceAtLeast(0.01)

            fun pointOffset(pt: ElectricityPlotPoint): Offset {
                val x = inset + pt.xFraction * usableW
                val ratio = ((pt.value - minY) / spanY).toFloat().coerceIn(0f, 1f)
                return Offset(x, bottom - usable * ratio)
            }

            if (points.size >= 2) {
                val linePath = Path()
                val areaPath = Path()
                points.forEachIndexed { i, pt ->
                    val p = pointOffset(pt)
                    if (i == 0) {
                        linePath.moveTo(p.x, p.y)
                        areaPath.moveTo(p.x, bottom)
                        areaPath.lineTo(p.x, p.y)
                    } else {
                        linePath.lineTo(p.x, p.y)
                        areaPath.lineTo(p.x, p.y)
                    }
                }
                val last = pointOffset(points.last())
                areaPath.lineTo(last.x, bottom)
                areaPath.close()
                drawPath(areaPath, color = accent.copy(alpha = 0.12f))
                drawPath(
                    linePath,
                    color = accent,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            points.forEachIndexed { i, pt ->
                val p = pointOffset(pt)
                val selected = i == selectedIndex
                val r = if (selected) 5.dp.toPx() else 3.2.dp.toPx()
                val ri = if (selected) 2.dp.toPx() else 1.2.dp.toPx()
                drawCircle(color = accent, radius = r, center = p)
                drawCircle(color = colors.cardBackground, radius = ri, center = p)
            }
        }

        // 横轴标签：按实际折点 X 位置对齐（最多 5 个）
        val labelIndices = remember(points.size) {
            if (points.size <= 5) points.indices.toList()
            else {
                val step = (points.size - 1).toDouble() / 4.0
                (0 until 5).map { (it * step).toInt() }.distinct()
            }
        }
        Layout(
            content = {
                labelIndices.forEach { idx ->
                    Text(
                        text = points[idx].axisLabel,
                        color = colors.secondaryText,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { measurables, constraints ->
            val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0)) }
            val h = placeables.maxOfOrNull { it.height } ?: 0
            val w = constraints.maxWidth
            val insetPx = 6.dp.roundToPx()
            val usableW = (w - insetPx * 2).coerceAtLeast(1)
            layout(w, h) {
                placeables.forEachIndexed { i, placeable ->
                    val frac = points[labelIndices[i]].xFraction
                    val centerX = insetPx + (frac * usableW).toInt()
                    val x = (centerX - placeable.width / 2).coerceIn(0, (w - placeable.width).coerceAtLeast(0))
                    placeable.placeRelative(x, 0)
                }
            }
        }
    }
}
