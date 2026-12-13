package com.ttandev.wenttoschool.shower

import android.content.Context
import com.ttandev.wenttoschool.core.AppLog
import com.ttandev.wenttoschool.core.SecurePrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class ShowerSessionState(
    val loginCode: String = "",
    val userId: String = "",
    val accountId: String = "",
    val projectId: String = "",
    val telephone: String = "",
    val displayName: String = "",
    val kickedReason: String? = null
) {
    val isLoggedIn: Boolean get() = loginCode.isNotEmpty()

    val authFields: Map<String, String>
        get() = mapOf(
            "loginCode" to loginCode,
            "userId" to userId,
            "accountId" to accountId,
            "projectId" to projectId,
            "telephone" to telephone,
            "telPhone" to telephone,
            "phoneSystem" to "android",
            "version" to "6.5.28"
        )
}

class ShowerSession(context: Context) {
    private val secure = SecurePrefs(context, "wts_shower_session")
    private val _state = MutableStateFlow(restore())
    val state: StateFlow<ShowerSessionState> = _state.asStateFlow()

    @Volatile
    var generation: String = UUID.randomUUID().toString()
        private set

    val current: ShowerSessionState get() = _state.value

    private fun restore(): ShowerSessionState = ShowerSessionState(
        loginCode = secure.getSecret("loginCode").orEmpty(),
        userId = secure.getSecret("userId").orEmpty(),
        accountId = secure.getSecret("accountId").orEmpty(),
        projectId = secure.getSecret("projectId").orEmpty(),
        telephone = secure.getSecret("telephone").orEmpty(),
        displayName = secure.getSecret("displayName").orEmpty()
    )

    fun save(
        loginCode: String,
        userId: String,
        accountId: String,
        projectId: String,
        telephone: String,
        displayName: String? = null
    ) {
        generation = UUID.randomUUID().toString()
        val nextName = displayName ?: _state.value.displayName
        secure.putSecret("loginCode", loginCode)
        secure.putSecret("userId", userId)
        secure.putSecret("accountId", accountId)
        secure.putSecret("projectId", projectId)
        secure.putSecret("telephone", telephone)
        secure.putSecret("displayName", nextName)
        _state.value = ShowerSessionState(
            loginCode = loginCode,
            userId = userId,
            accountId = accountId,
            projectId = projectId,
            telephone = telephone,
            displayName = nextName,
            kickedReason = null
        )
        AppLog.i("趣智校园登录态已保存", "projectId=$projectId")
    }

    fun logout(kickedReason: String? = null) {
        generation = UUID.randomUUID().toString()
        listOf("loginCode", "userId", "accountId", "projectId", "telephone", "displayName").forEach {
            secure.putSecret(it, null)
        }
        _state.value = ShowerSessionState(kickedReason = kickedReason)
        AppLog.i("趣智校园已退出登录")
    }

    fun clearKickedReason() {
        _state.value = _state.value.copy(kickedReason = null)
    }

    fun isRememberPassword(): Boolean = secure.getSecret("remember_password") != "false"
    fun savedPhone(): String = secure.getSecret("saved_phone").orEmpty()
    fun savedPassword(): String = if (isRememberPassword()) secure.getSecret("saved_password").orEmpty() else ""

    fun savePasswordCredentials(phone: String, password: String, remember: Boolean) {
        secure.putSecret("remember_password", if (remember) "true" else "false")
        secure.putSecret("saved_phone", phone)
        if (remember) {
            secure.putSecret("saved_password", password)
        } else {
            secure.putSecret("saved_password", null)
        }
    }
}
