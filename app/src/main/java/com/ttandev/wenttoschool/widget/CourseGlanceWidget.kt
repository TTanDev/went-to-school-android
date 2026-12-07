package com.ttandev.wenttoschool.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.ttandev.wenttoschool.MainActivity
import com.ttandev.wenttoschool.R
import com.ttandev.wenttoschool.academic.ClassSlot
import com.ttandev.wenttoschool.academic.PeriodSchedule
import com.ttandev.wenttoschool.academic.Timetable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalTime

/**
 * 1:1 复刻 iOS CourseWidget（山峦天空渐变背景 + 日期/星期表头 + 节次/课名/教室焦点卡 + 下一节预览 + 剩余堂数）。
 */
class CourseGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = context.getSharedPreferences("wts_academic", Context.MODE_PRIVATE)
        val widgetMode = prefs.getInt("widget_mode", 0).coerceIn(0, 2)
        val json = Json { ignoreUnknownKeys = true }
        val timetable = prefs.getString("timetable_json", null)?.let {
            runCatching { json.decodeFromString<Timetable>(it) }.getOrNull()
        }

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
                extraCount = extraCount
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
    extraCount: Int
) {
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(22.dp)
            .background(ImageProvider(R.drawable.widget_mountain_bg))
            .clickable(actionStartActivity<MainActivity>())
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            // 顶部日期 + 星期（23:00 后右上角显示「明天」胶囊）
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dateText,
                    style = TextStyle(
                        color = ColorProvider(Color.White),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Spacer(GlanceModifier.width(5.dp))
                Text(
                    text = weekdayText,
                    style = TextStyle(
                        color = ColorProvider(Color(0xB3FFFFFF)),
                        fontSize = 12.sp
                    ),
                    maxLines = 1
                )
                if (isTomorrow) {
                    Spacer(GlanceModifier.defaultWeight())
                    Box(
                        modifier = GlanceModifier
                            .cornerRadius(10.dp)
                            .background(Color(0x47FFFFFF))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "明天",
                            style = TextStyle(
                                color = ColorProvider(Color.White),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(GlanceModifier.height(8.dp))

            when {
                !hasTimetable -> {
                    Text(
                        text = "打开 App 同步教务课表",
                        style = TextStyle(color = ColorProvider(Color(0xCCFFFFFF)), fontSize = 13.sp)
                    )
                }
                !hasItems -> {
                    Text(
                        text = if (isTomorrow) "明天没有课" else "今天没有课",
                        style = TextStyle(
                            color = ColorProvider(Color(0xCCFFFFFF)),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
                widgetMode == 2 && remaining.isNotEmpty() -> {
                    Column(modifier = GlanceModifier.fillMaxWidth()) {
                        remaining.take(3).forEachIndexed { idx, c ->
                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = c.periodLabel(),
                                    style = TextStyle(
                                        color = ColorProvider(Color(0xDDFFFFFF)),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1
                                )
                                Spacer(GlanceModifier.width(6.dp))
                                Text(
                                    text = c.name,
                                    style = TextStyle(
                                        color = ColorProvider(Color.White),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    maxLines = 1
                                )
                            }
                            if (idx < minOf(remaining.size, 3) - 1) {
                                Spacer(GlanceModifier.height(4.dp))
                            }
                        }
                    }
                }
                headline != null -> {
                    // 主焦点课程（节次 -> 课名 -> 教室）
                    Text(
                        text = "${headline.periodLabel()}  ${PeriodSchedule.range(headline.startPeriod, headline.endPeriod)}",
                        style = TextStyle(
                            color = ColorProvider(Color(0xCCFFFFFF)),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                    Spacer(GlanceModifier.height(2.dp))
                    Text(
                        text = headline.name,
                        style = TextStyle(
                            color = ColorProvider(Color.White),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 2
                    )
                    val detail = headline.room.ifEmpty { headline.teacher }
                    if (detail.isNotEmpty()) {
                        Spacer(GlanceModifier.height(2.dp))
                        Text(
                            text = detail,
                            style = TextStyle(color = ColorProvider(Color(0xC2FFFFFF)), fontSize = 11.sp),
                            maxLines = 1
                        )
                    }
                    if (next != null) {
                        Spacer(GlanceModifier.height(8.dp))
                        Text(
                            text = "↳ ${next.periodLabel()}  ${next.name}",
                            style = TextStyle(color = ColorProvider(Color(0xCCFFFFFF)), fontSize = 11.sp),
                            maxLines = 1
                        )
                    }
                }
                else -> {
                    Text(
                        text = "今天的课结束了",
                        style = TextStyle(
                            color = ColorProvider(Color(0xCCFFFFFF)),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
            }

            Spacer(GlanceModifier.defaultWeight())

            if (extraCount > 0) {
                Text(
                    text = "还有 $extraCount 堂课",
                    style = TextStyle(color = ColorProvider(Color(0x99FFFFFF)), fontSize = 10.sp),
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
