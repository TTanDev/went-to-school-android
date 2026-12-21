package com.ttandev.wenttoschool.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.updateAll
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 全部 6 个桌面小组件定义（与 AndroidManifest 中 6 个固定尺寸 Receiver 一一对应）。
 */
enum class WtsWidgetKind(
    val key: String,
    val displayName: String,
    val sizeLabel: String,
    val subtitle: String,
    val receiverClass: Class<out GlanceAppWidgetReceiver>
) {
    COURSE_SMALL(
        key = "course_small",
        displayName = "今日课表(小)",
        sizeLabel = "2×2",
        subtitle = "查看当前与下一节课程",
        receiverClass = CourseGlanceWidgetReceiver::class.java
    ),
    COURSE_MEDIUM(
        key = "course_medium",
        displayName = "今日课表(中)",
        sizeLabel = "4×2",
        subtitle = "横向展示当天全部课程与周次",
        receiverClass = CourseMediumGlanceWidgetReceiver::class.java
    ),
    ELECTRICITY(
        key = "electricity",
        displayName = "宿舍电费",
        sizeLabel = "2×2",
        subtitle = "查看宿舍剩余电量（免登录模式）",
        receiverClass = ElectricityGlanceWidgetReceiver::class.java
    ),
    SHOWER_SMALL(
        key = "shower_small",
        displayName = "洗刷刷 · 设备",
        sizeLabel = "2×2",
        subtitle = "查看热水器状态并一键开/关阀",
        receiverClass = ShowerGlanceWidgetReceiver::class.java
    ),
    SHOWER_MEDIUM(
        key = "shower_medium",
        displayName = "洗刷刷 · 多功能",
        sizeLabel = "4×2",
        subtitle = "设备控制、余额与近期账单切换",
        receiverClass = ShowerMediumGlanceWidgetReceiver::class.java
    ),
    PDD_PARCEL(
        key = "pdd_parcel",
        displayName = "拼多多取件",
        sizeLabel = "2×2",
        subtitle = "左侧身份码、右侧快递列表",
        receiverClass = PddParcelGlanceWidgetReceiver::class.java
    );

    val isWide: Boolean
        get() = this == COURSE_MEDIUM || this == SHOWER_MEDIUM
}

data class WidgetCustomStyle(
    val hasCustomBackground: Boolean = false,
    val textColorHex: String? = null
) {
    val isCustomized: Boolean
        get() = hasCustomBackground || !textColorHex.isNullOrBlank()
}

data class AndroidRomWidgetGuide(
    val romName: String,
    val highlight: String,
    val steps: List<String>
)

object WidgetStyleStore {
    private const val PREFS_NAME = "wts_widget_styles"
    private const val KEY_GUIDE_SEEN = "guide_seen_v1"
    private const val KEY_GUIDE_ELIGIBLE_SESSION = "guide_eligible_session_v1"
    private const val KEY_GUIDE_LAST_DISMISSED = "guide_last_dismissed_v1"
    /** 关闭弹窗（非「不再提示」）后的冷却时长：7 天（168 小时） */
    const val SNOOZE_INTERVAL_MS = 7L * 24 * 60 * 60 * 1000

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun bgDir(context: Context): File =
        File(context.filesDir, "widget_bg").apply { if (!exists()) mkdirs() }

    private fun bgFile(context: Context, kind: WtsWidgetKind): File =
        File(bgDir(context), "bg_${kind.key}.jpg")

    fun style(context: Context, kind: WtsWidgetKind): WidgetCustomStyle {
        val p = prefs(context)
        val fileExists = bgFile(context, kind).exists()
        val hasBg = p.getBoolean("bg_${kind.key}", false) && fileExists
        val hex = p.getString("color_${kind.key}", null)?.takeIf { it.isNotBlank() }
        return WidgetCustomStyle(hasCustomBackground = hasBg, textColorHex = hex)
    }

    fun textColor(context: Context, kind: WtsWidgetKind): Color? =
        parseColor(style(context, kind).textColorHex)

    fun loadBackgroundBitmap(context: Context, kind: WtsWidgetKind): Bitmap? {
        if (!style(context, kind).hasCustomBackground) return null
        val file = bgFile(context, kind)
        if (!file.exists()) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    /**
     * 解码相册原图用于应用内交互裁切（自动处理 EXIF 旋转，限制最长边避免 OOM）。
     */
    fun decodeUriForCrop(context: Context, uri: Uri): Bitmap? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val maxSide = max(info.size.width, info.size.height)
                if (maxSide > 1440) {
                    val scale = 1440f / maxSide.toFloat()
                    decoder.setTargetSize(
                        max(1, (info.size.width * scale).roundToInt()),
                        max(1, (info.size.height * scale).roundToInt())
                    )
                }
            }
        } else {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= 1440 && bounds.outHeight / (sample * 2) >= 1440) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }
    }.getOrNull()

    /**
     * 保存已按小组件比例裁切好的位图，压缩写入后立即刷新对应桌面小组件。
     */
    suspend fun saveBackgroundBitmap(context: Context, kind: WtsWidgetKind, bitmap: Bitmap): Boolean {
        val saved = runCatching {
            val maxSide = if (kind.isWide) 640 else 480
            val scale = minOf(1f, maxSide.toFloat() / max(bitmap.width, bitmap.height).toFloat())
            val outBitmap = if (scale < 0.99f) {
                Bitmap.createScaledBitmap(
                    bitmap,
                    max(1, (bitmap.width * scale).roundToInt()),
                    max(1, (bitmap.height * scale).roundToInt()),
                    true
                )
            } else {
                bitmap
            }
            val outFile = bgFile(context, kind)
            FileOutputStream(outFile).use { fos ->
                outBitmap.compress(Bitmap.CompressFormat.JPEG, 82, fos)
            }
            if (outBitmap !== bitmap) outBitmap.recycle()
            prefs(context).edit().putBoolean("bg_${kind.key}", true).apply()
            true
        }.getOrDefault(false)

        if (saved) {
            refreshWidget(context, kind)
        }
        return saved
    }

    /**
     * 从相册 Uri 读取并等比压缩保存为小体积 JPEG，避免 RemoteViews 超过 Binder 1MB 限制。
     */
    suspend fun saveBackgroundUri(context: Context, kind: WtsWidgetKind, uri: Uri): Boolean {
        val saved = runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false

            val maxSide = if (kind.isWide) 560 else 420
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= maxSide && bounds.outHeight / (sample * 2) >= maxSide) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return false

            val scale = minOf(1f, maxSide.toFloat() / max(decoded.width, decoded.height).toFloat())
            val finalBitmap = if (scale < 0.99f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    max(1, (decoded.width * scale).roundToInt()),
                    max(1, (decoded.height * scale).roundToInt()),
                    true
                ).also { if (it !== decoded) decoded.recycle() }
            } else {
                decoded
            }

            val outFile = bgFile(context, kind)
            FileOutputStream(outFile).use { fos ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 80, fos)
            }
            finalBitmap.recycle()

            prefs(context).edit().putBoolean("bg_${kind.key}", true).apply()
            true
        }.getOrDefault(false)

        if (saved) {
            refreshWidget(context, kind)
        }
        return saved
    }

    suspend fun clearBackground(context: Context, kind: WtsWidgetKind) {
        runCatching { bgFile(context, kind).delete() }
        prefs(context).edit().putBoolean("bg_${kind.key}", false).apply()
        refreshWidget(context, kind)
    }

    suspend fun setTextColorHex(context: Context, kind: WtsWidgetKind, hex: String?) {
        val editor = prefs(context).edit()
        if (hex.isNullOrBlank()) {
            editor.remove("color_${kind.key}")
        } else {
            editor.putString("color_${kind.key}", hex)
        }
        editor.apply()
        refreshWidget(context, kind)
    }

    suspend fun reset(context: Context, kind: WtsWidgetKind) {
        runCatching { bgFile(context, kind).delete() }
        prefs(context).edit()
            .remove("bg_${kind.key}")
            .remove("color_${kind.key}")
            .apply()
        refreshWidget(context, kind)
    }

    suspend fun refreshWidget(context: Context, kind: WtsWidgetKind) {
        runCatching {
            when (kind) {
                WtsWidgetKind.COURSE_SMALL -> CourseGlanceWidget().updateAll(context)
                WtsWidgetKind.COURSE_MEDIUM -> CourseMediumGlanceWidget().updateAll(context)
                WtsWidgetKind.ELECTRICITY -> ElectricityGlanceWidget().updateAll(context)
                WtsWidgetKind.SHOWER_SMALL -> ShowerGlanceWidget().updateAll(context)
                WtsWidgetKind.SHOWER_MEDIUM -> ShowerMediumGlanceWidget().updateAll(context)
                WtsWidgetKind.PDD_PARCEL -> PddParcelGlanceWidget().updateAll(context)
            }
        }
    }

    fun addedWidgetKinds(context: Context): Set<WtsWidgetKind> {
        val mgr = AppWidgetManager.getInstance(context)
        return WtsWidgetKind.entries.filterTo(mutableSetOf()) { kind ->
            runCatching {
                mgr.getAppWidgetIds(ComponentName(context, kind.receiverClass)).isNotEmpty()
            }.getOrDefault(false)
        }
    }

    fun hasAnyWidgetAdded(context: Context): Boolean = addedWidgetKinds(context).isNotEmpty()

    fun canRequestPin(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return runCatching {
            AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported
        }.getOrDefault(false)
    }

    fun requestPin(context: Context, kind: WtsWidgetKind): Boolean {
        if (!canRequestPin(context)) return false
        return runCatching {
            val mgr = AppWidgetManager.getInstance(context)
            mgr.requestPinAppWidget(ComponentName(context, kind.receiverClass), null, null)
        }.getOrDefault(false)
    }

    fun parseColor(hex: String?): Color? {
        val raw = hex?.trim()?.removePrefix("#") ?: return null
        if (raw.length != 6) return null
        val rgb = raw.toLongOrNull(16) ?: return null
        return Color(0xFF000000L or rgb)
    }

    // MARK: - 首次小组件引导状态

    fun isGuideSeen(context: Context): Boolean =
        prefs(context).getBoolean(KEY_GUIDE_SEEN, false)

    fun markGuideSeen(context: Context) {
        prefs(context).edit().putBoolean(KEY_GUIDE_SEEN, true).apply()
    }

    fun markGuideSnoozed(context: Context, nowMs: Long = System.currentTimeMillis()) {
        if (isGuideSeen(context)) return
        prefs(context).edit().putLong(KEY_GUIDE_LAST_DISMISSED, nowMs).apply()
    }

    fun markGuideEligibleIfNeeded(context: Context, sessionToken: String) {
        if (isGuideSeen(context)) return
        val p = prefs(context)
        if (p.getString(KEY_GUIDE_ELIGIBLE_SESSION, null).isNullOrEmpty()) {
            p.edit().putString(KEY_GUIDE_ELIGIBLE_SESSION, sessionToken).apply()
        }
    }

    fun shouldCheckGuideOnSession(
        context: Context,
        sessionToken: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (isGuideSeen(context)) return false
        val p = prefs(context)
        val eligible = p.getString(KEY_GUIDE_ELIGIBLE_SESSION, null)
        if (eligible.isNullOrEmpty() || eligible == sessionToken) return false
        val lastDismissed = p.getLong(KEY_GUIDE_LAST_DISMISSED, 0L)
        if (lastDismissed > 0L && nowMs - lastDismissed < SNOOZE_INTERVAL_MS) return false
        return true
    }

    // MARK: - 国产 ROM 原生小组件入口适配提示

    fun detectRomGuide(): AndroidRomWidgetGuide {
        val brand = "${Build.MANUFACTURER} ${Build.BRAND}".lowercase()
        return when {
            brand.contains("vivo") || brand.contains("iqoo") -> AndroidRomWidgetGuide(
                romName = "OriginOS（vivo / iQOO）",
                highlight = "原生小组件被收纳在桌面组件页最底部的「应用挂件」内。",
                steps = listOf(
                    "长按桌面空白处，点击「原子组件」或「组件」",
                    "一路滑到页面最底部，点开「应用挂件」",
                    "在列表中找到「上了个学」，选好对应尺寸拖到桌面即可"
                )
            )
            brand.contains("oppo") || brand.contains("oneplus") || brand.contains("realme") -> AndroidRomWidgetGuide(
                romName = "ColorOS（OPPO / 一加 / 真我）",
                highlight = "原生小组件在桌面小组件页最底部的「插件」入口内。",
                steps = listOf(
                    "双指捏合或长按桌面空白处，点击「卡片 / 插件」",
                    "滑动到最底部，点击「插件」按钮进入原生组件列表",
                    "找到「上了个学」，选择对应尺寸添加到桌面"
                )
            )
            brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco") -> AndroidRomWidgetGuide(
                romName = "HyperOS / MIUI（小米 / 红米）",
                highlight = "已整合到「小组件中心」，没有独立的原生组件二级页，原生组件一般排在列表较靠后的位置。",
                steps = listOf(
                    "双指捏合或长按桌面空白处，点击「添加小部件」进入小组件中心",
                    "向下滑动到较靠后的位置，或在顶部搜索框输入「上了个学」",
                    "选择对应尺寸添加到桌面即可"
                )
            )
            else -> AndroidRomWidgetGuide(
                romName = "标准安卓桌面",
                highlight = "长按桌面空白处进入小组件列表，找到「上了个学」即可添加。",
                steps = listOf(
                    "在桌面空白处长按，点击「小组件 / 挂件」",
                    "在应用列表中找到「上了个学」",
                    "按住需要的小组件并拖放到桌面"
                )
            )
        }
    }
}
