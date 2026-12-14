# Changelog (Developer)

## v1.5.0 (versionCode 12) - 2026-12-14
- **Quzhi API Compatibility**: Updated `ShowerSessionState.authFields` and `ShowerApiClient` login/deduct parameters to `phoneSystem=ios` & `version=6.5.34` (retaining `WeChat` for H5 manual deduct), resolving server rejection (`系统版本错误,请更新到最新版本`).
- **Electricity Public Gateway**: Switched `PublicElectricityClient.PORT_LIST_URL` from OSS `port.json` to gateway `https://cxwg.ttan.xin/port` with 15s in-memory cache (`LIST_CACHE_TTL_MS = 15_000L`, bypassed on node fallback).
- **Widget Deep Links & Life Scroll Anchor**:
  - Unified `MainActivity` `widget_action` routing (`open_timetable`, `open_life`, `open_life_electricity`, `open_shower_devices`, `open_shower_bills`, `quick_start_shower`) across `CourseGlanceWidget`, `ElectricityGlanceWidget`, and `ShowerGlanceWidget`.
  - Added one-shot `consumedElectricityScrollTrigger` tracking in `MainApp` + `onGloballyPositioned` smooth `animateScrollTo` in `LifeScreen` so tapping the electricity widget scrolls once without re-triggering on tab switches.
- **Glance Widget Responsive Sizing**:
  - Enabled `SizeMode.Exact` across all three Glance widgets (`ElectricityGlanceWidget`, `ShowerGlanceWidget`, `CourseGlanceWidget`) with `LocalSize.current` width/height adaptive typography, padding, and dynamic bill/course row counts.
  - Added `WidgetSizing.kt` (`fixedSp` via `Resources.getSystem().displayMetrics` + `TypedValue.applyDimension` inverse binary search for Android 14+ non-linear `FontScaleConverter`, plus `fitTextSizeDp`).
  - Replaced emoji bolt in `ElectricityGlanceWidget` with vector drawable `ic_widget_bolt.xml`.
