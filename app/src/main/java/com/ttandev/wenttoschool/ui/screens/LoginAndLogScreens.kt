package com.ttandev.wenttoschool.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Search
import java.io.File
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ttandev.wenttoschool.academic.AcademicStore
import com.ttandev.wenttoschool.core.AppLog
import com.ttandev.wenttoschool.core.LogLevel
import com.ttandev.wenttoschool.shower.ShowerStore
import com.ttandev.wenttoschool.ui.theme.IosGlassTopBar
import com.ttandev.wenttoschool.ui.theme.LiquidGlassPill
import com.ttandev.wenttoschool.ui.theme.LocalWtsColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun JwxtLoginScreen(
    academicStore: AcademicStore,
    onSuccess: () -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalWtsColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var username by remember { mutableStateOf(academicStore.state.value.savedUsername) }
    var password by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        IosGlassTopBar(title = "登录教务系统", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("广西制造工程职业技术学院 · 青果教务", color = colors.secondaryText, fontSize = 14.sp)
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
                    label = { Text("教务密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                val xiquerHint = remember(colors.accentBlue, colors.secondaryText) {
                    buildAnnotatedString {
                        append("密码与喜鹊儿App的登录密码一致，若忘记密码可以打开喜鹊儿")
                        withLink(
                            LinkAnnotation.Clickable(
                                tag = "xiquer_reset",
                                styles = TextLinkStyles(
                                    style = SpanStyle(
                                        color = colors.accentBlue,
                                        fontWeight = FontWeight.Medium
                                    )
                                ),
                                linkInteractionListener = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("xiquer://")))
                                    }.onFailure {
                                        error = "未检测到喜鹊儿App，请先安装后再重置密码"
                                    }
                                }
                            )
                        ) {
                            append("重置密码")
                        }
                    }
                }
                Text(
                    text = xiquerHint,
                    color = colors.secondaryText,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(start = 4.dp)
                )
                Text(
                    text = "账号密码加密保存在本机安全存储中，用于获取课表、成绩与考试安排",
                    color = colors.secondaryText,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
            error?.let { Text(it, color = colors.accentRed, fontSize = 13.sp) }
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = {
                    loading = true
                    error = null
                    scope.launch {
                        val res = academicStore.loginAndFetch(username, password)
                        loading = false
                        res.onSuccess { onSuccess() }
                            .onFailure { error = it.message ?: "登录失败" }
                    }
                },
                enabled = !loading && username.isNotBlank() && password.isNotBlank(),
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text("登录并同步课表", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun QuzhiLoginScreen(
    showerStore: ShowerStore,
    onSuccess: () -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalWtsColors.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableIntStateOf(0) }
    var rememberPassword by remember { mutableStateOf(showerStore.session.isRememberPassword()) }
    var phone by remember { mutableStateOf(showerStore.session.savedPhone()) }
    var password by remember { mutableStateOf(showerStore.session.savedPassword()) }
    var smsCode by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        IosGlassTopBar(title = "登录趣智校园", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(selected = mode == 0, onClick = { mode = 0 }, shape = SegmentedButtonDefaults.itemShape(0, 2)) {
                    Text("密码登录")
                }
                SegmentedButton(selected = mode == 1, onClick = { mode = 1 }, shape = SegmentedButtonDefaults.itemShape(1, 2)) {
                    Text("验证码登录")
                }
            }

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("手机号") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth()
            )

            if (mode == 0) {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { rememberPassword = !rememberPassword }
                ) {
                    Checkbox(
                        checked = rememberPassword,
                        onCheckedChange = { rememberPassword = it }
                    )
                    Text(
                        text = "记住密码（加密保存在本机）",
                        color = colors.secondaryText,
                        fontSize = 13.sp
                    )
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = smsCode,
                        onValueChange = { smsCode = it },
                        label = { Text("短信验证码") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            error = null
                            scope.launch {
                                showerStore.sendSmsCode(phone)
                                    .onSuccess { info = "验证码已发送" }
                                    .onFailure { error = it.message }
                            }
                        },
                        enabled = phone.length == 11,
                        modifier = Modifier.height(56.dp)
                    ) { Text("获取验证码") }
                }
            }

            info?.let { Text(it, color = colors.accentGreen, fontSize = 13.sp) }
            error?.let { Text(it, color = colors.accentRed, fontSize = 13.sp) }

            Button(
                onClick = {
                    loading = true
                    error = null
                    scope.launch {
                        val res = if (mode == 0) {
                            showerStore.loginPassword(phone, password, rememberPassword)
                        } else {
                            showerStore.loginSms(phone, smsCode)
                        }
                        loading = false
                        res.onSuccess { onSuccess() }
                            .onFailure { error = it.message ?: "登录失败" }
                    }
                },
                enabled = !loading && phone.length == 11 && (if (mode == 0) password.isNotBlank() else smsCode.isNotBlank()),
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                if (loading) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                else Text("登录", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun LogScreen(onBack: () -> Unit) {
    val colors = LocalWtsColors.current
    val context = LocalContext.current
    val entries by AppLog.entries.collectAsState()
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss.SSS", Locale.US) }
    var filterIndex by remember { mutableIntStateOf(0) } // 0: 全部, 1: 警告, 2: 错误
    var searchText by remember { mutableStateOf("") }

    val filterLabels = remember { listOf("全部", "警告", "错误") }
    val visibleEntries = remember(entries, filterIndex, searchText) {
        val kw = searchText.trim()
        entries.filter { entry ->
            val levelOk = when (filterIndex) {
                1 -> entry.level == LogLevel.WARN
                2 -> entry.level == LogLevel.ERROR
                else -> true
            }
            levelOk && (kw.isEmpty() ||
                entry.title.contains(kw, ignoreCase = true) ||
                entry.detail.contains(kw, ignoreCase = true))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        IosGlassTopBar(
            title = "运行日志",
            onBack = onBack,
            trailing = {
                LiquidGlassPill(
                    onClick = {
                        runCatching {
                            val ts = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                            val dir = File(context.cacheDir, "logs").apply { mkdirs() }
                            val file = File(dir, "wenttoschool-log-$ts.wtslog")
                            file.writeText(AppLog.exportText(), Charsets.UTF_8)
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                file
                            )
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/octet-stream"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_SUBJECT, file.name)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "导出运行日志"))
                        }
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(Icons.Rounded.IosShare, contentDescription = "导出日志", tint = colors.accentBlue, modifier = Modifier.size(19.dp))
                }
            }
        )

        // 日志分类胶囊：全部 / 警告 / 错误（对齐 iOS）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            filterLabels.forEachIndexed { idx, label ->
                val active = filterIndex == idx
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (active) colors.accentBlue else colors.cardBackground)
                        .clickable { filterIndex = idx }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (active) Color.White else colors.secondaryText,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            if (entries.isNotEmpty()) {
                Text(
                    text = "清空",
                    color = colors.accentBlue,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { AppLog.clear() }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // 搜索框
        OutlinedTextField(
            value = searchText,
            onValueChange = { searchText = it },
            placeholder = { Text("搜索日志内容", fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
            trailingIcon = if (searchText.isNotEmpty()) {
                {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "清除搜索",
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { searchText = "" }
                    )
                }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .padding(bottom = 8.dp)
        )

        if (visibleEntries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (entries.isEmpty()) "暂无日志" else "暂无匹配日志",
                    color = colors.secondaryText,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(visibleEntries, key = { it.id }) { entry ->
                    val tint = when (entry.level) {
                        LogLevel.INFO -> colors.accentBlue
                        LogLevel.WARN -> colors.accentOrange
                        LogLevel.ERROR -> colors.accentRed
                    }
                    Surface(shape = RoundedCornerShape(14.dp), color = colors.cardBackground, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(timeFmt.format(Date(entry.timestamp)), color = colors.secondaryText, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                Text(entry.title, color = tint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                            if (entry.detail.isNotEmpty()) {
                                Text(entry.detail, color = colors.secondaryText, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(100.dp)) }
            }
        }
    }
}
