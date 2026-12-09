package com.ttandev.wenttoschool.ecard

import android.content.Context
import com.ttandev.wenttoschool.core.SecurePrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class EcardUiState(
    val isLoggedIn: Boolean = false,
    val username: String = "",
    val roomNo: String = "",
    val reading: ElectricityReading? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

/**
 * 缴费一卡通状态与本地持久化（凭据走 Android Keystore AES-GCM，宿舍号与电量缓存存私有 SharedPreferences）。
 */
class EcardStore(context: Context) {
    private val appContext = context.applicationContext
    private val secure = SecurePrefs(appContext, "wts_ecard_secure")
    private val prefs = appContext.getSharedPreferences("wts_ecard_cache", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private var cachedSession: EcardSession? = null

    @Volatile
    private var lastSilentRefreshAtMs: Long = 0L

    private companion object {
        const val MIN_SILENT_INTERVAL_MS = 15L * 60L * 1000L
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
        return EcardUiState(
            isLoggedIn = user.isNotEmpty() && pass.isNotEmpty(),
            username = user,
            roomNo = room,
            reading = reading
        )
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

            val effectiveRoom = r.ifEmpty { _state.value.roomNo }
            if (effectiveRoom.isNotEmpty()) {
                prefs.edit().putString("room_no", effectiveRoom).apply()
            }
            _state.update {
                it.copy(
                    isLoggedIn = true,
                    username = u,
                    roomNo = effectiveRoom,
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
        prefs.edit().putString("room_no", trimmed).apply()
        _state.update { it.copy(roomNo = trimmed, errorMessage = null) }
        refresh()
    }

    suspend fun refreshSilentlyIfNeeded(force: Boolean = false) {
        val cur = _state.value
        if (!cur.isLoggedIn || cur.isLoading || cur.roomNo.trim().isEmpty()) return
        val now = System.currentTimeMillis()
        if (!force && now - lastSilentRefreshAtMs < MIN_SILENT_INTERVAL_MS) return
        lastSilentRefreshAtMs = now
        refresh(silent = true)
    }

    suspend fun refresh(silent: Boolean = false) {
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

    fun logout() {
        secure.putSecret("username", null)
        secure.putSecret("password", null)
        prefs.edit().clear().apply()
        cachedSession = null
        _state.value = EcardUiState()
    }

    private fun saveReading(r: ElectricityReading) {
        prefs.edit().putString("reading_json", json.encodeToString(r)).apply()
        _state.update { it.copy(reading = r, isLoading = false, errorMessage = null) }
    }
}
