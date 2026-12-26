package com.ttandev.wenttoschool.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.ttandev.wenttoschool.BuildConfig
import com.ttandev.wenttoschool.academic.AcademicStore
import com.ttandev.wenttoschool.core.AppLog
import com.ttandev.wenttoschool.core.GitHubUpdater
import com.ttandev.wenttoschool.core.ReleaseHistoryItem
import com.ttandev.wenttoschool.core.SilentRefreshCoordinator
import com.ttandev.wenttoschool.core.StudentGreeting
import com.ttandev.wenttoschool.ecard.EcardQueryMode
import com.ttandev.wenttoschool.ecard.EcardStore
import com.ttandev.wenttoschool.shower.ShowerStore
import com.ttandev.wenttoschool.ui.screens.AccountManagementScreen
import com.ttandev.wenttoschool.ui.screens.ActiveShowerScreen
import com.ttandev.wenttoschool.ui.screens.GreetingCardDialog
import com.ttandev.wenttoschool.ui.screens.GreetingPrompt
import com.ttandev.wenttoschool.ui.screens.GreetingPromptStore
import com.ttandev.wenttoschool.ui.screens.MobileSAMModel
import com.ttandev.wenttoschool.ui.screens.ContactUsScreen
import com.ttandev.wenttoschool.ui.screens.DetailedSettingsScreen
import com.ttandev.wenttoschool.ui.screens.StudentLevelCardSettingsScreen
import com.ttandev.wenttoschool.ui.screens.EcardLoginScreen
import com.ttandev.wenttoschool.ui.screens.EcardResetPasswordWebScreen
import com.ttandev.wenttoschool.ui.screens.ExamsScreen
import com.ttandev.wenttoschool.ui.screens.FeatureIntroDetailScreen
import com.ttandev.wenttoschool.ui.screens.FeatureIntroListScreen
import com.ttandev.wenttoschool.ui.screens.GradesScreen
import com.ttandev.wenttoschool.ui.screens.HelpFeedbackScreen
import com.ttandev.wenttoschool.ui.screens.JwxtLoginScreen
import com.ttandev.wenttoschool.ui.screens.LifeScreen
import com.ttandev.wenttoschool.ui.screens.LocalMineSearchHighlight
import com.ttandev.wenttoschool.ui.screens.LogScreen
import com.ttandev.wenttoschool.ui.screens.MineScreen
import com.ttandev.wenttoschool.ui.screens.MineSearchHighlightController
import com.ttandev.wenttoschool.ui.screens.PrivacyNoticeScreen
import com.ttandev.wenttoschool.ui.screens.QuzhiLoginScreen
import com.ttandev.wenttoschool.ui.screens.ShowerBillsScreen
import com.ttandev.wenttoschool.ui.screens.ShowerDevicesScreen
import com.ttandev.wenttoschool.ui.screens.SpendingTrendScreen
import com.ttandev.wenttoschool.ui.screens.TimetableScreen
import com.ttandev.wenttoschool.ui.screens.VersionScreen
import com.ttandev.wenttoschool.ui.screens.WidgetGuideBottomSheet
import com.ttandev.wenttoschool.ui.screens.WidgetSettingsScreen
import com.ttandev.wenttoschool.widget.WidgetStyleStore
import java.util.UUID
import com.ttandev.wenttoschool.ui.theme.LiquidGlassBox
import com.ttandev.wenttoschool.ui.theme.LocalWtsColors
import com.ttandev.wenttoschool.ui.theme.WentToSchoolTheme
import com.ttandev.wenttoschool.ui.theme.WtsToast
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class AppRoute {
    JWXT_LOGIN,
    QUZHI_LOGIN,
    ECARD_LOGIN,
    ECARD_RESET_WEB,
    SHOWER_DEVICES,
    SHOWER_BILLS,
    SPENDING_TREND,
    ACTIVE_SHOWER,
    GRADES,
    EXAMS,
    ACCOUNT_MANAGEMENT,
    DETAILED_SETTINGS,
    STUDENT_LEVEL_CARD_SETTINGS,
    WIDGET_SETTINGS,
    HELP_FEEDBACK,
    CONTACT_US,
    LOGS,
    VERSION,
    FEATURE_INTRO,
    FEATURE_INTRO_DETAIL,
    PRIVACY_NOTICE
}

private data class TabItem(val title: String, val icon: ImageVector)

private data class NavSnapshot(val depth: Int, val route: AppRoute?, val tab: Int)

@Composable
fun MainApp(
    academicStore: AcademicStore,
    showerStore: ShowerStore,
    ecardStore: EcardStore,
    openActiveShowerTrigger: Int = 0,
    widgetActionEvent: Pair<Int, String>? = null
) {
    val academicState by academicStore.state.collectAsState()
    val showerState by showerStore.state.collectAsState()
    val ecardState by ecardStore.state.collectAsState()
    val updateState by GitHubUpdater.state.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val silentRefresh = remember { SilentRefreshCoordinator(academicStore, showerStore, ecardStore) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var lifeScrollToElectricityTrigger by remember { mutableIntStateOf(0) }
    var consumedElectricityScrollTrigger by remember { mutableIntStateOf(0) }
    var ecardInitialMode by remember { mutableStateOf<EcardQueryMode?>(null) }
    var appToast by remember { mutableStateOf<String?>(null) }
    var showWidgetGuide by remember { mutableStateOf(false) }
    var greetingPrompt by remember { mutableStateOf<GreetingPrompt?>(null) }
    var greetingBirthdayStudentNo by remember { mutableStateOf<String?>(null) }
    var selectedReleaseItem by remember { mutableStateOf<ReleaseHistoryItem?>(null) }
    var launchSessionToken by remember { mutableStateOf(UUID.randomUUID().toString()) }
    val backStack = remember { mutableStateListOf<AppRoute>() }
    val mineSearchHighlight = remember { MineSearchHighlightController() }

    val hasWidgetGuideMilestone = academicState.isLoggedIn ||
        showerState.isLoggedIn ||
        ecardState.isLoggedIn ||
        (ecardState.queryMode == EcardQueryMode.PUBLIC && ecardState.reading != null)

    fun checkWidgetGuideIfNeeded() {
        if (showWidgetGuide) return
        // 正在全屏用水，或已有挤号/版本更新/错误等弹窗时不撞车，顺延到下次打开再检查
        val hasConflict = backStack.lastOrNull() == AppRoute.ACTIVE_SHOWER ||
            (updateState.showPopupOnce && updateState.displayLatestVersion != null) ||
            showerState.kickedReason != null ||
            showerState.isStarting ||
            showerState.bleFallbackDevice != null ||
            academicState.refreshResultMessage != null ||
            showerState.errorMessage != null ||
            academicState.errorMessage != null
        if (hasConflict) return
        if (!WidgetStyleStore.shouldCheckGuideOnSession(context, launchSessionToken)) return
        if (WidgetStyleStore.hasAnyWidgetAdded(context)) {
            WidgetStyleStore.markGuideSeen(context)
        } else {
            showWidgetGuide = true
        }
    }

    /** 生日祝福与节日提醒共用一个判定入口；节日不依赖学籍，未登录也要判定 */
    fun checkGreetingIfNeeded() {
        if (greetingPrompt != null) return
        if (backStack.lastOrNull() == AppRoute.ACTIVE_SHOWER) return
        val tt = academicState.timetable
        if (tt != null) {
            val birthday = GreetingPromptStore.birthdayPromptIfNeeded(context, tt.studentNo, tt.studentName, tt.birthday)
            if (birthday != null) {
                greetingBirthdayStudentNo = tt.studentNo
                greetingPrompt = birthday
                return
            }
        }
        val festival = GreetingPromptStore.festivalPromptIfNeeded(context)
        if (festival != null) {
            greetingBirthdayStudentNo = null
            greetingPrompt = festival
        }
    }

    LaunchedEffect(academicState.timetable?.updatedAtMillis) {
        if (academicState.timetable != null) {
            delay(650L)
            checkGreetingIfNeeded()
        }
    }

    LaunchedEffect(hasWidgetGuideMilestone) {
        if (hasWidgetGuideMilestone) {
            WidgetStyleStore.markGuideEligibleIfNeeded(context, launchSessionToken)
        }
    }

    fun push(route: AppRoute) {
        if (backStack.lastOrNull() != route) backStack.add(route)
    }

    fun pop() {
        if (backStack.isNotEmpty()) backStack.removeAt(backStack.lastIndex)
    }

    /** 「登录缴费一卡通系统」入口：落在登录查询分页，不受上次停留在哪个分页影响；不改当前查询方式 */
    fun openEcardLogin() {
        ecardInitialMode = EcardQueryMode.LOGIN
        push(AppRoute.ECARD_LOGIN)
    }

    BackHandler(enabled = backStack.isNotEmpty()) { pop() }

    LaunchedEffect(openActiveShowerTrigger) {
        if (openActiveShowerTrigger > 0 && showerState.activeOrder != null) {
            push(AppRoute.ACTIVE_SHOWER)
        }
    }

    LaunchedEffect(widgetActionEvent) {
        val action = widgetActionEvent?.second ?: return@LaunchedEffect
        when (action) {
            "open_timetable" -> {
                backStack.clear()
                selectedTab = 0
            }
            "open_life" -> {
                backStack.clear()
                selectedTab = 1
            }
            "open_life_electricity" -> {
                backStack.clear()
                selectedTab = 1
                lifeScrollToElectricityTrigger++
            }
            "open_shower_devices" -> {
                backStack.clear()
                selectedTab = 1
                if (showerState.isLoggedIn) {
                    push(AppRoute.SHOWER_DEVICES)
                }
            }
            "open_shower_bills" -> {
                backStack.clear()
                selectedTab = 1
                if (showerState.isLoggedIn) {
                    push(AppRoute.SHOWER_BILLS)
                }
            }
            "quick_start_shower" -> {
                backStack.clear()
                selectedTab = 1
                if (showerState.isLoggedIn) {
                    if (showerState.activeOrder != null) {
                        push(AppRoute.ACTIVE_SHOWER)
                    } else {
                        push(AppRoute.SHOWER_DEVICES)
                        launch { showerStore.quickStartFromWidget() }
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        AppLog.i("App 启动")
        if (showerState.isLoggedIn) {
            AppLog.i("已恢复登录态：projectId=${showerStore.session.current.projectId}")
            AppLog.i("挤号检测启动（每 25s）")
            // 余额交给统一静默刷新通道，账单/待补扣/账户资料在这里照常拉取
            launch { showerStore.refreshAll(refreshWallet = false) }
        }
        silentRefresh.runIfNeeded()
        GitHubUpdater.checkSilentlyIfNeeded(context)
    }

    // 前台恢复与常驻前台时走统一静默刷新通道（课表 / 趣智校园余额 / 宿舍电费，15 分钟节流）
    // + 趣智校园挤号检测（立即探测 + 每 25 秒轮询）+ 新版本检测
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                if (hasWidgetGuideMilestone) {
                    WidgetStyleStore.markGuideEligibleIfNeeded(context, launchSessionToken)
                    launchSessionToken = UUID.randomUUID().toString()
                }
            } else if (event == Lifecycle.Event.ON_RESUME) {
                if (hasWidgetGuideMilestone) {
                    WidgetStyleStore.markGuideEligibleIfNeeded(context, launchSessionToken)
                }
                checkWidgetGuideIfNeeded()
                checkGreetingIfNeeded()
                scope.launch { GitHubUpdater.checkSilentlyIfNeeded(context) }
                scope.launch { silentRefresh.runIfNeeded() }
                scope.launch { showerStore.probeKickIfLoggedIn() }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(showerState.isLoggedIn) {
        if (!showerState.isLoggedIn) return@LaunchedEffect
        while (true) {
            delay(25_000L)
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                showerStore.probeKickIfLoggedIn()
            }
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30L * 60L * 1000L)
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                launch { GitHubUpdater.checkSilentlyIfNeeded(context) }
                launch { silentRefresh.runIfNeeded() }
            }
        }
    }

    LaunchedEffect(showerState.activeOrder?.startedAtMillis) {
        if (showerState.activeOrder != null && backStack.lastOrNull() == AppRoute.SHOWER_DEVICES) {
            pop()
            push(AppRoute.ACTIVE_SHOWER)
        }
    }

    LaunchedEffect(showerState.toastMessage) {
        if (showerState.toastMessage != null) {
            delay(2500)
            showerStore.clearToast()
        }
    }

    LaunchedEffect(appToast) {
        if (appToast != null) {
            delay(2500)
            appToast = null
        }
    }

    // 抠图模型已改为随包内置：启动时清掉旧版从云端拉下来的模型包
    LaunchedEffect(Unit) {
        MobileSAMModel.removeLegacyDownloadedModel(context)
    }

    WentToSchoolTheme(appearance = academicState.appearance) {
        CompositionLocalProvider(LocalMineSearchHighlight provides mineSearchHighlight) {
        val colors = LocalWtsColors.current
        val backdrop = rememberLayerBackdrop()
        val tabs = remember {
            listOf(
                TabItem("课表", Icons.Rounded.CalendarMonth),
                TabItem("生活", Icons.Rounded.AutoAwesome),
                TabItem("我的", Icons.Rounded.AccountCircle)
            )
        }

        val navState = NavSnapshot(
            depth = backStack.size,
            route = backStack.lastOrNull(),
            tab = selectedTab
        )
        val hideBottomBar = navState.route in setOf(
            AppRoute.JWXT_LOGIN,
            AppRoute.QUZHI_LOGIN,
            AppRoute.ECARD_LOGIN,
            AppRoute.ECARD_RESET_WEB,
            AppRoute.ACTIVE_SHOWER
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.groupedBackground)
        ) {
            // 主内容层同时作为液态玻璃采样源，承载推入/弹出转场
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop)
            ) {
                AnimatedContent(
                    targetState = navState,
                    transitionSpec = {
                        when {
                            targetState.depth > initialState.depth -> {
                                // Push：新页面从右侧滑入，旧页面轻微左移视差淡出
                                (slideInHorizontally(
                                    animationSpec = tween(320, easing = FastOutSlowInEasing),
                                    initialOffsetX = { it }
                                ) + fadeIn(tween(180))) togetherWith (
                                    slideOutHorizontally(
                                        animationSpec = tween(320, easing = FastOutSlowInEasing),
                                        targetOffsetX = { -it / 4 }
                                    ) + fadeOut(tween(240))
                                )
                            }
                            targetState.depth < initialState.depth -> {
                                // Pop：旧页面从左侧视差回弹，当前页面向右滑出
                                (slideInHorizontally(
                                    animationSpec = tween(300, easing = FastOutSlowInEasing),
                                    initialOffsetX = { -it / 4 }
                                ) + fadeIn(tween(200))) togetherWith (
                                    slideOutHorizontally(
                                        animationSpec = tween(300, easing = FastOutSlowInEasing),
                                        targetOffsetX = { it }
                                    ) + fadeOut(tween(180))
                                )
                            }
                            else -> {
                                // Tab 切换：干净快速淡入淡出
                                fadeIn(tween(160)) togetherWith fadeOut(tween(140))
                            }
                        }
                    },
                    label = "iosNavTransition"
                ) { snap ->
                    val bottomPadding = PaddingValues(bottom = 92.dp)
                    when (snap.route) {
                        AppRoute.JWXT_LOGIN -> JwxtLoginScreen(academicStore, onSuccess = { pop() }, onBack = { pop() })
                        AppRoute.QUZHI_LOGIN -> QuzhiLoginScreen(showerStore, onSuccess = { pop() }, onBack = { pop() })
                        AppRoute.ECARD_LOGIN -> EcardLoginScreen(
                            ecardStore = ecardStore,
                            ecardState = ecardState,
                            defaultUsername = academicState.savedUsername,
                            initialMode = ecardInitialMode,
                            onOpenResetPassword = { push(AppRoute.ECARD_RESET_WEB) },
                            onSuccess = { pop() },
                            onBack = { pop() }
                        )
                        AppRoute.ECARD_RESET_WEB -> EcardResetPasswordWebScreen(onBack = { pop() })
                        AppRoute.SHOWER_DEVICES -> ShowerDevicesScreen(showerStore, showerState, onBack = { pop() })
                        AppRoute.SHOWER_BILLS -> ShowerBillsScreen(showerStore, showerState, onBack = { pop() })
                        AppRoute.SPENDING_TREND -> SpendingTrendScreen(showerStore, showerState, onBack = { pop() })
                        AppRoute.ACTIVE_SHOWER -> ActiveShowerScreen(
                            state = showerState,
                            onStop = { scope.launch { showerStore.stopActiveOrder() } },
                            onBack = { pop() }
                        )
                        AppRoute.GRADES -> GradesScreen(
                            state = academicState,
                            onRefresh = { scope.launch { academicStore.refreshGrades() } },
                            onBack = { pop() }
                        )
                        AppRoute.EXAMS -> ExamsScreen(
                            state = academicState,
                            onRefresh = { code -> scope.launch { academicStore.refreshExams(code) } },
                            onBack = { pop() }
                        )
                        AppRoute.ACCOUNT_MANAGEMENT -> AccountManagementScreen(
                            academicState = academicState,
                            showerState = showerState,
                            ecardState = ecardState,
                            onOpenJwxtLogin = { push(AppRoute.JWXT_LOGIN) },
                            onLogoutJwxt = { academicStore.logout() },
                            onOpenQuzhiLogin = { push(AppRoute.QUZHI_LOGIN) },
                            onLogoutQuzhi = { showerStore.logout() },
                            onOpenEcardLogin = { openEcardLogin() },
                            onOpenEcardMode = { ecardInitialMode = null; push(AppRoute.ECARD_LOGIN) },
                            onUpdateEcardRoom = { room -> scope.launch { ecardStore.updateRoomAndQuery(room) } },
                            onBack = { pop() }
                        )
                        AppRoute.DETAILED_SETTINGS -> DetailedSettingsScreen(
                            academicStore = academicStore,
                            showerStore = showerStore,
                            ecardStore = ecardStore,
                            state = academicState,
                            showerState = showerState,
                            ecardState = ecardState,
                            backdrop = backdrop,
                            onOpenLevelCardSettings = { push(AppRoute.STUDENT_LEVEL_CARD_SETTINGS) },
                            onOpenWidgetSettings = { push(AppRoute.WIDGET_SETTINGS) },
                            onShowToast = { appToast = it },
                            onBack = { pop() }
                        )
                        AppRoute.STUDENT_LEVEL_CARD_SETTINGS -> StudentLevelCardSettingsScreen(
                            academicStore = academicStore,
                            state = academicState,
                            onShowToast = { appToast = it },
                            onBack = { pop() }
                        )
                        AppRoute.WIDGET_SETTINGS -> WidgetSettingsScreen(
                            academicStore = academicStore,
                            state = academicState,
                            onShowToast = { appToast = it },
                            onBack = { pop() }
                        )
                        AppRoute.HELP_FEEDBACK -> HelpFeedbackScreen(
                            onOpenLogs = { push(AppRoute.LOGS) },
                            onOpenContactUs = { push(AppRoute.CONTACT_US) },
                            onBack = { pop() }
                        )
                        AppRoute.CONTACT_US -> ContactUsScreen(onBack = { pop() })
                        AppRoute.LOGS -> LogScreen(onBack = { pop() })
                        AppRoute.VERSION -> VersionScreen(
                            onOpenFeatureIntro = { push(AppRoute.FEATURE_INTRO) },
                            onOpenPrivacy = { push(AppRoute.PRIVACY_NOTICE) },
                            onBack = { pop() }
                        )
                        AppRoute.FEATURE_INTRO -> FeatureIntroListScreen(
                            onOpenDetail = { item ->
                                selectedReleaseItem = item
                                push(AppRoute.FEATURE_INTRO_DETAIL)
                            },
                            onBack = { pop() }
                        )
                        AppRoute.FEATURE_INTRO_DETAIL -> {
                            val item = selectedReleaseItem
                            if (item != null) {
                                FeatureIntroDetailScreen(item = item, onBack = { pop() })
                            } else {
                                pop()
                            }
                        }
                        AppRoute.PRIVACY_NOTICE -> PrivacyNoticeScreen(onBack = { pop() })
                        null -> {
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                when (snap.tab) {
                                    0 -> TimetableScreen(
                                        state = academicState,
                                        backdrop = backdrop,
                                        onRefresh = { scope.launch { academicStore.refreshTimetable() } },
                                        onOpenLogin = { push(AppRoute.JWXT_LOGIN) },
                                        bottomBarPadding = bottomPadding
                                    )
                                    1 -> LifeScreen(
                                        academicState = academicState,
                                        showerState = showerState,
                                        ecardState = ecardState,
                                        onRefreshAll = {
                                            coroutineScope {
                                                val jobs = mutableListOf<kotlinx.coroutines.Deferred<Any?>>()
                                                if (showerState.isLoggedIn) {
                                                    jobs.add(async { showerStore.refreshAll() })
                                                }
                                                if ((ecardState.isLoggedIn || ecardState.queryMode == EcardQueryMode.PUBLIC) &&
                                                    ecardState.roomNo.isNotBlank()
                                                ) {
                                                    jobs.add(async { ecardStore.refresh() })
                                                }
                                                if (academicState.isLoggedIn && academicState.grades != null) {
                                                    jobs.add(async { academicStore.refreshGrades() })
                                                }
                                                if (academicState.isLoggedIn && academicState.exams != null) {
                                                    jobs.add(async { academicStore.refreshExams() })
                                                }
                                                jobs.awaitAll()
                                            }
                                        },
                                        onRefreshShower = { scope.launch { showerStore.refreshAll() } },
                                        onOpenQuzhiLogin = { push(AppRoute.QUZHI_LOGIN) },
                                        onOpenDevices = { push(AppRoute.SHOWER_DEVICES) },
                                        onOpenBills = { push(AppRoute.SHOWER_BILLS) },
                                        onOpenSpendingTrend = { push(AppRoute.SPENDING_TREND) },
                                        onOpenEcardLogin = { openEcardLogin() },
                                        onOpenEcardMode = { ecardInitialMode = null; push(AppRoute.ECARD_LOGIN) },
                                        onRefreshEcard = { scope.launch { ecardStore.refresh() } },
                                        onUpdateEcardRoom = { room -> scope.launch { ecardStore.updateRoomAndQuery(room) } },
                                        onOpenGrades = {
                                            if (academicState.isLoggedIn) push(AppRoute.GRADES) else push(AppRoute.JWXT_LOGIN)
                                        },
                                        onOpenExams = {
                                            if (academicState.isLoggedIn) push(AppRoute.EXAMS) else push(AppRoute.JWXT_LOGIN)
                                        },
                                        onOpenActiveShower = { push(AppRoute.ACTIVE_SHOWER) },
                                        onStopShower = { scope.launch { showerStore.stopActiveOrder() } },
                                        scrollToElectricityTrigger = lifeScrollToElectricityTrigger,
                                        consumedScrollToElectricityTrigger = consumedElectricityScrollTrigger,
                                        onMarkScrollToElectricityConsumed = { consumedElectricityScrollTrigger = it },
                                        bottomBarPadding = bottomPadding
                                    )
                                    else -> MineScreen(
                                        academicState = academicState,
                                        showerState = showerState,
                                        hasAvailableUpdate = updateState.hasAvailableUpdate,
                                        onRefreshAcademicAll = {
                                            if (academicState.isLoggedIn) scope.launch { academicStore.refreshAll() }
                                            else push(AppRoute.JWXT_LOGIN)
                                        },
                                        onOpenAccountManagement = { push(AppRoute.ACCOUNT_MANAGEMENT) },
                                        onOpenDetailedSettings = { push(AppRoute.DETAILED_SETTINGS) },
                                        onOpenHelpFeedback = { push(AppRoute.HELP_FEEDBACK) },
                                        onOpenVersion = { push(AppRoute.VERSION) },
                                        onNavigateFromSearch = { routes, anchor ->
                                            backStack.clear()
                                            routes.forEach { route ->
                                                if (route == AppRoute.ECARD_LOGIN) {
                                                    ecardInitialMode = null
                                                }
                                                backStack.add(route)
                                            }
                                            mineSearchHighlight.focus(anchor)
                                        },
                                        bottomBarPadding = bottomPadding
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 悬浮液态玻璃胶囊底栏
            if (!hideBottomBar) {
                LiquidGlassBox(
                    backdrop = backdrop,
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = 36.dp, end = 36.dp, bottom = 6.dp)
                        .fillMaxWidth()
                        .height(62.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 5.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        tabs.forEachIndexed { index, item ->
                            val selected = selectedTab == index
                            val pillColor = when {
                                selected && colors.isDark -> Color(0x28FFFFFF)
                                selected -> Color(0x14000000)
                                else -> Color.Transparent
                            }
                            val tint = if (selected) colors.accentBlue else colors.primaryText
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .clip(CircleShape)
                                    .background(pillColor)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        if (selectedTab == index) {
                                            backStack.clear()
                                        } else {
                                            backStack.clear()
                                            selectedTab = index
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = item.title,
                                            tint = tint,
                                            modifier = Modifier.size(23.dp)
                                        )
                                        if (index == 2 && updateState.hasAvailableUpdate) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFFFF3B30))
                                            )
                                        }
                                    }
                                    Text(
                                        text = item.title,
                                        color = tint,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 顶部轻提示气泡（用水提示与设置提示共用同一个组件，从顶部向下滑出、向上收起）
            val toastMessage = appToast ?: showerState.toastMessage
            // 收起动画期间 message 已经是 null，必须保留最后一条文案，
            // 否则 AnimatedVisibility 里的内容直接渲染成空，看起来就是瞬间消失
            val lastToastMessage = remember { mutableStateOf("") }
            toastMessage?.let { lastToastMessage.value = it }
            androidx.compose.animation.AnimatedVisibility(
                visible = toastMessage != null,
                enter = slideInVertically(
                    animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
                ) { -it - 140 } + fadeIn(tween(160)),
                // 收起只做向上位移、不淡出：气泡是滑回屏幕上方而不是原地消失
                exit = slideOutVertically(animationSpec = tween(240)) { -it - 140 },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp)
            ) {
                if (lastToastMessage.value.isNotEmpty()) WtsToast(lastToastMessage.value)
            }
        }

        if (showerState.isStarting) {
            AlertDialog(
                onDismissRequest = {},
                title = { Text("正在开启设备") },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(showerState.startingText.ifEmpty { "请稍候…" })
                    }
                },
                confirmButton = {}
            )
        }

        showerState.bleFallbackDevice?.let { device ->
            AlertDialog(
                onDismissRequest = { showerStore.dismissBleFallback() },
                title = { Text("设备不在线") },
                text = { Text("云端通道无法连接「${device.displayName}」，是否改用手机蓝牙直连开阀？") },
                confirmButton = {
                    TextButton(onClick = {
                        scope.launch { showerStore.startDevice(device, forceBle = true) }
                    }) { Text("改用蓝牙开启") }
                },
                dismissButton = {
                    TextButton(onClick = { showerStore.dismissBleFallback() }) { Text("取消") }
                }
            )
        }

        academicState.refreshResultMessage?.let { msg ->
            AlertDialog(
                onDismissRequest = { academicStore.clearRefreshResult() },
                title = { Text("教务数据同步结果", fontWeight = FontWeight.Bold) },
                text = { Text(msg) },
                confirmButton = {
                    TextButton(onClick = { academicStore.clearRefreshResult() }) { Text("好") }
                }
            )
        }

        if (updateState.showPopupOnce && updateState.displayLatestVersion != null) {
            val latestVer = updateState.displayLatestVersion!!
            AlertDialog(
                onDismissRequest = { GitHubUpdater.markPopupRead(context) },
                title = { Text("发现新版本 v$latestVer", fontWeight = FontWeight.Bold) },
                text = { Text("当前版本为 v${BuildConfig.VERSION_NAME}，前往「我的 → 版本」可查看更新详情。") },
                confirmButton = {
                    TextButton(onClick = { GitHubUpdater.markPopupRead(context) }) { Text("知道了") }
                }
            )
        }

        if (showerState.kickedReason != null) {
            AlertDialog(
                onDismissRequest = { showerStore.consumeKickedReason() },
                title = { Text("趣智校园登录已失效", fontWeight = FontWeight.Bold) },
                text = { Text("趣智校园账户已在别处登录，请重新登录。") },
                confirmButton = {
                    TextButton(onClick = { showerStore.consumeKickedReason() }) { Text("确定") }
                }
            )
        }

        val err = showerState.errorMessage ?: academicState.errorMessage
        if (err != null) {
            AlertDialog(
                onDismissRequest = {
                    showerStore.clearError()
                    academicStore.clearError()
                },
                title = { Text("提示") },
                text = { Text(err) },
                confirmButton = {
                    TextButton(onClick = {
                        showerStore.clearError()
                        academicStore.clearError()
                    }) { Text("确定") }
                }
            )
        }

        greetingPrompt?.let { prompt ->
            GreetingCardDialog(
                prompt = prompt,
                onDismiss = {
                    if (!prompt.isPreview) {
                        greetingBirthdayStudentNo?.let { GreetingPromptStore.markBirthdaySeen(context, it) }
                    }
                    greetingPrompt = null
                    // 同一天还命中另一个提醒时（生日 + 节日），关闭后再判定一次
                    scope.launch {
                        delay(650)
                        checkGreetingIfNeeded()
                    }
                }
            )
        }

        if (showWidgetGuide) {
            WidgetGuideBottomSheet(
                onDismiss = {
                    WidgetStyleStore.markGuideSnoozed(context)
                    showWidgetGuide = false
                },
                onGoAdd = {
                    WidgetStyleStore.markGuideSnoozed(context)
                    showWidgetGuide = false
                    selectedTab = 2
                    backStack.clear()
                    backStack.add(AppRoute.DETAILED_SETTINGS)
                    backStack.add(AppRoute.WIDGET_SETTINGS)
                },
                onNeverRemind = {
                    WidgetStyleStore.markGuideSeen(context)
                    showWidgetGuide = false
                }
            )
        }
        }
    }
}
