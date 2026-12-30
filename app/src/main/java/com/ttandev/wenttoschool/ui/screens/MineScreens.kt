package com.ttandev.wenttoschool.ui.screens

import android.Manifest
import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shower
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Icon
import com.ttandev.wenttoschool.ui.theme.Text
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiHorizontalDivider
import ui.feice.mochi.basic.MochiProgressBar
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.effect.glass.MochiBackdrop
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import com.ttandev.wenttoschool.BuildConfig
import com.ttandev.wenttoschool.R
import com.ttandev.wenttoschool.academic.AcademicStore
import com.ttandev.wenttoschool.academic.AcademicUiState
import com.ttandev.wenttoschool.academic.AppAppearance
import com.ttandev.wenttoschool.core.GitHubUpdater
import com.ttandev.wenttoschool.core.ReleaseHistoryItem
import com.ttandev.wenttoschool.core.UpdateCheckResult
import com.ttandev.wenttoschool.ecard.EcardQueryMode
import com.ttandev.wenttoschool.ecard.EcardStore
import com.ttandev.wenttoschool.ecard.EcardUiState
import com.ttandev.wenttoschool.shower.ShowerStore
import com.ttandev.wenttoschool.shower.ShowerUiState
import com.ttandev.wenttoschool.ui.AppRoute
import com.ttandev.wenttoschool.ui.theme.InsetGroupedRow
import com.ttandev.wenttoschool.ui.theme.InsetGroupedSection
import com.ttandev.wenttoschool.ui.theme.IosGlassTopBar
import com.ttandev.wenttoschool.ui.theme.IosSwitch
import com.ttandev.wenttoschool.ui.theme.GlassOptionOverlay
import com.ttandev.wenttoschool.ui.theme.LocalWtsColors
import com.ttandev.wenttoschool.core.StudentGreeting
import kotlinx.collections.immutable.persistentListOf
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.WaterDrop
import com.ttandev.wenttoschool.ui.theme.WtsIcons

@Composable
private fun AcademicRefreshRow(
    title: String,
    isRefreshing: Boolean,
    isSilentRefreshing: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalWtsColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable(enabled = !isRefreshing && !isSilentRefreshing, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .alpha(if (isRefreshing || isSilentRefreshing) 0.45f else 1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                tint = colors.accentBlue,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.weight(1f))
            if (isRefreshing) {
                MochiActivityIndicator(size = 18.dp, color = colors.accentBlue)
            }
            Text(
                text = title,
                color = if (isSilentRefreshing) colors.secondaryText else colors.accentBlue,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
        MochiHorizontalDivider(
            color = colors.separator,
            thickness = 0.5.dp,
            modifier = Modifier.padding(start = 16.dp)
        )
    }
}

@Composable
private fun AcademicTermRow(
    title: String,
    value: String,
    showDivider: Boolean
) {
    val colors = LocalWtsColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                color = colors.primaryText,
                fontSize = 16.sp,
                maxLines = 1
            )
            Text(
                text = value,
                color = colors.secondaryText,
                fontSize = 14.sp,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        if (showDivider) {
            MochiHorizontalDivider(
                color = colors.separator,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 16.dp)
            )
        }
    }
}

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
    onNavigateFromSearch: (List<AppRoute>, String?) -> Unit,
    bottomBarPadding: PaddingValues,
    onShowToast: (String) -> Unit = {}
) {
    val colors = LocalWtsColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val searchFocusRequester = remember { FocusRequester() }

    var isSearching by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchHistory by remember { mutableStateOf(MineSearchHistory.load(context)) }

    val searchMatches = remember(searchQuery) {
        MineSearchIndex.search(searchQuery)
    }

    fun closeSearchSmoothly() {
        focusManager.clearFocus()
        keyboardController?.hide()
        scope.launch {
            delay(70L)
            isSearching = false
            searchQuery = ""
        }
    }

    BackHandler(enabled = isSearching) {
        closeSearchSmoothly()
    }

    LaunchedEffect(isSearching) {
        if (isSearching) {
            searchHistory = MineSearchHistory.load(context)
            delay(110L)
            runCatching { searchFocusRequester.requestFocus() }
            keyboardController?.show()
        }
    }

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
            .padding(horizontal = 16.dp)
            .padding(top = 14.dp)
    ) {
        // 顶部栏：与 iOS 同步的单胶囊横向扩张设计（关闭按钮内置在搜索框右侧）
        val greetingAlpha by animateFloatAsState(
            targetValue = if (isSearching) 0f else 1f,
            animationSpec = tween(160),
            label = "mineGreetingAlpha"
        )
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            val pillWidth by animateDpAsState(
                targetValue = if (isSearching) maxWidth else 36.dp,
                animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
                label = "mineSearchPillWidth"
            )
            val pillHeight by animateDpAsState(
                targetValue = if (isSearching) 42.dp else 36.dp,
                animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
                label = "mineSearchPillHeight"
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(greetingAlpha),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = greeting.text,
                    color = colors.primaryText,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(48.dp))
            }

            Row(
                modifier = Modifier
                    .width(pillWidth)
                    .height(pillHeight)
                    .clip(CircleShape)
                    .background(colors.cardBackground)
                    .border(0.6.dp, colors.separator, CircleShape)
                    .then(
                        if (!isSearching) {
                            Modifier.clickable { isSearching = true }
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = if (isSearching) 14.dp else 0.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (isSearching) Arrangement.Start else Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "搜索设置",
                    tint = if (isSearching) colors.secondaryText else colors.primaryText,
                    modifier = Modifier.size(if (isSearching) 18.dp else 19.dp)
                )
                if (isSearching) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "搜索设置与功能",
                                color = colors.secondaryText,
                                fontSize = 15.sp,
                                maxLines = 1
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = colors.primaryText,
                                fontSize = 15.sp
                            ),
                            cursorBrush = SolidColor(colors.accentBlue),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    val q = searchQuery.trim()
                                    if (q.isNotEmpty()) {
                                        searchHistory = MineSearchHistory.record(context, q)
                                    }
                                    keyboardController?.hide()
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchFocusRequester)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable { closeSearchSmoothly() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "关闭搜索",
                            tint = colors.secondaryText,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        if (isSearching) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = bottomBarPadding.calculateBottomPadding() + 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val trimmed = searchQuery.trim()
                if (trimmed.isEmpty()) {
                    if (searchHistory.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "近期搜索",
                                color = colors.primaryText,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "清除",
                                color = colors.accentBlue,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { searchHistory = MineSearchHistory.clear(context) }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        InsetGroupedSection {
                            searchHistory.forEachIndexed { idx, item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            searchHistory = MineSearchHistory.record(context, item)
                                            searchQuery = item
                                        }
                                        .padding(horizontal = 16.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item,
                                        color = colors.primaryText,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "↖",
                                        color = colors.secondaryText,
                                        fontSize = 15.sp,
                                        modifier = Modifier.padding(start = 10.dp)
                                    )
                                }
                                if (idx < searchHistory.lastIndex) {
                                    MochiHorizontalDivider(
                                        color = colors.separator,
                                        thickness = 0.5.dp,
                                        modifier = Modifier.padding(start = 16.dp)
                                    )
                                }
                            }
                        }
                    }
                } else if (searchMatches.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 64.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "未找到「$trimmed」相关设置",
                            color = colors.secondaryText,
                            fontSize = 14.sp
                        )
                    }
                } else {
                    InsetGroupedSection {
                        searchMatches.forEachIndexed { idx, match ->
                            val entry = match.entry
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        searchHistory = MineSearchHistory.record(context, trimmed)
                                        isSearching = false
                                        searchQuery = ""
                                        keyboardController?.hide()
                                        onNavigateFromSearch(entry.route, entry.anchor)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (entry.icon != null) {
                                    val tint = entry.iconTint?.invoke(colors) ?: colors.accentBlue
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(tint.copy(alpha = 0.12f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = entry.icon,
                                            contentDescription = null,
                                            tint = tint,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = MineSearchIndex.highlightedAnnotatedString(
                                            text = entry.title,
                                            rawQuery = trimmed,
                                            baseColor = colors.primaryText,
                                            highlightColor = colors.accentBlue
                                        ),
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = MineSearchIndex.highlightedAnnotatedString(
                                            text = entry.breadcrumb,
                                            rawQuery = trimmed,
                                            baseColor = colors.secondaryText,
                                            highlightColor = colors.accentBlue
                                        ),
                                        fontSize = 12.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (idx < searchMatches.lastIndex) {
                                MochiHorizontalDivider(
                                    color = colors.separator,
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(start = 16.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = bottomBarPadding.calculateBottomPadding() + 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // 3D 金属学生等级卡（标题下方、账号管理上方，可在详细设置中自由开关）
                if (academicState.showStudentLevelCard && academicState.timetable != null) {
                    val levelInfo = remember(
                        academicState.timetable.enrollmentDate,
                        academicState.timetable.gender,
                        academicState.timetable.studentNo,
                        academicState.timetable.firstMondayEpochDay,
                        academicState.timetable.slots.size
                    ) {
                        StudentLevelInfo.from(academicState.timetable)
                    }
                    StudentLevelCard(info = levelInfo)
                }

                // 账号管理入口
                InsetGroupedSection {
                    InsetGroupedRow(
                        title = MinePageRegistry.account.title,
                        subtitle = "$jwxtLabel · $quzhiLabel",
                        icon = MinePageRegistry.account.icon,
                        iconTint = MinePageRegistry.account.iconTint?.invoke(colors) ?: colors.accentBlue,
                        iconInSoftTile = true,
                        showDivider = false,
                        onClick = onOpenAccountManagement
                    )
                }

                // 课表与教务（带实时刷新进度与结果反馈弹窗）
                InsetGroupedSection(title = "课表与教务") {
                    val academicBusy = academicState.isRefreshingAll ||
                        academicState.isRefreshingTimetable ||
                        academicState.isRefreshingGrades ||
                        academicState.isRefreshingExams
                    val academicSilentRefreshing = !academicBusy && academicState.isRefreshingSilently
                    AcademicRefreshRow(
                        title = when {
                            academicBusy -> "正在同步教务数据"
                            academicSilentRefreshing -> "正在后台更新"
                            else -> "刷新教务数据"
                        },
                        isRefreshing = academicBusy,
                        isSilentRefreshing = academicSilentRefreshing,
                        onClick = onRefreshAcademicAll
                    )
                    AcademicTermRow(
                        title = "本学期",
                        value = academicState.timetable?.let { "${it.term} · ${it.totalWeeks} 周" } ?: "未同步",
                        showDivider = true
                    )
                    AcademicTermRow(
                        title = "上次更新",
                        value = updatedText,
                        showDivider = false
                    )
                }

                // 更多设置
                InsetGroupedSection(title = "更多") {
                    InsetGroupedRow(
                        title = MinePageRegistry.settings.title,
                        icon = MinePageRegistry.settings.icon,
                        iconTint = MinePageRegistry.settings.iconTint?.invoke(colors) ?: colors.accentBlue,
                        onClick = onOpenDetailedSettings
                    )
                    InsetGroupedRow(
                        title = MinePageRegistry.help.title,
                        icon = MinePageRegistry.help.icon,
                        iconTint = MinePageRegistry.help.iconTint?.invoke(colors) ?: colors.accentBlue,
                        onClick = onOpenHelpFeedback
                    )
                    InsetGroupedRow(
                        title = MinePageRegistry.about.title,
                        icon = MinePageRegistry.about.icon,
                        iconTint = MinePageRegistry.about.iconTint?.invoke(colors) ?: colors.accentBlue,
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
    val scrollState = rememberScrollState()
    var showRoomDialog by remember { mutableStateOf(false) }
    var roomDraft by remember { mutableStateOf("") }
    var showLogoutJwxtConfirm by remember { mutableStateOf(false) }
    var showLogoutQuzhiConfirm by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        IosGlassTopBar(title = MinePageRegistry.account.title, onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            InsetGroupedSection(title = AccountRegistry.jwxt.title) {
                Box(modifier = Modifier.fillMaxWidth().mineSearchTarget(AccountRegistry.jwxt.uiAnchor, scrollState)) {
                    Column {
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
                                onClick = { showLogoutJwxtConfirm = true }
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
                }
            }

            InsetGroupedSection(title = AccountRegistry.quzhi.title) {
                Box(modifier = Modifier.fillMaxWidth().mineSearchTarget(AccountRegistry.quzhi.uiAnchor, scrollState)) {
                    Column {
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
                                onClick = { showLogoutQuzhiConfirm = true }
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
                }
            }

            InsetGroupedSection(title = "缴费一卡通账号") {
                InsetGroupedRow(
                    title = AccountRegistry.ecardMode.title,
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
                Box(modifier = Modifier.fillMaxWidth().mineSearchTarget(AccountRegistry.ecardRoom.uiAnchor, scrollState)) {
                    InsetGroupedRow(
                        title = AccountRegistry.ecardRoom.title,
                        value = ecardState.roomNo.ifEmpty { "未设置" },
                        showDivider = false,
                        onClick = {
                            roomDraft = ecardState.roomNo
                            showRoomDialog = true
                        }
                    )
                }
            }
            Spacer(Modifier.height(100.dp))
        }
    }

    if (showRoomDialog) {
        MochiDialog(
            visible = true,
            onDismissRequest = { showRoomDialog = false },
            title = "修改宿舍号",
            dismissOnOutsideTap = true,
            actions = persistentListOf(
                MochiDialogAction(
                    label = "保存并查询",
                    role = MochiDialogActionRole.Primary,
                    enabled = roomDraft.isNotBlank(),
                    onClick = {
                        val r = roomDraft.trim()
                        showRoomDialog = false
                        if (r.isNotEmpty()) onUpdateEcardRoom(r)
                    }
                ),
                MochiDialogAction(label = "取消", role = MochiDialogActionRole.Cancel)
            ),
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("请输入宿舍楼栋与房间号，例如 1-101", fontSize = 13.sp, color = colors.secondaryText)
                    MochiTextField(
                        value = roomDraft,
                        onValueChange = { roomDraft = it },
                        placeholder = "如 1-101",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        )
    }

    if (showLogoutJwxtConfirm) {
        MochiDialog(
            visible = true,
            onDismissRequest = { showLogoutJwxtConfirm = false },
            title = "退出教务账号",
            message = "退出后课表、成绩与考试安排会保留，重新登录需再次输入学号和密码，确定退出吗？",
            dismissOnOutsideTap = true,
            actions = persistentListOf(
                MochiDialogAction(
                    label = "退出",
                    role = MochiDialogActionRole.Destructive,
                    onClick = {
                        showLogoutJwxtConfirm = false
                        onLogoutJwxt()
                    }
                ),
                MochiDialogAction(label = "取消", role = MochiDialogActionRole.Cancel)
            )
        )
    }

    if (showLogoutQuzhiConfirm) {
        MochiDialog(
            visible = true,
            onDismissRequest = { showLogoutQuzhiConfirm = false },
            title = "退出趣智校园账号",
            message = "退出后需重新登录才能查看余额、使用热水器与账单补扣，确定退出吗？",
            dismissOnOutsideTap = true,
            actions = persistentListOf(
                MochiDialogAction(
                    label = "退出",
                    role = MochiDialogActionRole.Destructive,
                    onClick = {
                        showLogoutQuzhiConfirm = false
                        onLogoutQuzhi()
                    }
                ),
                MochiDialogAction(label = "取消", role = MochiDialogActionRole.Cancel)
            )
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
    backdrop: MochiBackdrop?,
    onOpenTimetableAppearance: () -> Unit,
    onOpenLevelCardSettings: () -> Unit,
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
        currentMonday == null -> if (state.isLoggedIn) "未设置" else "未登录教务"
        state.isFirstMondayAuto -> "自动"
        else -> currentMonday.format(dateFmt)
    }
    var showFirstMondayDialog by remember { mutableStateOf(false) }
    var appearanceMenuExpanded by remember { mutableStateOf(false) }
    var appearanceAnchor by remember { mutableStateOf<Rect?>(null) }
    var settingsRootBounds by remember { mutableStateOf(Rect.Zero) }
    val localBackdrop = rememberMochiBackdrop()
    val scrollState = rememberScrollState()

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
            .onGloballyPositioned { settingsRootBounds = it.boundsInRoot() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .mochiBackdropSource(localBackdrop)
        ) {
            IosGlassTopBar(title = "详细设置", onBack = onBack)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                DetailedSettingsRegistry.sections.forEach { section ->
                    InsetGroupedSection(title = section.title, footer = section.footer) {
                        section.items.forEachIndexed { index, item ->
                            val isLastStandardRow = index == section.items.lastIndex
                            val hasNotifyExtraRow = item.id == DetailedSettingId.NOTIFY && !notifyGranted
                            val showDivider = !isLastStandardRow || hasNotifyExtraRow
                            val iconTint = item.iconTint(colors)
                            var rowModifier = Modifier
                                .fillMaxWidth()
                                .mineSearchTarget(item.id.key, scrollState)
                            if (item.id == DetailedSettingId.APPEARANCE) {
                                rowModifier = rowModifier.onGloballyPositioned { appearanceAnchor = it.boundsInRoot() }
                            }
                            Box(modifier = rowModifier) {
                                when (item.id) {
                                    DetailedSettingId.FIRST_WEEK -> InsetGroupedRow(
                                        title = item.title,
                                        value = firstMondayValue,
                                        icon = item.icon,
                                        iconTint = iconTint,
                                        showDivider = showDivider,
                                        onClick = if (currentMonday != null) {
                                            { showFirstMondayDialog = true }
                                        } else null
                                    )

                                    DetailedSettingId.SILENT_TIMETABLE -> InsetGroupedRow(
                                        title = item.title,
                                        icon = item.icon,
                                        iconTint = iconTint,
                                        showChevron = false,
                                        showDivider = showDivider,
                                        trailing = {
                                            IosSwitch(
                                                checked = state.silentRefresh,
                                                onCheckedChange = { academicStore.setSilentRefresh(it) }
                                            )
                                        }
                                    )

                                    DetailedSettingId.SILENT_BALANCE -> InsetGroupedRow(
                                        title = item.title,
                                        icon = item.icon,
                                        iconTint = iconTint,
                                        showChevron = false,
                                        showDivider = showDivider,
                                        trailing = {
                                            IosSwitch(
                                                checked = showerState.silentRefreshBalance,
                                                onCheckedChange = { showerStore.setSilentRefreshBalance(it) }
                                            )
                                        }
                                    )

                                    DetailedSettingId.SILENT_ELECTRICITY -> InsetGroupedRow(
                                        title = item.title,
                                        icon = item.icon,
                                        iconTint = iconTint,
                                        showChevron = false,
                                        showDivider = showDivider,
                                        trailing = {
                                            IosSwitch(
                                                checked = ecardState.silentRefreshEnabled,
                                                onCheckedChange = { checked ->
                                                    ecardStore.setSilentRefreshEnabled(checked)
                                                }
                                            )
                                        }
                                    )

                                    DetailedSettingId.APPEARANCE -> InsetGroupedRow(
                                        title = item.title,
                                        icon = item.icon,
                                        iconTint = iconTint,
                                        showChevron = false,
                                        showDivider = showDivider,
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

                                    DetailedSettingId.TREND -> InsetGroupedRow(
                                        title = item.title,
                                        icon = item.icon,
                                        iconTint = iconTint,
                                        showChevron = false,
                                        showDivider = showDivider,
                                        trailing = {
                                            IosSwitch(
                                                checked = showerState.showSpendingTrend,
                                                onCheckedChange = { showerStore.setShowSpendingTrend(it) }
                                            )
                                        }
                                    )

                                    DetailedSettingId.TIMETABLE_APPEARANCE -> InsetGroupedRow(
                                        title = item.title,
                                        icon = item.icon,
                                        iconTint = iconTint,
                                        showDivider = showDivider,
                                        onClick = onOpenTimetableAppearance
                                    )

                                    DetailedSettingId.LEVEL_CARD -> InsetGroupedRow(
                                        title = item.title,
                                        icon = item.icon,
                                        iconTint = iconTint,
                                        showDivider = showDivider,
                                        onClick = onOpenLevelCardSettings
                                    )

                                    DetailedSettingId.WIDGETS -> InsetGroupedRow(
                                        title = item.title,
                                        icon = item.icon,
                                        iconTint = iconTint,
                                        showDivider = showDivider,
                                        onClick = onOpenWidgetSettings
                                    )

                                    DetailedSettingId.NOTIFY -> InsetGroupedRow(
                                        title = item.title,
                                        icon = item.icon,
                                        iconTint = iconTint,
                                        showChevron = false,
                                        showDivider = showDivider,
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
                                }
                            }
                            if (hasNotifyExtraRow) {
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
                    }
                }

                Spacer(Modifier.height(100.dp))
            }
        }

        GlassOptionOverlay(
            expanded = appearanceMenuExpanded,
            anchorInRoot = appearanceAnchor,
            rootBounds = settingsRootBounds,
            backdrop = localBackdrop,
            options = AppAppearance.entries.map { it.label },
            selectedIndex = AppAppearance.entries.indexOf(state.appearance),
            icons = AppAppearance.entries.map { mode ->
                when (mode) {
                    AppAppearance.SYSTEM -> Icons.Rounded.Contrast
                    AppAppearance.LIGHT -> Icons.Rounded.LightMode
                    AppAppearance.DARK -> Icons.Rounded.DarkMode
                }
            },
            onSelect = { idx ->
                academicStore.setAppearance(AppAppearance.entries[idx])
                appearanceMenuExpanded = false
            },
            onDismiss = { appearanceMenuExpanded = false }
        )
    }

    if (showFirstMondayDialog && currentMonday != null && autoMonday != null) {
        var useAuto by remember(showFirstMondayDialog) { mutableStateOf(state.isFirstMondayAuto) }
        var selection by remember(showFirstMondayDialog) { mutableStateOf(currentMonday) }

        MochiDialog(
            visible = true,
            onDismissRequest = { showFirstMondayDialog = false },
            title = "学期第一周",
            dismissOnOutsideTap = true,
            actions = persistentListOf(
                MochiDialogAction(
                    label = "完成",
                    role = MochiDialogActionRole.Primary,
                    onClick = {
                        if (useAuto) academicStore.resetFirstMondayToAuto()
                        else academicStore.updateFirstMonday(selection)
                        showFirstMondayDialog = false
                    }
                ),
                MochiDialogAction(label = "取消", role = MochiDialogActionRole.Cancel)
            ),
            content = {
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

                    MochiHorizontalDivider(color = colors.separator, thickness = 0.5.dp)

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
        IosGlassTopBar(title = MinePageRegistry.help.title, onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            InsetGroupedSection(
                footer = "遇到问题时，可先进入「运行日志」导出脱敏日志文件，再通过「联系我们」发送给开发者排查。"
            ) {
                Box(modifier = Modifier.fillMaxWidth().mineSearchTarget(HelpRegistry.logs.uiAnchor)) {
                    InsetGroupedRow(
                        title = HelpRegistry.logs.title,
                        titleColor = colors.accentBlue,
                        icon = HelpRegistry.logs.icon,
                        iconTint = HelpRegistry.logs.iconTint?.invoke(colors) ?: colors.accentBlue,
                        onClick = onOpenLogs
                    )
                }
                InsetGroupedRow(
                    title = HelpRegistry.contact.title,
                    icon = HelpRegistry.contact.icon,
                    iconTint = HelpRegistry.contact.iconTint?.invoke(colors) ?: colors.accentBlue,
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
    val scrollState = rememberScrollState()
    val email = "ttandev@126.com"
    val qrUrl = "https://ttan-tpo.oss-cn-shenzhen.aliyuncs.com/wechatqrcodeJPG"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        IosGlassTopBar(title = HelpRegistry.contact.title, onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            MochiSurface(
                shape = MochiRoundedRectangle(24.dp),
                color = colors.cardBackground,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .mineSearchTarget(ContactRegistry.wechat.uiAnchor, scrollState)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(ContactRegistry.wechat.title, color = colors.primaryText, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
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

            InsetGroupedSection(title = ContactRegistry.email.title) {
                Box(modifier = Modifier.fillMaxWidth().mineSearchTarget(ContactRegistry.email.uiAnchor, scrollState)) {
                    InsetGroupedRow(
                        title = email,
                        subtitle = "点击直接调起系统邮件发送",
                        icon = ContactRegistry.email.icon,
                        iconTint = ContactRegistry.email.iconTint?.invoke(colors) ?: colors.accentBlue,
                        showDivider = false,
                        onClick = {
                            val intent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:$email?subject=${Uri.encode("上了个学（Android）反馈")}")
                            }
                            runCatching { context.startActivity(intent) }
                        }
                    )
                }
            }
            Spacer(Modifier.height(100.dp))
        }
    }
}

@Composable
fun VersionScreen(
    onOpenFeatureIntro: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalWtsColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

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
        IosGlassTopBar(title = MinePageRegistry.about.title, onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 顶部应用图标卡片
            MochiSurface(shape = MochiRoundedRectangle(24.dp), color = colors.cardBackground, modifier = Modifier.fillMaxWidth()) {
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
                Box(modifier = Modifier.fillMaxWidth().mineSearchTarget(AboutRegistry.version.uiAnchor, scrollState)) {
                    InsetGroupedRow(
                        title = AboutRegistry.version.title,
                        value = "v${BuildConfig.VERSION_NAME}",
                        showChevron = false
                    )
                }
                InsetGroupedRow(
                    title = AboutRegistry.featureIntro.title,
                    showChevron = true,
                    onClick = onOpenFeatureIntro
                )
                InsetGroupedRow(
                    title = AboutRegistry.privacy.title,
                    showChevron = true,
                    onClick = onOpenPrivacy
                )
                Box(modifier = Modifier.fillMaxWidth().mineSearchTarget(AboutRegistry.star.uiAnchor, scrollState)) {
                    InsetGroupedRow(
                        title = AboutRegistry.star.title,
                        showChevron = true,
                        showDivider = false,
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GitHubUpdater.REPO_URL)))
                            }
                        }
                    )
                }
            }

            // 检查更新按钮卡片
            InsetGroupedSection(
                footer = statusText
            ) {
                Box(modifier = Modifier.fillMaxWidth().mineSearchTarget(AboutRegistry.checkUpdate.uiAnchor, scrollState)) {
                    InsetGroupedRow(
                        title = AboutRegistry.checkUpdate.title,
                        titleColor = colors.accentBlue,
                        icon = AboutRegistry.checkUpdate.icon,
                        iconTint = AboutRegistry.checkUpdate.iconTint?.invoke(colors) ?: colors.accentBlue,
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
                            { MochiActivityIndicator(size = 18.dp, color = colors.accentBlue) }
                        } else null
                    )
                }
            }

            result?.takeIf { it.hasUpdate }?.let { update ->
                MochiSurface(shape = MochiRoundedRectangle(24.dp), color = colors.cardBackground, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("发现新版本 v${update.latestVersion}", color = colors.primaryText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        if (update.releaseNotes.isNotBlank()) {
                            Text(update.releaseNotes, color = colors.secondaryText, fontSize = 13.sp)
                        }
                        if (downloading) {
                            MochiProgressBar(progress = progress, color = colors.accentBlue, modifier = Modifier.fillMaxWidth())
                            Text(
                                text = "正在通过${downloadSourceLabel}下载 ${(progress * 100).toInt()}%…",
                                color = colors.secondaryText,
                                fontSize = 12.sp
                            )
                            MochiButton(
                                onClick = {
                                    downloadJob?.cancel()
                                    downloadJob = null
                                    GitHubUpdater.cancelActiveDownload(context)
                                    downloading = false
                                    progress = 0f
                                    statusText = "已取消更新，未完成的安装包缓存已清理"
                                },
                                style = MochiButtonStyle.Outlined,
                                colors = MochiButtonDefaults.colors(MochiButtonStyle.Outlined)
                                    .copy(content = colors.accentRed),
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

                            MochiButton(
                                onClick = { startDownload(GitHubUpdater.OSS_MIRROR_1_URL, "国内高速更新 1") },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("国内高速更新 1")
                            }

                            if (!update.apkDownloadUrl.isNullOrEmpty()) {
                                MochiButton(
                                    onClick = { startDownload(update.apkDownloadUrl, "GitHub 更新") },
                                    style = MochiButtonStyle.Outlined,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("GitHub 更新")
                                }
                            } else {
                                MochiButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.htmlUrl)))
                                        }
                                    },
                                    style = MochiButtonStyle.Outlined,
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
            InsetGroupedSection(title = "一、个人信息收集与存储清单") {
                PrivacyItemRow(
                    title = "教务系统凭证（学号、密码）",
                    detail = "用途：直连学校教务系统同步课表、成绩与考试安排。\n存储方式：使用系统安全存储（Android Keystore）加密保存于本机，不上传开发者服务器；退出登录或关闭「记住密码」后立即清除。",
                    showDivider = true
                )
                PrivacyItemRow(
                    title = "趣智校园凭证（手机号、登录令牌）",
                    detail = "用途：直连趣智校园服务查询余额、账单及控制校园热水设备。\n存储方式：加密保存于本机，不上传开发者服务器；退出登录后立即清除。",
                    showDivider = true
                )
                PrivacyItemRow(
                    title = "缴费一卡通信息（学号、密码、宿舍号）",
                    detail = "用途：登录模式下直连学校缴费一卡通系统查询电量；免登录模式下仅提交用户填写的宿舍号以查询剩余电量，不关联个人学号或身份信息。",
                    showDivider = false
                )
            }

            InsetGroupedSection(title = "二、系统权限申请与使用清单") {
                PrivacyItemRow(
                    title = "蓝牙与附近设备权限",
                    detail = "触发场景：搜索、连接与控制蓝牙水表时。\n用途：近场发现设备并下发开/关阀与结算指令，不用于位置追踪。",
                    showDivider = true
                )
                PrivacyItemRow(
                    title = "相机权限",
                    detail = "触发场景：使用「扫码绑定设备」功能时。\n用途：识别水控设备二维码，不拍摄或留存任何图像。",
                    showDivider = true
                )
                PrivacyItemRow(
                    title = "照片选取（系统照片选择器）",
                    detail = "触发场景：自定义桌面小组件背景图时。\n用途：仅读取用户单次主动选取的图片并压缩保存至本机应用私有目录，不申请整机相册读写权限。",
                    showDivider = true
                )
                PrivacyItemRow(
                    title = "通知权限",
                    detail = "触发场景：开启「用水状态通知」时。\n用途：展示用水计时通知与快捷停止入口，保障后台用水稳定。",
                    showDivider = false
                )
            }

            InsetGroupedSection(title = "三、第三方服务与网络请求清单") {
                PrivacyItemRow(
                    title = "学校教务系统 / 缴费一卡通 / 趣智校园",
                    detail = "由本机直接向对应服务发起请求，本应用不设中转服务器，不留存任何账号密码或交易凭证。",
                    showDivider = true
                )
                PrivacyItemRow(
                    title = "免登录电费查询网关",
                    detail = "仅在用户主动选择「免登录查询」模式时，向公开查询节点提交宿舍号以获取剩余电量读数，不包含任何个人身份信息。",
                    showDivider = true
                )
                PrivacyItemRow(
                    title = "GitHub Releases 与国内分发源",
                    detail = "用于「检查更新」与「功能介绍」拉取公开版本说明；仅在用户主动点击下载更新时拉取安装包。",
                    showDivider = true
                )
                PrivacyItemRow(
                    title = "桌面小组件与本地日志",
                    detail = "桌面小组件仅读取本机同步的课表、电量与设备快照，不存储账号密码；运行日志仅保存在本机，仅在用户主动导出时由用户自行分享。",
                    showDivider = false
                )
            }

            InsetGroupedSection(title = "四、免责与知识产权声明") {
                Text(
                    text = "1. 本应用为个人开发者制作的第三方校园效率工具，与学校官方、趣智校园、拼多多及其他任何第三方机构均无官方隶属、授权或合作关系，相关商标、品牌名称及服务权益均归原权利人所有。\n" +
                        "2. 本应用不提供任何代充值、代扣费或资金交易服务，所有课表、成绩、电量与用水计费结果均以对应官方系统为准。\n" +
                        "3. 本应用所使用的第三方开源组件及致谢详见项目 GitHub 仓库 README 说明。",
                    color = colors.secondaryText,
                    fontSize = 13.5.sp,
                    lineHeight = 21.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                )
            }

            Spacer(Modifier.height(60.dp))
        }
    }
}

@Composable
private fun PrivacyItemRow(title: String, detail: String, showDivider: Boolean) {
    val colors = LocalWtsColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = title,
            color = colors.primaryText,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = detail,
            color = colors.secondaryText,
            fontSize = 13.sp,
            lineHeight = 19.5.sp
        )
    }
    if (showDivider) {
        MochiHorizontalDivider(
            color = colors.separator,
            thickness = 0.5.dp,
            modifier = Modifier.padding(start = 16.dp)
        )
    }
}

private fun notificationsAllowed(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

/**
 * 功能介绍列表页（我的 → 关于上了个学 → 应用信息 → 功能介绍）：
 * 按微信「功能介绍」风格逐行列出历史发行版，最高仅展示到当前安装版本。
 */
@Composable
fun FeatureIntroListScreen(
    onOpenDetail: (ReleaseHistoryItem) -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalWtsColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var items by remember { mutableStateOf(GitHubUpdater.loadCachedReleaseHistory(context)) }
    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun loadHistory() {
        if (loading) return
        loading = true
        errorMessage = null
        scope.launch {
            val res = GitHubUpdater.fetchReleaseHistory(context)
            loading = false
            res.onSuccess { list ->
                items = list
                if (list.isEmpty()) errorMessage = "暂无可展示的版本更新记录"
            }.onFailure {
                if (items.isEmpty()) errorMessage = "加载失败，请检查网络后重试"
            }
        }
    }

    LaunchedEffect(Unit) { loadHistory() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        IosGlassTopBar(title = "功能介绍", onBack = onBack)

        when {
            items.isEmpty() && loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MochiActivityIndicator(size = 28.dp, color = colors.accentBlue)
                        Text("正在加载更新记录…", color = colors.secondaryText, fontSize = 14.sp)
                    }
                }
            }
            items.isEmpty() && errorMessage != null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(errorMessage.orEmpty(), color = colors.secondaryText, fontSize = 14.sp)
                        MochiButton(onClick = { loadHistory() }) {
                            Text("重试")
                        }
                    }
                }
            }
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    InsetGroupedSection {
                        items.forEachIndexed { idx, item ->
                            InsetGroupedRow(
                                title = item.title,
                                subtitle = item.dateText.ifBlank { null },
                                showChevron = true,
                                showDivider = idx < items.lastIndex,
                                onClick = { onOpenDetail(item) }
                            )
                        }
                    }
                    Spacer(Modifier.height(60.dp))
                }
            }
        }
    }
}

@Composable
fun FeatureIntroDetailScreen(
    item: ReleaseHistoryItem,
    onBack: () -> Unit
) {
    val colors = LocalWtsColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        IosGlassTopBar(title = "v${item.version}", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            MochiSurface(
                shape = MochiRoundedRectangle(22.dp),
                color = colors.cardBackground,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = item.title,
                            color = colors.primaryText,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (item.dateText.isNotBlank()) {
                            Text(
                                text = item.dateText,
                                color = colors.secondaryText,
                                fontSize = 13.sp
                            )
                        }
                    }
                    MochiHorizontalDivider(color = colors.separator, thickness = 0.5.dp)
                    Text(
                        text = item.notes.ifBlank { "该版本暂无更新说明" },
                        color = if (item.notes.isBlank()) colors.secondaryText else colors.primaryText,
                        fontSize = 15.sp,
                        lineHeight = 23.sp
                    )
                }
            }
            Spacer(Modifier.height(60.dp))
        }
    }
}
