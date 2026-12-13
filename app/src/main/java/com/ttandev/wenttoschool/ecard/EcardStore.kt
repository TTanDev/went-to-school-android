package com.ttandev.wenttoschool.ecard

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.ttandev.wenttoschool.core.AppLog
import com.ttandev.wenttoschool.core.SecurePrefs
import com.ttandev.wenttoschool.widget.ElectricityGlanceWidget
import com.ttandev.wenttoschool.widget.ElectricityWidgetScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale
import kotlin.math.abs

enum class EcardQueryMode { LOGIN, PUBLIC }

@Serializable
data class ElectricityHistoryPoint(
    val value: Double,
    val recordedAtMillis: Long
)

data class EcardUiState(
    val isLoggedIn: Boolean = false,
    val username: String = "",
    val roomNo: String = "",
    val reading: ElectricityReading? = null,
    val previousReading: ElectricityReading? = null,
    val historyByRoom: Map<String, List<ElectricityHistoryPoint>> = emptyMap(),
    val queryMode: EcardQueryMode = EcardQueryMode.LOGIN,
    val silentRefreshEnabled: Boolean = true,
    val publicEndpointReady: Boolean = false,
    val quotaCooldownUntilMs: Long = 0L,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
) {
    /** 指定宿舍号的历史查询记录（按时间升序） */
    fun historyForRoom(room: String = roomNo): List<ElectricityHistoryPoint> {
        val key = room.trim()
        if (key.isEmpty()) return emptyList()
        return historyByRoom[key].orEmpty().sortedBy { it.recordedAtMillis }
    }
    /** 与上一次成功查询相比的变化量；首次查询或换过宿舍时不显示 */
    val deltaText: String?
        get() {
            val current = reading ?: return null
            val previous = previousReading ?: return null
            if (previous.roomNo != current.roomNo) return null
            val cur = current.numericValue ?: return null
            val prev = previous.numericValue ?: return null
            val diff = cur - prev
            return when {
                diff > 0.005 -> String.format(Locale.CHINA, "+%.2f度", diff)
                diff < -0.005 -> String.format(Locale.CHINA, "-%.2f度", -diff)
                else -> "±0.00度"
            }
        }
}

/**
 * 缴费一卡通状态与本地持久化（凭据走 Android Keystore AES-GCM，宿舍号与电量缓存存私有 SharedPreferences）。
 *
 * 两种查询方式：
 * - [EcardQueryMode.LOGIN]：直连学校一卡通，需要学号密码，可静默刷新；
 * - [EcardQueryMode.PUBLIC]：免登录公共端点，只能手动刷新。
 */
class EcardStore(context: Context) {
    private val appContext = context.applicationContext
    private val secure = SecurePrefs(appContext, "wts_ecard_secure")
    private val prefs = appContext.getSharedPreferences("wts_ecard_cache", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private var cachedSession: EcardSession? = null
    private var cachedPublicBase: String? = null

    @Volatile
    private var lastSilentRefreshAtMs: Long = 0L

    private companion object {
        const val MIN_SILENT_INTERVAL_MS = 15L * 60L * 1000L
        const val FRESH_WINDOW_MS = 10L * 1000L
        const val EAGER_WINDOW_MS = 10L * 60L * 1000L
    }

    private val _state = MutableStateFlow(loadInitial())
    val state: StateFlow<EcardUiState> = _state.asStateFlow()

    private fun loadInitial(): EcardUiState {
        val user = secure.getSecret("username").orEmpty()
        val pass = secure.getSecret("password").orEmpty()
        val room = prefs.getString("room_no", "").orEmpty()
        val reading = prefs.getString("reading_json", null)?.let {
            runCatching { json.decodeFromString<ElectricityReading>(it) }.getOrNull()
        }
        val previous = prefs.getString("previous_reading_json", null)?.let {
            runCatching { json.decodeFromString<ElectricityReading>(it) }.getOrNull()
        }
        val historyMap = prefs.getString("history_by_room_json", null)?.let {
            runCatching { json.decodeFromString<Map<String, List<ElectricityHistoryPoint>>>(it) }.getOrNull()
        }?.toMutableMap() ?: mutableMapOf()
        // 迁移：旧版已有读数但历史表为空时补录进去
        var migrated = false
        for (r in listOfNotNull(previous, reading)) {
            val key = r.roomNo.trim()
            val v = r.numericValue
            if (key.isNotEmpty() && v != null && v.isFinite() && historyMap[key].isNullOrEmpty()) {
                historyMap[key] = listOf(ElectricityHistoryPoint(v, r.updatedAtMillis))
                migrated = true
            }
        }
        if (migrated) {
            prefs.edit().putString("history_by_room_json", json.encodeToString(historyMap.toMap())).apply()
        }
        val mode = runCatching {
            EcardQueryMode.valueOf(prefs.getString("query_mode", EcardQueryMode.LOGIN.name).orEmpty())
        }.getOrDefault(EcardQueryMode.LOGIN)
        cachedPublicBase = prefs.getString("public_base", null)
        return EcardUiState(
            isLoggedIn = user.isNotEmpty() && pass.isNotEmpty(),
            username = user,
            roomNo = room,
            reading = reading,
            previousReading = previous,
            historyByRoom = historyMap.toMap(),
            queryMode = mode,
            silentRefreshEnabled = prefs.getBoolean("silent_refresh", true),
            publicEndpointReady = cachedPublicBase != null,
            quotaCooldownUntilMs = prefs.getLong("quota_cooldown_until", 0L)
        )
    }

    /** 已保存的一卡通密码，仅用于在登录页回填输入框 */
    fun savedPassword(): String = secure.getSecret("password").orEmpty()

    fun setQueryMode(mode: EcardQueryMode) {
        if (_state.value.queryMode == mode) return
        prefs.edit().putString("query_mode", mode.name).apply()
        _state.update {
            it.copy(queryMode = mode, errorMessage = null, publicEndpointReady = cachedPublicBase != null)
        }
        notifyElectricityWidget()
    }

    fun setSilentRefreshEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("silent_refresh", enabled).apply()
        _state.update { it.copy(silentRefreshEnabled = enabled) }
    }

    suspend fun login(username: String, password: String, room: String?): Result<Unit> {
        val u = username.trim()
        val r = room?.trim().orEmpty()
        _state.update { it.copy(isLoading = true, errorMessage = null) }
        return runCatching {
            val client = EcardClient()
            val session = client.loginAndPrepare(u, password)
            secure.putSecret("username", u)
            secure.putSecret("password", password)
            cachedSession = session
            prefs.edit().putString("query_mode", EcardQueryMode.LOGIN.name).apply()

            val effectiveRoom = r.ifEmpty { _state.value.roomNo }
            if (effectiveRoom.isNotEmpty()) {
                prefs.edit().putString("room_no", effectiveRoom).apply()
            }
            _state.update {
                it.copy(
                    isLoggedIn = true,
                    username = u,
                    roomNo = effectiveRoom,
                    queryMode = EcardQueryMode.LOGIN,
                    isLoading = false,
                    errorMessage = null
                )
            }
            if (effectiveRoom.isNotEmpty()) {
                runCatching { client.queryElectricity(session, effectiveRoom) }
                    .onSuccess { saveReading(it) }
                    .onFailure { err ->
                        _state.update { it.copy(errorMessage = err.message ?: "查询电量失败") }
                    }
            }
        }.onFailure { err ->
            _state.update { it.copy(isLoading = false, errorMessage = err.message ?: "登录失败") }
        }
    }

    suspend fun updateRoomAndQuery(newRoom: String) {
        val trimmed = newRoom.trim()
        if (trimmed.isEmpty()) return
        val changed = trimmed != _state.value.roomNo
        prefs.edit().putString("room_no", trimmed).apply()
        if (changed) {
            // 换宿舍后旧读数与差值都不再对应当前宿舍，先清掉避免卡片顶着旧数据
            prefs.edit().remove("reading_json").remove("previous_reading_json").apply()
        }
        _state.update {
            it.copy(
                roomNo = trimmed,
                reading = if (changed) null else it.reading,
                previousReading = if (changed) null else it.previousReading,
                errorMessage = null
            )
        }
        notifyElectricityWidget()
        refresh()
    }

    /** 「获取接口」：拉端点列表并探测出第一个可用端点（端点地址不展示给用户） */
    suspend fun preparePublicEndpoint(): Boolean {
        _state.update { it.copy(isLoading = true, errorMessage = null) }
        return try {
            val base = PublicElectricityClient.resolveEndpoint()
            cachedPublicBase = base
            prefs.edit().putString("public_base", base).apply()
            _state.update { it.copy(isLoading = false, publicEndpointReady = true, errorMessage = null) }
            true
        } catch (e: PublicQueryException) {
            applyPublicError(e)
            false
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            applyPublicError(PublicQueryException(t.message ?: "获取查询端点失败，请稍后重试", endpointUnusable = true))
            false
        }
    }

    suspend fun refreshSilentlyIfNeeded(force: Boolean = false) {
        val cur = _state.value
        if (!cur.silentRefreshEnabled) return
        if (cur.queryMode == EcardQueryMode.LOGIN && !cur.isLoggedIn) return
        val targetRoom = cur.roomNo.trim()
        if (cur.isLoading || targetRoom.isEmpty()) return
        val now = System.currentTimeMillis()
        if (!force) {
            // 跨主 App ↔ 小组件竞态检查：25 秒租约内或 15 分钟内刚由小组件/主 App 成功拉取过则跳过
            val inFlightRoom = prefs.getString("in_flight_room", null)
            val inFlightUntil = prefs.getLong("in_flight_until", 0L)
            if (inFlightRoom == targetRoom && now < inFlightUntil) return
            val persistedReading = prefs.getString("reading_json", null)?.let {
                runCatching { json.decodeFromString<ElectricityReading>(it) }.getOrNull()
            }
            val latestSuccess = maxOf(
                lastSilentRefreshAtMs,
                if (persistedReading?.roomNo == targetRoom) persistedReading.updatedAtMillis else 0L
            )
            if (latestSuccess > 0L && now - latestSuccess < MIN_SILENT_INTERVAL_MS) {
                // 若小组件刚更新了本地读数，同步刷进内存状态
                if (persistedReading != null && persistedReading.updatedAtMillis > (cur.reading?.updatedAtMillis ?: 0L)) {
                    val historyMap = prefs.getString("history_by_room_json", null)?.let {
                        runCatching { json.decodeFromString<Map<String, List<ElectricityHistoryPoint>>>(it) }.getOrNull()
                    } ?: cur.historyByRoom
                    _state.update { it.copy(reading = persistedReading, historyByRoom = historyMap) }
                }
                return
            }
        }
        lastSilentRefreshAtMs = now
        refresh(silent = true)
    }

    suspend fun refresh(silent: Boolean = false) {
        if (_state.value.queryMode == EcardQueryMode.PUBLIC) {
            queryPublic(silent = silent)
            return
        }
        val cur = _state.value
        if (!cur.isLoggedIn || cur.isLoading) return
        val targetRoom = cur.roomNo.trim()
        if (targetRoom.isEmpty()) {
            if (!silent) _state.update { it.copy(errorMessage = "请先设置宿舍号（如 1-101）") }
            return
        }
        _state.update { it.copy(isLoading = true, errorMessage = if (silent) it.errorMessage else null) }
        try {
            val existing = cachedSession
            if (existing != null) {
                try {
                    val res = EcardClient(existing.cookies).queryElectricity(existing, targetRoom)
                    lastSilentRefreshAtMs = System.currentTimeMillis()
                    saveReading(res)
                    return
                } catch (e: EcardException) {
                    if (e.isRoomNotFound) throw e
                    cachedSession = null
                } catch (_: Throwable) {
                    cachedSession = null
                }
            }

            val u = secure.getSecret("username").orEmpty()
            val p = secure.getSecret("password").orEmpty()
            if (u.isEmpty() || p.isEmpty()) {
                throw EcardException("一卡通会话已失效，请重新登录", isSessionExpired = true)
            }
            val client = EcardClient()
            val session = client.loginAndPrepare(u, p)
            cachedSession = session
            val res = client.queryElectricity(session, targetRoom)
            lastSilentRefreshAtMs = System.currentTimeMillis()
            saveReading(res)
        } catch (t: Throwable) {
            _state.update {
                it.copy(
                    isLoading = false,
                    errorMessage = if (silent && it.reading != null) it.errorMessage else (t.message ?: "查询电量失败")
                )
            }
        }
    }

    private suspend fun queryPublic(silent: Boolean = false): Boolean {
        val cur = _state.value
        val room = cur.roomNo.trim()
        if (room.isEmpty()) {
            if (!silent) _state.update { it.copy(errorMessage = "请先设置宿舍号（如 1-101）") }
            return false
        }
        val now = System.currentTimeMillis()
        if (now < cur.quotaCooldownUntilMs) {
            if (!silent) {
                val minutes = ((cur.quotaCooldownUntilMs - now) / 60_000L).toInt() + 1
                _state.update { it.copy(errorMessage = "当前查询人数过多，请 $minutes 分钟后再试") }
            }
            return false
        }
        if (cur.isLoading) return false
        val fresh = if (silent) false else nextFresh(now)
        _state.update { it.copy(isLoading = true, errorMessage = if (silent) it.errorMessage else null) }
        prefs.edit()
            .putString("in_flight_room", room)
            .putLong("in_flight_until", System.currentTimeMillis() + 25_000L)
            .apply()
        return try {
            val res = PublicElectricityClient.query(room, fresh, cachedPublicBase)
            cachedPublicBase = res.baseUrl
            prefs.edit().putString("public_base", res.baseUrl).apply()
            lastSilentRefreshAtMs = System.currentTimeMillis()
            saveReading(res.reading)
            if (!silent) markManualSuccess(System.currentTimeMillis())
            _state.update { it.copy(publicEndpointReady = true) }
            true
        } catch (e: PublicQueryException) {
            if (!silent || _state.value.reading == null) {
                applyPublicError(e)
            } else {
                val cooldownUntil = if (e.retryAfterSeconds > 0) {
                    (System.currentTimeMillis() + e.retryAfterSeconds * 1000L).also {
                        prefs.edit().putLong("quota_cooldown_until", it).apply()
                    }
                } else _state.value.quotaCooldownUntilMs
                _state.update { it.copy(isLoading = false, quotaCooldownUntilMs = cooldownUntil) }
            }
            false
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            if (!silent || _state.value.reading == null) {
                applyPublicError(PublicQueryException(t.message ?: "查询失败，请稍后重试", endpointUnusable = true))
            } else {
                _state.update { it.copy(isLoading = false) }
            }
            false
        } finally {
            prefs.edit().remove("in_flight_room").remove("in_flight_until").apply()
        }
    }

    /**
     * 免登录端点有 30 秒缓存：上一次手动查询成功后 10 秒内再次手动刷新，说明用户着急核对余额，
     * 此时带 fresh=true 跳过缓存；超过 10 分钟没有任何查询就回到默认（走缓存）。
     */
    private fun nextFresh(now: Long): Boolean {
        val lastQueryAt = prefs.getLong("last_manual_query_at", 0L)
        var lastSuccessAt = prefs.getLong("last_manual_success_at", 0L)
        if (now - lastQueryAt > EAGER_WINDOW_MS) lastSuccessAt = 0L
        prefs.edit()
            .putLong("last_manual_query_at", now)
            .putLong("last_manual_success_at", lastSuccessAt)
            .apply()
        return lastSuccessAt > 0L && now - lastSuccessAt <= FRESH_WINDOW_MS
    }

    private fun markManualSuccess(now: Long) {
        prefs.edit().putLong("last_manual_success_at", now).apply()
    }

    private fun applyPublicError(e: PublicQueryException) {
        val cooldownUntil = if (e.retryAfterSeconds > 0) {
            (System.currentTimeMillis() + e.retryAfterSeconds * 1000L).also {
                prefs.edit().putLong("quota_cooldown_until", it).apply()
            }
        } else {
            _state.value.quotaCooldownUntilMs
        }
        if (e.endpointUnusable) {
            cachedPublicBase = null
            prefs.edit().remove("public_base").apply()
        }
        _state.update {
            it.copy(
                isLoading = false,
                publicEndpointReady = cachedPublicBase != null,
                quotaCooldownUntilMs = cooldownUntil,
                errorMessage = e.message
            )
        }
    }

    fun logout() {
        // 仅注销登录态与凭据，保留按宿舍号入库的电费历史查询记录
        secure.putSecret("username", null)
        secure.putSecret("password", null)
        prefs.edit()
            .remove("last_manual_query_at")
            .remove("last_manual_success_at")
            .apply()
        cachedSession = null
        _state.update {
            it.copy(
                isLoggedIn = false,
                username = "",
                errorMessage = null
            )
        }
    }

    /**
     * 写入一次成功查询的结果：旧的当前值降为「上一次」，并按宿舍号追加进历史记录。
     */
    private fun saveReading(r: ElectricityReading) {
        val old = _state.value.reading
        val previous = if (old != null && old.roomNo == r.roomNo) old else null
        val updatedHistory = appendHistory(_state.value.historyByRoom, r)
        prefs.edit()
            .putString("reading_json", json.encodeToString(r))
            .putString("previous_reading_json", previous?.let { json.encodeToString(it) })
            .putString("history_by_room_json", json.encodeToString(updatedHistory))
            .apply()
        AppLog.i("宿舍电费查询成功", "${r.roomNo} · ${r.remainingText}")
        _state.update {
            it.copy(
                reading = r,
                previousReading = previous,
                historyByRoom = updatedHistory,
                isLoading = false,
                errorMessage = null
            )
        }
        notifyElectricityWidget()
    }

    private fun notifyElectricityWidget() {
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { ElectricityGlanceWidget().updateAll(appContext) }
            if (_state.value.queryMode == EcardQueryMode.PUBLIC) {
                ElectricityWidgetScheduler.scheduleNext(appContext)
            }
        }
    }

    private fun appendHistory(
        current: Map<String, List<ElectricityHistoryPoint>>,
        r: ElectricityReading
    ): Map<String, List<ElectricityHistoryPoint>> {
        val key = r.roomNo.trim()
        val value = r.numericValue
        if (key.isEmpty() || value == null || !value.isFinite()) return current
        val existing = current[key].orEmpty()
        val point = ElectricityHistoryPoint(value, r.updatedAtMillis)
        val last = existing.lastOrNull()
        if (last != null &&
            abs(last.recordedAtMillis - point.recordedAtMillis) < 1000L &&
            abs(last.value - point.value) < 0.0001
        ) {
            return current
        }
        val cutoff = System.currentTimeMillis() - 30L * 24L * 3600L * 1000L
        val nextList = (existing + point)
            .filter { it.recordedAtMillis >= cutoff }
            .sortedBy { it.recordedAtMillis }
            .takeLast(200)
        return current + (key to nextList)
    }
}
