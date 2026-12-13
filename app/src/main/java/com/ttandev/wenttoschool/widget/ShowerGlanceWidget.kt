package com.ttandev.wenttoschool.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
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
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.ttandev.wenttoschool.MainActivity
import com.ttandev.wenttoschool.R
import com.ttandev.wenttoschool.shower.BillDTO
import com.ttandev.wenttoschool.shower.DeviceInfo
import com.ttandev.wenttoschool.shower.ShowerSession
import kotlinx.serialization.json.Json
import java.util.Locale

private val TAB_ACTION_KEY = ActionParameters.Key<Int>("tab")
private val WIDGET_ACTION_EXTRA_KEY = ActionParameters.Key<String>("widget_action")
private val TAB_PREF_KEY = intPreferencesKey("shower_widget_tab")

class SwitchShowerWidgetTabAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val target = (parameters[TAB_ACTION_KEY] ?: 0).coerceIn(0, 2)
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            prefs.toMutablePreferences().apply {
                this[TAB_PREF_KEY] = target
            }
        }
        ShowerGlanceWidget().update(context, glanceId)
    }
}

/**
 * 洗刷刷桌面小组件（对齐 iOS）：
 * - 小号（2×2）：展示设备名、上次消费/余额与「开阀」快捷入口（进使用设备页自动刷新并开水）；
 * - 中号（宽尺寸 ≥ 220dp）：左侧三页切换栏（设备 / 我的余额 / 近期账单），基于 Glance State 瞬时切换。
 */
class ShowerGlanceWidget : GlanceAppWidget() {
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val session = ShowerSession(context).current
        val prefs = context.getSharedPreferences("wts_shower_cache", Context.MODE_PRIVATE)
        val json = Json { ignoreUnknownKeys = true }
        val wallet = prefs.getString("wallet_balance", null)?.toDoubleOrNull()
        val favorites = prefs.getString("favorite_devices", null)?.let {
            runCatching { json.decodeFromString<List<DeviceInfo>>(it) }.getOrNull()
        }.orEmpty()
        val recentBills = prefs.getString("widget_recent_bills_json", null)?.let {
            runCatching { json.decodeFromString<List<BillDTO>>(it) }.getOrNull()
        }.orEmpty()
        val syncMs = prefs.getLong("widget_sync_ms", 0L)

        val rawDeviceName = favorites.firstOrNull()?.displayName
        val shortName = rawDeviceName?.let { shortRoomName(it) }
        val lastConsume = recentBills.firstOrNull { (it.yuan ?: 0.0) > 0.0 }?.yuan

        val syncAgo = if (syncMs > 0L) {
            val mins = ((System.currentTimeMillis() - syncMs) / 60_000L).coerceAtLeast(0L)
            when {
                mins < 1 -> "刚刚"
                mins < 60 -> "${mins} 分钟前"
                else -> "${mins / 60} 小时前"
            }
        } else ""

        provideContent {
            val state = currentState<Preferences>()
            val selectedTab = (state[TAB_PREF_KEY] ?: 0).coerceIn(0, 2)
            ShowerWidgetContent(
                isLoggedIn = session.isLoggedIn,
                walletBalance = wallet,
                deviceFullName = rawDeviceName,
                deviceShortName = shortName,
                lastConsume = lastConsume,
                recentBills = recentBills.take(3),
                selectedTab = selectedTab,
                syncAgo = syncAgo
            )
        }
    }

    private fun shortRoomName(raw: String): String {
        val idx = raw.lastIndexOf('）')
        return if (idx >= 0 && idx + 1 < raw.length) raw.substring(idx + 1).trim() else raw
    }
}

@Composable
private fun ShowerWidgetContent(
    isLoggedIn: Boolean,
    walletBalance: Double?,
    deviceFullName: String?,
    deviceShortName: String?,
    lastConsume: Double?,
    recentBills: List<BillDTO>,
    selectedTab: Int,
    syncAgo: String
) {
    val bgColor = Color(0xFFF3F7FF)
    val cardColor = Color(0x121F6AF2)
    val railInactive = Color(0x14000000)
    val accent = Color(0xFF1F6AF2)
    val green = Color(0xFF22C55E)
    val primary = Color(0xFF1C1C1E)
    val secondary = Color(0xFF6E6E73)

    val quickStartAction = actionStartActivity<MainActivity>(
        actionParametersOf(WIDGET_ACTION_EXTRA_KEY to "quick_start_shower")
    )

    val isWide = LocalSize.current.width >= 220.dp

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(22.dp)
            .background(ColorProvider(bgColor))
            .padding(12.dp)
    ) {
        if (!isLoggedIn) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(actionStartActivity<MainActivity>()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(text = "🚿", style = TextStyle(fontSize = 24.sp))
                Spacer(GlanceModifier.height(6.dp))
                Text(
                    text = "洗刷刷",
                    style = TextStyle(color = ColorProvider(primary), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                )
                Spacer(GlanceModifier.height(2.dp))
                Text(
                    text = "打开 App 登录趣智校园",
                    style = TextStyle(color = ColorProvider(secondary), fontSize = 11.sp)
                )
            }
        } else if (isWide) {
            Row(modifier = GlanceModifier.fillMaxSize()) {
                Column(
                    modifier = GlanceModifier
                        .width(36.dp)
                        .fillMaxHeight()
                ) {
                    RailTabButton("💧", selectedTab == 0, 0, accent, railInactive, primary)
                    Spacer(GlanceModifier.height(6.dp))
                    RailTabButton("¥", selectedTab == 1, 1, accent, railInactive, primary)
                    Spacer(GlanceModifier.height(6.dp))
                    RailTabButton("📄", selectedTab == 2, 2, accent, railInactive, primary)
                }

                Spacer(GlanceModifier.width(10.dp))

                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .fillMaxHeight()
                ) {
                    when (selectedTab) {
                        0 -> WideDevicePage(
                            deviceName = deviceFullName ?: deviceShortName ?: "校园热水器",
                            lastConsume = lastConsume,
                            walletBalance = walletBalance,
                            cardColor = cardColor,
                            accent = accent,
                            green = green,
                            primary = primary,
                            secondary = secondary,
                            quickStartAction = quickStartAction
                        )
                        1 -> WideBalancePage(
                            walletBalance = walletBalance,
                            syncAgo = syncAgo,
                            cardColor = cardColor,
                            accent = accent,
                            primary = primary,
                            secondary = secondary
                        )
                        else -> WideBillsPage(
                            bills = recentBills,
                            cardColor = cardColor,
                            primary = primary,
                            secondary = secondary
                        )
                    }
                }
            }
        } else {
            Column(modifier = GlanceModifier.fillMaxSize()) {
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .clickable(actionStartActivity<MainActivity>()),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "●", style = TextStyle(color = ColorProvider(green), fontSize = 9.sp))
                    Spacer(GlanceModifier.width(5.dp))
                    Text(
                        text = deviceShortName ?: "洗刷刷",
                        style = TextStyle(color = ColorProvider(primary), fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }
                Spacer(GlanceModifier.height(8.dp))
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .cornerRadius(12.dp)
                        .background(ColorProvider(cardColor))
                        .clickable(actionStartActivity<MainActivity>())
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (lastConsume != null) "上次消费" else "趣智校园余额",
                            style = TextStyle(color = ColorProvider(secondary), fontSize = 10.sp),
                            maxLines = 1
                        )
                        Spacer(GlanceModifier.height(2.dp))
                        val valueText = if (lastConsume != null) {
                            String.format(Locale.CHINA, "¥ %.2f", lastConsume)
                        } else {
                            walletBalance?.let { String.format(Locale.CHINA, "¥ %.2f", it) } ?: "¥ --"
                        }
                        Text(
                            text = valueText,
                            style = TextStyle(color = ColorProvider(primary), fontSize = 22.sp, fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                    }
                }
                Spacer(GlanceModifier.height(8.dp))
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(32.dp)
                        .cornerRadius(10.dp)
                        .background(ColorProvider(accent))
                        .clickable(quickStartAction),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_power),
                            contentDescription = "开阀",
                            modifier = GlanceModifier.size(14.dp)
                        )
                        Spacer(GlanceModifier.width(4.dp))
                        Text(
                            text = "开阀",
                            style = TextStyle(color = ColorProvider(Color.White), fontSize = 12.sp, fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun androidx.glance.layout.ColumnScope.RailTabButton(
    symbol: String,
    active: Boolean,
    targetTab: Int,
    accent: Color,
    inactiveBg: Color,
    primary: Color
) {
    Box(
        modifier = GlanceModifier
            .fillMaxWidth()
            .defaultWeight()
            .cornerRadius(10.dp)
            .background(ColorProvider(if (active) accent else inactiveBg))
            .clickable(actionRunCallback<SwitchShowerWidgetTabAction>(actionParametersOf(TAB_ACTION_KEY to targetTab))),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            style = TextStyle(
                color = ColorProvider(if (active) Color.White else primary),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        )
    }
}

@Composable
private fun WideDevicePage(
    deviceName: String,
    lastConsume: Double?,
    walletBalance: Double?,
    cardColor: Color,
    accent: Color,
    green: Color,
    primary: Color,
    secondary: Color,
    quickStartAction: androidx.glance.action.Action
) {
    Column(modifier = GlanceModifier.fillMaxSize()) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "●", style = TextStyle(color = ColorProvider(green), fontSize = 9.sp))
            Spacer(GlanceModifier.width(5.dp))
            Text(
                text = deviceName,
                style = TextStyle(color = ColorProvider(primary), fontSize = 13.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight()
            )
            Spacer(GlanceModifier.width(4.dp))
            Box(
                modifier = GlanceModifier
                    .cornerRadius(8.dp)
                    .background(ColorProvider(Color(0x2222C55E)))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "空闲",
                    style = TextStyle(color = ColorProvider(green), fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
            }
        }

        Spacer(GlanceModifier.height(8.dp))

        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight()
        ) {
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
                    .cornerRadius(12.dp)
                    .background(ColorProvider(cardColor))
                    .clickable(actionStartActivity<MainActivity>())
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (lastConsume != null) "上次消费" else "趣智校园余额",
                        style = TextStyle(color = ColorProvider(secondary), fontSize = 11.sp),
                        maxLines = 1
                    )
                    Spacer(GlanceModifier.height(4.dp))
                    val amountText = if (lastConsume != null) {
                        String.format(Locale.CHINA, "¥ %.2f", lastConsume)
                    } else {
                        walletBalance?.let { String.format(Locale.CHINA, "¥ %.2f", it) } ?: "¥ --"
                    }
                    Text(
                        text = amountText,
                        style = TextStyle(color = ColorProvider(primary), fontSize = 26.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }
            }

            Spacer(GlanceModifier.width(8.dp))

            Box(
                modifier = GlanceModifier
                    .width(64.dp)
                    .fillMaxHeight()
                    .cornerRadius(12.dp)
                    .background(ColorProvider(accent))
                    .clickable(quickStartAction),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_power),
                    contentDescription = "启动水阀",
                    modifier = GlanceModifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun WideBalancePage(
    walletBalance: Double?,
    syncAgo: String,
    cardColor: Color,
    accent: Color,
    primary: Color,
    secondary: Color
) {
    Column(modifier = GlanceModifier.fillMaxSize()) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "我的余额",
                style = TextStyle(color = ColorProvider(primary), fontSize = 13.sp, fontWeight = FontWeight.Bold),
                maxLines = 1
            )
            Spacer(GlanceModifier.defaultWeight())
            if (syncAgo.isNotEmpty()) {
                Text(
                    text = syncAgo,
                    style = TextStyle(color = ColorProvider(secondary), fontSize = 10.sp),
                    maxLines = 1
                )
            }
        }

        Spacer(GlanceModifier.height(8.dp))

        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight()
                .cornerRadius(12.dp)
                .background(ColorProvider(cardColor))
                .clickable(actionStartActivity<MainActivity>())
                .padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "趣智校园余额",
                    style = TextStyle(color = ColorProvider(secondary), fontSize = 11.sp),
                    maxLines = 1
                )
                Spacer(GlanceModifier.height(4.dp))
                Text(
                    text = walletBalance?.let { String.format(Locale.CHINA, "¥ %.2f", it) } ?: "¥ --",
                    style = TextStyle(color = ColorProvider(primary), fontSize = 30.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
                Spacer(GlanceModifier.height(2.dp))
                Text(
                    text = "点击查看洗刷刷详情 ›",
                    style = TextStyle(color = ColorProvider(accent), fontSize = 10.sp),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun WideBillsPage(
    bills: List<BillDTO>,
    cardColor: Color,
    primary: Color,
    secondary: Color
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .clickable(actionStartActivity<MainActivity>())
    ) {
        Text(
            text = "近期账单",
            style = TextStyle(color = ColorProvider(primary), fontSize = 13.sp, fontWeight = FontWeight.Bold),
            maxLines = 1
        )
        Spacer(GlanceModifier.height(6.dp))
        if (bills.isEmpty()) {
            Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "暂无消费记录",
                    style = TextStyle(color = ColorProvider(secondary), fontSize = 11.sp)
                )
            }
        } else {
            bills.take(3).forEachIndexed { idx, bill ->
                if (idx > 0) Spacer(GlanceModifier.height(4.dp))
                val rawName = bill.description.orEmpty().ifBlank { bill.deviceDescription.orEmpty() }.ifBlank { "校园洗浴" }
                val shortName = run {
                    val i = rawName.lastIndexOf('）')
                    val tail = if (i >= 0 && i + 1 < rawName.length) rawName.substring(i + 1) else rawName
                    tail.trim().trimStart('-', '—', '·', ' ')
                }
                val amountStr = bill.yuan?.let { String.format(Locale.CHINA, "-¥%.2f", it) } ?: "--"
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .cornerRadius(8.dp)
                        .background(ColorProvider(cardColor))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = shortName,
                            style = TextStyle(color = ColorProvider(primary), fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                        Text(
                            text = bill.effectiveDate.take(16),
                            style = TextStyle(color = ColorProvider(secondary), fontSize = 9.sp),
                            maxLines = 1
                        )
                    }
                    Text(
                        text = amountStr,
                        style = TextStyle(color = ColorProvider(primary), fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

class ShowerGlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ShowerGlanceWidget()
}
