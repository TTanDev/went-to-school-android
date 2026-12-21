package com.ttandev.wenttoschool.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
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
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.ttandev.wenttoschool.MainActivity
import com.ttandev.wenttoschool.R
import com.ttandev.wenttoschool.ecard.EcardQueryMode
import com.ttandev.wenttoschool.ecard.ElectricityHistoryPoint
import com.ttandev.wenttoschool.ecard.ElectricityReading
import com.ttandev.wenttoschool.ecard.PublicElectricityClient
import com.ttandev.wenttoschool.ecard.PublicQueryException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * 2×2 宿舍电费桌面小组件：
 * - 仅免登录查询模式（PUBLIC）下启用；
 * - 从每天 00:00 起每 6 小时整点（00:00 / 06:00 / 12:00 / 18:00）自动调用免登录接口刷新剩余电量，
 *   并同步写入按宿舍号隔离的历史记录表。
 */
class ElectricityGlanceWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = context.getSharedPreferences("wts_ecard_cache", Context.MODE_PRIVATE)
        val json = Json { ignoreUnknownKeys = true }
        val mode = runCatching {
            EcardQueryMode.valueOf(prefs.getString("query_mode", EcardQueryMode.LOGIN.name).orEmpty())
        }.getOrDefault(EcardQueryMode.LOGIN)
        val roomNo = prefs.getString("room_no", "").orEmpty().trim()
        val reading = prefs.getString("reading_json", null)?.let {
            runCatching { json.decodeFromString<ElectricityReading>(it) }.getOrNull()
        }
        val previous = prefs.getString("previous_reading_json", null)?.let {
            runCatching { json.decodeFromString<ElectricityReading>(it) }.getOrNull()
        }

        val deltaText = run {
            val cur = reading?.numericValue ?: return@run null
            val prev = if (previous?.roomNo == reading.roomNo) previous.numericValue else null
            if (prev == null) return@run "±0.00度"
            val diff = cur - prev
            when {
                diff > 0.005 -> String.format(Locale.CHINA, "+%.2f度", diff)
                diff < -0.005 -> String.format(Locale.CHINA, "-%.2f度", -diff)
                else -> "±0.00度"
            }
        }
        val timeText = reading?.updatedAtMillis?.let {
            SimpleDateFormat("M/d HH:mm", Locale.CHINA).format(Date(it))
        }

        val bgBitmap = WidgetStyleStore.loadBackgroundBitmap(context, WtsWidgetKind.ELECTRICITY)
        val customTextColor = WidgetStyleStore.textColor(context, WtsWidgetKind.ELECTRICITY)

        provideContent {
            ElectricityWidgetContent(
                isPublicMode = mode == EcardQueryMode.PUBLIC,
                roomNo = roomNo,
                remainingText = reading?.remainingText,
                deltaText = deltaText,
                timeText = timeText,
                bgBitmap = bgBitmap,
                customTextColor = customTextColor
            )
        }
    }
}

@Composable
private fun ElectricityWidgetContent(
    isPublicMode: Boolean,
    roomNo: String,
    remainingText: String?,
    deltaText: String?,
    timeText: String?,
    bgBitmap: Bitmap?,
    customTextColor: Color?
) {
    val bgColor = Color(0xFFFFF8EE)
    val accent = customTextColor ?: Color(0xFFF58220)
    val primary = customTextColor ?: Color(0xFF1C1C1E)
    val secondary = customTextColor?.copy(alpha = 0.78f) ?: Color(0xFF6E6E73)

    val size = LocalSize.current
    val w = size.width.value
    val h = size.height.value
    val compact = w < 138f || h < 138f
    val tight = w < 120f || h < 120f
    val pad = if (tight) 9.dp else if (compact) 11.dp else 14.dp
    val iconSize = if (tight) 20.dp else 24.dp

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(22.dp)
            .let { mod -> if (bgBitmap == null) mod.background(ColorProvider(bgColor)) else mod }
            .clickable(
                actionStartActivity<MainActivity>(
                    actionParametersOf(ActionParameters.Key<String>("widget_action") to "open_life_electricity")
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
        Column(modifier = GlanceModifier.fillMaxSize().padding(pad)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = GlanceModifier
                        .width(iconSize)
                        .height(iconSize)
                        .cornerRadius(7.dp)
                        .background(ColorProvider(Color(0x2EF58220))),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_bolt),
                        contentDescription = "宿舍电费",
                        modifier = GlanceModifier.size(if (tight) 13.dp else 15.dp)
                    )
                }
                Spacer(GlanceModifier.width(if (tight) 5.dp else 6.dp))
                Text(
                    text = "宿舍电费",
                    style = TextStyle(
                        color = ColorProvider(primary),
                        fontSize = fixedSp(if (tight) 11.5f else 13f),
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }

            if (!isPublicMode) {
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    text = "请切换至免登录查询模式以使用电费小组件",
                    style = TextStyle(color = ColorProvider(secondary), fontSize = fixedSp(if (tight) 10f else 11f)),
                    maxLines = 3
                )
                Spacer(GlanceModifier.defaultWeight())
            } else if (roomNo.isEmpty()) {
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    text = "请先在 App 内设置宿舍号（如 1-101）",
                    style = TextStyle(color = ColorProvider(secondary), fontSize = fixedSp(if (tight) 10f else 11f)),
                    maxLines = 3
                )
                Spacer(GlanceModifier.defaultWeight())
            } else {
                Spacer(GlanceModifier.height(if (tight) 2.dp else 4.dp))
                Text(
                    text = "宿舍 $roomNo",
                    style = TextStyle(color = ColorProvider(secondary), fontSize = fixedSp(if (tight) 9.5f else 11f)),
                    maxLines = 1
                )
                Spacer(GlanceModifier.defaultWeight())
                val displayRemaining = remainingText ?: "-- 度"
                val availW = (w - pad.value * 2f - 6f).coerceAtLeast(56f)
                val availH = (h - pad.value * 2f - if (tight) 48f else 58f).coerceAtLeast(18f)
                val maxByW = fitTextSizeDp(displayRemaining, availW, minDp = 13f, maxDp = 26f)
                val maxByH = (availH * 0.56f).coerceIn(13f, 26f)
                val adaptiveFontSize = fixedSp(minOf(maxByW, maxByH))
                Box(
                    modifier = GlanceModifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = displayRemaining,
                        style = TextStyle(
                            color = ColorProvider(primary),
                            fontSize = adaptiveFontSize,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
                Spacer(GlanceModifier.defaultWeight())
                val footerText = listOfNotNull(deltaText, timeText).joinToString(" ")
                val footerDp = fitTextSizeDp(
                    footerText.ifEmpty { "±0.00度 12/14 16:00" },
                    availWidthDp = availW,
                    minDp = 8.0f,
                    maxDp = if (compact) 9.5f else 10.0f
                )
                val footerSp = fixedSp(footerDp)
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!deltaText.isNullOrEmpty()) {
                        Text(
                            text = deltaText,
                            style = TextStyle(
                                color = ColorProvider(accent),
                                fontSize = footerSp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                    Spacer(GlanceModifier.defaultWeight())
                    if (!timeText.isNullOrEmpty()) {
                        Text(
                            text = timeText,
                            style = TextStyle(color = ColorProvider(secondary), fontSize = footerSp),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

class ElectricityGlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ElectricityGlanceWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        ElectricityWidgetScheduler.scheduleNext(context)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        ElectricityWidgetScheduler.scheduleNext(context)
    }
}

/**
 * 每 6 小时整点（00:00 / 06:00 / 12:00 / 18:00）唤醒刷新宿舍电费小组件。
 */
object ElectricityWidgetScheduler {
    private const val REQUEST_CODE = 3002

    fun scheduleNext(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerMillis = computeNextSixHourBoundaryMillis()
        val intent = Intent(context, ElectricityWidgetRefreshReceiver::class.java)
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
                am.setWindow(AlarmManager.RTC_WAKEUP, triggerMillis, 5 * 60_000L, pi)
            }
        }
    }

    fun computeNextSixHourBoundaryMillis(): Long {
        val zone = ZoneId.systemDefault()
        val now = LocalDateTime.now(zone)
        val nextBucketHour = ((now.hour / 6) + 1) * 6
        val target = if (nextBucketHour < 24) {
            LocalDateTime.of(now.toLocalDate(), LocalTime.of(nextBucketHour, 0))
        } else {
            LocalDateTime.of(now.toLocalDate().plusDays(1), LocalTime.MIDNIGHT)
        }
        return target.atZone(zone).toInstant().toEpochMilli()
    }
}

class ElectricityWidgetRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        val appCtx = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = appCtx.getSharedPreferences("wts_ecard_cache", Context.MODE_PRIVATE)
                val json = Json { ignoreUnknownKeys = true }
                val mode = runCatching {
                    EcardQueryMode.valueOf(prefs.getString("query_mode", EcardQueryMode.LOGIN.name).orEmpty())
                }.getOrDefault(EcardQueryMode.LOGIN)
                val room = prefs.getString("room_no", "").orEmpty().trim()
                val cooldownUntil = prefs.getLong("quota_cooldown_until", 0L)
                val now = System.currentTimeMillis()

                val inFlightRoom = prefs.getString("in_flight_room", null)
                val inFlightUntil = prefs.getLong("in_flight_until", 0L)
                val existingReading = prefs.getString("reading_json", null)?.let {
                    runCatching { json.decodeFromString<ElectricityReading>(it) }.getOrNull()
                }
                val recentlyFresh = existingReading != null &&
                    existingReading.roomNo == room &&
                    now - existingReading.updatedAtMillis < 15L * 60L * 1000L
                val inFlight = inFlightRoom == room && now < inFlightUntil

                if (mode == EcardQueryMode.PUBLIC && room.isNotEmpty() && now >= cooldownUntil && !recentlyFresh && !inFlight) {
                    val preferredBase = prefs.getString("public_base", null)
                    prefs.edit()
                        .putString("in_flight_room", room)
                        .putLong("in_flight_until", now + 25_000L)
                        .apply()
                    try {
                        val res = PublicElectricityClient.query(room, fresh = false, preferredBase = preferredBase)
                        val old = prefs.getString("reading_json", null)?.let {
                            runCatching { json.decodeFromString<ElectricityReading>(it) }.getOrNull()
                        }
                        val previous = if (old != null && old.roomNo == res.reading.roomNo) old else null

                        val historyMap = prefs.getString("history_by_room_json", null)?.let {
                            runCatching { json.decodeFromString<Map<String, List<ElectricityHistoryPoint>>>(it) }.getOrNull()
                        }?.toMutableMap() ?: mutableMapOf()
                        val value = res.reading.numericValue
                        if (value != null && value.isFinite()) {
                            val existing = historyMap[room].orEmpty()
                            val point = ElectricityHistoryPoint(value, res.reading.updatedAtMillis)
                            val last = existing.lastOrNull()
                            if (last == null ||
                                abs(last.recordedAtMillis - point.recordedAtMillis) >= 1000L ||
                                abs(last.value - point.value) >= 0.0001
                            ) {
                                val cutoff = now - 30L * 24L * 3600L * 1000L
                                historyMap[room] = (existing + point)
                                    .filter { it.recordedAtMillis >= cutoff }
                                    .sortedBy { it.recordedAtMillis }
                                    .takeLast(200)
                            }
                        }

                        prefs.edit()
                            .putString("public_base", res.baseUrl)
                            .putString("reading_json", json.encodeToString(res.reading))
                            .putString("previous_reading_json", previous?.let { json.encodeToString(it) })
                            .putString("history_by_room_json", json.encodeToString(historyMap.toMap()))
                            .apply()
                    } catch (e: PublicQueryException) {
                        if (e.retryAfterSeconds > 0) {
                            prefs.edit()
                                .putLong("quota_cooldown_until", now + e.retryAfterSeconds * 1000L)
                                .apply()
                        }
                    } catch (_: Throwable) {
                        // 静默忽略后台网络错误，保留上次有效缓存
                    } finally {
                        prefs.edit().remove("in_flight_room").remove("in_flight_until").apply()
                    }
                }
                runCatching { ElectricityGlanceWidget().updateAll(appCtx) }
                ElectricityWidgetScheduler.scheduleNext(appCtx)
            } finally {
                pending.finish()
            }
        }
    }
}
