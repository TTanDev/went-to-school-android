package com.ttandev.wenttoschool.core

import com.ttandev.wenttoschool.academic.AcademicStore
import com.ttandev.wenttoschool.ecard.EcardStore
import com.ttandev.wenttoschool.shower.ShowerStore
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * 统一的「打开时静默刷新」通道。
 *
 * 教务课表、趣智校园余额、宿舍电费共用同一个触发器与同一个 15 分钟节流，
 * 三者的刷新时机完全一致；各自是否执行由「详细设置 → 打开时静默刷新」里的开关决定。
 */
class SilentRefreshCoordinator(
    private val academicStore: AcademicStore,
    private val showerStore: ShowerStore,
    private val ecardStore: EcardStore
) {
    @Volatile
    private var lastRunAtMs: Long = 0L

    suspend fun runIfNeeded(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastRunAtMs < MIN_INTERVAL_MS) return
        lastRunAtMs = now
        coroutineScope {
            launch { academicStore.refreshTimetableSilently() }
            launch { showerStore.refreshBalanceSilently() }
            launch { ecardStore.refreshSilentlyIfNeeded() }
        }
    }

    private companion object {
        const val MIN_INTERVAL_MS = 15L * 60L * 1000L
    }
}
