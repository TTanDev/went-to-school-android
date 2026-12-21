package com.ttandev.wenttoschool.ui.screens

import android.Manifest
import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shower
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.ttandev.wenttoschool.BuildConfig
import com.ttandev.wenttoschool.R
import com.ttandev.wenttoschool.academic.AcademicStore
import com.ttandev.wenttoschool.academic.AcademicUiState
import com.ttandev.wenttoschool.academic.AppAppearance
import com.ttandev.wenttoschool.core.GitHubUpdater
import com.ttandev.wenttoschool.core.UpdateCheckResult
import com.ttandev.wenttoschool.ecard.EcardQueryMode
import com.ttandev.wenttoschool.ecard.EcardStore
import com.ttandev.wenttoschool.ecard.EcardUiState
import com.ttandev.wenttoschool.shower.ShowerStore
import com.ttandev.wenttoschool.shower.ShowerUiState
import com.ttandev.wenttoschool.ui.theme.InsetGroupedRow
import com.ttandev.wenttoschool.ui.theme.InsetGroupedSection
import com.ttandev.wenttoschool.ui.theme.IosGlassTopBar
import com.ttandev.wenttoschool.ui.theme.IosSwitch
import com.ttandev.wenttoschool.ui.theme.LiquidGlassBox
import com.ttandev.wenttoschool.ui.theme.LocalWtsColors
import com.ttandev.wenttoschool.core.StudentGreeting
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Date
import java.util.Locale

@Composable
fun MineScreen(
    academicState: AcademicUiState,
    showerState: ShowerUiState,
    hasAvailableUpdate: Boolean = false,
    onRefreshAcademicAll: () -> Unit,
    onOpenAccountManagement: () -> Unit,
    onOpenDetailedSettings: () -> Unit,
    onOpenHelpFeedback: () -> Unit,
    onOpenVersion: () -> Unit,
    bottomBarPadding: PaddingValues
) {
    val colors = LocalWtsColors.current
    val jwxtLabel = if (academicState.isLoggedIn) {
        "教务：${academicState.timetable?.studentName?.ifEmpty { academicState.savedUsername } ?: academicState.savedUsername}"
    } else "教务：未登录"
    val quzhiLabel = if (showerState.isLoggedIn) "趣智校园：已登录" else "趣智校园：未登录"

    val updatedText = remember(academicState.timetable?.updatedAtMillis) {
        val ms = academicState.timetable?.updatedAtMillis ?: return@remember "未同步"
        SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(Date(ms))
    }

    var greetingTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            greetingTick++
        }
    }
    val greeting = remember(academicState.timetable?.studentName, greetingTick) {
        StudentGreeting.make(academicState.timetable?.studentName)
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
            text = greeting.text,
            color = colors.primaryText,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
        )

        // 账号管理入口
        InsetGroupedSection {
            InsetGroupedRow(
                title = "账号管理",
                subtitle = "$jwxtLabel · $quzhiLabel",
                icon = Icons.Rounded.Group,
                iconTint = colors.accentBlue,
                iconInSoftTile = true,
                showDivider = false,
                onClick = onOpenAccountManagement
            )
        }

        // 课表与教务（带实时刷新进度与结果反馈弹窗）
        InsetGroupedSection(title = "课表与教务") {
            InsetGroupedRow(
                title = if (academicState.isRefreshingAll) "正在同步教务数据…" else "刷新教务数据",
                titleColor = colors.accentBlue,
                icon = Icons.Rounded.Refresh,
                iconTint = colors.accentBlue,
                showChevron = false,
                onClick = if (!academicState.isRefreshingAll) onRefreshAcademicAll else null,
                trailing = if (academicState.isRefreshingAll) {
                    { CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp) }
                } else null
            )
            InsetGroupedRow(
                title = "本学期",
                value = academicState.timetable?.let { "${it.term} · ${it.totalWeeks} 周" } ?: "未同步",
                showChevron = false
            )
            InsetGroupedRow(
                title = "上次更新",
                value = updatedText,
                showChevron = false,
                showDivider = false
            )
        }

        // 更多设置
        InsetGroupedSection(title = "更多") {
            InsetGroupedRow(
                title = "详细设置",
                icon = Icons.Rounded.Settings,
                iconTint = colors.accentBlue,
                onClick = onOpenDetailedSettings
            )
            InsetGroupedRow(
                title = "帮助与反馈",
                icon = Icons.AutoMirrored.Rounded.HelpOutline,
                iconTint = colors.accentBlue,
                onClick = onOpenHelpFeedback
            )
            InsetGroupedRow(
                title = "关于上了个学",
                icon = Icons.Rounded.Info,
                iconTint = colors.accentBlue,
                showDivider = false,
                onClick = onOpenVersion,
                trailing = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (hasAvailableUpdate) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(colors.accentRed)
                            )
                        }
                        Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            color = colors.secondaryText,
                            fontSize = 15.sp
                        )
                    }
                }
            )
        }
    }
}

@Composable
fun AccountManagementScreen(
    academicState: AcademicUiState,
    showerState: ShowerUiState,
    ecardState: EcardUiState,
    onOpenJwxtLogin: () -> Unit,
    onLogoutJwxt: () -> Unit,
    onOpenQuzhiLogin: () -> Unit,
    onLogoutQuzhi: () -> Unit,
    onOpenEcardLogin: () -> Unit,
    onOpenEcardMode: () -> Unit,
    onUpdateEcardRoom: (String) -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalWtsColors.current
    var showRoomDialog by remember { mutableStateOf(false) }
    var roomDraft by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        IosGlassTopBar(title = "账号管理", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            InsetGroupedSection(title = "教务系统（广西制造工程职业技术学院）") {
                if (academicState.isLoggedIn) {
                    InsetGroupedRow(
                        title = academicState.timetable?.studentName?.ifEmpty { academicState.savedUsername }
                            ?: academicState.savedUsername,
                        subtitle = "学号 ${academicState.savedUsername}",
                        icon = Icons.Rounded.Badge,
                        iconTint = colors.accentBlue,
                        showChevron = false
                    )
                    InsetGroupedRow(
                        title = "退出教务账号",
                        titleColor = colors.accentRed,
                        icon = Icons.Rounded.Badge,
                        iconTint = colors.accentRed,
                        showChevron = false,
                        showDivider = false,
                        onClick = onLogoutJwxt
                    )
                } else {
                    InsetGroupedRow(
                        title = "登录教务系统",
                        subtitle = "同步课表、成绩与考试安排",
                        icon = Icons.Rounded.Badge,
                        iconTint = colors.accentBlue,
                        showDivider = false,
                        onClick = onOpenJwxtLogin
                    )
                }
            }

            InsetGroupedSection(title = "洗刷刷（趣智校园）") {
                if (showerState.isLoggedIn) {
                    InsetGroupedRow(
                        title = showerState.displayName.ifEmpty { showerState.telephone },
                        subtitle = "手机号 ${showerState.telephone}",
                        icon = Icons.Rounded.Shower,
                        iconTint = colors.accentGreen,
                        showChevron = false
                    )
                    InsetGroupedRow(
                        title = "退出趣智校园账号",
                        titleColor = colors.accentRed,
                        icon = Icons.Rounded.Shower,
                        iconTint = colors.accentRed,
                        showChevron = false,
                        showDivider = false,
                        onClick = onLogoutQuzhi
                    )
                } else {
                    InsetGroupedRow(
                        title = "登录趣智校园",
                        subtitle = "查看余额、使用热水器与账单补扣",
                        icon = Icons.Rounded.Shower,
                        iconTint = colors.accentGreen,
                        showDivider = false,
                        onClick = onOpenQuzhiLogin
                    )
                }
            }

            InsetGroupedSection(title = "缴费一卡通账号") {
                InsetGroupedRow(
                    title = "查询方式",
                    value = if (ecardState.queryMode == EcardQueryMode.PUBLIC) "免登录" else "登录查询",
                    onClick = onOpenEcardMode
                )
                if (ecardState.queryMode == EcardQueryMode.LOGIN) {
                    InsetGroupedRow(
                        title = "学号",
                        value = ecardState.username.ifEmpty { "未登录" },
                        showChevron = false
                    )
                }
                InsetGroupedRow(
                    title = "宿舍号",
                    value = ecardState.roomNo.ifEmpty { "未设置" },
                    showDivider = false,
                    onClick = {
                        roomDraft = ecardState.roomNo
                        showRoomDialog = true
                    }
                )
            }
            Spacer(Modifier.height(100.dp))
        }
    }

    if (showRoomDialog) {
        AlertDialog(
            onDismissRequest = { showRoomDialog = false },
            title = { Text("修改宿舍号", fontWeight = FontWeight.Bold) },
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
                ) { Text("保存并查询") }
            },
            dismissButton = {
                TextButton(onClick = { showRoomDialog = false }) { Text("取消") }
            }
        )
    }
}

@Composable
fun DetailedSettingsScreen(
    academicStore: AcademicStore,
    showerStore: ShowerStore,
    ecardStore: EcardStore,
    state: AcademicUiState,
    showerState: ShowerUiState,
    ecardState: EcardUiState,
    backdrop: Backdrop?,
    onOpenWidgetSettings: () -> Unit,
    onShowToast: (String) -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalWtsColors.current
    val context = LocalContext.current
    val dateFmt = remember { DateTimeFormatter.ofPattern("yyyy年M月d日") }
    val currentMonday = state.timetable?.firstMonday
    val autoMonday = state.autoFirstMonday ?: currentMonday
    val firstMondayValue = when {
        currentMonday == null -> "未设置"
        state.isFirstMondayAuto -> "自动"
        else -> currentMonday.format(dateFmt)
    }
    var showFirstMondayDialog by remember { mutableStateOf(false) }
    var appearanceMenuExpanded by remember { mutableStateOf(false) }
    var widgetModeMenuExpanded by remember { mutableStateOf(false) }
    val widgetModes = remember { listOf("智能切换", "始终下节课", "精简列表") }
    val localBackdrop = rememberLayerBackdrop()

    // 「用水状态通知」：Android 13+ 需要运行时授权，被拒后引导到系统设置
    var notifyGranted by remember { mutableStateOf(notificationsAllowed(context)) }
    val notifyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notifyGranted = granted
        showerStore.setNotifyEnabled(granted)
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) notifyGranted = notificationsAllowed(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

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
            IosGlassTopBar(title = "详细设置", onBack = onBack)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                InsetGroupedSection(title = "课表设置") {
                    InsetGroupedRow(
                        title = "第一周周一",
                        value = firstMondayValue,
                        icon = Icons.Rounded.CalendarToday,
                        iconTint = colors.accentBlue,
                        showDivider = false,
                        onClick = if (currentMonday != null) {
                            { showFirstMondayDialog = true }
                        } else null
                    )
                }

                InsetGroupedSection(
                    title = "打开时静默刷新",
                    footer = "关闭后只能手动刷新"
                ) {
                    InsetGroupedRow(
                        title = "教务课程表",
                        icon = Icons.Rounded.Refresh,
                        iconTint = colors.accentBlue,
                        showChevron = false,
                        trailing = {
                            IosSwitch(
                                checked = state.silentRefresh,
                                onCheckedChange = { academicStore.setSilentRefresh(it) }
                            )
                        }
                    )
                    InsetGroupedRow(
                        title = "趣智校园余额",
                        icon = Icons.Rounded.Shower,
                        iconTint = colors.accentGreen,
                        showChevron = false,
                        trailing = {
                            IosSwitch(
                                checked = showerState.silentRefreshBalance,
                                onCheckedChange = { showerStore.setSilentRefreshBalance(it) }
                            )
                        }
                    )
                    InsetGroupedRow(
                        title = "宿舍电费",
                        icon = Icons.Rounded.AutoAwesome,
                        iconTint = colors.accentOrange,
                        showChevron = false,
                        showDivider = false,
                        trailing = {
                            IosSwitch(
                                checked = ecardState.silentRefreshEnabled,
                                onCheckedChange = { checked ->
                                    ecardStore.setSilentRefreshEnabled(checked)
                                }
                            )
                        }
                    )
                }

                InsetGroupedSection(title = "外观与个性化") {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        InsetGroupedRow(
                            title = "外观主题",
                            icon = Icons.Rounded.Contrast,
                            iconTint = colors.accentBlue,
                            showChevron = false,
                            onClick = { appearanceMenuExpanded = !appearanceMenuExpanded },
                            trailing = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable { appearanceMenuExpanded = !appearanceMenuExpanded }
                                ) {
                                    Text(state.appearance.label, color = colors.secondaryText, fontSize = 15.sp)
                                    Spacer(Modifier.width(2.dp))
                                    Icon(Icons.Rounded.UnfoldMore, contentDescription = null, tint = colors.secondaryText, modifier = Modifier.size(16.dp))
                                }
                            }
                        )
                        androidx.compose.animation.AnimatedVisibility(
                            visible = appearanceMenuExpanded,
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
                                .padding(top = 52.dp, end = 20.dp)
                        ) {
                            LiquidGlassBox(
                                backdrop = localBackdrop,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.width(184.dp)
                            ) {
                                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                    AppAppearance.entries.forEachIndexed { idx, mode ->
                                        val selected = state.appearance == mode
                                        val modeIcon = when (mode) {
                                            AppAppearance.SYSTEM -> Icons.Rounded.Contrast
                                            AppAppearance.LIGHT -> Icons.Rounded.LightMode
                                            AppAppearance.DARK -> Icons.Rounded.DarkMode
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    academicStore.setAppearance(mode)
                                                    appearanceMenuExpanded = false
                                                }
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = modeIcon,
                                                contentDescription = null,
                                                tint = if (selected) colors.accentBlue else colors.primaryText,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Text(
                                                text = mode.label,
                                                color = if (selected) colors.accentBlue else colors.primaryText,
                                                fontSize = 15.sp,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (selected) {
                                                Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        if (idx < AppAppearance.entries.lastIndex) {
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
                    InsetGroupedRow(
                        title = "显示洗浴消费趋势",
                        showChevron = false,
                        trailing = {
                            IosSwitch(
                                checked = showerState.showSpendingTrend,
                                onCheckedChange = { showerStore.setShowSpendingTrend(it) }
                            )
                        }
                    )
                    InsetGroupedRow(
                        title = "小组件",
                        icon = Icons.Rounded.AutoAwesome,
                        iconTint = colors.accentBlue,
                        showDivider = false,
                        onClick = onOpenWidgetSettings
                    )
                }

                InsetGroupedSection(
                    title = "通知",
                    footer = "关闭后用水期间不再显示通知栏计时与「停止用水」按钮，App 退到后台时可能被系统回收。"
                ) {
                    InsetGroupedRow(
                        title = "用水状态通知",
                        icon = Icons.Rounded.Notifications,
                        iconTint = colors.accentRed,
                        showChevron = false,
                        showDivider = !notifyGranted,
                        trailing = {
                            IosSwitch(
                                checked = showerState.notifyEnabled,
                                onCheckedChange = { checked ->
                                    when {
                                        !checked -> showerStore.setNotifyEnabled(false)
                                        notifyGranted -> showerStore.setNotifyEnabled(true)
                                        else -> notifyLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }
                            )
                        }
                    )
                    if (!notifyGranted) {
                        InsetGroupedRow(
                            title = "前往系统设置开启通知",
                            showDivider = false,
                            onClick = {
                                context.startActivity(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                )
                            }
                        )
                    }
                }

                InsetGroupedSection(
                    title = "桌面小组件",
                    footer = "长按桌面空白处 → 添加小组件 → 搜索「上了个学」添加今日课表小组件"
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        InsetGroupedRow(
                            title = "课表小组件显示",
                            showChevron = false,
                            showDivider = false,
                            onClick = { widgetModeMenuExpanded = !widgetModeMenuExpanded },
                            trailing = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable { widgetModeMenuExpanded = !widgetModeMenuExpanded }
                                ) {
                                    Text(
                                        text = widgetModes.getOrElse(state.widgetMode) { "智能切换" },
                                        color = colors.secondaryText,
                                        fontSize = 15.sp
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Icon(Icons.Rounded.UnfoldMore, contentDescription = null, tint = colors.secondaryText, modifier = Modifier.size(16.dp))
                                }
                            }
                        )
                        androidx.compose.animation.AnimatedVisibility(
                            visible = widgetModeMenuExpanded,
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
                                .padding(top = 52.dp, end = 20.dp)
                        ) {
                            LiquidGlassBox(
                                backdrop = localBackdrop,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.width(184.dp)
                            ) {
                                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                    widgetModes.forEachIndexed { idx, label ->
                                        val selected = state.widgetMode == idx
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    academicStore.setWidgetMode(idx)
                                                    widgetModeMenuExpanded = false
                                                }
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = label,
                                                color = if (selected) colors.accentBlue else colors.primaryText,
                                                fontSize = 15.sp,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (selected) {
                                                Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        if (idx < widgetModes.lastIndex) {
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
                Spacer(Modifier.height(100.dp))
            }
        }

        // 浮窗展开时的透明遮罩：点击空白处收起
        if (appearanceMenuExpanded || widgetModeMenuExpanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        appearanceMenuExpanded = false
                        widgetModeMenuExpanded = false
                    }
            )
        }
    }

    if (showFirstMondayDialog && currentMonday != null && autoMonday != null) {
        var useAuto by remember(showFirstMondayDialog) { mutableStateOf(state.isFirstMondayAuto) }
        var selection by remember(showFirstMondayDialog) { mutableStateOf(currentMonday) }

        AlertDialog(
            onDismissRequest = { showFirstMondayDialog = false },
            title = { Text("学期第一周", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.groupedBackground)
                            .clickable {
                                useAuto = true
                                selection = autoMonday
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("自动识别", color = colors.primaryText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text("按学年学期推算：${autoMonday.format(dateFmt)}", color = colors.secondaryText, fontSize = 12.sp)
                        }
                        Icon(
                            imageVector = if (useAuto) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (useAuto) colors.accentBlue else colors.secondaryText.copy(alpha = 0.5f),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    HorizontalDivider(color = colors.separator, thickness = 0.5.dp)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.groupedBackground)
                            .clickable {
                                DatePickerDialog(
                                    context,
                                    { _, y, m, d ->
                                        val picked = LocalDate.of(y, m + 1, d)
                                        selection = picked.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                                        useAuto = false
                                    },
                                    selection.year,
                                    selection.monthValue - 1,
                                    selection.dayOfMonth
                                ).show()
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, tint = colors.accentOrange, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("手动校准日期", color = colors.primaryText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text("已选周一：${selection.format(dateFmt)}（点击重选）", color = colors.secondaryText, fontSize = 12.sp)
                        }
                        Icon(
                            imageVector = if (!useAuto) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (!useAuto) colors.accentBlue else colors.secondaryText.copy(alpha = 0.5f),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Text(
                        text = "「第一周周一」决定第几周的计算起点，改错会让所有周次整体偏移。\n" +
                            if (useAuto) "当前使用自动识别。点「手动校准日期」可切换为手动校准，点「完成」后生效。"
                            else "手动校准已选中：选任意一天都会自动对齐到所在周的周一，点「完成」后生效。",
                        color = colors.secondaryText,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (useAuto) academicStore.resetFirstMondayToAuto()
                    else academicStore.updateFirstMonday(selection)
                    showFirstMondayDialog = false
                }) { Text("完成", fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showFirstMondayDialog = false }) { Text("取消") }
            }
        )
    }
}

@Composable
fun HelpFeedbackScreen(
    onOpenLogs: () -> Unit,
    onOpenContactUs: () -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalWtsColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        IosGlassTopBar(title = "帮助与反馈", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            InsetGroupedSection(
                footer = "遇到问题时，可先进入「运行日志」导出脱敏日志文件，再通过「联系我们」发送给开发者排查。"
            ) {
                InsetGroupedRow(
                    title = "运行日志",
                    titleColor = colors.accentBlue,
                    icon = Icons.Rounded.Description,
                    iconTint = colors.accentBlue,
                    onClick = onOpenLogs
                )
                InsetGroupedRow(
                    title = "联系我们",
                    icon = Icons.Rounded.MailOutline,
                    iconTint = colors.accentBlue,
                    showDivider = false,
                    onClick = onOpenContactUs
                )
            }
        }
    }
}

@Composable
fun ContactUsScreen(onBack: () -> Unit) {
    val colors = LocalWtsColors.current
    val context = LocalContext.current
    val email = "ttandev@126.com"
    val qrUrl = "https://ttan-tpo.oss-cn-shenzhen.aliyuncs.com/wechatqrcodeJPG"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        IosGlassTopBar(title = "联系我们", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(shape = RoundedCornerShape(24.dp), color = colors.cardBackground, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("微信联系作者", color = colors.primaryText, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    AsyncImage(
                        model = qrUrl,
                        contentDescription = "微信二维码",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(220.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Text("扫码添加微信反馈问题或建议", color = colors.secondaryText, fontSize = 13.sp)
                }
            }

            InsetGroupedSection(title = "电子邮箱") {
                InsetGroupedRow(
                    title = email,
                    subtitle = "点击直接调起系统邮件发送",
                    icon = Icons.Rounded.Email,
                    iconTint = colors.accentBlue,
                    showDivider = false,
                    onClick = {
                        val intent = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:$email?subject=${Uri.encode("上了个学（Android）反馈")}")
                        }
                        runCatching { context.startActivity(intent) }
                    }
                )
            }
            Spacer(Modifier.height(100.dp))
        }
    }
}

@Composable
fun VersionScreen(
    onOpenPrivacy: () -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalWtsColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var checking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf(GitHubUpdater.state.value.latestAvailable) }
    var statusText by remember {
        mutableStateOf(
            GitHubUpdater.state.value.displayLatestVersion?.let { "发现新版本 v$it" }
        )
    }
    var downloading by remember { mutableStateOf(false) }
    var downloadSourceLabel by remember { mutableStateOf("") }
    var progress by remember { mutableFloatStateOf(0f) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }

    // 每次进入版本页都强制静默刷新一次（不弹新版本弹窗），保证页面上的版本号、更新日志与下载链接是最新的
    LaunchedEffect(Unit) {
        GitHubUpdater.checkSilentlyIfNeeded(context, force = true, allowPopup = false)
        GitHubUpdater.state.value.latestAvailable?.let { info ->
            result = info
            statusText = if (info.hasUpdate) {
                "发现新版本 v${info.latestVersion}"
            } else {
                "当前已是最新版本（v${info.currentVersion}）"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        IosGlassTopBar(title = "关于上了个学", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 顶部应用图标卡片
            Surface(shape = RoundedCornerShape(24.dp), color = colors.cardBackground, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.app_icon),
                        contentDescription = "上了个学",
                        modifier = Modifier
                            .size(76.dp)
                            .clip(RoundedCornerShape(18.dp))
                    )
                    Spacer(Modifier.height(2.dp))
                    Text("上了个学", color = colors.primaryText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", color = colors.secondaryText, fontSize = 14.sp)
                }
            }

            // 应用信息
            InsetGroupedSection(title = "应用信息") {
                InsetGroupedRow(title = "作者", value = "TTan", showChevron = false)
                InsetGroupedRow(
                    title = "当前版本",
                    value = "v${BuildConfig.VERSION_NAME}",
                    showChevron = false
                )
                InsetGroupedRow(
                    title = "隐私说明",
                    showChevron = true,
                    showDivider = false,
                    onClick = onOpenPrivacy
                )
            }

            // 检查更新按钮卡片
            InsetGroupedSection(
                footer = statusText ?: "通过 GitHub Releases 检测新版本，发现新版本后可直接下载 APK 安装更新。"
            ) {
                InsetGroupedRow(
                    title = "检查更新",
                    titleColor = colors.accentBlue,
                    icon = Icons.Rounded.Refresh,
                    iconTint = colors.accentBlue,
                    showChevron = false,
                    showDivider = false,
                    onClick = if (!checking && !downloading) {
                        {
                            checking = true
                            statusText = "正在检测更新…"
                            scope.launch {
                                val res = GitHubUpdater.checkLatest()
                                checking = false
                                res.onSuccess { info ->
                                    GitHubUpdater.applyCheckResult(context, info, allowPopup = false)
                                    result = info
                                    statusText = if (info.hasUpdate) {
                                        "发现新版本 v${info.latestVersion}"
                                    } else {
                                        "当前已是最新版本（v${info.currentVersion}）"
                                    }
                                }.onFailure {
                                    statusText = "检测失败：${it.message}"
                                }
                            }
                        }
                    } else null,
                    trailing = if (checking) {
                        { CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp) }
                    } else null
                )
            }

            result?.takeIf { it.hasUpdate }?.let { update ->
                Surface(shape = RoundedCornerShape(24.dp), color = colors.cardBackground, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("发现新版本 v${update.latestVersion}", color = colors.primaryText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        if (update.releaseNotes.isNotBlank()) {
                            Text(update.releaseNotes, color = colors.secondaryText, fontSize = 13.sp)
                        }
                        if (downloading) {
                            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                            Text(
                                text = "正在通过${downloadSourceLabel}下载 ${(progress * 100).toInt()}%…",
                                color = colors.secondaryText,
                                fontSize = 12.sp
                            )
                            OutlinedButton(
                                onClick = {
                                    downloadJob?.cancel()
                                    downloadJob = null
                                    GitHubUpdater.cancelActiveDownload(context)
                                    downloading = false
                                    progress = 0f
                                    statusText = "已取消更新，未完成的安装包缓存已清理"
                                },
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("取消更新", color = colors.accentRed)
                            }
                        } else {
                            fun startDownload(url: String, sourceLabel: String) {
                                downloading = true
                                downloadSourceLabel = sourceLabel
                                progress = 0f
                                statusText = "正在通过${sourceLabel}下载 v${update.latestVersion}…"
                                downloadJob = scope.launch {
                                    try {
                                        val dl = GitHubUpdater.downloadAndInstallApk(
                                            context = context,
                                            url = url,
                                            version = update.latestVersion,
                                            onProgress = { progress = it }
                                        )
                                        downloading = false
                                        downloadJob = null
                                        dl.onFailure { statusText = "下载/安装失败：${it.message}" }
                                    } catch (_: CancellationException) {
                                        downloading = false
                                        downloadJob = null
                                    }
                                }
                            }

                            Button(
                                onClick = { startDownload(GitHubUpdater.OSS_MIRROR_1_URL, "国内高速更新 1") },
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("国内高速更新 1")
                            }

                            if (!update.apkDownloadUrl.isNullOrEmpty()) {
                                OutlinedButton(
                                    onClick = { startDownload(update.apkDownloadUrl, "GitHub 更新") },
                                    shape = CircleShape,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("GitHub 更新")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.htmlUrl)))
                                        }
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("前往 GitHub Release 页面")
                                }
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
fun PrivacyNoticeScreen(onBack: () -> Unit) {
    val colors = LocalWtsColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        IosGlassTopBar(title = "隐私说明", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            PrivacyNoticeBlock(
                title = "账号与凭证存储",
                body = "教务系统、趣智校园与缴费一卡通的账号密码及登录凭证仅加密保存在本机安全存储（Android Keystore）中，用于课表、成绩、考试、校园用水与宿舍电费查询，不会上传至任何第三方服务器。退出登录或关闭「记住密码」时将立即清除对应凭证。"
            )
            PrivacyNoticeBlock(
                title = "数据直连与免登录查询",
                body = "教务数据、趣智校园及登录模式下的宿舍电费均由本机直连对应服务；选择「宿舍电费 · 免登录」时，仅向同学维护的公开查询接口提交你填写的宿舍号以获取剩余电量，不包含个人学号或身份信息。"
            )
            PrivacyNoticeBlock(
                title = "设备权限与本地日志",
                body = "蓝牙与相机权限仅用于搜索、扫码绑定与控制校园热水器；应用运行日志仅保存在本机，仅在你主动点击导出时由你自行分享。"
            )
            PrivacyNoticeBlock(
                title = "桌面小组件与版本检查",
                body = "桌面小组件仅读取本机同步的课表、电量与设备状态快照，不保存任何账号密码；检查更新仅请求公开的 GitHub Releases 信息。"
            )
            Spacer(Modifier.height(60.dp))
        }
    }
}

@Composable
private fun PrivacyNoticeBlock(title: String, body: String) {
    val colors = LocalWtsColors.current
    InsetGroupedSection(title = title) {
        Text(
            text = body,
            color = colors.secondaryText,
            fontSize = 14.sp,
            lineHeight = 21.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        )
    }
}

private fun notificationsAllowed(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
