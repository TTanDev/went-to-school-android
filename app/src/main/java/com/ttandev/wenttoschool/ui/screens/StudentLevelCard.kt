package com.ttandev.wenttoschool.ui.screens

import android.content.Context
import android.graphics.ImageDecoder
import android.graphics.drawable.Animatable as DrawableAnimatable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.widget.ImageView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.ttandev.wenttoschool.R
import com.ttandev.wenttoschool.academic.AcademicStore
import com.ttandev.wenttoschool.academic.AcademicUiState
import com.ttandev.wenttoschool.academic.Timetable
import com.ttandev.wenttoschool.ui.theme.InsetGroupedRow
import com.ttandev.wenttoschool.ui.theme.InsetGroupedSection
import com.ttandev.wenttoschool.ui.theme.IosGlassTopBar
import com.ttandev.wenttoschool.ui.theme.IosSwitch
import com.ttandev.wenttoschool.ui.theme.LocalWtsColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 学生等级卡计算模型（专科三年：Lv1 白银 / Lv2 浅金 / Lv3 深金 + 本学期实时进度）。
 */
data class StudentLevelInfo(
    val level: Int,
    val levelLabel: String,
    val gradeShort: String,
    val enrollText: String,
    val isFemale: Boolean,
    val progress: Float,
    val progressPercent: Int,
    val currentWeek: Int,
    val totalWeeks: Int,
    val remainText: String
) {
    companion object {
        fun from(timetable: Timetable, today: LocalDate = LocalDate.now()): StudentLevelInfo {
            val curYear = today.year
            val curMonth = today.monthValue

            var enrollYear: Int? = null
            var enrollDisplay = ""
            val rawEnroll = timetable.enrollmentDate?.trim().orEmpty()
            if (rawEnroll.isNotEmpty()) {
                val y = rawEnroll.split("-").firstOrNull()?.toIntOrNull()
                if (y != null && y in 2015..2040) {
                    enrollYear = y
                    enrollDisplay = "$rawEnroll 入学"
                }
            }
            if (enrollYear == null) {
                val y = timetable.studentNo.take(4).toIntOrNull()
                if (y != null && y in 2015..2040) {
                    enrollYear = y
                    enrollDisplay = "${y} 年入学"
                }
            }
            val resolvedYear = enrollYear ?: if (curMonth >= 9) curYear else curYear - 1
            if (enrollDisplay.isEmpty()) enrollDisplay = "${resolvedYear} 年入学"

            val academicYear = if (curMonth >= 9) curYear else curYear - 1
            val level = (academicYear - resolvedYear + 1).coerceIn(1, 3)
            val gradeShort = "%02d级".format(resolvedYear % 100)
            val isFemale = timetable.gender?.contains("女") == true

            val totalWeeks = timetable.totalWeeks.coerceAtLeast(1)
            val zone = ZoneId.systemDefault()
            val startMs = timetable.firstMonday.atStartOfDay(zone).toInstant().toEpochMilli()
            val endMs = timetable.firstMonday.plusDays((totalWeeks * 7).toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
            val nowMs = LocalDateTime.now().atZone(zone).toInstant().toEpochMilli()
            val span = (endMs - startMs).coerceAtLeast(1L).toDouble()
            val progress = ((nowMs - startMs) / span).toFloat().coerceIn(0f, 1f)
            val pct = (progress * 100f).roundToInt()

            val rawWeek = timetable.weekOf(today)
            val clampedWeek = rawWeek.coerceIn(1, totalWeeks)
            val remainWeeks = (totalWeeks - clampedWeek).coerceAtLeast(0)
            val remainText = when {
                rawWeek <= 0 -> "新学期即将开启 · 共 $totalWeeks 周"
                progress >= 1f -> "本学期已过 100% · 圆满收官"
                remainWeeks == 0 -> "本学期已过 ${pct}% · 最后一周冲刺"
                else -> "本学期已过 ${pct}% · 距期末 $remainWeeks 周"
            }

            return StudentLevelInfo(
                level = level,
                levelLabel = "Lv$level",
                gradeShort = gradeShort,
                enrollText = enrollDisplay,
                isFemale = isFemale,
                progress = progress,
                progressPercent = pct,
                currentWeek = clampedWeek,
                totalWeeks = totalWeeks,
                remainText = remainText
            )
        }
    }
}

/**
 * 生日祝福按「学号 + 自然年」记录已读状态：
 * - 当年关闭过一次后不再重复弹出（即使当天重新登录同一账号）；
 * - 切换为其他同学账号或进入下一年时会自动重新判定。
 */
object BirthdayGreetingStore {
    private const val PREF_NAME = "wts_birthday_v1"

    fun isBirthdayToday(rawBirthday: String?, today: LocalDate = LocalDate.now()): Boolean {
        val raw = rawBirthday?.trim().orEmpty()
        if (raw.isEmpty()) return false
        val parts = raw.split("-")
        if (parts.size < 3) return false
        val bMonth = parts[1].toIntOrNull() ?: return false
        val bDay = parts[2].toIntOrNull() ?: return false
        if (bMonth == today.monthValue && bDay == today.dayOfMonth) return true
        if (bMonth == 2 && bDay == 29 && today.monthValue == 2 && today.dayOfMonth == 28 && !today.isLeapYear) {
            return true
        }
        return false
    }

    private fun seenKey(studentNo: String, today: LocalDate): String =
        "seen_${studentNo}_${today.year}"

    fun shouldShow(context: Context, studentNo: String, rawBirthday: String?, today: LocalDate = LocalDate.now()): Boolean {
        if (studentNo.isBlank() || !isBirthdayToday(rawBirthday, today)) return false
        return !context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(seenKey(studentNo, today), false)
    }

    fun markSeen(context: Context, studentNo: String, today: LocalDate = LocalDate.now()) {
        if (studentNo.isBlank()) return
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(seenKey(studentNo, today), true)
            .apply()
    }
}

@Composable
private fun rememberGyroTilt(): State<Pair<Float, Float>> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(0f to 0f) }

    DisposableEffect(context) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (sm == null || sensor == null) {
            return@DisposableEffect onDispose {}
        }

        val rotMatrix = FloatArray(9)
        val orient = FloatArray(3)
        var basePitch: Float? = null
        var baseRoll: Float? = null
        var smoothPitch = 0f
        var smoothRoll = 0f

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                SensorManager.getOrientation(rotMatrix, orient)
                val p = orient[1]
                val r = orient[2]
                if (basePitch == null) {
                    basePitch = p
                    baseRoll = r
                }
                basePitch = basePitch!! * 0.992f + p * 0.008f
                baseRoll = baseRoll!! * 0.992f + r * 0.008f

                val dp = ((p - basePitch!!) / 0.45f).coerceIn(-1f, 1f)
                val dr = ((r - baseRoll!!) / 0.45f).coerceIn(-1f, 1f)
                smoothPitch += (dp - smoothPitch) * 0.16f
                smoothRoll += (dr - smoothRoll) * 0.16f
                state.value = smoothPitch to smoothRoll
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose { sm.unregisterListener(listener) }
    }

    return state
}

private data class LevelCardPalette(
    val cardGradient: List<Color>,
    val slabEdge: Color,
    val rimColors: List<Color>,
    val sheenColor: Color,
    val sheenAlpha: Float,
    val lvGradient: List<Color>,
    val lvExtrude: Color,
    val titleColor: Color,
    val subColor: Color,
    val pillBg: Color,
    val pillBorder: Color,
    val trackBg: Color,
    val trackFill: List<Color>,
    val thumbColor: Color,
    val shadowColor: Color
)

private fun levelPalette(level: Int): LevelCardPalette = when (level) {
    1 -> LevelCardPalette(
        cardGradient = listOf(Color(0xFFF8FBFF), Color(0xFFDEE7F2), Color(0xFFC1D0E3), Color(0xFF9CB0C9)),
        slabEdge = Color(0xFF7D93B0),
        rimColors = listOf(Color.White.copy(alpha = 0.95f), Color(0xFFE8F0FA).copy(alpha = 0.5f), Color(0xFF89A0BC).copy(alpha = 0.3f)),
        sheenColor = Color.White,
        sheenAlpha = 0.60f,
        lvGradient = listOf(Color(0xFF5F7896), Color(0xFF2C435E), Color(0xFF18283B)),
        lvExtrude = Color(0xFF8EA4BF),
        titleColor = Color(0xFF1C2B3D),
        subColor = Color(0xFF3C516B),
        pillBg = Color(0xFF1C2B3D).copy(alpha = 0.11f),
        pillBorder = Color(0xFF1C2B3D).copy(alpha = 0.16f),
        trackBg = Color(0xFF1C2B3D).copy(alpha = 0.16f),
        trackFill = listOf(Color(0xFF4F75A6), Color(0xFF213B5E)),
        thumbColor = Color.White,
        shadowColor = Color(0xFF152233)
    )
    2 -> LevelCardPalette(
        cardGradient = listOf(Color(0xFFFFF9E2), Color(0xFFF5DC93), Color(0xFFDEB356), Color(0xFFBF8E2E)),
        slabEdge = Color(0xFF9A6E18),
        rimColors = listOf(Color(0xFFFFFDF4).copy(alpha = 0.95f), Color(0xFFFFEBA8).copy(alpha = 0.55f), Color(0xFF9E6E16).copy(alpha = 0.35f)),
        sheenColor = Color(0xFFFFFDF2),
        sheenAlpha = 0.64f,
        lvGradient = listOf(Color(0xFFC98924), Color(0xFF945C0A), Color(0xFF5C3503)),
        lvExtrude = Color(0xFFE8BA5D),
        titleColor = Color(0xFF3D2504),
        subColor = Color(0xFF69450C),
        pillBg = Color(0xFF3D2504).copy(alpha = 0.12f),
        pillBorder = Color(0xFF3D2504).copy(alpha = 0.16f),
        trackBg = Color(0xFF3D2504).copy(alpha = 0.17f),
        trackFill = listOf(Color(0xFFAD7212), Color(0xFF633B03)),
        thumbColor = Color(0xFFFFFDF2),
        shadowColor = Color(0xFF664104)
    )
    else -> LevelCardPalette(
        cardGradient = listOf(Color(0xFF6E5222), Color(0xFF443114), Color(0xFF261B0B), Color(0xFF140E06)),
        slabEdge = Color(0xFFA67C2E),
        rimColors = listOf(Color(0xFFFFE9AD).copy(alpha = 0.88f), Color(0xFFCFA042).copy(alpha = 0.48f), Color(0xFF543B13).copy(alpha = 0.3f)),
        sheenColor = Color(0xFFFFEBAD),
        sheenAlpha = 0.36f,
        lvGradient = listOf(Color(0xFFFFF0BE), Color(0xFFE5B85B), Color(0xFFA87721)),
        lvExtrude = Color(0xFF4D340C),
        titleColor = Color(0xFFFDE5A8),
        subColor = Color(0xFFD1B06F),
        pillBg = Color(0xFFF7D788).copy(alpha = 0.16f),
        pillBorder = Color(0xFFFDE5A8).copy(alpha = 0.28f),
        trackBg = Color(0xFFF7D788).copy(alpha = 0.20f),
        trackFill = listOf(Color(0xFFFFE7A8), Color(0xFFC48A2B)),
        thumbColor = Color(0xFFFFF4CC),
        shadowColor = Color.Black
    )
}

/**
 * 3D 立体金属学生等级卡（V3 展台透视 + 陀螺仪倾斜 + 动态金属扫光 + 独立抠图人物）。
 */
@Composable
fun StudentLevelCard(
    info: StudentLevelInfo,
    modifier: Modifier = Modifier
) {
    val p = remember(info.level) { levelPalette(info.level) }
    val context = LocalContext.current
    val avatarRev by StudentCardAvatarStore.revision.collectAsState()
    val customAvatarFile = remember(avatarRev) {
        StudentCardAvatarStore.avatarFile(context).takeIf { it.exists() && it.length() > 0L }
    }
    val gyro by rememberGyroTilt()
    val scope = rememberCoroutineScope()
    val dragPitch = remember { Animatable(0f) }
    val dragRoll = remember { Animatable(0f) }
    val density = LocalDensity.current.density

    val activePitch = (gyro.first + dragPitch.value).coerceIn(-1f, 1f)
    val activeRoll = (gyro.second + dragRoll.value).coerceIn(-1f, 1f)
    val deckRotX = 16f + activePitch * 9f
    val deckRotY = activeRoll * 11f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(202.dp)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        scope.launch { dragPitch.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) }
                        scope.launch { dragRoll.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) }
                    },
                    onDragCancel = {
                        scope.launch { dragPitch.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) }
                        scope.launch { dragRoll.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) }
                    },
                    onDrag = { _, dragAmount ->
                        scope.launch {
                            dragRoll.snapTo((dragRoll.value + dragAmount.x / 220f).coerceIn(-1f, 1f))
                            dragPitch.snapTo((dragPitch.value - dragAmount.y / 220f).coerceIn(-1f, 1f))
                        }
                    }
                )
            }
    ) {
        // 1. 金属厚边 + 大倾角梯形透视卡面
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 28.dp)
                .height(158.dp)
                .graphicsLayer {
                    rotationX = deckRotX
                    rotationY = deckRotY
                    cameraDistance = 12f * density
                }
        ) {
            // 底部实体金属厚边
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .offset(y = 4.5.dp)
                    .shadow(
                        elevation = 16.dp,
                        shape = RoundedCornerShape(22.dp),
                        ambientColor = p.shadowColor,
                        spotColor = p.shadowColor
                    )
                    .clip(RoundedCornerShape(22.dp))
                    .background(p.slabEdge)
            )

            // 主金属卡面
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(p.cardGradient))
                    .border(
                        width = 1.4.dp,
                        brush = Brush.linearGradient(p.rimColors),
                        shape = RoundedCornerShape(22.dp)
                    )
            ) {
                // 左上定向柔光 + 随陀螺仪自由移动的斜向金属扫光
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                p.sheenColor.copy(alpha = if (info.level == 3) 0.22f else 0.42f),
                                Color.Transparent
                            ),
                            center = Offset(
                                x = size.width * (0.18f + activeRoll * 0.16f),
                                y = size.height * (0.10f + activePitch * 0.12f)
                            ),
                            radius = size.width * 0.65f
                        )
                    )
                    val sheenCenter = size.width * (0.46f + activeRoll * 0.34f)
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                p.sheenColor.copy(alpha = p.sheenAlpha),
                                p.sheenColor.copy(alpha = p.sheenAlpha * 0.2f),
                                Color.Transparent
                            ),
                            start = Offset(sheenCenter - 140f, 0f),
                            end = Offset(sheenCenter + 140f, size.height)
                        )
                    )
                    // 人物落在卡面上的接触阴影
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                p.shadowColor.copy(alpha = if (info.level == 3) 0.45f else 0.22f),
                                Color.Transparent
                            ),
                            center = Offset(size.width - 148f + activeRoll * 14f, size.height - 54f),
                            radius = 120f
                        ),
                        topLeft = Offset(size.width - 260f + activeRoll * 14f, size.height - 82f),
                        size = androidx.compose.ui.geometry.Size(224f, 56f)
                    )
                }

                // 卡面文字与学期进度条
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Spacer(Modifier.width(92.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(p.pillBg)
                                .border(0.8.dp, p.pillBorder, CircleShape)
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = info.gradeShort,
                                color = p.titleColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Text(
                        text = "第 ${info.currentWeek} / ${info.totalWeeks} 周",
                        color = p.subColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )

                    Spacer(Modifier.weight(1f))

                    // 带发光圆点的学期进度条
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 110.dp)
                            .height(14.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        val trackW = maxWidth
                        val fillW = (trackW * info.progress).coerceAtLeast(12.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.5.dp)
                                .clip(CircleShape)
                                .background(p.trackBg)
                        )
                        Box(
                            modifier = Modifier
                                .width(fillW)
                                .height(6.5.dp)
                                .clip(CircleShape)
                                .background(Brush.horizontalGradient(p.trackFill))
                        )
                        Box(
                            modifier = Modifier
                                .offset(x = (fillW - 6.dp).coerceAtLeast(0.dp))
                                .size(12.dp)
                                .shadow(6.dp, CircleShape, ambientColor = p.thumbColor, spotColor = p.thumbColor)
                                .clip(CircleShape)
                                .background(p.thumbColor)
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = info.remainText,
                        color = p.subColor.copy(alpha = 0.9f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // 2. 扎根在左上角、顶部微微破框立起的 3D 金属 LvX
        Box(
            modifier = Modifier
                .padding(start = 20.dp, top = 18.dp)
                .offset(x = (activeRoll * 6f).dp, y = (-activePitch * 4f).dp)
                .graphicsLayer {
                    rotationX = 6f + activePitch * 4f
                    rotationY = activeRoll * 7f
                    cameraDistance = 14f * density
                }
        ) {
            Text(
                text = info.levelLabel,
                color = p.lvExtrude.copy(alpha = 0.88f),
                fontSize = 40.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1).sp,
                modifier = Modifier.offset(x = 1.5.dp, y = 2.5.dp)
            )
            Text(
                text = info.levelLabel,
                style = TextStyle(
                    brush = Brush.verticalGradient(p.lvGradient),
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-1).sp
                )
            )
        }

        // 3. 右侧独立抠图 3D 青春学生形象（支持热更换静态透明 PNG 与动态 GIF）
        StudentCardAvatarImage(
            file = customAvatarFile,
            revision = avatarRev,
            fallbackResId = if (info.isFemale) R.drawable.student_avatar_female else R.drawable.student_avatar_male,
            contentDescription = if (info.isFemale) "女同学形象" else "男同学形象",
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 10.dp, top = 2.dp)
                .then(
                    if (customAvatarFile != null) Modifier.size(138.dp) else Modifier.height(138.dp)
                )
                .offset(x = (activeRoll * 10f).dp, y = (-activePitch * 6f).dp)
                .graphicsLayer {
                    rotationX = 4f + activePitch * 4f
                    rotationY = activeRoll * 6f
                    cameraDistance = 16f * density
                }
        )
    }
}

/**
 * 学生等级卡右侧人物自定义图片存储（原样保存 PNG/JPG/GIF/WebP 字节以保留透明通道与动图帧）。
 */
object StudentCardAvatarStore {
    private const val FILE_NAME = "student_card_custom_avatar.bin"
    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision

    fun avatarFile(context: Context): File = File(context.filesDir, FILE_NAME)

    fun hasCustomAvatar(context: Context): Boolean {
        val f = avatarFile(context)
        return f.exists() && f.length() > 0L
    }

    fun saveFromUri(context: Context, uri: Uri): Boolean {
        val tmp = File(context.filesDir, "$FILE_NAME.tmp")
        return try {
            val stream = context.contentResolver.openInputStream(uri) ?: return false
            stream.use { input ->
                tmp.outputStream().use { output -> input.copyTo(output) }
            }
            if (tmp.length() <= 0L) {
                tmp.delete()
                return false
            }
            // 校验图片可解码（兼容 PNG/JPG/WebP/GIF/HEIC）
            ImageDecoder.decodeDrawable(ImageDecoder.createSource(tmp))
            val target = avatarFile(context)
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            _revision.value += 1
            true
        } catch (_: Throwable) {
            tmp.delete()
            false
        }
    }

    fun saveBytes(context: Context, bytes: ByteArray): Boolean {
        val tmp = File(context.filesDir, "$FILE_NAME.tmp")
        return try {
            if (bytes.isEmpty()) return false
            tmp.writeBytes(bytes)
            ImageDecoder.decodeDrawable(ImageDecoder.createSource(tmp))
            val target = avatarFile(context)
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            _revision.value += 1
            true
        } catch (_: Throwable) {
            tmp.delete()
            false
        }
    }

    fun reset(context: Context) {
        avatarFile(context).delete()
        _revision.value += 1
    }
}

@Composable
private fun StudentCardAvatarImage(
    file: File?,
    revision: Int,
    fallbackResId: Int,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    if (file != null && file.exists()) {
        AndroidView(
            modifier = modifier,
            factory = { ctx ->
                ImageView(ctx).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    this.contentDescription = contentDescription
                }
            },
            update = { iv ->
                if (iv.tag != revision) {
                    (iv.drawable as? DrawableAnimatable)?.stop()
                    val drawable = runCatching {
                        val src = ImageDecoder.createSource(file)
                        ImageDecoder.decodeDrawable(src) { decoder, info, _ ->
                            val maxDim = max(info.size.width, info.size.height)
                            if (maxDim > 512) {
                                val scale = 512f / maxDim.toFloat()
                                decoder.setTargetSize(
                                    (info.size.width * scale).roundToInt().coerceAtLeast(1),
                                    (info.size.height * scale).roundToInt().coerceAtLeast(1)
                                )
                            }
                        }
                    }.getOrNull()
                    iv.setImageDrawable(drawable)
                    (drawable as? DrawableAnimatable)?.start()
                    iv.tag = revision
                }
            },
            onRelease = { iv ->
                (iv.drawable as? DrawableAnimatable)?.stop()
                iv.setImageDrawable(null)
            }
        )
    } else {
        Image(
            painter = painterResource(id = fallbackResId),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = modifier
        )
    }
}

private fun previewStudentLevelInfo(): StudentLevelInfo = StudentLevelInfo(
    level = 2,
    levelLabel = "Lv2",
    gradeShort = "25级",
    enrollText = "",
    isFemale = false,
    progress = 0.62f,
    progressPercent = 62,
    currentWeek = 12,
    totalWeeks = 19,
    remainText = "本学期已过 62% · 距期末 7 周"
)

/**
 * 三级页：学生等级卡设置（开关 + 自定义人物/GIF 热更换 + 3D 实时预览）。
 */
@Composable
fun StudentLevelCardSettingsScreen(
    academicStore: AcademicStore,
    state: AcademicUiState,
    onShowToast: (String) -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalWtsColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val avatarRev by StudentCardAvatarStore.revision.collectAsState()
    val hasCustom = remember(avatarRev) { StudentCardAvatarStore.hasCustomAvatar(context) }
    var modelDownloaded by remember { mutableStateOf(MobileSAMModelManager.isDownloaded(context)) }
    var showResetAvatarDialog by remember { mutableStateOf(false) }
    var showDeleteModelDialog by remember { mutableStateOf(false) }
    var pendingPickUri by remember { mutableStateOf<Uri?>(null) }

    val previewInfo = remember(state.timetable) {
        val tt = state.timetable
        if (tt != null) StudentLevelInfo.from(tt) else previewStudentLevelInfo()
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            pendingPickUri = uri
        }
    }

    if (pendingPickUri != null) {
        AvatarImportFlowDialog(
            sourceUri = pendingPickUri!!,
            onCancel = {
                pendingPickUri = null
                modelDownloaded = MobileSAMModelManager.isDownloaded(context)
            },
            onComplete = { finalBytes ->
                pendingPickUri = null
                modelDownloaded = MobileSAMModelManager.isDownloaded(context)
                scope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        StudentCardAvatarStore.saveBytes(context, finalBytes)
                    }
                    if (ok) {
                        onShowToast("已更新人物图片")
                    } else {
                        onShowToast("图片保存失败，请重试")
                    }
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        IosGlassTopBar(title = "学生等级卡", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            InsetGroupedSection(title = "显示设置") {
                Box(modifier = Modifier.fillMaxWidth().mineSearchTarget("card_toggle", scrollState)) {
                    InsetGroupedRow(
                        title = "显示学生等级卡",
                        showChevron = false,
                        showDivider = false,
                        trailing = {
                            IosSwitch(
                                checked = state.showStudentLevelCard,
                                onCheckedChange = { academicStore.setShowStudentLevelCard(it) }
                            )
                        }
                    )
                }
            }

            InsetGroupedSection(
                title = "自定义人物形象",
                footer = "选图后将先进入裁选；若图片本身不含透明通道（或非 PNG/GIF/WebP），将自动转换并通过 MobileSAM 交互抠图去除底色。"
            ) {
                Box(modifier = Modifier.fillMaxWidth().mineSearchTarget("card_avatar", scrollState)) {
                    InsetGroupedRow(
                        title = if (hasCustom) "更换人物图片" else "选择人物图片",
                        titleColor = colors.accentBlue,
                        showChevron = false,
                        showDivider = hasCustom || modelDownloaded,
                        onClick = { imagePicker.launch("image/*") }
                    )
                }
                if (hasCustom) {
                    InsetGroupedRow(
                        title = "恢复默认",
                        titleColor = colors.accentRed,
                        showChevron = false,
                        showDivider = modelDownloaded,
                        onClick = { showResetAvatarDialog = true }
                    )
                }
                if (modelDownloaded) {
                    InsetGroupedRow(
                        title = "清除本地抠图模型",
                        value = "已缓存",
                        titleColor = colors.accentRed,
                        showChevron = false,
                        showDivider = false,
                        onClick = { showDeleteModelDialog = true }
                    )
                }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "实时效果预览",
                    color = colors.secondaryText,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(start = 16.dp, bottom = 6.dp)
                )
                StudentLevelCard(
                    info = previewInfo,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(20.dp))
        }
    }

    if (showResetAvatarDialog) {
        AlertDialog(
            onDismissRequest = { showResetAvatarDialog = false },
            title = { Text("恢复默认人物形象") },
            text = { Text("将清除当前自定义人物图片，恢复为系统默认 3D 学生形象。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetAvatarDialog = false
                        StudentCardAvatarStore.reset(context)
                        onShowToast("已恢复默认人物形象")
                    }
                ) {
                    Text("恢复默认", color = colors.accentRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetAvatarDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    if (showDeleteModelDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteModelDialog = false },
            title = { Text("清除本地抠图模型") },
            text = { Text("清除后将释放本地缓存空间，下次需要抠图时需重新从云端下载模型。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteModelDialog = false
                        MobileSAMModelManager.deleteModel(context)
                        modelDownloaded = false
                        onShowToast("已清除本地抠图模型")
                    }
                ) {
                    Text("确认清除", color = colors.accentRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteModelDialog = false }) {
                    Text("取消")
                }
            }
        )
    }
}

/**
 * 生日祝福惊喜弹窗。
 */
@Composable
fun BirthdayGreetingDialog(
    salutation: String,
    onDismiss: () -> Unit
) {
    val scale = remember { Animatable(0.86f) }
    LaunchedEffect(Unit) {
        scale.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.48f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(312.dp)
                .height(408.dp)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                }
                .shadow(24.dp, RoundedCornerShape(28.dp))
                .clip(RoundedCornerShape(28.dp))
                .border(1.5.dp, Color(0xFFFFEDC7).copy(alpha = 0.85f), RoundedCornerShape(28.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Image(
                painter = painterResource(id = R.drawable.birthday_card_bg),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 26.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(68.dp))

                Text(
                    text = "生日快乐，$salutation",
                    color = Color(0xFF573314),
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(18.dp))

                Text(
                    text = "一岁一礼，一寸欢喜\n岁岁常欢愉，年年皆胜意",
                    color = Color(0xFF734A24),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 28.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(22.dp))

                Text(
                    text = "— 上了个学 App",
                    color = Color(0xFF8F6338).copy(alpha = 0.85f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.weight(1f))

                Box(
                    modifier = Modifier
                        .shadow(10.dp, CircleShape, ambientColor = Color(0xFFC77526), spotColor = Color(0xFFC77526))
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFFE69E40), Color(0xFFD17D2E))
                            )
                        )
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 32.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "收下这份祝福",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
