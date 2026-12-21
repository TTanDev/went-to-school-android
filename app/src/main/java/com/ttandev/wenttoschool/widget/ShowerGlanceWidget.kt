package com.ttandev.wenttoschool.widget

import android.content.Context
import android.graphics.Bitmap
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
import androidx.glance.layout.ContentScale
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
        ShowerMediumGlanceWidget().update(context, glanceId)
    }
}

/**
 * 洗刷刷桌面小组件：
 * - 小号（2×2）：展示设备名、上次消费/余额与「开阀」快捷入口（进使用设备页自动刷新并开水）；
 * - 中号（宽尺寸 ≥ 220dp）：左侧三页切换栏（设备 / 我的余额 / 近期账单），基于 Glance State 瞬时切换。
 */
open class ShowerGlanceWidget(private val forceWide: Boolean = false) : GlanceAppWidget() {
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

        val widgetKind = if (forceWide) WtsWidgetKind.SHOWER_MEDIUM else WtsWidgetKind.SHOWER_SMALL
        val bgBitmap = WidgetStyleStore.loadBackgroundBitmap(context, widgetKind)
        val customTextColor = WidgetStyleStore.textColor(context, widgetKind)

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
                syncAgo = syncAgo,
                isWide = forceWide,
                bgBitmap = bgBitmap,
                customTextColor = customTextColor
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
    syncAgo: String,
    isWide: Boolean,
    bgBitmap: Bitmap?,
    customTextColor: Color?
) {
    val bgColor = Color(0xFFF3F7FF)
    val cardColor = Color(0x121F6AF2)
    val railInactive = Color(0x14000000)
    val accent = Color(0xFF1F6AF2)
    val green = Color(0xFF22C55E)
    val primary = customTextColor ?: Color(0xFF1C1C1E)
    val secondary = customTextColor?.copy(alpha = 0.78f) ?: Color(0xFF6E6E73)

    val openLifeAction = actionStartActivity<MainActivity>(
        actionParametersOf(WIDGET_ACTION_EXTRA_KEY to "open_life")
    )
    val openDevicesAction = actionStartActivity<MainActivity>(
        actionParametersOf(WIDGET_ACTION_EXTRA_KEY to "open_shower_devices")
    )
    val openBillsAction = actionStartActivity<MainActivity>(
        actionParametersOf(WIDGET_ACTION_EXTRA_KEY to "open_shower_bills")
    )
    val quickStartAction = actionStartActivity<MainActivity>(
        actionParametersOf(WIDGET_ACTION_EXTRA_KEY to "quick_start_shower")
    )

    val size = LocalSize.current
    val w = size.width.value
    val h = size.height.value
    val compactH = h < 140f
    val tightH = h < 120f
    val outerPad = if (tightH) 8.dp else if (compactH) 10.dp else 12.dp

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(22.dp)
            .let { mod -> if (bgBitmap == null) mod.background(ColorProvider(bgColor)) else mod }
    ) {
        if (bgBitmap != null) {
            Image(
                provider = ImageProvider(bgBitmap),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier.fillMaxSize()
            )
        }
        Box(modifier = GlanceModifier.fillMaxSize().padding(outerPad)) {
            if (!isLoggedIn) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(openLifeAction),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(text = "🚿", style = TextStyle(fontSize = fixedSp(if (tightH) 20f else 24f)))
                Spacer(GlanceModifier.height(if (tightH) 4.dp else 6.dp))
                Text(
                    text = "洗刷刷",
                    style = TextStyle(color = ColorProvider(primary), fontSize = fixedSp(if (tightH) 12.5f else 14f), fontWeight = FontWeight.Bold)
                )
                Spacer(GlanceModifier.height(2.dp))
                Text(
                    text = "打开 App 登录趣智校园",
                    style = TextStyle(color = ColorProvider(secondary), fontSize = fixedSp(if (tightH) 10f else 11f))
                )
            }
        } else if (isWide) {
            val railW = if (w < 250f) 32.dp else 36.dp
            val railGap = if (tightH) 4.dp else 6.dp
            Row(modifier = GlanceModifier.fillMaxSize()) {
                Column(
                    modifier = GlanceModifier
                        .width(railW)
                        .fillMaxHeight()
                ) {
                    RailTabButton("💧", selectedTab == 0, 0, accent, railInactive, primary, compactH)
                    Spacer(GlanceModifier.height(railGap))
                    RailTabButton("¥", selectedTab == 1, 1, accent, railInactive, primary, compactH)
                    Spacer(GlanceModifier.height(railGap))
                    RailTabButton("📄", selectedTab == 2, 2, accent, railInactive, primary, compactH)
                }

                Spacer(GlanceModifier.width(if (w < 250f) 8.dp else 10.dp))

                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .fillMaxHeight()
                ) {
                    val contentW = (w - outerPad.value * 2f - railW.value - if (w < 250f) 8f else 10f).coerceAtLeast(120f)
                    val contentH = (h - outerPad.value * 2f).coerceAtLeast(70f)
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
                            openDevicesAction = openDevicesAction,
                            quickStartAction = quickStartAction,
                            contentW = contentW,
                            contentH = contentH
                        )
                        1 -> WideBalancePage(
                            walletBalance = walletBalance,
                            syncAgo = syncAgo,
                            cardColor = cardColor,
                            accent = accent,
                            primary = primary,
                            secondary = secondary,
                            openDevicesAction = openDevicesAction,
                            contentW = contentW,
                            contentH = contentH
                        )
                        else -> WideBillsPage(
                            bills = recentBills,
                            cardColor = cardColor,
                            primary = primary,
                            secondary = secondary,
                            openBillsAction = openBillsAction,
                            contentH = contentH
                        )
                    }
                }
            }
        } else {
            val gap = if (tightH) 4.dp else if (compactH) 6.dp else 8.dp
            val btnH = if (tightH) 26.dp else if (compactH) 28.dp else 32.dp
            val headerH = if (tightH) 15f else 18f
            val cardAvailH = (h - outerPad.value * 2f - headerH - btnH.value - gap.value * 2f).coerceAtLeast(32f)
            val cardAvailW = (w - outerPad.value * 2f - 14f).coerceAtLeast(60f)

            Column(modifier = GlanceModifier.fillMaxSize()) {
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .clickable(openDevicesAction),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "●", style = TextStyle(color = ColorProvider(green), fontSize = fixedSp(8.5f)))
                    Spacer(GlanceModifier.width(4.dp))
                    Text(
                        text = deviceShortName ?: "洗刷刷",
                        style = TextStyle(
                            color = ColorProvider(primary),
                            fontSize = fixedSp(if (tightH) 11.5f else 13f),
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
                Spacer(GlanceModifier.height(gap))
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .cornerRadius(12.dp)
                        .background(ColorProvider(cardColor))
                        .clickable(openDevicesAction)
                        .padding(horizontal = 8.dp, vertical = if (tightH) 2.dp else if (compactH) 4.dp else 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (lastConsume != null) "上次消费" else "趣智校园余额",
                            style = TextStyle(color = ColorProvider(secondary), fontSize = fixedSp(if (tightH) 9f else 10f)),
                            maxLines = 1
                        )
                        Spacer(GlanceModifier.height(if (tightH) 1.dp else 2.dp))
                        val valueText = if (lastConsume != null) {
                            String.format(Locale.CHINA, "¥ %.2f", lastConsume)
                        } else {
                            walletBalance?.let { String.format(Locale.CHINA, "¥ %.2f", it) } ?: "¥ --"
                        }
                        val maxByW = fitTextSizeDp(valueText, cardAvailW, minDp = 13f, maxDp = 20f)
                        val maxByH = (cardAvailH * 0.36f).coerceIn(13f, 20f)
                        Text(
                            text = valueText,
                            style = TextStyle(
                                color = ColorProvider(primary),
                                fontSize = fixedSp(minOf(maxByW, maxByH)),
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }
                Spacer(GlanceModifier.height(gap))
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(btnH)
                        .cornerRadius(10.dp)
                        .background(ColorProvider(accent))
                        .clickable(quickStartAction),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_power),
                            contentDescription = "开阀",
                            modifier = GlanceModifier.size(if (tightH) 12.dp else 14.dp)
                        )
                        Spacer(GlanceModifier.width(4.dp))
                        Text(
                            text = "开阀",
                            style = TextStyle(
                                color = ColorProvider(Color.White),
                                fontSize = fixedSp(if (tightH) 11f else 12f),
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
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
    primary: Color,
    compact: Boolean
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
                fontSize = fixedSp(if (compact) 11.5f else 13f),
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
    openDevicesAction: androidx.glance.action.Action,
    quickStartAction: androidx.glance.action.Action,
    contentW: Float,
    contentH: Float
) {
    val compact = contentH < 118f
    val btnW = if (contentW < 185f) 52.dp else 64.dp
    val cardW = (contentW - btnW.value - 24f).coerceAtLeast(70f)
    val cardH = (contentH - if (compact) 24f else 30f).coerceAtLeast(44f)

    Column(modifier = GlanceModifier.fillMaxSize()) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .clickable(openDevicesAction),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "●", style = TextStyle(color = ColorProvider(green), fontSize = fixedSp(8.5f)))
            Spacer(GlanceModifier.width(4.dp))
            Text(
                text = deviceName,
                style = TextStyle(color = ColorProvider(primary), fontSize = fixedSp(if (compact) 12f else 13f), fontWeight = FontWeight.Bold),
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
                    style = TextStyle(color = ColorProvider(green), fontSize = fixedSp(if (compact) 9.5f else 10f), fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
            }
        }

        Spacer(GlanceModifier.height(if (compact) 5.dp else 8.dp))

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
                    .clickable(openDevicesAction)
                    .padding(if (compact) 6.dp else 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (lastConsume != null) "上次消费" else "趣智校园余额",
                        style = TextStyle(color = ColorProvider(secondary), fontSize = fixedSp(if (compact) 10f else 11f)),
                        maxLines = 1
                    )
                    Spacer(GlanceModifier.height(if (compact) 2.dp else 4.dp))
                    val amountText = if (lastConsume != null) {
                        String.format(Locale.CHINA, "¥ %.2f", lastConsume)
                    } else {
                        walletBalance?.let { String.format(Locale.CHINA, "¥ %.2f", it) } ?: "¥ --"
                    }
                    val maxByW = fitTextSizeDp(amountText, cardW, minDp = 15f, maxDp = 26f)
                    val maxByH = (cardH * 0.38f).coerceIn(15f, 26f)
                    Text(
                        text = amountText,
                        style = TextStyle(
                            color = ColorProvider(primary),
                            fontSize = fixedSp(minOf(maxByW, maxByH)),
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
            }

            Spacer(GlanceModifier.width(8.dp))

            Box(
                modifier = GlanceModifier
                    .width(btnW)
                    .fillMaxHeight()
                    .cornerRadius(12.dp)
                    .background(ColorProvider(accent))
                    .clickable(quickStartAction),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_power),
                    contentDescription = "启动水阀",
                    modifier = GlanceModifier.size(if (compact) 22.dp else 26.dp)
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
    secondary: Color,
    openDevicesAction: androidx.glance.action.Action,
    contentW: Float,
    contentH: Float
) {
    val compact = contentH < 118f
    val showHint = contentH >= 116f
    val cardH = (contentH - if (compact) 22f else 28f).coerceAtLeast(46f)
    val balanceText = walletBalance?.let { String.format(Locale.CHINA, "¥ %.2f", it) } ?: "¥ --"
    val maxByW = fitTextSizeDp(balanceText, (contentW - 20f).coerceAtLeast(80f), minDp = 16f, maxDp = 28f)
    val maxByH = (cardH * if (showHint) 0.34f else 0.44f).coerceIn(16f, 28f)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .clickable(openDevicesAction)
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "我的余额",
                style = TextStyle(color = ColorProvider(primary), fontSize = fixedSp(if (compact) 12f else 13f), fontWeight = FontWeight.Bold),
                maxLines = 1
            )
            Spacer(GlanceModifier.defaultWeight())
            if (syncAgo.isNotEmpty()) {
                Text(
                    text = syncAgo,
                    style = TextStyle(color = ColorProvider(secondary), fontSize = fixedSp(if (compact) 9.5f else 10f)),
                    maxLines = 1
                )
            }
        }

        Spacer(GlanceModifier.height(if (compact) 5.dp else 8.dp))

        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight()
                .cornerRadius(12.dp)
                .background(ColorProvider(cardColor))
                .clickable(openDevicesAction)
                .padding(horizontal = 10.dp, vertical = if (compact) 5.dp else 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "趣智校园余额",
                    style = TextStyle(color = ColorProvider(secondary), fontSize = fixedSp(if (compact) 10f else 11f)),
                    maxLines = 1
                )
                Spacer(GlanceModifier.height(if (compact) 2.dp else 3.dp))
                Text(
                    text = balanceText,
                    style = TextStyle(
                        color = ColorProvider(primary),
                        fontSize = fixedSp(minOf(maxByW, maxByH)),
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                if (showHint) {
                    Spacer(GlanceModifier.height(2.dp))
                    Text(
                        text = "点击查看洗刷刷详情 ›",
                        style = TextStyle(color = ColorProvider(accent), fontSize = fixedSp(9.5f)),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun WideBillsPage(
    bills: List<BillDTO>,
    cardColor: Color,
    primary: Color,
    secondary: Color,
    openBillsAction: androidx.glance.action.Action,
    contentH: Float
) {
    val compact = contentH < 126f
    val maxBills = when {
        contentH >= 128f -> 3
        contentH >= 80f -> 2
        else -> 1
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .clickable(openBillsAction)
    ) {
        Text(
            text = "近期账单",
            style = TextStyle(color = ColorProvider(primary), fontSize = fixedSp(if (compact) 12f else 13f), fontWeight = FontWeight.Bold),
            maxLines = 1
        )
        Spacer(GlanceModifier.height(if (compact) 4.dp else 6.dp))
        if (bills.isEmpty()) {
            Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "暂无消费记录",
                    style = TextStyle(color = ColorProvider(secondary), fontSize = fixedSp(11f))
                )
            }
        } else {
            bills.take(maxBills).forEachIndexed { idx, bill ->
                if (idx > 0) Spacer(GlanceModifier.height(if (compact) 3.dp else 4.dp))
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
                        .padding(horizontal = 8.dp, vertical = if (compact) 3.dp else 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = shortName,
                            style = TextStyle(color = ColorProvider(primary), fontSize = fixedSp(if (compact) 10.5f else 11f), fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                        Text(
                            text = bill.effectiveDate.take(16),
                            style = TextStyle(color = ColorProvider(secondary), fontSize = fixedSp(if (compact) 8.5f else 9f)),
                            maxLines = 1
                        )
                    }
                    Text(
                        text = amountStr,
                        style = TextStyle(color = ColorProvider(primary), fontSize = fixedSp(if (compact) 10.5f else 11f), fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

class ShowerMediumGlanceWidget : ShowerGlanceWidget(forceWide = true)

class ShowerGlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ShowerGlanceWidget(forceWide = false)
}

class ShowerMediumGlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ShowerMediumGlanceWidget()
}
