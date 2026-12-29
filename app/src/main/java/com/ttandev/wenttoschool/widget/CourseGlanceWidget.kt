package com.ttandev.wenttoschool.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.ttandev.wenttoschool.MainActivity
import com.ttandev.wenttoschool.R
import com.ttandev.wenttoschool.academic.ClassSlot
import com.ttandev.wenttoschool.academic.CourseCustomizationStore
import com.ttandev.wenttoschool.academic.PeriodSchedule
import com.ttandev.wenttoschool.academic.Timetable
import com.ttandev.wenttoschool.academic.withCustomization
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalTime

/**
 * 课程表桌面小组件：山峦天空渐变背景 + 日期/星期表头 + 焦点课程卡 + 下一节预览 + 剩余堂数。
 */
class CourseGlanceWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = context.getSharedPreferences("wts_academic", Context.MODE_PRIVATE)
        val widgetMode = prefs.getInt("widget_mode", 0).coerceIn(0, 2)
        val json = Json { ignoreUnknownKeys = true }
        val timetable = prefs.getString("timetable_json", null)?.let {
            runCatching { json.decodeFromString<Timetable>(it) }.getOrNull()
        }
        val customizations = CourseCustomizationStore.loadFromPrefs(prefs)

        val nowTime = LocalTime.now()
        val isTomorrow = nowTime.hour >= 23
        val today = LocalDate.now()
        val refDate = if (isTomorrow) today.plusDays(1) else today
        val nowMinutes = if (isTomorrow) -1 else nowTime.hour * 60 + nowTime.minute

        val week = timetable?.weekOf(refDate) ?: 1
        val dow = refDate.dayOfWeek.value
        val items = timetable
            ?.slotsInWeek(week)
            ?.filter { it.day == dow }
            ?.sortedBy { it.startPeriod }
            ?.map { it.withCustomization(customizations[it.name]) }
            .orEmpty()

        val remaining = items.filter { slot ->
            val endMin = PeriodSchedule.slot(slot.endPeriod)?.end ?: 0
            endMin > nowMinutes
        }
        val ongoing = items.firstOrNull { slot ->
            val startMin = PeriodSchedule.slot(slot.startPeriod)?.start ?: 0
            val endMin = PeriodSchedule.slot(slot.endPeriod)?.end ?: 0
            nowMinutes in startMin until endMin
        }
        val headline = if (widgetMode == 1) remaining.firstOrNull() else (ongoing ?: remaining.firstOrNull())
        val next = headline?.let { h ->
            items.firstOrNull { it.startPeriod > h.endPeriod }
        }
        val shown = when {
            widgetMode == 2 -> minOf(remaining.size, 3)
            headline == null -> 0
            next == null -> 1
            else -> 2
        }
        val extraCount = (remaining.size - shown).coerceAtLeast(0)

        val dateText = "${today.monthValue}月${today.dayOfMonth}日"
        val weekdayText = when (today.dayOfWeek.value) {
            1 -> "周一"
            2 -> "周二"
            3 -> "周三"
            4 -> "周四"
            5 -> "周五"
            6 -> "周六"
            else -> "周日"
        }

        val bgBitmap = WidgetStyleStore.loadBackgroundBitmap(context, WtsWidgetKind.COURSE_SMALL)
        val customTextColor = WidgetStyleStore.textColor(context, WtsWidgetKind.COURSE_SMALL)

        provideContent {
            CourseWidgetContent(
                dateText = dateText,
                weekdayText = weekdayText,
                isTomorrow = isTomorrow,
                widgetMode = widgetMode,
                hasTimetable = timetable != null,
                hasItems = items.isNotEmpty(),
                remaining = remaining,
                headline = headline,
                next = next,
                extraCount = extraCount,
                bgBitmap = bgBitmap,
                customTextColor = customTextColor
            )
        }
    }
}

private fun ClassSlot.periodLabel(): String =
    if (startPeriod == endPeriod) "$startPeriod 节" else "$startPeriod-$endPeriod 节"

@Composable
private fun CourseWidgetContent(
    dateText: String,
    weekdayText: String,
    isTomorrow: Boolean,
    widgetMode: Int,
    hasTimetable: Boolean,
    hasItems: Boolean,
    remaining: List<ClassSlot>,
    headline: ClassSlot?,
    next: ClassSlot?,
    extraCount: Int,
    bgBitmap: Bitmap?,
    customTextColor: Color?
) {
    val size = LocalSize.current
    val w = size.width.value
    val h = size.height.value
    val compact = h < 142f
    val tight = h < 108f
    val narrow = w < 150f
    val maxCourses = if (h >= 136f) 3 else 2
    val hPad = if (tight) 10.dp else if (w < 168f) 11.dp else 14.dp
    val availWidthDp = (w - hPad.value * 2f).coerceAtLeast(100f)
    val headerSp = when {
        w < 130f -> if (isTomorrow) 9.5f else 10.5f
        w < 168f -> if (isTomorrow) 10.5f else 11.5f
        else -> 12.5f
    }
    val pillSp = if (w < 130f) 8f else 8.5f
    val fg = customTextColor ?: Color.White
    val fgSub = fg.copy(alpha = 0.78f)
    val fgMuted = fg.copy(alpha = 0.68f)

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(22.dp)
            .let { mod -> if (bgBitmap == null) mod.background(ImageProvider(R.drawable.widget_mountain_bg)) else mod }
            .clickable(
                actionStartActivity<MainActivity>(
                    actionParametersOf(ActionParameters.Key<String>("widget_action") to "open_timetable")
                )
            )
    ) {
        if (bgBitmap != null) {
            Image(
                provider = ImageProvider(bgBitmap),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier.fillMaxSize()
            )
        }
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(horizontal = hPad, vertical = if (tight) 8.dp else 11.dp)
        ) {
            // 顶部日期 + 星期（23:00 后右上角挂「明天」胶囊）
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dateText,
                    style = TextStyle(
                        color = ColorProvider(fg),
                        fontSize = fixedSp(headerSp),
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Spacer(GlanceModifier.width(if (w < 168f) 3.dp else 5.dp))
                Text(
                    text = weekdayText,
                    style = TextStyle(
                        color = ColorProvider(fgMuted),
                        fontSize = fixedSp(headerSp)
                    ),
                    maxLines = 1
                )
                if (isTomorrow) {
                    Spacer(GlanceModifier.defaultWeight())
                    Box(
                        modifier = GlanceModifier
                            .cornerRadius(10.dp)
                            .background(fg.copy(alpha = 0.24f))
                            .padding(horizontal = 5.dp, vertical = 1.5.dp)
                    ) {
                        Text(
                            text = "明天",
                            style = TextStyle(
                                color = ColorProvider(fg),
                                fontSize = fixedSp(pillSp),
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(GlanceModifier.height(if (tight) 3.dp else 6.dp))

            // 中间主内容区挂 defaultWeight()，确保底部的「还有 X 堂课」永远不会被挤出小组件边界
            Column(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    !hasTimetable -> {
                        Text(
                            text = "打开 App 同步教务课表",
                            style = TextStyle(color = ColorProvider(fgSub), fontSize = fixedSp(13.5f))
                        )
                    }
                    !hasItems -> {
                        Text(
                            text = if (isTomorrow) "明天没有课" else "今天没有课",
                            style = TextStyle(
                                color = ColorProvider(fgSub),
                                fontSize = fixedSp(if (tight) 14f else 16f),
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }
                    widgetMode == 2 && remaining.isNotEmpty() -> {
                        remaining.take(maxCourses).forEachIndexed { idx, c ->
                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = c.periodLabel(),
                                    style = TextStyle(
                                        color = ColorProvider(fgSub),
                                        fontSize = fixedSp(if (tight) 10.5f else 12f),
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1
                                )
                                Spacer(GlanceModifier.width(6.dp))
                                Text(
                                    text = c.name,
                                    style = TextStyle(
                                        color = ColorProvider(fg),
                                        fontSize = fixedSp(if (tight) 11.5f else 13f),
                                        fontWeight = FontWeight.Medium
                                    ),
                                    maxLines = 1
                                )
                            }
                            if (idx < minOf(remaining.size, maxCourses) - 1) {
                                Spacer(GlanceModifier.height(if (tight) 2.dp else 4.dp))
                            }
                        }
                    }
                    headline != null -> {
                        val nameDp = fitTextSizeDp(
                            text = headline.name,
                            availWidthDp = availWidthDp,
                            minDp = if (tight) 12f else 13.5f,
                            maxDp = if (tight) 15f else 17f
                        )
                        Text(
                            text = headline.periodLabel(),
                            style = TextStyle(
                                color = ColorProvider(fgSub),
                                fontSize = fixedSp(if (tight) 11f else if (narrow) 12.5f else 13f),
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Spacer(GlanceModifier.height(2.dp))
                        Text(
                            text = headline.name,
                            style = TextStyle(
                                color = ColorProvider(fg),
                                fontSize = fixedSp(nameDp),
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 2
                        )
                        val detail = headline.room.ifEmpty { headline.teacher }
                        if (detail.isNotEmpty()) {
                            Spacer(GlanceModifier.height(2.dp))
                            val detailSp = fitTextSizeDp(
                                text = detail,
                                availWidthDp = availWidthDp,
                                minDp = 9.5f,
                                maxDp = if (tight) 10f else 11f
                            )
                            Text(
                                text = detail,
                                style = TextStyle(
                                    color = ColorProvider(fgSub),
                                    fontSize = fixedSp(detailSp)
                                ),
                                maxLines = 1
                            )
                        }
                        if (next != null && !tight) {
                            Spacer(GlanceModifier.height(if (compact || narrow) 4.dp else 5.dp))
                            val nextText = "↳ ${next.periodLabel()} ${next.name}"
                            val nextSp = fitTextSizeDp(
                                text = nextText,
                                availWidthDp = availWidthDp,
                                minDp = 8.5f,
                                maxDp = if (narrow) 10.5f else 11f
                            )
                            Text(
                                text = nextText,
                                style = TextStyle(
                                    color = ColorProvider(fgSub),
                                    fontSize = fixedSp(nextSp)
                                ),
                                maxLines = 1
                            )
                        }
                    }
                    else -> {
                        Text(
                            text = "今天的课结束了",
                            style = TextStyle(
                                color = ColorProvider(fgSub),
                                fontSize = fixedSp(if (tight) 14f else 16f),
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }
                }
            }

            if (extraCount > 0) {
                Spacer(GlanceModifier.height(2.dp))
                Text(
                    text = "还有 $extraCount 堂课",
                    style = TextStyle(
                        color = ColorProvider(fgMuted),
                        fontSize = fixedSp(if (tight) 9.5f else 10.5f)
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

class CourseGlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CourseGlanceWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        CourseWidgetScheduler.scheduleNext(context)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: android.appwidget.AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        CourseWidgetScheduler.scheduleNext(context)
    }
}

/**
 * 中号课表小组件（4×2 固定尺寸）：
 * 左上角月日+周几，右上角「明天」胶囊，中间按剩余节数竖排均匀分布，底部居中「第 x/y 周」。
 */
class CourseMediumGlanceWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = context.getSharedPreferences("wts_academic", Context.MODE_PRIVATE)
        val json = Json { ignoreUnknownKeys = true }
        val timetable = prefs.getString("timetable_json", null)?.let {
            runCatching { json.decodeFromString<Timetable>(it) }.getOrNull()
        }
        val customizations = CourseCustomizationStore.loadFromPrefs(prefs)

        val nowTime = LocalTime.now()
        val isTomorrow = nowTime.hour >= 23
        val today = LocalDate.now()
        val refDate = if (isTomorrow) today.plusDays(1) else today

        val totalWeeks = (timetable?.totalWeeks ?: 20).coerceAtLeast(1)
        val rawWeek = timetable?.weekOf(refDate) ?: 1
        val week = rawWeek.coerceIn(1, totalWeeks)
        val dow = refDate.dayOfWeek.value
        val dayCourses = timetable
            ?.slotsInWeek(rawWeek)
            ?.filter { it.day == dow }
            ?.sortedBy { it.startPeriod }
            ?.map { it.withCustomization(customizations[it.name]) }
            .orEmpty()
            .take(5)

        val dateText = "${today.monthValue}月${today.dayOfMonth}日"
        val weekdayText = when (today.dayOfWeek.value) {
            1 -> "周一"
            2 -> "周二"
            3 -> "周三"
            4 -> "周四"
            5 -> "周五"
            6 -> "周六"
            else -> "周日"
        }

        val bgBitmap = WidgetStyleStore.loadBackgroundBitmap(context, WtsWidgetKind.COURSE_MEDIUM)
        val customTextColor = WidgetStyleStore.textColor(context, WtsWidgetKind.COURSE_MEDIUM)

        provideContent {
            CourseMediumWidgetContent(
                dateText = dateText,
                weekdayText = weekdayText,
                isTomorrow = isTomorrow,
                hasTimetable = timetable != null,
                dayCourses = dayCourses,
                weekFooter = if (timetable != null) "第 $week/$totalWeeks 周" else null,
                bgBitmap = bgBitmap,
                customTextColor = customTextColor
            )
        }
    }
}

@Composable
private fun CourseMediumWidgetContent(
    dateText: String,
    weekdayText: String,
    isTomorrow: Boolean,
    hasTimetable: Boolean,
    dayCourses: List<ClassSlot>,
    weekFooter: String?,
    bgBitmap: Bitmap?,
    customTextColor: Color?
) {
    val size = LocalSize.current
    val tight = size.height.value < 120f
    val fg = customTextColor ?: Color.White
    val fgSub = fg.copy(alpha = 0.78f)
    val fgMuted = fg.copy(alpha = 0.70f)

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(22.dp)
            .let { mod -> if (bgBitmap == null) mod.background(ImageProvider(R.drawable.widget_mountain_bg)) else mod }
            .clickable(
                actionStartActivity<MainActivity>(
                    actionParametersOf(ActionParameters.Key<String>("widget_action") to "open_timetable")
                )
            )
    ) {
        if (bgBitmap != null) {
            Image(
                provider = ImageProvider(bgBitmap),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier.fillMaxSize()
            )
        }
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = if (tight) 6.dp else 8.dp)
        ) {
            // 顶部：月日+周几 + 「明天」胶囊
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dateText,
                    style = TextStyle(
                        color = ColorProvider(fg),
                        fontSize = fixedSp(12.5f),
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Spacer(GlanceModifier.width(5.dp))
                Text(
                    text = weekdayText,
                    style = TextStyle(
                        color = ColorProvider(fgMuted),
                        fontSize = fixedSp(12.5f)
                    ),
                    maxLines = 1
                )
                if (isTomorrow) {
                    Spacer(GlanceModifier.defaultWeight())
                    Box(
                        modifier = GlanceModifier
                            .cornerRadius(10.dp)
                            .background(fg.copy(alpha = 0.24f))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "明天",
                            style = TextStyle(
                                color = ColorProvider(fg),
                                fontSize = fixedSp(9.5f),
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(GlanceModifier.height(if (tight) 3.dp else 4.dp))

            // 中间：展示当天全部课程（最多 5 节），23:00 自动切到明天课表
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight(),
                contentAlignment = Alignment.Center
            ) {
                when {
                    !hasTimetable -> {
                        Text(
                            text = "打开 App 同步教务课表",
                            style = TextStyle(color = ColorProvider(fgSub), fontSize = fixedSp(13.5f))
                        )
                    }
                    dayCourses.isEmpty() -> {
                        Text(
                            text = if (isTomorrow) "明天没有课" else "今天没有课",
                            style = TextStyle(
                                color = ColorProvider(fgSub),
                                fontSize = fixedSp(15f),
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }
                    else -> {
                        val count = dayCourses.size
                        val periodSp = if (count >= 4) 9f else 9.5f
                        val nameSp = when {
                            count <= 2 -> 12f
                            count == 3 -> 10.5f
                            count == 4 -> 9.5f
                            else -> 9f
                        }
                        val roomSp = if (count >= 4) 8.5f else 9f
                        val colGap = if (count >= 4) 5.dp else 7.dp

                        Row(
                            modifier = GlanceModifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            dayCourses.forEachIndexed { idx, slot ->
                                Column(
                                    modifier = GlanceModifier
                                        .defaultWeight()
                                        .fillMaxHeight()
                                        .cornerRadius(12.dp)
                                        .background(ColorProvider(fg.copy(alpha = 0.14f)))
                                        .padding(horizontal = if (count >= 4) 4.dp else 6.dp, vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = slot.periodLabel(),
                                        style = TextStyle(
                                            color = ColorProvider(fgSub),
                                            fontSize = fixedSp(periodSp),
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center
                                        ),
                                        maxLines = 1
                                    )
                                    Box(
                                        modifier = GlanceModifier
                                            .fillMaxWidth()
                                            .defaultWeight(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = slot.name,
                                            style = TextStyle(
                                                color = ColorProvider(fg),
                                                fontSize = fixedSp(nameSp),
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center
                                            ),
                                            maxLines = if (slot.room.length > 6) 2 else 3
                                        )
                                    }
                                    val detail = slot.room.ifEmpty { slot.teacher }
                                    Text(
                                        text = detail.ifEmpty { " " },
                                        style = TextStyle(
                                            color = ColorProvider(fgSub),
                                            fontSize = fixedSp(roomSp),
                                            textAlign = TextAlign.Center
                                        ),
                                        maxLines = 2
                                    )
                                }
                                if (idx < count - 1) {
                                    Spacer(GlanceModifier.width(colGap))
                                }
                            }
                        }
                    }
                }
            }

            // 底部居中：第 x/y 周
            if (weekFooter != null) {
                Spacer(GlanceModifier.height(3.dp))
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = weekFooter,
                        style = TextStyle(
                            color = ColorProvider(fgMuted),
                            fontSize = fixedSp(10.5f),
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

class CourseMediumGlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CourseMediumGlanceWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        CourseWidgetScheduler.scheduleNext(context)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: android.appwidget.AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        CourseWidgetScheduler.scheduleNext(context)
    }
}
