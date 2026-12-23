package com.ttandev.wenttoschool.ui.screens

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shower
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.ttandev.wenttoschool.ui.AppRoute
import com.ttandev.wenttoschool.ui.theme.LocalWtsColors
import com.ttandev.wenttoschool.ui.theme.WtsColors
import kotlinx.coroutines.delay
import org.json.JSONArray
import kotlin.math.roundToInt

/**
 * 「我的」页全局设置搜索索引项。
 * 支持从二级/三级/四级任意选项直达，并定位滚动居中 + 1.5s 高亮反馈。
 */
data class MineSearchEntry(
    val id: String,
    val title: String,
    val breadcrumb: String,
    val keywords: List<String>,
    val route: List<AppRoute>,
    val anchor: String? = null,
    val icon: ImageVector? = null,
    val iconTint: ((WtsColors) -> Color)? = null
)

data class MineSearchMatch(
    val entry: MineSearchEntry,
    val score: Int
)

@Stable
class MineSearchHighlightController {
    var pendingAnchor by mutableStateOf<String?>(null)
        private set
    var activeAnchor by mutableStateOf<String?>(null)
        private set
    var focusToken by mutableLongStateOf(0L)
        private set

    fun focus(anchor: String?) {
        if (anchor.isNullOrBlank()) {
            pendingAnchor = null
            activeAnchor = null
            return
        }
        pendingAnchor = anchor
        activeAnchor = null
        focusToken = System.nanoTime()
    }

    fun consumeAndHighlight(anchor: String) {
        if (pendingAnchor == anchor) {
            pendingAnchor = null
        }
        activeAnchor = anchor
    }

    fun clearIfMatches(anchor: String) {
        if (activeAnchor == anchor) {
            activeAnchor = null
        }
    }
}

val LocalMineSearchHighlight = compositionLocalOf { MineSearchHighlightController() }

/**
 * 将某个设置行标记为搜索定位目标：
 * - 当它被搜索跳转命中时，自动滚动到屏幕视觉居中位置（若位于底部则滚到底部确保完整可见）；
 * - 随后高亮 1.5 秒并平滑淡出。
 */
fun Modifier.mineSearchTarget(
    anchor: String,
    scrollState: ScrollState? = null
): Modifier = composed {
    val controller = LocalMineSearchHighlight.current
    val colors = LocalWtsColors.current
    val density = LocalDensity.current
    val screenHeightPx = with(density) { LocalConfiguration.current.screenHeightDp.dp.toPx() }

    var itemTopInWindow by remember(anchor) { mutableFloatStateOf(-1f) }
    var itemHeightPx by remember(anchor) { mutableFloatStateOf(0f) }

    val isPending = controller.pendingAnchor == anchor
    val isActive = controller.activeAnchor == anchor

    LaunchedEffect(isPending, controller.focusToken) {
        if (!isPending) return@LaunchedEffect
        // 等待页面推入转场与首次布局完成
        delay(280L)
        if (scrollState != null && itemTopInWindow >= 0f && scrollState.maxValue > 0) {
            val itemCenterY = itemTopInWindow + itemHeightPx / 2f
            val delta = itemCenterY - screenHeightPx / 2f
            val target = (scrollState.value + delta).roundToInt().coerceIn(0, scrollState.maxValue)
            scrollState.animateScrollTo(target)
        }
        controller.consumeAndHighlight(anchor)
        delay(1500L)
        controller.clearIfMatches(anchor)
    }

    val highlightColor by animateColorAsState(
        targetValue = if (isActive) colors.accentBlue.copy(alpha = 0.20f) else Color.Transparent,
        animationSpec = tween(durationMillis = if (isActive) 180 else 420),
        label = "mineSearchHighlight"
    )

    this
        .onGloballyPositioned { coords ->
            itemTopInWindow = coords.positionInWindow().y
            itemHeightPx = coords.size.height.toFloat()
        }
        .background(highlightColor)
}

/**
 * 搜索历史持久化（最多 10 条；再次点击历史项会将其置顶到第一位）。
 */
object MineSearchHistory {
    private const val PREF_NAME = "wts_mine_search_history_v1"
    private const val KEY_ITEMS = "items_json"
    private const val MAX_COUNT = 10

    fun load(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ITEMS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i).trim()
                    if (s.isNotEmpty()) add(s)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun record(context: Context, query: String): List<String> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return load(context)
        val next = load(context).toMutableList()
        next.removeAll { it.equals(trimmed, ignoreCase = true) }
        next.add(0, trimmed)
        val capped = next.take(MAX_COUNT)
        save(context, capped)
        return capped
    }

    fun remove(context: Context, query: String): List<String> {
        val next = load(context).filterNot { it == query }
        save(context, next)
        return next
    }

    fun clear(context: Context): List<String> {
        save(context, emptyList())
        return emptyList()
    }

    private fun save(context: Context, items: List<String>) {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEMS, arr.toString())
            .apply()
    }
}

/**
 * 「我的」页全量设置搜索引擎（精确子串 + 模糊子序列 + 关键词匹配 + 蓝字高亮）。
 */
object MineSearchIndex {
    val entries: List<MineSearchEntry> = listOf(
        // 账号管理
        MineSearchEntry(
            id = "acct_page",
            title = "账号管理",
            breadcrumb = "我的 › 账号管理",
            keywords = listOf("账号", "登录", "退出", "学号", "切换账号"),
            route = listOf(AppRoute.ACCOUNT_MANAGEMENT),
            anchor = null,
            icon = Icons.Rounded.Group,
            iconTint = { it.accentBlue }
        ),
        MineSearchEntry(
            id = "acct_jwxt",
            title = "教务系统账号",
            breadcrumb = "账号管理 › 教务系统",
            keywords = listOf("教务", "学号", "课表", "成绩", "考试", "退出教务", "登录教务"),
            route = listOf(AppRoute.ACCOUNT_MANAGEMENT),
            anchor = "acct_jwxt",
            icon = Icons.Rounded.Badge,
            iconTint = { it.accentBlue }
        ),
        MineSearchEntry(
            id = "acct_quzhi",
            title = "趣智校园账号",
            breadcrumb = "账号管理 › 洗刷刷（趣智校园）",
            keywords = listOf("洗刷刷", "热水", "趣智", "手机号", "退出趣智", "登录趣智"),
            route = listOf(AppRoute.ACCOUNT_MANAGEMENT),
            anchor = "acct_quzhi",
            icon = Icons.Rounded.Shower,
            iconTint = { it.accentGreen }
        ),
        MineSearchEntry(
            id = "acct_ecard_mode",
            title = "缴费一卡通 · 查询方式",
            breadcrumb = "账号管理 › 缴费一卡通账号",
            keywords = listOf("电费", "一卡通", "免登录", "登录查询", "查询方式", "切换模式"),
            route = listOf(AppRoute.ACCOUNT_MANAGEMENT, AppRoute.ECARD_LOGIN),
            anchor = null
        ),
        MineSearchEntry(
            id = "acct_ecard_room",
            title = "宿舍号",
            breadcrumb = "账号管理 › 缴费一卡通账号",
            keywords = listOf("宿舍", "房号", "寝室", "电费", "修改宿舍号"),
            route = listOf(AppRoute.ACCOUNT_MANAGEMENT),
            anchor = "acct_ecard_room"
        ),

        // 详细设置
        MineSearchEntry(
            id = "set_page",
            title = "详细设置",
            breadcrumb = "我的 › 详细设置",
            keywords = listOf("设置", "偏好", "选项"),
            route = listOf(AppRoute.DETAILED_SETTINGS),
            anchor = null,
            icon = Icons.Rounded.Settings,
            iconTint = { it.accentBlue }
        ),
        MineSearchEntry(
            id = "set_first_week",
            title = "第一周周一",
            breadcrumb = "详细设置 › 课表设置",
            keywords = listOf("开学", "第一周", "周一", "周次", "校准", "日期"),
            route = listOf(AppRoute.DETAILED_SETTINGS),
            anchor = "set_first_week",
            icon = Icons.Rounded.CalendarToday,
            iconTint = { it.accentBlue }
        ),
        MineSearchEntry(
            id = "set_silent_timetable",
            title = "教务课程表（打开时静默刷新）",
            breadcrumb = "详细设置 › 打开时静默刷新",
            keywords = listOf("静默刷新", "自动刷新", "课表", "同步"),
            route = listOf(AppRoute.DETAILED_SETTINGS),
            anchor = "set_silent_timetable",
            icon = Icons.Rounded.Refresh,
            iconTint = { it.accentBlue }
        ),
        MineSearchEntry(
            id = "set_silent_balance",
            title = "趣智校园余额（打开时静默刷新）",
            breadcrumb = "详细设置 › 打开时静默刷新",
            keywords = listOf("静默刷新", "自动刷新", "余额", "趣智", "洗刷刷"),
            route = listOf(AppRoute.DETAILED_SETTINGS),
            anchor = "set_silent_balance",
            icon = Icons.Rounded.Shower,
            iconTint = { it.accentGreen }
        ),
        MineSearchEntry(
            id = "set_silent_electricity",
            title = "宿舍电费（打开时静默刷新）",
            breadcrumb = "详细设置 › 打开时静默刷新",
            keywords = listOf("静默刷新", "自动刷新", "电费", "宿舍"),
            route = listOf(AppRoute.DETAILED_SETTINGS),
            anchor = "set_silent_electricity",
            icon = Icons.Rounded.AutoAwesome,
            iconTint = { it.accentOrange }
        ),
        MineSearchEntry(
            id = "set_appearance",
            title = "外观主题",
            breadcrumb = "详细设置 › 外观与个性化",
            keywords = listOf("深色", "浅色", "暗黑", "夜间", "跟随系统", "主题", "外观"),
            route = listOf(AppRoute.DETAILED_SETTINGS),
            anchor = "set_appearance",
            icon = Icons.Rounded.Contrast,
            iconTint = { it.accentBlue }
        ),
        MineSearchEntry(
            id = "set_trend",
            title = "显示洗浴消费趋势",
            breadcrumb = "详细设置 › 外观与个性化",
            keywords = listOf("洗浴", "消费", "趋势", "图表", "折线图", "账单"),
            route = listOf(AppRoute.DETAILED_SETTINGS),
            anchor = "set_trend"
        ),
        // 学生等级卡
        MineSearchEntry(
            id = "level_card_page",
            title = "学生等级卡",
            breadcrumb = "详细设置 › 外观与个性化 › 学生等级卡",
            keywords = listOf("等级卡", "会员卡", "3D卡片", "白银", "浅金", "深金", "Lv1", "Lv2", "Lv3"),
            route = listOf(AppRoute.DETAILED_SETTINGS, AppRoute.STUDENT_LEVEL_CARD_SETTINGS),
            anchor = null,
            icon = Icons.Rounded.AutoAwesome,
            iconTint = { it.accentOrange }
        ),
        MineSearchEntry(
            id = "card_toggle",
            title = "显示学生等级卡",
            breadcrumb = "详细设置 › 学生等级卡",
            keywords = listOf("开关", "隐藏等级卡", "关闭等级卡", "3D卡片"),
            route = listOf(AppRoute.DETAILED_SETTINGS, AppRoute.STUDENT_LEVEL_CARD_SETTINGS),
            anchor = "card_toggle"
        ),
        MineSearchEntry(
            id = "card_avatar",
            title = "更换人物图片",
            breadcrumb = "详细设置 › 学生等级卡",
            keywords = listOf("自定义人物", "动图", "GIF", "PNG", "头像", "立绘", "恢复默认"),
            route = listOf(AppRoute.DETAILED_SETTINGS, AppRoute.STUDENT_LEVEL_CARD_SETTINGS),
            anchor = "card_avatar"
        ),
        MineSearchEntry(
            id = "set_notify",
            title = "用水状态通知",
            breadcrumb = "详细设置 › 通知",
            keywords = listOf("通知", "提醒", "计时", "通知栏", "停止用水", "后台"),
            route = listOf(AppRoute.DETAILED_SETTINGS),
            anchor = "set_notify",
            icon = Icons.Rounded.Notifications,
            iconTint = { it.accentRed }
        ),

        // 小组件
        MineSearchEntry(
            id = "widget_page",
            title = "小组件",
            breadcrumb = "详细设置 › 外观与个性化 › 小组件",
            keywords = listOf("桌面", "小组件", "插件", "挂件", "背景", "自定义背景", "文字颜色"),
            route = listOf(AppRoute.DETAILED_SETTINGS, AppRoute.WIDGET_SETTINGS),
            anchor = null,
            icon = Icons.Rounded.AutoAwesome,
            iconTint = { it.accentBlue }
        ),
        MineSearchEntry(
            id = "widget_course_small",
            title = "今日课表(小) 2×2",
            breadcrumb = "小组件 › 桌面小组件",
            keywords = listOf("课表小组件", "小号课表", "自定义背景", "文字颜色"),
            route = listOf(AppRoute.DETAILED_SETTINGS, AppRoute.WIDGET_SETTINGS),
            anchor = "widget_course_small",
            icon = Icons.Rounded.CalendarToday,
            iconTint = { it.accentBlue }
        ),
        MineSearchEntry(
            id = "widget_course_medium",
            title = "今日课表(中) 4×2",
            breadcrumb = "小组件 › 桌面小组件",
            keywords = listOf("课表小组件", "中号课表", "全部课程", "周次", "自定义背景"),
            route = listOf(AppRoute.DETAILED_SETTINGS, AppRoute.WIDGET_SETTINGS),
            anchor = "widget_course_medium",
            icon = Icons.Rounded.CalendarMonth,
            iconTint = { it.accentBlue }
        ),
        MineSearchEntry(
            id = "widget_electricity",
            title = "宿舍电费 2×2",
            breadcrumb = "小组件 › 桌面小组件",
            keywords = listOf("电费小组件", "电量", "自定义背景"),
            route = listOf(AppRoute.DETAILED_SETTINGS, AppRoute.WIDGET_SETTINGS),
            anchor = "widget_electricity",
            icon = Icons.Rounded.AutoAwesome,
            iconTint = { it.accentOrange }
        ),
        MineSearchEntry(
            id = "widget_shower_small",
            title = "洗刷刷 · 设备 2×2",
            breadcrumb = "小组件 › 桌面小组件",
            keywords = listOf("热水器", "水阀", "小组件", "开阀", "关阀", "自定义背景"),
            route = listOf(AppRoute.DETAILED_SETTINGS, AppRoute.WIDGET_SETTINGS),
            anchor = "widget_shower_small",
            icon = Icons.Rounded.Shower,
            iconTint = { it.accentGreen }
        ),
        MineSearchEntry(
            id = "widget_shower_medium",
            title = "洗刷刷 · 多功能 4×2",
            breadcrumb = "小组件 › 桌面小组件",
            keywords = listOf("洗刷刷", "多功能", "账单", "余额", "小组件", "自定义背景"),
            route = listOf(AppRoute.DETAILED_SETTINGS, AppRoute.WIDGET_SETTINGS),
            anchor = "widget_shower_medium",
            icon = Icons.Rounded.Shower,
            iconTint = { it.accentGreen }
        ),
        MineSearchEntry(
            id = "widget_pdd_parcel",
            title = "拼多多取件 2×2",
            breadcrumb = "小组件 › 桌面小组件",
            keywords = listOf("拼多多", "身份码", "快递", "取件码", "小组件", "自定义背景"),
            route = listOf(AppRoute.DETAILED_SETTINGS, AppRoute.WIDGET_SETTINGS),
            anchor = "widget_pdd_parcel",
            icon = Icons.Rounded.AutoAwesome,
            iconTint = { it.accentRed }
        ),
        MineSearchEntry(
            id = "widget_mode",
            title = "小号课表显示模式",
            breadcrumb = "小组件 › 课表小组件显示",
            keywords = listOf("智能切换", "始终下节课", "精简列表", "显示模式", "课表小组件"),
            route = listOf(AppRoute.DETAILED_SETTINGS, AppRoute.WIDGET_SETTINGS),
            anchor = "widget_mode"
        ),

        // 帮助与反馈
        MineSearchEntry(
            id = "help_page",
            title = "帮助与反馈",
            breadcrumb = "我的 › 帮助与反馈",
            keywords = listOf("帮助", "反馈", "问题", "报错", "客服"),
            route = listOf(AppRoute.HELP_FEEDBACK),
            anchor = null,
            icon = Icons.AutoMirrored.Rounded.HelpOutline,
            iconTint = { it.accentBlue }
        ),
        MineSearchEntry(
            id = "help_logs",
            title = "运行日志",
            breadcrumb = "帮助与反馈 › 运行日志",
            keywords = listOf("日志", "导出", "排错", "调试", "log", "脱敏"),
            route = listOf(AppRoute.HELP_FEEDBACK),
            anchor = "help_logs",
            icon = Icons.Rounded.Description,
            iconTint = { it.accentBlue }
        ),
        MineSearchEntry(
            id = "help_contact",
            title = "联系我们",
            breadcrumb = "帮助与反馈 › 联系我们",
            keywords = listOf("联系", "作者", "开发者", "微信", "二维码", "邮箱", "反馈"),
            route = listOf(AppRoute.HELP_FEEDBACK, AppRoute.CONTACT_US),
            anchor = null,
            icon = Icons.Rounded.MailOutline,
            iconTint = { it.accentBlue }
        ),
        MineSearchEntry(
            id = "contact_wechat",
            title = "微信联系作者",
            breadcrumb = "帮助与反馈 › 联系我们",
            keywords = listOf("微信", "二维码", "扫码", "作者"),
            route = listOf(AppRoute.HELP_FEEDBACK, AppRoute.CONTACT_US),
            anchor = "contact_wechat"
        ),
        MineSearchEntry(
            id = "contact_email",
            title = "电子邮箱",
            breadcrumb = "帮助与反馈 › 联系我们",
            keywords = listOf("邮箱", "邮件", "email", "ttandev"),
            route = listOf(AppRoute.HELP_FEEDBACK, AppRoute.CONTACT_US),
            anchor = "contact_email",
            icon = Icons.Rounded.Email,
            iconTint = { it.accentBlue }
        ),

        // 关于上了个学
        MineSearchEntry(
            id = "about_page",
            title = "关于上了个学",
            breadcrumb = "我的 › 关于上了个学",
            keywords = listOf("关于", "版本", "作者", "开源"),
            route = listOf(AppRoute.VERSION),
            anchor = null,
            icon = Icons.Rounded.Info,
            iconTint = { it.accentBlue }
        ),
        MineSearchEntry(
            id = "about_version",
            title = "当前版本",
            breadcrumb = "关于上了个学 › 应用信息",
            keywords = listOf("版本号", "版本", "build"),
            route = listOf(AppRoute.VERSION),
            anchor = "about_version"
        ),
        MineSearchEntry(
            id = "about_feature_intro",
            title = "功能介绍",
            breadcrumb = "关于上了个学 › 应用信息 › 功能介绍",
            keywords = listOf("历史版本", "更新日志", "更新说明", "功能介绍", "release"),
            route = listOf(AppRoute.VERSION, AppRoute.FEATURE_INTRO),
            anchor = null
        ),
        MineSearchEntry(
            id = "about_privacy",
            title = "隐私说明",
            breadcrumb = "关于上了个学 › 应用信息 › 隐私说明",
            keywords = listOf("隐私", "权限", "数据", "收集", "安全", "免责", "开源"),
            route = listOf(AppRoute.VERSION, AppRoute.PRIVACY_NOTICE),
            anchor = null
        ),
        MineSearchEntry(
            id = "about_star",
            title = "为 App 点颗星",
            breadcrumb = "关于上了个学 › 应用信息",
            keywords = listOf("star", "点赞", "github", "开源", "仓库", "点颗星"),
            route = listOf(AppRoute.VERSION),
            anchor = "about_star"
        ),
        MineSearchEntry(
            id = "about_check_update",
            title = "检查更新",
            breadcrumb = "关于上了个学 › 检查更新",
            keywords = listOf("更新", "新版本", "升级", "下载", "apk"),
            route = listOf(AppRoute.VERSION),
            anchor = "about_check_update",
            icon = Icons.Rounded.Refresh,
            iconTint = { it.accentBlue }
        )
    )

    fun search(rawQuery: String): List<MineSearchMatch> {
        val query = rawQuery.trim()
        if (query.isEmpty()) return emptyList()
        val qLower = query.lowercase()
        val qCompact = qLower.filterNot { it.isWhitespace() }
        if (qCompact.isEmpty()) return emptyList()

        return entries.mapNotNull { entry ->
            val score = scoreEntry(entry, qLower, qCompact)
            if (score > 0) MineSearchMatch(entry, score) else null
        }.sortedWith(compareByDescending<MineSearchMatch> { it.score }.thenBy { it.entry.title.length })
    }

    private fun scoreEntry(entry: MineSearchEntry, qLower: String, qCompact: String): Int {
        val titleLower = entry.title.lowercase()
        val crumbLower = entry.breadcrumb.lowercase()

        if (titleLower == qLower) return 1000
        if (titleLower.startsWith(qLower)) return 900
        if (titleLower.contains(qLower)) return 800
        if (entry.keywords.any { it.lowercase() == qLower }) return 760
        if (entry.keywords.any { it.lowercase().contains(qLower) }) return 700
        if (crumbLower.contains(qLower)) return 620

        // 模糊子序列匹配（按顺序命中全部字符）
        val titleFuzzy = fuzzyScore(titleLower, qCompact)
        if (titleFuzzy > 0) return 500 + titleFuzzy
        val kwFuzzy = entry.keywords.maxOfOrNull { fuzzyScore(it.lowercase(), qCompact) } ?: 0
        if (kwFuzzy > 0) return 420 + kwFuzzy
        val crumbFuzzy = fuzzyScore(crumbLower, qCompact)
        if (crumbFuzzy > 0) return 350 + crumbFuzzy

        return 0
    }

    private fun fuzzyScore(target: String, query: String): Int {
        if (query.isEmpty() || target.isEmpty()) return 0
        var qi = 0
        var consecutive = 0
        var bonus = 0
        for (ch in target) {
            if (qi < query.length && ch == query[qi]) {
                qi++
                consecutive++
                bonus += if (consecutive > 1) 12 else 5
            } else {
                consecutive = 0
            }
        }
        return if (qi == query.length) bonus else 0
    }

    /**
     * 对匹配文字进行蓝色高亮：
     * - 若为精确子串匹配，高亮所有连续命中的子串；
     * - 否则按模糊子序列逐字高亮。
     */
    fun highlightedAnnotatedString(
        text: String,
        rawQuery: String,
        baseColor: Color,
        highlightColor: Color
    ): AnnotatedString {
        val query = rawQuery.trim()
        if (query.isEmpty()) {
            return AnnotatedString(text)
        }
        val lowerText = text.lowercase()
        val lowerQuery = query.lowercase()
        val matchedIndices = BooleanArray(text.length)

        var start = 0
        var exactHit = false
        while (start < lowerText.length) {
            val idx = lowerText.indexOf(lowerQuery, start)
            if (idx < 0) break
            exactHit = true
            for (i in idx until (idx + lowerQuery.length).coerceAtMost(text.length)) {
                matchedIndices[i] = true
            }
            start = idx + lowerQuery.length
        }

        if (!exactHit) {
            val compact = lowerQuery.filterNot { it.isWhitespace() }
            var qi = 0
            val temp = IntArray(compact.length) { -1 }
            for (i in lowerText.indices) {
                if (qi < compact.length && lowerText[i] == compact[qi]) {
                    temp[qi] = i
                    qi++
                }
            }
            if (qi == compact.length) {
                temp.forEach { matchedIndices[it] = true }
            }
        }

        return buildAnnotatedString {
            for (i in text.indices) {
                if (matchedIndices[i]) {
                    withStyle(SpanStyle(color = highlightColor, fontWeight = FontWeight.SemiBold)) {
                        append(text[i])
                    }
                } else {
                    withStyle(SpanStyle(color = baseColor)) {
                        append(text[i])
                    }
                }
            }
        }
    }
}
