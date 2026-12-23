# Changelog (Developer)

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
