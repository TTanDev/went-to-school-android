package com.ttandev.wenttoschool.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.glance.appwidget.updateAll
import com.ttandev.wenttoschool.academic.PeriodSchedule
import com.ttandev.wenttoschool.academic.Timetable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * 精准排期小组件刷新：
 * 自动计算下一个「上课 / 下课 / 23:00 预告明天 / 00:00 跨天」时间点，
 * 优先使用 RTC_WAKEUP 精确闹钟（window=0），回退至 60 秒窄窗口，避免被系统合批延迟几十分钟。
 */
object CourseWidgetScheduler {
    private const val REQUEST_CODE = 3001
    private val json = Json { ignoreUnknownKeys = true }

    fun scheduleNext(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerMillis = computeNextTriggerMillis(context)
        val intent = Intent(context, CourseWidgetRefreshReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
            } else {
                am.setWindow(AlarmManager.RTC_WAKEUP, triggerMillis, 60_000L, pi)
            }
        }
    }

    private fun computeNextTriggerMillis(context: Context): Long {
        val zone = ZoneId.systemDefault()
        val now = LocalDateTime.now(zone)
        val nowMillis = now.atZone(zone).toInstant().toEpochMilli()
        val minTrigger = nowMillis + 15_000L

        val prefs = context.getSharedPreferences("wts_academic", Context.MODE_PRIVATE)
        val timetable = prefs.getString("timetable_json", null)?.let {
            runCatching { json.decodeFromString<Timetable>(it) }.getOrNull()
        }

        val candidates = mutableListOf<Long>()
        val today = now.toLocalDate()

        for (offset in 0L..1L) {
            val day = today.plusDays(offset)
            // 00:00 跨天 & 23:00 提前预告明天课表
            candidates.add(LocalDateTime.of(day, LocalTime.MIDNIGHT).atZone(zone).toInstant().toEpochMilli())
            candidates.add(LocalDateTime.of(day, LocalTime.of(23, 0)).atZone(zone).toInstant().toEpochMilli())

            if (timetable != null) {
                val week = timetable.weekOf(day)
                val dow = day.dayOfWeek.value
                val slots = timetable.slotsInWeek(week).filter { it.day == dow }
                for (slot in slots) {
                    PeriodSchedule.slot(slot.startPeriod)?.let { p ->
                        val t = LocalTime.of(p.start / 60, p.start % 60)
                        candidates.add(LocalDateTime.of(day, t).atZone(zone).toInstant().toEpochMilli())
                    }
                    PeriodSchedule.slot(slot.endPeriod)?.let { p ->
                        val t = LocalTime.of(p.end / 60, p.end % 60)
                        candidates.add(LocalDateTime.of(day, t).atZone(zone).toInstant().toEpochMilli())
                    }
                }
            }
        }

        return candidates
            .filter { it >= minTrigger }
            .minOrNull()
            ?: (nowMillis + 30 * 60 * 1000L)
    }
}

class CourseWidgetRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        val appCtx = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                runCatching { CourseGlanceWidget().updateAll(appCtx) }
                runCatching { CourseMediumGlanceWidget().updateAll(appCtx) }
                CourseWidgetScheduler.scheduleNext(appCtx)
            } finally {
                pending.finish()
            }
        }
    }
}
