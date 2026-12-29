package com.ttandev.wenttoschool.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shower
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.ttandev.wenttoschool.ui.AppRoute
import com.ttandev.wenttoschool.ui.theme.WtsColors
import com.ttandev.wenttoschool.ui.theme.WtsIcons
import com.ttandev.wenttoschool.widget.WtsWidgetKind

/**
 * 「我的」全页唯一数据源：页面行、图标、关键词、路由与搜索索引均由本注册表生成。
 */
data class MineRegistryItem(
    val id: String,
    val title: String,
    val searchTitle: String = title,
    val icon: ImageVector? = null,
    val iconTint: ((WtsColors) -> Color)? = null,
    val keywords: List<String>,
    val route: List<AppRoute>,
    val anchor: String? = null,
    val pageAnchor: String? = null,
    val breadcrumb: String
) {
    val uiAnchor: String get() = pageAnchor ?: anchor ?: id

    fun searchEntry(): MineSearchEntry = MineSearchEntry(
        id = id,
        title = searchTitle,
        breadcrumb = breadcrumb,
        keywords = keywords,
        route = route,
        anchor = anchor,
        icon = icon,
        iconTint = iconTint
    )
}

object MinePageRegistry {
    val account = MineRegistryItem(
        id = "acct_page",
        title = "账号管理",
        icon = Icons.Rounded.Group,
        iconTint = { it.accentBlue },
        keywords = listOf("账号", "登录", "退出", "学号", "切换账号"),
        route = listOf(AppRoute.ACCOUNT_MANAGEMENT),
        breadcrumb = "我的 › 账号管理"
    )
    val settings = MineRegistryItem(
        id = "set_page",
        title = "详细设置",
        icon = Icons.Rounded.Settings,
        iconTint = { it.accentBlue },
        keywords = listOf("设置", "偏好", "选项"),
        route = listOf(AppRoute.DETAILED_SETTINGS),
        breadcrumb = "我的 › 详细设置"
    )
    val help = MineRegistryItem(
        id = "help_page",
        title = "帮助与反馈",
        icon = Icons.AutoMirrored.Rounded.HelpOutline,
        iconTint = { it.accentBlue },
        keywords = listOf("帮助", "反馈", "问题", "报错", "客服"),
        route = listOf(AppRoute.HELP_FEEDBACK),
        breadcrumb = "我的 › 帮助与反馈"
    )
    val about = MineRegistryItem(
        id = "about_page",
        title = "关于上了个学",
        icon = Icons.Rounded.Info,
        iconTint = { it.accentBlue },
        keywords = listOf("关于", "版本", "作者", "开源"),
        route = listOf(AppRoute.VERSION),
        breadcrumb = "我的 › 关于上了个学"
    )
    val pages = listOf(account, settings, help, about)
}

object AccountRegistry {
    val jwxt = MineRegistryItem(
        id = "acct_jwxt",
        title = "教务系统（广西制造工程职业技术学院）",
        searchTitle = "教务系统账号",
        icon = Icons.Rounded.Badge,
        iconTint = { it.accentBlue },
        keywords = listOf("教务", "学号", "课表", "成绩", "考试", "退出教务", "登录教务"),
        route = listOf(AppRoute.ACCOUNT_MANAGEMENT),
        anchor = "acct_jwxt",
        breadcrumb = "账号管理 › 教务系统"
    )
    val quzhi = MineRegistryItem(
        id = "acct_quzhi",
        title = "洗刷刷（趣智校园）",
        searchTitle = "趣智校园账号",
        icon = Icons.Rounded.Shower,
        iconTint = { it.accentGreen },
        keywords = listOf("洗刷刷", "热水", "趣智", "手机号", "退出趣智", "登录趣智"),
        route = listOf(AppRoute.ACCOUNT_MANAGEMENT),
        anchor = "acct_quzhi",
        breadcrumb = "账号管理 › 洗刷刷（趣智校园）"
    )
    val ecardMode = MineRegistryItem(
        id = "acct_ecard_mode",
        title = "查询方式",
        searchTitle = "缴费一卡通 · 查询方式",
        keywords = listOf("电费", "一卡通", "免登录", "登录查询", "查询方式", "切换模式"),
        route = listOf(AppRoute.ACCOUNT_MANAGEMENT, AppRoute.ECARD_LOGIN),
        breadcrumb = "账号管理 › 缴费一卡通账号"
    )
    val ecardRoom = MineRegistryItem(
        id = "acct_ecard_room",
        title = "宿舍号",
        keywords = listOf("宿舍", "房号", "寝室", "电费", "修改宿舍号"),
        route = listOf(AppRoute.ACCOUNT_MANAGEMENT),
        anchor = "acct_ecard_room",
        breadcrumb = "账号管理 › 缴费一卡通账号"
    )
    val rows = listOf(jwxt, quzhi, ecardMode, ecardRoom)
}

object LevelCardRegistry {
    val toggle = MineRegistryItem(
        id = "card_toggle",
        title = "显示学生等级卡",
        keywords = listOf("开关", "隐藏等级卡", "关闭等级卡", "3D卡片"),
        route = listOf(AppRoute.DETAILED_SETTINGS, AppRoute.STUDENT_LEVEL_CARD_SETTINGS),
        anchor = "card_toggle",
        breadcrumb = "详细设置 › 学生等级卡"
    )
    val avatar = MineRegistryItem(
        id = "card_avatar",
        title = "更换人物图片",
        keywords = listOf("自定义人物", "动图", "GIF", "PNG", "头像", "立绘", "恢复默认"),
        route = listOf(AppRoute.DETAILED_SETTINGS, AppRoute.STUDENT_LEVEL_CARD_SETTINGS),
        anchor = "card_avatar",
        breadcrumb = "详细设置 › 学生等级卡"
    )
    val rows = listOf(toggle, avatar)
}

object WidgetRegistry {
    private fun iconFor(kind: WtsWidgetKind): ImageVector = when (kind) {
        WtsWidgetKind.COURSE_SMALL -> Icons.Rounded.CalendarToday
        WtsWidgetKind.COURSE_MEDIUM -> Icons.Rounded.CalendarMonth
        WtsWidgetKind.ELECTRICITY -> WtsIcons.Bolt
        WtsWidgetKind.SHOWER_SMALL -> Icons.Rounded.Shower
        WtsWidgetKind.SHOWER_MEDIUM -> WtsIcons.Split2x1
        WtsWidgetKind.PDD_PARCEL -> WtsIcons.Parcel
    }

    private fun tintFor(kind: WtsWidgetKind): (WtsColors) -> Color = when (kind) {
        WtsWidgetKind.COURSE_SMALL, WtsWidgetKind.COURSE_MEDIUM -> { it -> it.accentBlue }
        WtsWidgetKind.ELECTRICITY -> { it -> it.accentOrange }
        WtsWidgetKind.SHOWER_SMALL, WtsWidgetKind.SHOWER_MEDIUM -> { it -> it.accentGreen }
        WtsWidgetKind.PDD_PARCEL -> { it -> it.accentRed }
    }

    private fun keywordsFor(kind: WtsWidgetKind): List<String> = when (kind) {
        WtsWidgetKind.COURSE_SMALL -> listOf("课表小组件", "小号课表", "自定义背景", "文字颜色")
        WtsWidgetKind.COURSE_MEDIUM -> listOf("课表小组件", "中号课表", "全部课程", "周次", "自定义背景")
        WtsWidgetKind.ELECTRICITY -> listOf("电费小组件", "电量", "自定义背景")
        WtsWidgetKind.SHOWER_SMALL -> listOf("热水器", "水阀", "小组件", "开阀", "关阀", "自定义背景")
        WtsWidgetKind.SHOWER_MEDIUM -> listOf("洗刷刷", "多功能", "账单", "余额", "小组件", "自定义背景")
        WtsWidgetKind.PDD_PARCEL -> listOf("拼多多", "身份码", "快递", "取件码", "小组件", "自定义背景")
    }

    val widgetRows: List<Pair<WtsWidgetKind, MineRegistryItem>> = WtsWidgetKind.entries.map { kind ->
        kind to MineRegistryItem(
            id = "widget_${kind.key}",
            title = "${kind.displayName} ${kind.sizeLabel}",
            icon = iconFor(kind),
            iconTint = tintFor(kind),
            keywords = keywordsFor(kind),
            route = listOf(AppRoute.DETAILED_SETTINGS, AppRoute.WIDGET_SETTINGS),
            anchor = "widget_${kind.key}",
            breadcrumb = "小组件 › 桌面小组件"
        )
    }

    val rowByKind: Map<WtsWidgetKind, MineRegistryItem> = widgetRows.toMap()

    val mode = MineRegistryItem(
        id = "widget_mode",
        title = "小号课表显示模式",
        keywords = listOf("智能切换", "始终下节课", "精简列表", "显示模式", "课表小组件"),
        route = listOf(AppRoute.DETAILED_SETTINGS, AppRoute.WIDGET_SETTINGS),
        anchor = "widget_mode",
        breadcrumb = "小组件 › 课表小组件显示"
    )

    fun rowFor(kind: WtsWidgetKind): MineRegistryItem = rowByKind[kind] ?: widgetRows.first().second

    val searchEntries: List<MineSearchEntry>
        get() = widgetRows.map { it.second.searchEntry() } + mode.searchEntry()
}

object HelpRegistry {
    val logs = MineRegistryItem(
        id = "help_logs",
        title = "运行日志",
        icon = Icons.Rounded.Description,
        iconTint = { it.accentBlue },
        keywords = listOf("日志", "导出", "排错", "调试", "log", "脱敏"),
        route = listOf(AppRoute.HELP_FEEDBACK),
        anchor = "help_logs",
        breadcrumb = "帮助与反馈 › 运行日志"
    )
    val contact = MineRegistryItem(
        id = "help_contact",
        title = "联系我们",
        icon = Icons.Rounded.MailOutline,
        iconTint = { it.accentBlue },
        keywords = listOf("联系", "作者", "开发者", "微信", "二维码", "邮箱", "反馈"),
        route = listOf(AppRoute.HELP_FEEDBACK, AppRoute.CONTACT_US),
        anchor = null,
        pageAnchor = "help_contact",
        breadcrumb = "帮助与反馈 › 联系我们"
    )
    val rows = listOf(logs, contact)
}

object ContactRegistry {
    val wechat = MineRegistryItem(
        id = "contact_wechat",
        title = "微信联系作者",
        keywords = listOf("微信", "二维码", "扫码", "作者"),
        route = listOf(AppRoute.HELP_FEEDBACK, AppRoute.CONTACT_US),
        anchor = "contact_wechat",
        breadcrumb = "帮助与反馈 › 联系我们"
    )
    val email = MineRegistryItem(
        id = "contact_email",
        title = "电子邮箱",
        icon = Icons.Rounded.Email,
        iconTint = { it.accentBlue },
        keywords = listOf("邮箱", "邮件", "email", "ttandev"),
        route = listOf(AppRoute.HELP_FEEDBACK, AppRoute.CONTACT_US),
        anchor = "contact_email",
        breadcrumb = "帮助与反馈 › 联系我们"
    )
    val rows = listOf(wechat, email)
}

object AboutRegistry {
    val version = MineRegistryItem(
        id = "about_version",
        title = "当前版本",
        keywords = listOf("版本号", "版本", "build"),
        route = listOf(AppRoute.VERSION),
        anchor = "about_version",
        breadcrumb = "关于上了个学 › 应用信息"
    )
    val featureIntro = MineRegistryItem(
        id = "about_feature_intro",
        title = "功能介绍",
        keywords = listOf("历史版本", "更新日志", "更新说明", "功能介绍", "release"),
        route = listOf(AppRoute.VERSION, AppRoute.FEATURE_INTRO),
        breadcrumb = "关于上了个学 › 应用信息 › 功能介绍"
    )
    val privacy = MineRegistryItem(
        id = "about_privacy",
        title = "隐私说明",
        keywords = listOf("隐私", "权限", "数据", "收集", "安全", "免责", "开源"),
        route = listOf(AppRoute.VERSION, AppRoute.PRIVACY_NOTICE),
        breadcrumb = "关于上了个学 › 应用信息 › 隐私说明"
    )
    val star = MineRegistryItem(
        id = "about_star",
        title = "为 App 点颗星",
        keywords = listOf("star", "点赞", "github", "开源", "仓库", "点颗星"),
        route = listOf(AppRoute.VERSION),
        anchor = "about_star",
        breadcrumb = "关于上了个学 › 应用信息"
    )
    val checkUpdate = MineRegistryItem(
        id = "about_check_update",
        title = "检查更新",
        icon = WtsIcons.Sync,
        iconTint = { it.accentBlue },
        keywords = listOf("更新", "新版本", "升级", "下载", "apk"),
        route = listOf(AppRoute.VERSION),
        anchor = "about_check_update",
        breadcrumb = "关于上了个学 › 检查更新"
    )
    val rows = listOf(version, featureIntro, privacy, star, checkUpdate)
}

object MineRegistry {
    val searchEntries: List<MineSearchEntry>
        get() = MinePageRegistry.pages.map { it.searchEntry() } +
            AccountRegistry.rows.map { it.searchEntry() } +
            DetailedSettingsRegistry.searchEntries +
            LevelCardRegistry.rows.map { it.searchEntry() } +
            WidgetRegistry.searchEntries +
            HelpRegistry.rows.map { it.searchEntry() } +
            ContactRegistry.rows.map { it.searchEntry() } +
            AboutRegistry.rows.map { it.searchEntry() }
}
