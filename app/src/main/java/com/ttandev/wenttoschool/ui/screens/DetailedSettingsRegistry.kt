package com.ttandev.wenttoschool.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.ttandev.wenttoschool.ui.AppRoute
import com.ttandev.wenttoschool.ui.theme.WtsColors
import com.ttandev.wenttoschool.ui.theme.WtsIcons

/**
 * 「详细设置」页唯一数据源：页面分组/行、标题、图标、关键词、跳转路由和搜索索引均由本表生成。
 */
enum class DetailedSettingId(val key: String) {
    FIRST_WEEK("set_first_week"),
    SILENT_TIMETABLE("set_silent_timetable"),
    SILENT_BALANCE("set_silent_balance"),
    SILENT_ELECTRICITY("set_silent_electricity"),
    APPEARANCE("set_appearance"),
    TREND("set_trend"),
    TIMETABLE_APPEARANCE("set_timetable_appearance"),
    LEVEL_CARD("set_level_card"),
    WIDGETS("set_widgets"),
    NOTIFY("set_notify")
}

data class DetailedSettingItem(
    val id: DetailedSettingId,
    val title: String,
    val searchTitle: String = title,
    val icon: ImageVector,
    val iconTint: (WtsColors) -> Color,
    val keywords: List<String>,
    val route: List<AppRoute>,
    val subpageTitle: String? = null
)

data class DetailedSettingSection(
    val title: String,
    val footer: String? = null,
    val items: List<DetailedSettingItem>
)

object DetailedSettingsRegistry {
    val sections: List<DetailedSettingSection> = listOf(
        DetailedSettingSection(
            title = "课表设置",
            items = listOf(
                DetailedSettingItem(
                    id = DetailedSettingId.FIRST_WEEK,
                    title = "第一周周一",
                    icon = Icons.Rounded.CalendarToday,
                    iconTint = { it.accentBlue },
                    keywords = listOf("开学", "第一周", "周一", "周次", "校准", "日期"),
                    route = listOf(AppRoute.DETAILED_SETTINGS)
                )
            )
        ),
        DetailedSettingSection(
            title = "打开时静默刷新",
            footer = "关闭后只能手动刷新",
            items = listOf(
                DetailedSettingItem(
                    id = DetailedSettingId.SILENT_TIMETABLE,
                    title = "教务课程表",
                    searchTitle = "教务课程表（打开时静默刷新）",
                    icon = Icons.Rounded.CalendarMonth,
                    iconTint = { it.accentBlue },
                    keywords = listOf("静默刷新", "自动刷新", "课表", "同步"),
                    route = listOf(AppRoute.DETAILED_SETTINGS)
                ),
                DetailedSettingItem(
                    id = DetailedSettingId.SILENT_BALANCE,
                    title = "趣智校园余额",
                    searchTitle = "趣智校园余额（打开时静默刷新）",
                    icon = Icons.Rounded.WaterDrop,
                    iconTint = { it.accentBlue },
                    keywords = listOf("静默刷新", "自动刷新", "余额", "趣智", "洗刷刷"),
                    route = listOf(AppRoute.DETAILED_SETTINGS)
                ),
                DetailedSettingItem(
                    id = DetailedSettingId.SILENT_ELECTRICITY,
                    title = "宿舍电费",
                    searchTitle = "宿舍电费（打开时静默刷新）",
                    icon = WtsIcons.Bolt,
                    iconTint = { it.accentBlue },
                    keywords = listOf("静默刷新", "自动刷新", "电费", "宿舍"),
                    route = listOf(AppRoute.DETAILED_SETTINGS)
                )
            )
        ),
        DetailedSettingSection(
            title = "外观与个性化",
            items = listOf(
                DetailedSettingItem(
                    id = DetailedSettingId.APPEARANCE,
                    title = "外观主题",
                    icon = Icons.Rounded.Contrast,
                    iconTint = { it.accentBlue },
                    keywords = listOf("深色", "浅色", "暗黑", "夜间", "跟随系统", "主题", "外观"),
                    route = listOf(AppRoute.DETAILED_SETTINGS)
                ),
                DetailedSettingItem(
                    id = DetailedSettingId.TREND,
                    title = "显示洗浴消费趋势",
                    icon = Icons.AutoMirrored.Rounded.ShowChart,
                    iconTint = { it.accentBlue },
                    keywords = listOf("洗浴", "消费", "趋势", "图表", "折线图", "账单"),
                    route = listOf(AppRoute.DETAILED_SETTINGS)
                ),
                DetailedSettingItem(
                    id = DetailedSettingId.TIMETABLE_APPEARANCE,
                    title = "课表",
                    icon = Icons.Rounded.CalendarMonth,
                    iconTint = { it.accentBlue },
                    keywords = listOf("课表", "课程颜色", "课程备注", "教室备注", "备注", "改色", "调色盘"),
                    route = listOf(AppRoute.DETAILED_SETTINGS, AppRoute.TIMETABLE_APPEARANCE),
                    subpageTitle = "课表"
                ),
                DetailedSettingItem(
                    id = DetailedSettingId.LEVEL_CARD,
                    title = "学生等级卡",
                    icon = WtsIcons.PersonCard,
                    iconTint = { it.accentBlue },
                    keywords = listOf("等级卡", "会员卡", "3D卡片", "白银", "浅金", "深金", "Lv1", "Lv2", "Lv3"),
                    route = listOf(AppRoute.DETAILED_SETTINGS, AppRoute.STUDENT_LEVEL_CARD_SETTINGS),
                    subpageTitle = "学生等级卡"
                ),
                DetailedSettingItem(
                    id = DetailedSettingId.WIDGETS,
                    title = "小组件",
                    icon = WtsIcons.Grid2x2,
                    iconTint = { it.accentBlue },
                    keywords = listOf("桌面", "小组件", "插件", "挂件", "背景", "自定义背景", "文字颜色"),
                    route = listOf(AppRoute.DETAILED_SETTINGS, AppRoute.WIDGET_SETTINGS),
                    subpageTitle = "小组件"
                )
            )
        ),
        DetailedSettingSection(
            title = "通知",
            footer = "关闭后用水期间不再显示通知栏计时与「停止用水」按钮，App 退到后台时可能被系统回收。",
            items = listOf(
                DetailedSettingItem(
                    id = DetailedSettingId.NOTIFY,
                    title = "用水状态通知",
                    icon = Icons.Rounded.Notifications,
                    iconTint = { it.accentRed },
                    keywords = listOf("通知", "提醒", "计时", "通知栏", "停止用水", "后台"),
                    route = listOf(AppRoute.DETAILED_SETTINGS)
                )
            )
        )
    )

    val allItems: List<DetailedSettingItem> = sections.flatMap { it.items }

    fun item(id: DetailedSettingId): DetailedSettingItem = allItems.first { it.id == id }

    val searchEntries: List<MineSearchEntry>
        get() = sections.flatMap { section ->
            section.items.map { item ->
                val breadcrumb = "详细设置 › ${section.title}" +
                    (item.subpageTitle?.let { " › $it" } ?: "")
                MineSearchEntry(
                    id = item.id.key,
                    title = item.searchTitle,
                    breadcrumb = breadcrumb,
                    keywords = item.keywords,
                    route = item.route,
                    anchor = if (item.route.size > 1) null else item.id.key,
                    icon = item.icon,
                    iconTint = item.iconTint
                )
            }
        }
}
