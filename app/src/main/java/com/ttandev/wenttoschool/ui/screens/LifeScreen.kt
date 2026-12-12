package com.ttandev.wenttoschool.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shower
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ttandev.wenttoschool.academic.AcademicUiState
import com.ttandev.wenttoschool.ecard.EcardQueryMode
import com.ttandev.wenttoschool.ecard.EcardUiState
import com.ttandev.wenttoschool.shower.ShowerUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.ttandev.wenttoschool.ui.theme.GlassPillBadge
import com.ttandev.wenttoschool.ui.theme.InsetGroupedRow
import com.ttandev.wenttoschool.ui.theme.InsetGroupedSection
import com.ttandev.wenttoschool.ui.theme.LocalWtsColors
import kotlinx.coroutines.delay

@Composable
fun LifeScreen(
    academicState: AcademicUiState,
    showerState: ShowerUiState,
    ecardState: EcardUiState,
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
    onOpenActiveShower: () -> Unit,
    onStopShower: () -> Unit,
    bottomBarPadding: PaddingValues
) {
    val colors = LocalWtsColors.current
    var showRoomDialog by remember { mutableStateOf(false) }
    var roomDraft by remember { mutableStateOf("") }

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 18.dp, bottom = bottomBarPadding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            text = "生活",
            color = colors.primaryText,
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold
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
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colors.accentBlue,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenActiveShower)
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
                    Button(
                        onClick = onStopShower,
                        enabled = !showerState.isStopping,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = colors.accentRed),
                        shape = CircleShape
                    ) {
                        Icon(Icons.Rounded.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (showerState.isStopping) "关闭中…" else "结束用水", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // 校园洗浴卡片（1:1 复刻 iOS：仅显示趣智校园余额，彻底无一卡通余额）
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
                    Button(
                        onClick = onOpenQuzhiLogin,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F6AF2)),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Text("登录趣智校园", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Column(
                        modifier = Modifier.clickable { onRefreshShower() },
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
                        Button(
                            onClick = onOpenDevices,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF1F6AF2),
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(vertical = 12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.WaterDrop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("使用设备", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }

                        Surface(
                            onClick = onOpenBills,
                            shape = RoundedCornerShape(14.dp),
                            color = colors.accentBlue.copy(alpha = if (colors.isDark) 0.22f else 0.12f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ReceiptLong, contentDescription = null, tint = Color(0xFF1F6AF2), modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("消费账单", color = Color(0xFF1F6AF2), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    if (showerState.showSpendingTrend) {
                        HorizontalDivider(color = colors.separator, thickness = 0.5.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenSpendingTrend)
                                .padding(top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ShowChart, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("消费趋势", color = colors.primaryText, fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = colors.secondaryText.copy(alpha = 0.6f))
                        }
                    }
                }
            }
        }

        // 宿舍电费卡片（缴费一卡通 / 免登录公共查询，位于校园洗浴下方）
        val publicMode = ecardState.queryMode == EcardQueryMode.PUBLIC
        val electricityActive = publicMode || ecardState.isLoggedIn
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
                        Text(sub, color = colors.secondaryText, fontSize = 13.sp, maxLines = 1)
                    }
                    if (electricityActive) {
                        Surface(
                            onClick = {
                                if (!ecardState.isLoading) {
                                    if (ecardState.roomNo.isEmpty()) {
                                        roomDraft = ""
                                        showRoomDialog = true
                                    } else {
                                        onRefreshEcard()
                                    }
                                }
                            },
                            shape = CircleShape,
                            color = colors.accentOrange.copy(alpha = if (colors.isDark) 0.22f else 0.12f),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                if (ecardState.isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = colors.accentOrange
                                    )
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
                }

                if (!electricityActive) {
                    Button(
                        onClick = onOpenEcardLogin,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accentOrange, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Text("登录缴费一卡通系统", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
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
                }
            }
        }

        // 学业服务卡片（1:1 复刻 iOS）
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
                showDivider = false,
                onClick = onOpenExams
            )
        }
    }

    if (showRoomDialog) {
        AlertDialog(
            onDismissRequest = { showRoomDialog = false },
            title = { Text("设置宿舍号", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("请输入宿舍楼栋与房间号，例如 1-101", fontSize = 13.sp, color = colors.secondaryText)
                    OutlinedTextField(
                        value = roomDraft,
                        onValueChange = { roomDraft = it },
                        placeholder = { Text("如 1-101") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val r = roomDraft.trim()
                        showRoomDialog = false
                        if (r.isNotEmpty()) onUpdateEcardRoom(r)
                    },
                    enabled = roomDraft.isNotBlank()
                ) { Text("查询") }
            },
            dismissButton = {
                TextButton(onClick = { showRoomDialog = false }) { Text("取消") }
            }
        )
    }
}
