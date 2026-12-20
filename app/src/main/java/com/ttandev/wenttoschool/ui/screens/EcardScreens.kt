package com.ttandev.wenttoschool.ui.screens

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.ttandev.wenttoschool.ecard.EcardClient
import com.ttandev.wenttoschool.ecard.EcardQueryMode
import com.ttandev.wenttoschool.ecard.EcardStore
import com.ttandev.wenttoschool.ecard.EcardUiState
import com.ttandev.wenttoschool.ui.theme.InsetGroupedRow
import com.ttandev.wenttoschool.ui.theme.InsetGroupedSection
import com.ttandev.wenttoschool.ui.theme.IosGlassTopBar
import com.ttandev.wenttoschool.ui.theme.LocalWtsColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EcardLoginScreen(
    ecardStore: EcardStore,
    ecardState: EcardUiState,
    defaultUsername: String,
    initialMode: EcardQueryMode? = null,
    onOpenResetPassword: () -> Unit,
    onSuccess: () -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalWtsColors.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    var username by remember { mutableStateOf(ecardState.username.ifEmpty { defaultUsername }) }
    var password by remember { mutableStateOf(ecardStore.savedPassword()) }
    var roomNo by remember { mutableStateOf(ecardState.roomNo) }
    var loading by remember { mutableStateOf(false) }
    var loginSucceeded by remember { mutableStateOf(false) }
    var stageIndex by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var endpointMessage by remember { mutableStateOf<String?>(null) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val stageMessages = remember {
        listOf(
            "正在连接缴费一卡通…",
            "正在验证学号与登录态…",
            "正在同步宿舍电费信息…"
        )
    }

    // 分页只是本页的视图状态：切到「免登录」= 选择免登录方式；切回「登录查询」不改方式
    var tab by remember { mutableStateOf(initialMode ?: ecardState.queryMode) }
    val publicMode = tab == EcardQueryMode.PUBLIC
    val coolingDown = ecardState.quotaCooldownUntilMs > nowMs

    BackHandler(enabled = loading) {}

    LaunchedEffect(publicMode) {
        while (publicMode) {
            nowMs = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    AnimatedContent(
        targetState = loading,
        transitionSpec = {
            (fadeIn(tween(260)) + scaleIn(initialScale = 0.96f, animationSpec = tween(260))) togetherWith fadeOut(tween(200))
        },
        label = "ecardLoginState",
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) { isLoading ->
        if (isLoading) {
            JwxtLoginOrbitalContent(
                statusText = if (loginSucceeded) "登录成功" else stageMessages[stageIndex.coerceIn(0, stageMessages.lastIndex)],
                subtitleText = if (loginSucceeded) "即将返回宿舍电费" else "正在为你直连学校缴费一卡通",
                succeeded = loginSucceeded,
                theme = CampusOrbitalTheme.ECARD,
                centerIcon = Icons.Rounded.Badge,
                centerTint = Color(0xFFF59E0B)
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.groupedBackground)
            ) {
                IosGlassTopBar(title = "缴费一卡通", onBack = { if (!loading && !ecardState.isLoading) onBack() })
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
            QueryModeTabs(
                selected = tab,
                onSelect = { mode ->
                    tab = mode
                    // 切到「免登录」= 选择免登录方式；
                    // 切到「登录查询」只有已登录时才切回登录查询，未登录时不动当前查询方式
                    if (mode == EcardQueryMode.PUBLIC) {
                        ecardStore.setQueryMode(EcardQueryMode.PUBLIC)
                    } else if (ecardState.isLoggedIn) {
                        ecardStore.setQueryMode(EcardQueryMode.LOGIN)
                    }
                    error = null
                    endpointMessage = null
                }
            )

            if (!publicMode) {
                Text("广西制造工程职业技术学院 · 缴费一卡通", color = colors.secondaryText, fontSize = 14.sp)
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("学号") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("一卡通密码") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "忘记密码",
                            color = colors.accentBlue,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clickable(enabled = !loading) { onOpenResetPassword() }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = roomNo,
                    onValueChange = { roomNo = it },
                    label = { Text("宿舍号（如 1-101，可登录后再填）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { Text(it, color = colors.accentRed, fontSize = 13.sp) }
                Spacer(Modifier.height(4.dp))
                // 学号 / 密码 / 宿舍号任意一项被改过，就说明用户想重新登录
                val credentialsChanged = username.trim() != ecardState.username ||
                    password != ecardStore.savedPassword() ||
                    roomNo.trim() != ecardState.roomNo
                if (ecardState.isLoggedIn && !credentialsChanged) {
                    OutlinedButton(
                        onClick = { showLogoutDialog = true },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Text("退出缴费一卡通系统", color = colors.accentRed, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            error = null
                            scope.launch {
                                delay(140L)
                                loading = true
                                loginSucceeded = false
                                stageIndex = 0
                                val startedAt = System.currentTimeMillis()
                                val stageJob = launch {
                                    delay(1000L)
                                    stageIndex = 1
                                    delay(1100L)
                                    stageIndex = 2
                                }
                                val res = ecardStore.login(username, password, roomNo)
                                if (res.isSuccess) {
                                    password = ecardStore.savedPassword()
                                    val elapsed = System.currentTimeMillis() - startedAt
                                    if (elapsed < 3200L) {
                                        delay(3200L - elapsed)
                                    }
                                    stageJob.cancel()
                                    loginSucceeded = true
                                    delay(560L)
                                    onSuccess()
                                } else {
                                    stageJob.cancel()
                                    loading = false
                                    loginSucceeded = false
                                    error = res.exceptionOrNull()?.message ?: "登录失败"
                                }
                            }
                        },
                        enabled = !loading && username.isNotBlank() && password.isNotBlank(),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accentOrange, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Text("登录缴费一卡通系统", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                InsetGroupedSection(
                    title = "免登录公共查询"
                ) {
                    InsetGroupedRow(
                        title = "获取接口",
                        showChevron = false,
                        showDivider = endpointMessage == null,
                        onClick = {
                            endpointMessage = null
                            scope.launch {
                                endpointMessage = if (ecardStore.preparePublicEndpoint()) {
                                    "已获取到可用查询端点"
                                } else {
                                    null
                                }
                            }
                        },
                        trailing = if (ecardState.isLoading) {
                            { CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp) }
                        } else null
                    )
                    endpointMessage?.let {
                        Text(
                            text = it,
                            color = colors.accentGreen,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 14.dp)
                        )
                    }
                }

                InsetGroupedSection(title = "宿舍信息") {
                    Column(modifier = Modifier.padding(18.dp)) {
                        OutlinedTextField(
                            value = roomNo,
                            onValueChange = { roomNo = it },
                            label = { Text("宿舍号（如 1-101）") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                ecardState.errorMessage?.let {
                    Text(it, color = colors.accentRed, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 4.dp))
                }

                Button(
                    onClick = { scope.launch { ecardStore.updateRoomAndQuery(roomNo) } },
                    enabled = !ecardState.isLoading && !coolingDown && roomNo.isNotBlank(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentOrange, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    if (ecardState.isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Text(
                            text = if (coolingDown) "查询人数过多，请稍后再试" else "查询电量",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                ResultSection(ecardState)
            }
            Spacer(Modifier.height(100.dp))
                }
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("退出缴费一卡通", fontWeight = FontWeight.Bold) },
            text = { Text("会同时清除本机保存的一卡通账号密码及宿舍电量缓存", fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutDialog = false
                    ecardStore.logout()
                    username = ""
                    password = ""
                    roomNo = ""
                }) { Text("退出", color = colors.accentRed) }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun ResultSection(ecardState: EcardUiState) {
    val colors = LocalWtsColors.current
    val reading = ecardState.reading ?: return
    InsetGroupedSection(title = "查询结果") {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(reading.roomDisplayName, color = colors.secondaryText, fontSize = 13.sp)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = reading.remainingText,
                    color = colors.primaryText,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Black
                )
                ecardState.deltaText?.let { delta ->
                    Spacer(Modifier.width(6.dp))
                    Text(delta, color = colors.secondaryText, fontSize = 12.sp)
                }
            }
            Text(
                text = "上次查询：" + SimpleDateFormat("M月d日 HH:mm", Locale.CHINA)
                    .format(Date(reading.updatedAtMillis)),
                color = colors.secondaryText,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun QueryModeTabs(selected: EcardQueryMode, onSelect: (EcardQueryMode) -> Unit) {
    val colors = LocalWtsColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.cardBackground,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(3.dp)) {
            listOf(EcardQueryMode.LOGIN to "登录查询", EcardQueryMode.PUBLIC to "免登录").forEach { (mode, label) ->
                val active = selected == mode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) colors.accentOrange else Color.Transparent)
                        .clickable { onSelect(mode) }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (active) Color.White else colors.primaryText,
                        fontSize = 15.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun EcardResetPasswordWebScreen(onBack: () -> Unit) {
    val colors = LocalWtsColors.current
    var progress by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        IosGlassTopBar(title = "重置一卡通密码", onBack = onBack)
        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.fillMaxWidth()
            )
        }
        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        webViewClient = WebViewClient()
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                progress = newProgress
                            }
                        }
                        loadUrl(EcardClient.RESET_PASSWORD_URL)
                    }
                }
            )
        }
    }
}
