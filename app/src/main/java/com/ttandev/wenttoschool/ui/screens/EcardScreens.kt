package com.ttandev.wenttoschool.ui.screens

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.ttandev.wenttoschool.ecard.EcardClient
import com.ttandev.wenttoschool.ecard.EcardStore
import com.ttandev.wenttoschool.ui.theme.IosGlassTopBar
import com.ttandev.wenttoschool.ui.theme.LocalWtsColors
import kotlinx.coroutines.launch

@Composable
fun EcardLoginScreen(
    ecardStore: EcardStore,
    defaultUsername: String,
    onOpenResetPassword: () -> Unit,
    onSuccess: () -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalWtsColors.current
    val scope = rememberCoroutineScope()
    var username by remember { mutableStateOf(ecardStore.state.value.username.ifEmpty { defaultUsername }) }
    var password by remember { mutableStateOf("") }
    var roomNo by remember { mutableStateOf(ecardStore.state.value.roomNo) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        IosGlassTopBar(title = "登录缴费一卡通", onBack = { if (!loading) onBack() })
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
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
            Text(
                text = "账号密码加密保存在本机安全存储中，仅用于直连学校缴费一卡通查询宿舍电量。",
                color = colors.secondaryText,
                fontSize = 12.sp
            )
            error?.let { Text(it, color = colors.accentRed, fontSize = 13.sp) }
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    loading = true
                    error = null
                    scope.launch {
                        val res = ecardStore.login(username, password, roomNo)
                        loading = false
                        res.onSuccess { onSuccess() }
                            .onFailure { error = it.message ?: "登录失败" }
                    }
                },
                enabled = !loading && username.isNotBlank() && password.isNotBlank(),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = colors.accentOrange, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                } else {
                    Text("登录缴费一卡通系统", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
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
