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
import androidx.compose.material.icons.automirrored.rounded.ShowChart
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
import androidx.compose.material.icons.rounded.WaterDrop
import com.ttandev.wenttoschool.ui.theme.WtsIcons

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
    val entries: List<MineSearchEntry> = MineRegistry.searchEntries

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
