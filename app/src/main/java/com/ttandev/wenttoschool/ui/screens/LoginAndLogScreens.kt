package com.ttandev.wenttoschool.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shower
import androidx.compose.material.icons.rounded.WaterDrop
import java.io.File
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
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
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    var username by remember {
        mutableStateOf(
            academicStore.rememberedUsername().ifEmpty { academicStore.state.value.savedUsername }
        )
    }
    var password by remember { mutableStateOf(academicStore.rememberedPassword()) }
    var rememberPassword by remember { mutableStateOf(academicStore.isRememberPassword()) }
    var loading by remember { mutableStateOf(false) }
    var loginSucceeded by remember { mutableStateOf(false) }
    var stageIndex by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }

    val stageMessages = remember {
        listOf(
            "正在连接教务系统…",
            "正在验证账号并拉取课表…",
            "正在解析课程与学期信息…"
        )
    }

    // 登录解析期间拦截物理返回，防止中断状态
    BackHandler(enabled = loading) {}

    AnimatedContent(
        targetState = loading,
        transitionSpec = {
            (fadeIn(tween(260)) + scaleIn(initialScale = 0.96f, animationSpec = tween(260))) togetherWith fadeOut(tween(200))
        },
        label = "jwxtLoginState",
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) { isLoading ->
        if (isLoading) {
            JwxtLoginOrbitalContent(
                statusText = if (loginSucceeded) "课表同步完成" else stageMessages[stageIndex.coerceIn(0, stageMessages.lastIndex)],
                subtitleText = if (loginSucceeded) "即将进入课表" else "正在为你同步本学期教务数据",
                succeeded = loginSucceeded
            )
        } else {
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    rememberPassword = !rememberPassword
                                    if (!rememberPassword) academicStore.clearRememberedCredential()
                                }
                        ) {
                            Checkbox(
                                checked = rememberPassword,
                                onCheckedChange = { checked ->
                                    rememberPassword = checked
                                    if (!checked) academicStore.clearRememberedCredential()
                                }
                            )
                            Text(
                                text = "记住密码",
                                color = colors.secondaryText,
                                fontSize = 13.sp
                            )
                        }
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
                    }
                    error?.let { Text(it, color = colors.accentRed, fontSize = 13.sp) }
                    Spacer(Modifier.height(6.dp))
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
                                val res = academicStore.loginAndFetch(username, password)
                                if (res.isSuccess) {
                                    if (rememberPassword) {
                                        academicStore.saveRememberedCredential(username, password)
                                    } else {
                                        academicStore.clearRememberedCredential()
                                    }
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
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Text("登录并同步课表", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/**
 * 96 粒子物理运动曲线引擎（基于 ngocdevv/icloud-sign-in-animation, MIT License）
 */
private object CampusSignInMotion {
    const val STAGE_SIZE = 331.0
    const val INTRO_DURATION = 800.0
    const val ORBIT_PERIOD = 12000.0
    const val PHASE_DEGREES = -0.314
    const val FIRST_ICON = 800.0
    const val ICON_INTERVAL = 1500.0
    const val ICON_DURATION = 1700.0
    const val ICON_BOX_SIZE = 86.0
    const val RESTING_SCALE = 0.182995745
    const val TAU = PI * 2

    data class ParticleMeta(val angle: Double, val radius: Double, val dotRadius: Double, val revealDelay: Double)
    data class IconState(val scale: Double, val glyphOpacity: Double, val opacity: Double)
    data class Response(val radial: Double, val tangential: Double, val scale: Double)

    private val laneRadii = doubleArrayOf(0.304229607, 0.346394763, 0.383635448, 0.437734139)
    private val laneDotRadii = doubleArrayOf(0.014431017, 0.018650554, 0.017945619, 0.024984894)
    val particles = Array(96) { index ->
        val lane = index % 4
        val slot = index / 4
        ParticleMeta(
            slot / 24.0 * TAU + if (lane % 2 == 0) 0.0 else TAU / 48,
            laneRadii[lane],
            laneDotRadii[lane],
            ((slot * 5 + lane * 11) % 24) / 24.0 * 0.42
        )
    }
    val carrierIndices = IntArray(4) { iconIndex ->
        val target = -PI / 2 + iconIndex * PI / 4
        var closest = 3
        var distance = Double.POSITIVE_INFINITY
        for (index in 3 until particles.size step 4) {
            val delta = particles[index].angle - target
            val angularDistance = abs(atan2(sin(delta), cos(delta)))
            if (angularDistance < distance) {
                closest = index
                distance = angularDistance
            }
        }
        closest
    }
    private val carrierSlots = IntArray(96) { carrierIndices.indexOf(it) }

    private val radialTimes = doubleArrayOf(0.0, 50.0, 100.0, 150.0, 200.0, 250.0, 300.0, 350.0, 400.0, 450.0, 500.0, 550.0, 600.0, 650.0, 700.0, 750.0, 800.0)
    private val radialValues = doubleArrayOf(0.307917, 0.317723, 0.345109, 0.385948, 0.457981, 0.543629, 0.635995, 0.7246, 0.801949, 0.864439, 0.911718, 0.945457, 0.96833, 0.983003, 0.991954, 0.997012, 1.0)
    private val rotationTimes = doubleArrayOf(0.0, 16.667, 33.333, 50.0, 66.667, 83.333, 100.0, 116.667, 135.0, 150.0, 201.7, 251.7, 301.7, 351.7, 401.7, 503.3, 553.3, 605.0, 656.7, 705.0, 753.3, 800.0)
    private val rotationValues = doubleArrayOf(-73.7132, -73.0679, -72.3491, -71.5324, -70.6177, -69.605, -68.4943, -67.3151, -65.8897, -64.6, -57.0, -47.3, -37.5, -29.5, -23.1, -13.7, -10.3, -7.4, -5.0, -3.0, -1.3, 0.0)
    private val sizeTimes = doubleArrayOf(0.0, 150.0, 200.0, 250.0, 300.0, 350.0, 400.0, 500.0, 650.0, 800.0)
    private val innerSizes = doubleArrayOf(0.2, 0.227, 0.333, 0.437, 0.548, 0.654, 0.745, 0.881, 0.98, 1.0)
    private val outerSizes = doubleArrayOf(0.4, 0.471, 0.532, 0.606, 0.693, 0.776, 0.843, 0.934, 0.99, 1.0)
    private val colorTimes = doubleArrayOf(0.0, 100.0, 150.0, 200.0, 250.0, 300.0, 350.0, 400.0, 800.0)
    private val colorValues = doubleArrayOf(0.180758, 0.259296, 0.468568, 0.602909, 0.74193, 0.837831, 0.913511, 0.997463, 1.0)
    private val morphTimes = doubleArrayOf(0.0, 36.7, 101.7, 168.3, 233.3, 401.7, 900.0, 1203.3, 1403.3, 1505.0, 1538.3, 1591.7, 1690.0, 1700.0)
    private val morphValues = doubleArrayOf(0.0, 0.114, 0.531, 0.91, 0.995, 0.916, 0.9, 0.812, 0.663, 0.541, 0.487, 0.395, 0.092, 0.0)
    private val colorStops = arrayOf(
        doubleArrayOf(0.0, 0.6481, 0.3644, 0.8077), doubleArrayOf(0.12, 0.5204, 0.4438, 0.9178),
        doubleArrayOf(0.25, 0.5047, 0.7263, 0.9175), doubleArrayOf(0.38, 0.7629, 0.7879, 0.7529),
        doubleArrayOf(0.5, 0.8747, 0.7479, 0.6191), doubleArrayOf(0.62, 0.8898, 0.6237, 0.5132),
        doubleArrayOf(0.75, 0.8345, 0.4229, 0.4616), doubleArrayOf(0.87, 0.7759, 0.3873, 0.6345),
        doubleArrayOf(1.0, 0.6481, 0.3644, 0.8077)
    )
    private val colorLut = Array(256) { index ->
        val at = index / 255.0
        var stop = 0
        while (stop < colorStops.size - 2 && at > colorStops[stop + 1][0]) stop++
        val from = colorStops[stop]
        val to = colorStops[stop + 1]
        val progress = (at - from[0]) / (to[0] - from[0])
        DoubleArray(3) { channel -> mix(from[channel + 1], to[channel + 1], progress) }
    }
    val academicCarrierColors = arrayOf(
        doubleArrayOf(22 / 255.0, 138 / 255.0, 244 / 255.0), // 课表 · 校园蓝
        doubleArrayOf(99 / 255.0, 102 / 255.0, 241 / 255.0), // 成绩 · 靛紫
        doubleArrayOf(245 / 255.0, 158 / 255.0, 11 / 255.0), // 考试 · 琥珀橙
        doubleArrayOf(40 / 255.0, 220 / 255.0, 74 / 255.0)   // 校园生活 · 青绿
    )
    val quzhiCarrierColors = arrayOf(
        doubleArrayOf(14 / 255.0, 165 / 255.0, 233 / 255.0), // 淋浴用水 · 天青蓝
        doubleArrayOf(37 / 255.0, 99 / 255.0, 235 / 255.0),  // 蓝牙搜阀 · 蔚蓝
        doubleArrayOf(16 / 255.0, 185 / 255.0, 129 / 255.0), // 消费账单 · 翡翠绿
        doubleArrayOf(245 / 255.0, 158 / 255.0, 11 / 255.0)  // 扫码添阀 · 暖琥珀
    )
    val ecardCarrierColors = arrayOf(
        doubleArrayOf(245 / 255.0, 158 / 255.0, 11 / 255.0), // 校园一卡通 · 琥珀橙
        doubleArrayOf(239 / 255.0, 68 / 255.0, 68 / 255.0),  // 宿舍房间 · 暖珊瑚
        doubleArrayOf(16 / 255.0, 185 / 255.0, 129 / 255.0), // 电量趋势 · 翡翠绿
        doubleArrayOf(59 / 255.0, 130 / 255.0, 246 / 255.0)  // 定时同步 · 蔚蓝
    )
    private val introBlue = doubleArrayOf(0.24, 0.53, 0.92)

    fun clamp(value: Double) = value.coerceIn(0.0, 1.0)
    fun mix(from: Double, to: Double, progress: Double) = from + (to - from) * progress
    fun smoothstep(from: Double, to: Double, value: Double): Double {
        val progress = clamp((value - from) / (to - from))
        return progress * progress * (3 - 2 * progress)
    }
    private fun modulo(value: Double, divisor: Double) = ((value % divisor) + divisor) % divisor

    private fun track(time: Double, times: DoubleArray, values: DoubleArray): Double {
        if (time <= times[0]) return values[0]
        for (index in 1 until times.size) if (time <= times[index])
            return mix(values[index - 1], values[index], clamp((time - times[index - 1]) / (times[index] - times[index - 1])))
        return values.last()
    }

    private fun radialScale(elapsedMs: Double) = track(max(0.0, elapsedMs), radialTimes, radialValues)
    private fun orbitRotation(elapsedMs: Double) = if (elapsedMs < INTRO_DURATION)
        (track(max(0.0, elapsedMs), rotationTimes, rotationValues) + PHASE_DEGREES) * PI / 180
    else PHASE_DEGREES * PI / 180 + ((elapsedMs - INTRO_DURATION) / ORBIT_PERIOD) * TAU

    private fun icon(elapsedMs: Double, index: Int): IconState {
        val firstAppearance = FIRST_ICON + index * ICON_INTERVAL
        if (elapsedMs < firstAppearance) return IconState(RESTING_SCALE, 0.0, 0.0)
        val local = modulo(elapsedMs - firstAppearance, ICON_INTERVAL * 4)
        if (local > ICON_DURATION) return IconState(RESTING_SCALE, 0.0, 0.0)
        val scale = mix(RESTING_SCALE, 1.04, track(local, morphTimes, morphValues))
        return IconState(
            scale,
            smoothstep(RESTING_SCALE, RESTING_SCALE + 0.3, scale),
            smoothstep(0.0, 150.0, local) * (1 - smoothstep(ICON_DURATION - 300, ICON_DURATION, local))
        )
    }

    private fun entrance(progress: Double, delay: Double, lane: Int): Double {
        val settled = mix(0.7, 1.0, smoothstep(0.0, 0.25, clamp(progress)))
        if (lane % 2 == 1) return settled
        val start = max(0.0, delay) * 2 / 3
        return settled * smoothstep(start, start + 0.04, clamp(progress))
    }

    private fun computeResponse(particleIndex: Int, carrierIndex: Int): Response {
        val lane = particleIndex % 4
        val angularDelta = atan2(
            sin(particles[particleIndex].angle - particles[carrierIndex].angle),
            cos(particles[particleIndex].angle - particles[carrierIndex].angle)
        )
        val delta = abs(angularDelta)
        val direction = if (angularDelta < 0) -1 else 1
        val halfStep = PI / 24
        val fullStep = PI / 12
        val measured = when {
            lane == 0 && abs(delta - halfStep) <= 0.001 -> Response(-17.4, direction * 15.1, 0.735)
            lane == 0 && abs(delta - halfStep * 3) <= 0.001 -> Response(-9.6, direction * 11.2, 0.738)
            lane == 1 && delta <= 0.001 -> Response(-81.6, 0.0, 0.75)
            lane == 1 && abs(delta - fullStep) <= 0.001 -> Response(-21.2, direction * 22.6, 0.75)
            lane == 2 && abs(delta - halfStep) <= 0.001 -> Response(33.2, direction * 120.9, 0.75)
            lane == 3 && abs(delta - fullStep) <= 0.001 -> Response(43.1, direction * 45.2, 0.7)
            else -> Response(0.0, 0.0, 1.0)
        }
        return Response(measured.radial / 3.0, measured.tangential / 3.0, measured.scale)
    }

    private val responses = Array(4) { icon -> Array(96) { dot -> computeResponse(dot, carrierIndices[icon]) } }

    class ParticleState {
        var x = 0.0; var y = 0.0; var radius = 0.0
        var red = 0.0; var green = 0.0; var blue = 0.0; var alpha = 0.0
    }

    class Scene {
        val dots = Array(96) { ParticleState() }
        val icons = Array(4) { IconState(RESTING_SCALE, 0.0, 0.0) }
        var radialScale = 0.0
        var rotation = 0.0
    }

    fun sample(
        elapsedMs: Double,
        size: Double,
        into: Scene,
        carrierColors: Array<DoubleArray> = academicCarrierColors
    ): Scene {
        val ratio = size / STAGE_SIZE
        val intro = clamp(elapsedMs / INTRO_DURATION)
        val bloom = track(intro * INTRO_DURATION, colorTimes, colorValues)
        into.radialScale = radialScale(elapsedMs)
        into.rotation = orbitRotation(elapsedMs)
        for (index in 0..3) into.icons[index] = icon(elapsedMs, index)
        for (index in particles.indices) {
            val particle = particles[index]
            val angle = particle.angle + into.rotation
            val cosAngle = cos(angle); val sinAngle = sin(angle)
            val radius = size * particle.radius * into.radialScale
            var x = cosAngle * radius; var y = sinAngle * radius; var scale = 1.0
            for (icon in 0..3) {
                val strength = clamp((into.icons[icon].scale - RESTING_SCALE) / (1.04 - RESTING_SCALE))
                val response = responses[icon][index]
                val radial = response.radial * ratio * strength
                val tangential = response.tangential * ratio * strength
                x += cosAngle * radial - sinAngle * tangential
                y += sinAngle * radial + cosAngle * tangential
                scale = min(scale, 1 - (1 - response.scale) * strength)
            }
            val dot = into.dots[index]
            dot.x = x; dot.y = y
            dot.radius = size * particle.dotRadius * track(intro * INTRO_DURATION, sizeTimes, if (index % 4 >= 2) outerSizes else innerSizes) * scale
            val slot = carrierSlots[index]
            val carrierActive = slot >= 0 && elapsedMs >= FIRST_ICON + slot * ICON_INTERVAL
            if (carrierActive) dot.radius = max(dot.radius, ICON_BOX_SIZE * ratio * max(0.0, into.icons[slot].scale) / 2)
            val colorIndex = min(255, floor(modulo(atan2(y, x), TAU) / TAU * 255).toInt())
            dot.red = mix(introBlue[0], colorLut[colorIndex][0], bloom)
            dot.green = mix(introBlue[1], colorLut[colorIndex][1], bloom)
            dot.blue = mix(introBlue[2], colorLut[colorIndex][2], bloom)
            dot.alpha = entrance(intro, particle.revealDelay, index % 4) * 0.96
            if (carrierActive) {
                val frame = into.icons[slot]; val color = carrierColors[slot]
                dot.red = mix(dot.red, color[0], frame.glyphOpacity)
                dot.green = mix(dot.green, color[1], frame.glyphOpacity)
                dot.blue = mix(dot.blue, color[2], frame.glyphOpacity)
                dot.alpha = max(dot.alpha, frame.opacity * 0.96)
            }
        }
        return into
    }
}

internal enum class CampusOrbitalTheme { ACADEMIC, QUZHI, ECARD }

/**
 * 96 粒子校园登录星环动效：
 * 4 层交错星轨绽放公转 + 外圈宿主圆点放大成校园徽章（邻近粒子物理推开避让）+ 成功后向中央收缩变绿勾。
 */
@Composable
internal fun JwxtLoginOrbitalContent(
    statusText: String,
    subtitleText: String,
    succeeded: Boolean,
    theme: CampusOrbitalTheme = CampusOrbitalTheme.ACADEMIC,
    centerIcon: ImageVector = Icons.Rounded.School,
    centerTint: Color? = null
) {
    val colors = LocalWtsColors.current
    var elapsedMs by remember { mutableFloatStateOf(0f) }
    var succeededAtMs by remember { mutableStateOf<Float?>(null) }
    val scene = remember { CampusSignInMotion.Scene() }
    val badgeIcons = remember(theme) {
        when (theme) {
            CampusOrbitalTheme.ACADEMIC -> listOf(
                Icons.Rounded.CalendarMonth,
                Icons.AutoMirrored.Rounded.ShowChart,
                Icons.AutoMirrored.Rounded.Assignment,
                Icons.Rounded.AutoAwesome
            )
            CampusOrbitalTheme.QUZHI -> listOf(
                Icons.Rounded.Shower,
                Icons.AutoMirrored.Rounded.BluetoothSearching,
                Icons.AutoMirrored.Rounded.ReceiptLong,
                Icons.Rounded.QrCodeScanner
            )
            CampusOrbitalTheme.ECARD -> listOf(
                Icons.Rounded.Badge,
                Icons.Rounded.Home,
                Icons.AutoMirrored.Rounded.ShowChart,
                Icons.Rounded.AccessTime
            )
        }
    }
    val carrierColors = remember(theme) {
        when (theme) {
            CampusOrbitalTheme.ACADEMIC -> CampusSignInMotion.academicCarrierColors
            CampusOrbitalTheme.QUZHI -> CampusSignInMotion.quzhiCarrierColors
            CampusOrbitalTheme.ECARD -> CampusSignInMotion.ecardCarrierColors
        }
    }

    LaunchedEffect(succeeded) {
        if (succeeded) {
            if (succeededAtMs == null) succeededAtMs = elapsedMs
        } else {
            succeededAtMs = null
        }
    }

    LaunchedEffect(Unit) {
        // 先让登录转场淡入稳定，再从 0ms 开始逐帧推进星环绽放动画
        delay(120)
        var prevNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { frameNanos ->
                val dtMs = ((frameNanos - prevNanos) / 1_000_000.0).toFloat().coerceIn(0f, 32f)
                prevNanos = frameNanos
                elapsedMs += dtMs
            }
        }
    }

    val stageDp = 266.0
    val ratio = stageDp / CampusSignInMotion.STAGE_SIZE
    CampusSignInMotion.sample(elapsedMs.toDouble(), stageDp, scene, carrierColors)

    val shrinkProgress = if (succeeded && succeededAtMs != null) {
        ((elapsedMs - succeededAtMs!!) / 460.0).coerceIn(0.0, 1.0)
    } else {
        0.0
    }
    val shrinkEase = shrinkProgress * shrinkProgress * (3.0 - 2.0 * shrinkProgress)
    val radiusFactor = (1.0 - shrinkEase).coerceAtLeast(0.0)
    val dotFade = if (shrinkProgress < 0.55) 1.0 else (1.0 - (shrinkProgress - 0.55) / 0.45).coerceAtLeast(0.0)
    val greenMix = CampusSignInMotion.smoothstep(0.0, 0.45, shrinkProgress)
    val introGrow = CampusSignInMotion.smoothstep(0.0, 0.62, CampusSignInMotion.clamp(elapsedMs / 1050.0))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.cardBackground)
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(332.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // 在 DrawScope 内显式读取 elapsedMs 并实时采样，确保每一帧都会触发 Canvas 重绘，彻底消除开场跳帧
                val currentMs = elapsedMs.toDouble()
                CampusSignInMotion.sample(currentMs, stageDp, scene, carrierColors)
                if (dotFade <= 0.01) return@Canvas
                val center = Offset(size.width / 2f, size.height / 2f)
                for (dot in scene.dots) {
                    val alpha = dot.alpha * dotFade
                    val rDp = dot.radius * (0.35 + 0.65 * radiusFactor)
                    if (alpha <= 0.005 || rDp <= 0.2) continue
                    val r = if (succeeded) CampusSignInMotion.mix(dot.red, 34.0 / 255.0, greenMix) else dot.red
                    val g = if (succeeded) CampusSignInMotion.mix(dot.green, 197.0 / 255.0, greenMix) else dot.green
                    val b = if (succeeded) CampusSignInMotion.mix(dot.blue, 94.0 / 255.0, greenMix) else dot.blue
                    drawCircle(
                        color = Color(r.toFloat(), g.toFloat(), b.toFloat(), alpha.toFloat()),
                        radius = rDp.dp.toPx(),
                        center = Offset(
                            center.x + (dot.x * radiusFactor).dp.toPx(),
                            center.y + (dot.y * radiusFactor).dp.toPx()
                        )
                    )
                }
            }

            // 4 个外圈宿主圆点吹大后渐显的校园服务图标
            val iconAlphaFactor = if (succeeded) (1.0 - shrinkProgress * 2.4).coerceAtLeast(0.0) else 1.0
            if (iconAlphaFactor > 0.01) {
                for (idx in 0..3) {
                    val frame = scene.icons[idx]
                    val iconAlpha = frame.glyphOpacity * iconAlphaFactor
                    if (iconAlpha <= 0.01) continue
                    val meta = CampusSignInMotion.particles[CampusSignInMotion.carrierIndices[idx]]
                    val angle = meta.angle + scene.rotation
                    val orbitDp = stageDp * meta.radius * scene.radialScale * radiusFactor
                    val xDp = cos(angle) * orbitDp
                    val yDp = sin(angle) * orbitDp
                    val iconScale = (frame.scale * ratio * (0.35 + 0.65 * radiusFactor)).toFloat()
                    Icon(
                        imageVector = badgeIcons[idx],
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier
                            .offset(x = xDp.dp, y = yDp.dp)
                            .size(38.dp)
                            .scale(iconScale)
                            .alpha(iconAlpha.toFloat())
                    )
                }
            }

            // 中央主徽章（进场弹性放大 / 成功后切换绿色对勾）
            val centerScale = if (succeeded) {
                (1.0 + 0.08 * sin(shrinkProgress * PI)).toFloat()
            } else {
                CampusSignInMotion.mix(0.45, 1.0, introGrow).toFloat()
            }
            Box(
                modifier = Modifier
                    .scale(centerScale)
                    .size(82.dp)
                    .clip(CircleShape)
                    .background(
                        if (succeeded) Color(0xFF22C55E).copy(alpha = 0.14f)
                        else (centerTint?.copy(alpha = 0.12f) ?: colors.primaryText.copy(alpha = 0.06f))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (succeeded) Icons.Rounded.Check else centerIcon,
                    contentDescription = null,
                    tint = if (succeeded) Color(0xFF22C55E) else (centerTint ?: colors.primaryText),
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        Spacer(Modifier.height(32.dp))

        Text(
            text = statusText,
            color = colors.primaryText,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = subtitleText,
            color = colors.secondaryText,
            fontSize = 13.sp
        )
    }
}

@Composable
fun QuzhiLoginScreen(
    showerStore: ShowerStore,
    onSuccess: () -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalWtsColors.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableIntStateOf(0) }
    var rememberPassword by remember { mutableStateOf(showerStore.session.isRememberPassword()) }
    var phone by remember { mutableStateOf(showerStore.session.savedPhone()) }
    var password by remember { mutableStateOf(showerStore.session.savedPassword()) }
    var smsCode by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var loginSucceeded by remember { mutableStateOf(false) }
    var stageIndex by remember { mutableIntStateOf(0) }
    var info by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val stageMessages = remember {
        listOf(
            "正在连接趣智校园…",
            "正在验证账号并拉取钱包…",
            "正在同步近期消费记录…"
        )
    }

    BackHandler(enabled = loading) {}

    AnimatedContent(
        targetState = loading,
        transitionSpec = {
            (fadeIn(tween(260)) + scaleIn(initialScale = 0.96f, animationSpec = tween(260))) togetherWith fadeOut(tween(200))
        },
        label = "quzhiLoginState",
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) { isLoading ->
        if (isLoading) {
            JwxtLoginOrbitalContent(
                statusText = if (loginSucceeded) "登录成功" else stageMessages[stageIndex.coerceIn(0, stageMessages.lastIndex)],
                subtitleText = if (loginSucceeded) "即将返回" else "正在为你同步校园用水账户",
                succeeded = loginSucceeded,
                theme = CampusOrbitalTheme.QUZHI,
                centerIcon = Icons.Rounded.WaterDrop,
                centerTint = Color(0xFF168AF4)
            )
        } else {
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentType = ContentType.PhoneNumber }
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
                                text = "记住密码",
                                color = colors.secondaryText,
                                fontSize = 13.sp
                            )
                        }
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = smsCode,
                                onValueChange = { smsCode = it },
                                label = { Text("短信验证码") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .semantics { contentType = ContentType.SmsOtpCode }
                            )
                            Button(
                                onClick = {
                                    error = null
                                    scope.launch {
                                        showerStore.sendSmsCode(phone)
                                            .onSuccess { info = "验证码已发送" }
                                            .onFailure { error = it.message }
                                    }
                                },
                                enabled = phone.length == 11,
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.accentBlue,
                                    contentColor = Color.White,
                                    disabledContainerColor = colors.secondaryText.copy(alpha = 0.16f),
                                    disabledContentColor = colors.secondaryText
                                ),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp),
                                modifier = Modifier
                                    .padding(top = 8.dp)
                                    .height(56.dp)
                            ) { Text("获取验证码", fontSize = 13.sp, maxLines = 1) }
                        }
                    }

                    info?.let { Text(it, color = colors.accentGreen, fontSize = 13.sp) }
                    error?.let { Text(it, color = colors.accentRed, fontSize = 13.sp) }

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
                                val res = if (mode == 0) {
                                    showerStore.loginPassword(phone, password, rememberPassword)
                                } else {
                                    showerStore.loginSms(phone, smsCode)
                                }
                                if (res.isSuccess) {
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
                        enabled = !loading && phone.length == 11 && (if (mode == 0) password.isNotBlank() else smsCode.isNotBlank()),
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Text("登录", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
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

        // 日志分类胶囊：全部 / 警告 / 错误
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
