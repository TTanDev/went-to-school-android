package com.ttandev.wenttoschool.ui.screens

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.ttandev.wenttoschool.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ttandev.wenttoschool.R
import com.ttandev.wenttoschool.core.StudentGreeting
import java.time.LocalDate

/**
 * 节日提醒（8 个节日）。
 *
 * 日期表 2024–2060 一次性生成、双端共用，保证两端弹出的日期完全一致：
 * - 农历节日（春节 / 元宵 / 端午 / 中秋）取自系统中国历，闰月不计入；
 * - 清明 / 冬至按太阳视黄经 15° / 270° 的交节时刻落在北京时间哪一天；
 * - 已用高精度星历逐条复核。
 *
 * 超出表内年份时不再弹出，重新生成表格即可。
 */
enum class Festival(
    val displayName: String,
    val lines: List<String>,
    val imageRes: Int,
    val usesLightText: Boolean,
    /** 文案块距卡片顶部的距离（dp）：冬至的深色天空区偏上，文字要整体上移才不会压到亮色雪顶 */
    val textTopSpacingDp: Int = 122
) {
    NEWYEAR("元旦", listOf("新岁启封", "愿你所求皆如愿", "所行皆坦途"), R.drawable.festival_newyear, false),
    SPRING("春节", listOf("新程启瑞", "福伴朝夕", "万事向荣"), R.drawable.festival_spring, true),
    LANTERN("元宵节", listOf("灯火良宵", "月圆人安", "万事顺遂"), R.drawable.festival_lantern, true),
    QINGMING("清明", listOf("春风寄思念", "慎终而追远"), R.drawable.festival_qingming, false),
    DRAGONBOAT("端午节", listOf("风清粽香", "岁岁安康", "平安常伴"), R.drawable.festival_dragonboat, false),
    MIDAUTUMN("中秋节", listOf("月华流转", "愿你他乡亦有温柔相伴"), R.drawable.festival_midautumn, true),
    NATIONAL("国庆节", listOf("山河锦绣", "国泰民安", "共赴新程"), R.drawable.festival_national, false),
    DONGZHI("冬至", listOf("寒至冬至", "暖意随心", "岁岁长安"), R.drawable.festival_dongzhi, true, textTopSpacingDp = 82)
}

object FestivalCalendar {
    /** 每年 8 个节日的 MMDD，顺序与 [Festival.values] 一致 */
    private val table: Map<Int, IntArray> = mapOf(
        2024 to intArrayOf(101, 210, 224, 404, 610, 917, 1001, 1221),
        2025 to intArrayOf(101, 129, 212, 404, 531, 1006, 1001, 1221),
        2026 to intArrayOf(101, 217, 303, 405, 619, 925, 1001, 1222),
        2027 to intArrayOf(101, 206, 220, 405, 609, 915, 1001, 1222),
        2028 to intArrayOf(101, 126, 209, 404, 528, 1003, 1001, 1221),
        2029 to intArrayOf(101, 213, 227, 404, 616, 922, 1001, 1221),
        2030 to intArrayOf(101, 203, 217, 405, 605, 912, 1001, 1222),
        2031 to intArrayOf(101, 123, 206, 405, 624, 1001, 1001, 1222),
        2032 to intArrayOf(101, 211, 225, 404, 612, 919, 1001, 1221),
        2033 to intArrayOf(101, 131, 214, 404, 601, 908, 1001, 1221),
        2034 to intArrayOf(101, 219, 305, 405, 620, 927, 1001, 1222),
        2035 to intArrayOf(101, 208, 222, 405, 610, 916, 1001, 1222),
        2036 to intArrayOf(101, 128, 211, 404, 530, 1004, 1001, 1221),
        2037 to intArrayOf(101, 215, 301, 404, 618, 924, 1001, 1221),
        2038 to intArrayOf(101, 204, 218, 405, 607, 913, 1001, 1222),
        2039 to intArrayOf(101, 124, 207, 405, 527, 1002, 1001, 1222),
        2040 to intArrayOf(101, 212, 226, 404, 614, 920, 1001, 1221),
        2041 to intArrayOf(101, 201, 215, 404, 603, 910, 1001, 1221),
        2042 to intArrayOf(101, 122, 205, 404, 622, 928, 1001, 1222),
        2043 to intArrayOf(101, 210, 224, 405, 611, 917, 1001, 1222),
        2044 to intArrayOf(101, 130, 213, 404, 531, 1005, 1001, 1221),
        2045 to intArrayOf(101, 217, 303, 404, 619, 925, 1001, 1221),
        2046 to intArrayOf(101, 206, 220, 404, 608, 915, 1001, 1222),
        2047 to intArrayOf(101, 126, 209, 405, 529, 1004, 1001, 1222),
        2048 to intArrayOf(101, 214, 228, 404, 615, 922, 1001, 1221),
        2049 to intArrayOf(101, 202, 216, 404, 604, 911, 1001, 1221),
        2050 to intArrayOf(101, 123, 206, 404, 623, 930, 1001, 1222),
        2051 to intArrayOf(101, 211, 225, 405, 613, 919, 1001, 1222),
        2052 to intArrayOf(101, 201, 215, 404, 601, 907, 1001, 1221),
        2053 to intArrayOf(101, 219, 305, 404, 620, 926, 1001, 1221),
        2054 to intArrayOf(101, 208, 222, 404, 610, 916, 1001, 1222),
        2055 to intArrayOf(101, 128, 211, 405, 530, 1005, 1001, 1222),
        2056 to intArrayOf(101, 215, 229, 404, 617, 924, 1001, 1221),
        2057 to intArrayOf(101, 204, 218, 404, 606, 913, 1001, 1221),
        2058 to intArrayOf(101, 124, 207, 404, 625, 1002, 1001, 1221),
        2059 to intArrayOf(101, 212, 226, 405, 614, 921, 1001, 1222),
        2060 to intArrayOf(101, 202, 216, 404, 603, 909, 1001, 1221),
    )

    /** 当天命中哪个节日；同一天命中多个（如 2031 年中秋与国庆）时取表中靠前的 */
    fun festivalOn(date: LocalDate = LocalDate.now()): Festival? {
        val row = table[date.year] ?: return null
        val index = row.indexOf(date.monthValue * 100 + date.dayOfMonth)
        return if (index >= 0 && index < Festival.values().size) Festival.values()[index] else null
    }
}

/** 祝福弹窗配色：生日卡与节日卡共用同一套结构，只换颜色 */
data class GreetingPalette(
    val titleColor: Color,
    val bodyColor: Color,
    val signatureColor: Color,
    val borderColor: Color
) {
    companion object {
        val Birthday = GreetingPalette(
            titleColor = Color(0xFF573314),
            bodyColor = Color(0xFF734A24),
            signatureColor = Color(0xFF8F6338).copy(alpha = 0.85f),
            borderColor = Color(0xFFFFEDC7).copy(alpha = 0.85f)
        )

        fun festival(lightText: Boolean) = GreetingPalette(
            titleColor = if (lightText) Color.White else Color(0xFF573314),
            bodyColor = if (lightText) Color.White else Color(0xFF734A24),
            signatureColor = if (lightText) Color.White.copy(alpha = 0.85f) else Color(0xFF8F6338).copy(alpha = 0.85f),
            borderColor = if (lightText) Color.White.copy(alpha = 0.35f) else Color(0xFFFFEDC7).copy(alpha = 0.85f)
        )
    }
}

/** 一次弹窗展示的全部内容：生日祝福与节日提醒共用 */
data class GreetingPrompt(
    val id: String,
    val imageRes: Int,
    val title: String?,
    val lines: List<String>,
    val topSpacing: Dp,
    val cardWidth: Dp,
    val cardHeight: Dp,
    val palette: GreetingPalette,
    val isPreview: Boolean
)

/**
 * 祝福弹窗状态机：生日祝福与 8 个节日提醒共用一个入口。
 *
 * - 生日：逻辑保持不变 —— 需要学籍里的生日与学号，按「学号 + 自然年」记录已读，关闭时写入。
 * - 节日：无需登录，按「节日 + 自然年」记录已读，弹出即写入（当天弹一次，明年再弹）。
 */
object GreetingPromptStore {
    private const val PREF_BIRTHDAY = "wts_birthday_v1"
    private const val PREF_FESTIVAL = "wts_festival_v1"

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

    private fun birthdaySeenKey(studentNo: String, today: LocalDate): String = "seen_${studentNo}_${today.year}"
    private fun festivalSeenKey(festival: Festival, today: LocalDate): String = "seen_${festival.name}_${today.year}"

    fun birthdayPromptIfNeeded(
        context: Context,
        studentNo: String,
        studentName: String?,
        rawBirthday: String?,
        today: LocalDate = LocalDate.now()
    ): GreetingPrompt? {
        if (studentNo.isBlank() || !isBirthdayToday(rawBirthday, today)) return null
        val key = birthdaySeenKey(studentNo, today)
        if (context.getSharedPreferences(PREF_BIRTHDAY, Context.MODE_PRIVATE).getBoolean(key, false)) return null
        return birthdayPrompt(studentName, isPreview = false, id = key)
    }

    fun markBirthdaySeen(context: Context, studentNo: String, today: LocalDate = LocalDate.now()) {
        if (studentNo.isBlank()) return
        context.getSharedPreferences(PREF_BIRTHDAY, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(birthdaySeenKey(studentNo, today), true)
            .apply()
    }

    /** 节日提醒：无需登录，弹出即计入已读 */
    fun festivalPromptIfNeeded(context: Context, today: LocalDate = LocalDate.now()): GreetingPrompt? {
        val festival = FestivalCalendar.festivalOn(today) ?: return null
        val key = festivalSeenKey(festival, today)
        val prefs = context.getSharedPreferences(PREF_FESTIVAL, Context.MODE_PRIVATE)
        if (prefs.getBoolean(key, false)) return null
        prefs.edit().putBoolean(key, true).apply()
        return festivalPrompt(festival, isPreview = false, id = key)
    }

    fun birthdayPreviewPrompt(studentName: String?): GreetingPrompt =
        birthdayPrompt(studentName, isPreview = true, id = "preview_birthday")

    fun festivalPreviewPrompt(festival: Festival): GreetingPrompt =
        festivalPrompt(festival, isPreview = true, id = "preview_${festival.name}")

    private fun birthdayPrompt(studentName: String?, isPreview: Boolean, id: String) = GreetingPrompt(
        id = id,
        imageRes = R.drawable.birthday_card_bg,
        title = "生日快乐，${StudentGreeting.extractSalutation(studentName)}",
        lines = listOf("一岁一礼，一寸欢喜", "岁岁常欢愉，年年皆胜意"),
        topSpacing = 68.dp,
        cardWidth = 312.dp,
        cardHeight = 408.dp,
        palette = GreetingPalette.Birthday,
        isPreview = isPreview
    )

    private fun festivalPrompt(festival: Festival, isPreview: Boolean, id: String) = GreetingPrompt(
        id = id,
        imageRes = festival.imageRes,
        title = null,
        lines = festival.lines,
        // 容器自带 28dp 纵向内边距，122 + 28 = 与 iOS 的 150pt 文字起点对齐
        topSpacing = festival.textTopSpacingDp.dp,
        cardWidth = 312.dp,
        cardHeight = 555.dp,
        palette = GreetingPalette.festival(festival.usesLightText),
        isPreview = isPreview
    )
}

/** 祝福弹窗：生日卡（312×408）与节日卡（312×555，9:16 底图）共用 */
@Composable
fun GreetingCardDialog(
    prompt: GreetingPrompt,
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
                .width(prompt.cardWidth)
                .height(prompt.cardHeight)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                }
                .shadow(24.dp, RoundedCornerShape(28.dp))
                .clip(RoundedCornerShape(28.dp))
                .border(1.5.dp, prompt.palette.borderColor, RoundedCornerShape(28.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Image(
                painter = painterResource(id = prompt.imageRes),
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
                Spacer(Modifier.height(prompt.topSpacing))

                if (prompt.title != null) {
                    Text(
                        text = prompt.title,
                        color = prompt.palette.titleColor,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(18.dp))
                }

                Text(
                    text = prompt.lines.joinToString("\n"),
                    color = prompt.palette.bodyColor,
                    fontSize = if (prompt.title == null) 18.sp else 16.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = if (prompt.title == null) 32.sp else 28.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(22.dp))

                Text(
                    text = "— 上了个学 App",
                    color = prompt.palette.signatureColor,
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
