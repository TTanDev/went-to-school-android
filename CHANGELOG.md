# Changelog (Developer)

## v1.8.0 (versionCode 19) - 2026-12-31
- **底部 Tab 独立导航栈**: `MainApp` 以 `tabStacks` 取代单一 `backStack`，每个底部 Tab 独立保留子页面栈；切换 Tab 淡入淡出并保持各自栈，再次点击当前 Tab 清空该 Tab 栈回到主页；系统返回键仅弹当前 Tab 栈；`stateKey` 增加 Tab 维度隔离保存状态；深链/搜索/引导跳转按目标 Tab 更新栈。
- **课表周次自动定位修复**: `TimetableScreen` 按 `term + firstMondayEpochDay` 重建 `PagerState`，`autoWeekKey` 在首次登录/换学期时自动定位当前周并把页码夹紧到 `totalWeeks` 内，修复首次登录停在第一周以及换学期残留旧周次越界的问题；同一学期刷新与切 Tab 保留手动选择。
- **历史课表**: 新增 `HistoryTimetable` 模型、`JwxtClient.fetchHistoryTerms` / `fetchHistoryTimetable`；`AcademicStore` 持久缓存 `history_terms_json` / `history_timetables_json`，登录期间保留，退出登录/重新登录清空，不参与任何刷新状态机；新增 `HistoryTimetableScreen`（生活 → 学业服务 → 历史课表），支持 `GlassOptionOverlay` 学期菜单、只读课表、左右滑周 `HorizontalPager`、课表式周次浮窗、当前周高亮与只读课程详情。
- **查空教室**: `JwxtClient` 接入公共查询下拉与 `kbbp/dykb.fjsickkxzcjc_data.jsp`；新增 `EmptyClassroomParser`（按红色单元格解析占用）与 `EmptyClassroomRoomNameParser`（适配标准房号、`—/ - 子号`、全角括号子号、括号备注、无数字场地名，按楼层+主房号+子号排序）；新增 `EmptyClassroomScreen`：`GlassOptionOverlay` 选择校区/楼房（楼房含「请选择楼房」）、点击教室直接查询（无查询按钮、不默认选教室、失败 Toast、结果固定占位避免滚动跳顶）、当天星期蓝字高亮仅当前周生效、左右滑周、悬浮周次弹窗（描边+阴影）、楼层内从左下至右上排列且自动换行、结果区水平 16dp 留白；`WtsIcons` 新增 `Building` / `History` 对齐 iOS 图标；`GlassOptionOverlay` 限制最大高度并支持内部滚动与边界夹紧。
- **版本号**: 1.8.0 (versionCode 19)。

## v1.7.1 (versionCode 18) - 2026-12-30
- **教务刷新稳定性**: `JwxtClient` 连接超时由 25s 调整为 10s；`AcademicStore.refreshAll()` 在课表刷新因连接失败（`ConnectException` / `SocketTimeoutException` / `UnknownHostException` 及 cause 链）时跳过成绩与考试并写入未刷新说明；补齐 `CancellationException` 透传及 `finally` 复位 `isRefreshingAll` / `isRefreshingTimetable` / `isRefreshingGrades` / `isRefreshingExams` / `refreshResultMessage`，修复教务系统不可达时长时间卡在「正在同步教务数据」。
- **静默刷新状态与刷新行**: `AcademicUiState` 新增 `isRefreshingSilently`，`refreshTimetableSilently()` 全程标记并在 `finally` 清除；我的页刷新行按手动/静默刷新切换「正在同步教务数据」/「正在后台更新」，整行 `alpha(0.45f)` 且不可点击；移除手动刷新完成后冗余 Toast。
- **我的页与详细设置文案修复**: 「上次更新」改用 `AcademicTermRow` 与「本学期」保持统一字号（标题 16sp / 值 14sp）；未登录教务时「第一周周一」右侧显示「未登录教务」，已登录但未设置仍显示「未设置」。

## v1.7.0 (versionCode 17) - 2026-12-29
- **Mochi Compose 0.8.0 组件迁移**: 接入 `mochi-compose` / `mochi-ios` / `mochi-icons`，新增 `MochiCompat.kt` 兼容层；`MainActivity` 改用 `mochiEnableEdgeToEdge()`，全局交互组件迁移至 Mochi（按钮、输入框、弹窗、分段控件、Chip、ActivityIndicator、RefreshIndicator、TabBar、Toast、液态玻璃背景 `rememberMochiBackdrop` / `mochiBackdropSource`），统一各页面视觉与动效；AndroidManifest 增加 `adjustResize`。
- **课程外观自定义**: 新增 `CourseCustomization` 与 `CourseCustomizationStore`（`course_customizations_json`，按原教室 `roomAliases` 存储并兼容旧版 `roomName`）；新增 `TimetableAppearanceScreen`（课程外观设置页与 `CourseCustomizationSheet` 分页半屏弹窗：备注 / 颜色，圆盘 HSV 调色器 / 7×7 格子调色器，高度自适应且内容超出才可滚动）；课表与桌面小组件同步应用自定义颜色、课名与教室备注，浅色配色自动使用深色文字。
- **我的页注册表与搜索扩展**: 新增 `DetailedSettingsRegistry`、`MineRegistry`（页面 / 账号 / 等级卡 / 小组件 / 帮助 / 联系 / 关于注册表），`MineSearch.entries` 改由注册表统一生成并覆盖整个「我的」页；`MineScreen`、`StudentLevelCard`、`WidgetSettingsScreen` 的标题、图标、路由与搜索锚点复用注册表。
- **刷新反馈与日志确认**: 教务数据、成绩、考试、课表、消费趋势、宿舍电费等刷新操作补充 Toast 提示；日志清空前改为二次确认弹窗；生活页支持 Mochi 下拉刷新与过度滚动效果。
- **旧版问题修复**: 修复「我的 → 课表与教务 → 本学期」内容被截断的问题（单行自适应且右对齐）；修复未登录时宿舍电费卡片说明文案被截断的问题（允许两行换行）。

## v1.6.3 (versionCode 16) - 2026-12-26
- **节日提醒（8 个节日）**: 新增 `ui/screens/GreetingPrompt.kt`（`Festival` 枚举 + `FestivalCalendar` 2024–2060 日期表 + `GreetingPromptStore` 统一状态机 + `GreetingCardDialog` 通用弹窗）。日期表与 iOS 同源：春节/元宵/端午/中秋取自系统中国历且闰月不计入，清明/冬至按太阳视黄经 15°/270° 的交节时刻落在北京时间哪一天，已用高精度星历逐年复核。节日无需登录、按「节日 + 自然年」弹出即记已读；生日祝福逻辑原样保留（学号 + 自然年、关闭时记已读、2/29 补 2/28）；同一天同时命中时生日优先，关闭后再判定一次。节日卡按 9:16 全幅 312×555，文案一句一行并保留「— 上了个学 App」落款；8 张底图压缩为 JPEG（935×1665，合计约 3 MB）。
- **抠图模型随包内置**: MobileSAM ONNX 模型（`mobile_sam_image_encoder.onnx` / `sam_mask_decoder_single.onnx`，约 43 MB）内置于 `app/src/main/assets/mobilesam/`，`MobileSAMOnnxEngine` 改为从 assets 读入字节创建 `OrtSession`；移除 OSS + GitHub 下载流程与下载阶段视图，设置页「清除本地抠图模型」入口一并移除；`MobileSAMModel.removeLegacyDownloadedModel()` 在 App 启动时清理旧版从云端拉取的 `filesDir/mobilesam`、staging 目录与缓存 zip。
- **抠图模型 int8 量化**: 使用 `onnxruntime.quantization.quantize_dynamic` 对两个 ONNX 做 MatMul/Gemm 权重的动态 int8 量化（per-channel, QUInt8），模型合计 42.6 MB -> 18.3 MB，APK 140 MB -> 117 MB；与 fp32 对比编码器 embeddings 余弦相似度 0.9992、掩码 IoU 0.995~0.9995。仅量化 Conv 误差过大（IoU 0.57~0.85），已排除。
- **图标与 iOS 对齐**: 新增 `ui/theme/WtsIcons.kt`（`Bolt` / `Grid2x2` / `PersonCard` / `Sync` / `Parcel` / `Split2x1`，矢量路径对齐 SF Symbols 语义），详细设置页、搜索索引与小组件设置不再共用 `AutoAwesome` / `Refresh` / `Shower`：宿舍电费 -> `Bolt`、学生等级卡 -> `PersonCard`、小组件 -> `Grid2x2`、拼多多取件 -> `Parcel`、检查更新 -> `Sync`、教务课程表 -> `CalendarMonth`、趣智校园余额 -> `WaterDrop`、洗刷刷·多功能 -> `Split2x1`，配色统一为蓝色强调色。

- **安装包瘦身**: `app/build.gradle.kts` 仅保留 `arm64-v8a`（去掉 armeabi-v7a / x86 / x86_64），并开启 `packaging.dex.useLegacyPackaging` + `packaging.jniLibs.useLegacyPackaging` 压缩 APK 内 dex 与 so（安装时由系统解压）；9 张节日/生日底图与 2 张学生头像转为 WebP（4.7 MB → 0.73 MB）。APK 77 MB → 约 30 MB。
- **抠图页修复与细节**: 「跳过」按钮改为直接用颜色透明度表达禁用/加载态（修复完成抠图后按钮底色消失）；主按钮增加 `contentPadding` 并限制单行，修复三按钮并排时「重新智能抠图」换行。
- **详细设置与小组件显示模式**: 删除详细设置页底部残留的「桌面小组件 · 课表小组件显示」展开菜单（点击闪退）；新增共用液态玻璃气泡选项组件 `GlassOptionOverlay`（`ui/theme/Theme.kt`），小组件页底部「小号课表显示模式」与详细设置页「外观主题」均改用该气泡菜单，点击空白处收起。气泡作为页面根层级覆盖层绘制（与 `layerBackdrop` 内容同级，避免嵌在自身采样的层内引发自引用闪退），按触发行根坐标定位，靠近底部时自动向上展开。
- **版本提号**: `versionCode 16` / `versionName 1.6.3`。
- **抠图页支持跳过**: 裁选后在「智能抠图」右侧新增「跳过」按钮，Material3 `AlertDialog` 二次确认，确认后直接应用裁选原图（PNG / 透明 GIF）；模型加载或处理中底部按钮 `alpha 0.45` 变暗。移除节日弹窗临时测试入口。

## v1.6.2 (versionCode 15) - 2026-12-23
- **3D Student Level Card & Custom Avatar Cutout**:
  - Added JWXT `STU_BaseInfoAction.do?hidOption=InitData&menucode_current=` GBK/XML parser for `<bdtime>`, `<xb>`, and `<csrq>`.
  - Added 3D metallic `StudentLevelCard` (Lv1 Silver / Lv2 Light Gold / Lv3 Deep Gold) in `MineScreen` with gyroscope 3D tilt, metallic sheen, semester progress bar, and standalone 3D gender-matched avatars.
  - Added `StudentLevelCardSettingsScreen` (`AppRoute.STUDENT_LEVEL_CARD_SETTINGS`) with visibility toggle, live 3D preview, custom static/GIF avatar hot-swap (`ImageDecoder` `AnimatedImageDrawable`), confirmation dialogs for reset/model-clear, full-screen freeform cropper with 48dp nearest-corner hit zones + `systemGestureExclusion()`, alpha-channel detection, and on-device **MobileSAM ONNX Runtime** (`com.microsoft.onnxruntime:onnxruntime-android:1.20.0`, OSS + GitHub fallback download, smart one-tap cutout + expandable fine-tune point prompts + pure-Kotlin transparent GIF89a encoder).
- **Birthday Greeting Surprise Dialog**: Added `BirthdayGreetingDialog` with `birthday_card_bg.jpg`, per-`(studentNo, year)` read tracking, and auto-trigger on the student's birthday.
- **Mine Settings Search & Life Pull-to-Refresh**: Added `MineSearch.kt` (expanding capsule search bar, history, fuzzy + blue highlight, 1.5s scroll highlight) and pull-to-refresh on `LifeScreen`.
- **About, History & Privacy**: Added「功能介绍」(filtered `<= currentVersion`),「为 App 点颗星」, and formal 4-section「隐私说明」.
- **Autofill & Upstream `yehu-imei/linyu` (`v3.2.2`) Port**: Added `ContentType.PhoneNumber` / `ContentType.SmsOtpCode` autofill hints on Quzhi SMS login and ported cloud water-meter stability fixes.
- **UI & Animation Fixes**: Fixed `JwxtLoginOrbitalContent` Canvas draw-phase invalidation (sampling `elapsedMs` inside `DrawScope` with 120ms fade-in delay and clamped `dt <= 32ms`) so the opening ring bloom renders smoothly without frame skipping; fixed `WidgetGuideBottomSheet` left/right preview card bottom clipping.

## v1.6.1 (versionCode 14) - 2026-12-21
- **6 Fixed-Size Glance Widgets**: Locked all 6 Home Screen widgets with `resizeMode="none"` in `res/xml/*_widget_info.xml` & `AndroidManifest.xml`; resized `CourseGlanceWidget` (`今日课表(小)`) to 2×2, added `CourseMediumGlanceWidget` (`今日课表(中)`, 4×2 equal-height full-day cards with 23:00 tomorrow switch and `第 x/y 周` footer), and split `ShowerMediumGlanceWidget` (`洗刷刷 · 多功能`, 4×2) from `ShowerGlanceWidget` (`洗刷刷 · 设备`, 2×2).
- **Widget Customization & Style Store**: Added `WidgetStyleStore.kt` storing per-widget compressed JPEG backgrounds (`filesDir/widget_bg/`) and text color overrides (`wts_widget_styles`), wired across `CourseGlanceWidget.kt`, `ElectricityGlanceWidget.kt`, `ShowerGlanceWidget.kt`, and `PddParcelGlanceWidget.kt`.
- **Widget Settings, ROM Guide & In-Sheet Cropper**: Added `WidgetSettingsScreen.kt` (`AppRoute.WIDGET_SETTINGS`, entry under「我的 → 详细设置 → 外观与个性化 → 小组件」) with ROM-specific add guides (OriginOS「应用挂件」/ ColorOS「插件」/ HyperOS「小组件中心」), live `AppWidgetManager` added status, and an in-sheet `ModalBottomSheet` editor with animated height expansion into a focal-point pinch/drag cropper (`1:1` / `2.12:1`) and text color palette.
- **First-Time Widget Guide Sheet**: Added `WidgetGuideBottomSheet` (3 privacy-safe placeholder cards, `去添加` deep navigation, `不再提示` persistent flag, 168-hour snooze cooldown, and active-dialog/shower conflict guard in `MainApp.kt`).
- **UI Fixes**: Aligned `QuzhiLoginScreen`「获取验证码」button (`Button` with disabled gray fill + `8.dp` top offset & `Alignment.Bottom` matching `OutlinedTextField`), fixed step-number vertical centering (`includeFontPadding = false`), and tuned 2×2/4×2 course widget typography to prevent header/course clipping.

## v1.6.0 (versionCode 13) - 2026-12-20
- **96-Particle Login Orbital Animation**: Ported deterministic 96-particle physics & repulsion engine (based on `ngocdevv/icloud-sign-in-animation`, MIT) driven by `withFrameNanos` + Compose `Canvas` in `LoginAndLogScreens.kt`, with 3.2s minimum duration, keyboard pre-dismiss (`140ms`), inward success shrink, and dedicated themes (`CampusOrbitalTheme.ACADEMIC`, `QUZHI`, `ECARD`) across JWXT, Quzhi, and Ecard login query screens.
- **JWXT Remember Password**: Added `jwxt_remember_password` + `jwxt_remembered_user` / `jwxt_remembered_pass` in `AcademicStore.kt` (surviving `logout()`) and checkbox UI in `JwxtLoginScreen`.
- **Personalized Greeting Title**: Added `StudentGreeting.kt` (compound surnames, ethnic names, 5 exact time bands) rendered directly in `MineScreen` top title (`19.sp`).
- **Pinduoduo Parcel 2×2 Glance Widget**: Added `PddParcelGlanceWidget` + `PddParcelGlanceWidgetReceiver` with dual left/right `actionStartActivity(Intent.ACTION_VIEW)` direct scheme jumps to Pinduoduo ID code & parcel list, plus `<queries>` entry for `pinduoduo`.
- **CourseGlanceWidget Alignment**: Removed period time range after `1-2 节`, pinned bottom `还有 X 堂课` footer via middle `Column.defaultWeight()`, and applied `fitTextSizeDp` single-line auto-sizing for long course titles.
- **About & Privacy Consolidation**: Renamed「版本」→「关于上了个学」, added `AppRoute.PRIVACY_NOTICE` (`PrivacyNoticeScreen`) with push/pop slide transition, and removed inline Keystore disclaimers from login screens.
- **Codebase Hygiene**: Standardized comments across 16 Kotlin files.

## v1.5.0 (versionCode 12) - 2026-12-14
- **Quzhi API Compatibility**: Updated `ShowerSessionState.authFields` and `ShowerApiClient` login/deduct parameters to `phoneSystem=ios` & `version=6.5.34` (retaining `WeChat` for H5 manual deduct), resolving server rejection (`系统版本错误,请更新到最新版本`).
- **Electricity Public Gateway**: Switched `PublicElectricityClient.PORT_LIST_URL` from OSS `port.json` to gateway `https://cxwg.ttan.xin/port` with 15s in-memory cache (`LIST_CACHE_TTL_MS = 15_000L`, bypassed on node fallback).
- **Widget Deep Links & Life Scroll Anchor**:
  - Unified `MainActivity` `widget_action` routing (`open_timetable`, `open_life`, `open_life_electricity`, `open_shower_devices`, `open_shower_bills`, `quick_start_shower`) across `CourseGlanceWidget`, `ElectricityGlanceWidget`, and `ShowerGlanceWidget`.
  - Added one-shot `consumedElectricityScrollTrigger` tracking in `MainApp` + `onGloballyPositioned` smooth `animateScrollTo` in `LifeScreen`.
- **Glance Widget Responsive Sizing**:
  - Enabled `SizeMode.Exact` across all Glance widgets (`ElectricityGlanceWidget`, `ShowerGlanceWidget`, `CourseGlanceWidget`) with `LocalSize.current` adaptive typography, padding, and row counts.
  - Added `WidgetSizing.kt` (`fixedSp` inverse binary search for Android 14+ non-linear `FontScaleConverter`, plus `fitTextSizeDp`).
  - Replaced emoji bolt in `ElectricityGlanceWidget` with vector drawable `ic_widget_bolt.xml`.

## v1.4.1 (versionCode 11) - 2026-12-13
- **Widgets**: Added 2×2 `ElectricityGlanceWidget` (6-hour refresh schedule at 00/06/12/18 with race deduplication) and `ShowerGlanceWidget` (small valve-start card + medium 3-tab device/balance/bills switcher).
- **7-Day Electricity Trend & Inline Spending Trend**: Persisted per-room electricity readings keyed by dorm room with collapsible 7-day chart; moved Quzhi spending trend into a collapsible section in `LifeScreen` and filtered outliers from per-session averages.
- **Logs, Notifications & Remember Password**: Added log category filters (All / Warn / Error) and aligned log verbosity; added「用水状态通知」toggle with `POST_NOTIFICATIONS` permission handling; added Quzhi password-login remember-password option; added unified root `WtsToast` overlay.

## v1.4.0 (versionCode 10) - 2026-12-12
- **Public Electricity Query**: Added login-free public electricity query mode in `EcardStore` / `EcardScreens` with delta comparison against previous reading.
- **Unified Silent Refresh**: Consolidated foreground silent refresh settings for timetable, Quzhi balance, and dorm electricity; version page auto-refreshes latest release info on enter.
- **BLE Stability**: Fixed BLE valve-close cleanup, order recovery, and peripheral scan discovery.

## v1.3.2 (versionCode 9) - 2026-12-10
- **Dorm Electricity Silent Refresh & OSS ZIP Updater**: Connected dorm electricity query to foreground silent refresh; switched domestic OSS update mirror to download `app-release.zip` and extract APK locally before installing.

## v1.3.1 (versionCode 8) - 2026-12-09
- **OSS Update Channel**: Added domestic high-speed update channel and cancelable download with cache cleanup; displayed actual dorm room number on electricity card; added Gitee mirror links in `README.md`.

## v1.3.0 (versionCode 7) - 2026-12-08
- **Dormitory Electricity Query**: Added `EcardClient` / `EcardStore` / `EcardScreens` for read-only dorm electricity balance lookup and in-app password reset WebView.
- **Academic & Quzhi Enhancements**: Added grades filter/sort/detail sheet, Quzhi kick-watch detection, and clickable `xiquer://` password reset hint in JWXT login.

## v1.2.0 (versionCode 6) - 2026-12-08
- **Update Check & Build Stability**: Added foreground silent update check (`GitHubUpdater`) and JWXT login hint; disabled R8 minification (`isMinifyEnabled = false`) and trimmed unused icon/camera dependencies into `app/libs/material-icons-subset.jar` for stable release builds.

## v1.1.3 (versionCode 5) - 2026-12-07
- **Initial Android Release**: Launched「上了个学」Android native Compose app with JWXT timetable, grades & exam schedule, Course Glance widget, Quzhi BLE/4G shower control with foreground notification, spending analytics, and local log viewer.
