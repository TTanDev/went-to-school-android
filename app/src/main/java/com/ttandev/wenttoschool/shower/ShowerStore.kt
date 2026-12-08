package com.ttandev.wenttoschool.shower

import android.content.Context
import com.ttandev.wenttoschool.core.AppLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class ShowerUiState(
    val isLoggedIn: Boolean = false,
    val telephone: String = "",
    val displayName: String = "",
    val walletBalance: Double? = null,
    val bills: List<BillDTO> = emptyList(),
    val unpaidBills: List<UnpaidBill> = emptyList(),
    val favoriteDevices: List<DeviceInfo> = emptyList(),
    val resolvedBleDevices: Map<String, DeviceInfo> = emptyMap(),
    val activeOrder: ActiveShowerOrder? = null,
    val isRefreshing: Boolean = false,
    val isStarting: Boolean = false,
    val startingText: String = "",
    val isStopping: Boolean = false,
    val bleFallbackDevice: DeviceInfo? = null,
    val deductingDate: String? = null,
    val showSpendingTrend: Boolean = true,
    val toastMessage: String? = null,
    val errorMessage: String? = null,
    val kickedReason: String? = null
)

class ShowerStore(private val context: Context) {
    val session = ShowerSession(context)
    val api = ShowerApiClient(session)
    val ble = ShowerBleController(context)

    private val prefs = context.getSharedPreferences("wts_shower_cache", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(loadInitial())
    val state: StateFlow<ShowerUiState> = _state.asStateFlow()

    private val resolvingMacs = mutableSetOf<String>()

    init {
        ShowerForegroundService.onStopRequested = {
            scope.launch { stopActiveOrder() }
        }
        // 当 BLE 扫描到附近水表时，自动并发向服务端查询真实设备名称（每台仅查一次并缓存）
        scope.launch {
            ble.discovered.collect { list ->
                if (!session.current.isLoggedIn) return@collect
                for (item in list) {
                    val key = item.snCode.uppercase()
                    if (_state.value.resolvedBleDevices.containsKey(key)) continue
                    if (!resolvingMacs.add(key)) continue
                    launch {
                        val info = runCatching { api.lookupDeviceByMac(key) }.getOrNull()
                        if (info != null) {
                            val updated = _state.value.resolvedBleDevices.toMutableMap()
                            updated[key] = info
                            _state.value = _state.value.copy(resolvedBleDevices = updated)
                        } else {
                            resolvingMacs.remove(key)
                        }
                    }
                }
            }
        }
    }

    fun setShowSpendingTrend(enabled: Boolean) {
        prefs.edit().putBoolean("show_spending_trend", enabled).apply()
        _state.value = _state.value.copy(showSpendingTrend = enabled)
    }

    private fun loadInitial(): ShowerUiState {
        val s = session.current
        val favorites = prefs.getString("favorite_devices", null)?.let {
            runCatching { json.decodeFromString<List<DeviceInfo>>(it) }.getOrNull()
        }.orEmpty()
        val wallet = prefs.getString("wallet_balance", null)?.toDoubleOrNull()
        val showTrend = prefs.getBoolean("show_spending_trend", true)
        return ShowerUiState(
            isLoggedIn = s.isLoggedIn,
            telephone = s.telephone,
            displayName = s.displayName,
            walletBalance = wallet,
            favoriteDevices = favorites,
            showSpendingTrend = showTrend
        )
    }

    fun clearToast() { _state.value = _state.value.copy(toastMessage = null) }
    fun clearError() { _state.value = _state.value.copy(errorMessage = null) }
    fun dismissBleFallback() { _state.value = _state.value.copy(bleFallbackDevice = null) }

    suspend fun loginPassword(phone: String, password: String): Result<Unit> = runCatching {
        val data = api.loginPassword(phone.trim(), password)
        persistLogin(data, phone.trim())
    }

    suspend fun sendSmsCode(phone: String): Result<Unit> = runCatching {
        api.sendSmsCode(phone.trim())
    }

    suspend fun loginSms(phone: String, smsCode: String): Result<Unit> = runCatching {
        val data = api.loginSms(phone.trim(), smsCode.trim())
        persistLogin(data, phone.trim())
    }

    private suspend fun persistLogin(data: LoginData, phone: String) {
        session.save(
            loginCode = data.loginCode.orEmpty(),
            userId = data.userId?.toString().orEmpty(),
            accountId = data.userAccount?.accountId?.toString().orEmpty(),
            projectId = data.userAccount?.projectId?.toString().orEmpty(),
            telephone = phone,
            displayName = data.userAccount?.name
        )
        _state.value = _state.value.copy(
            isLoggedIn = true,
            telephone = phone,
            displayName = data.userAccount?.name.orEmpty(),
            errorMessage = null
        )
        // 登录后立即并行拉取钱包、一卡通与账单，零竞态延迟
        refreshAll()
    }

    fun logout() {
        ble.stopScan()
        ble.disconnect()
        ShowerForegroundService.stop(context)
        session.logout()
        resolvingMacs.clear()
        prefs.edit().remove("wallet_balance").remove("campus_balance").apply()
        _state.value = ShowerUiState(
            favoriteDevices = _state.value.favoriteDevices,
            showSpendingTrend = _state.value.showSpendingTrend
        )
    }

    suspend fun refreshAll() {
        if (!session.current.isLoggedIn) return
        val gen = session.generation
        _state.value = _state.value.copy(isRefreshing = true)
        coroutineScope {
            val walletDef = async { api.loadWallet() }
            val billsDef = async { api.loadRecentBills() }
            val unpaidDef = async { api.loadUnpaidBills() }
            val accountDef = async { api.loadAccountInfo() }

            val wallet = walletDef.await()
            val bills = billsDef.await()
            val unpaid = unpaidDef.await()
            val account = accountDef.await()

            if (session.generation != gen) return@coroutineScope

            val walletYuan = wallet?.money ?: _state.value.walletBalance
            prefs.edit()
                .putString("wallet_balance", walletYuan?.toString().orEmpty())
                .apply()

            _state.value = _state.value.copy(
                walletBalance = walletYuan,
                bills = bills,
                unpaidBills = unpaid ?: _state.value.unpaidBills,
                displayName = account?.name?.takeIf { it.isNotBlank() } ?: _state.value.displayName,
                isRefreshing = false
            )
        }
    }

    suspend fun deductUnpaid(consumeDate: String) {
        if (_state.value.deductingDate != null) return
        _state.value = _state.value.copy(deductingDate = consumeDate)
        val res = api.deductUnpaid(consumeDate)
        _state.value = _state.value.copy(
            deductingDate = null,
            toastMessage = res.getOrElse { it.message ?: "补扣失败" }
        )
        refreshAll()
    }

    suspend fun lookupAndAddDevice(macOrQr: String): Result<DeviceInfo> {
        val mac = extractMac(macOrQr)
            ?: return Result.failure(IllegalArgumentException("未识别到有效的设备 MAC / 二维码"))
        return runCatching {
            val info = api.lookupDeviceByMac(mac)
                ?: throw IllegalStateException("未查询到该设备信息（$mac）")
            rememberFavorite(info)
            info
        }
    }

    fun rememberFavorite(device: DeviceInfo) {
        val current = _state.value.favoriteDevices.toMutableList()
        current.removeAll { it.connectMac == device.connectMac }
        current.add(0, device)
        val trimmed = current.take(12)
        prefs.edit().putString("favorite_devices", json.encodeToString(trimmed)).apply()
        _state.value = _state.value.copy(favoriteDevices = trimmed)
    }

    fun removeFavorite(device: DeviceInfo) {
        val updated = _state.value.favoriteDevices.filterNot { it.connectMac == device.connectMac }
        prefs.edit().putString("favorite_devices", json.encodeToString(updated)).apply()
        _state.value = _state.value.copy(favoriteDevices = updated)
    }

    fun toggleFavorite(device: DeviceInfo) {
        val current = _state.value.favoriteDevices.toMutableList()
        val existed = current.any { it.connectMac == device.connectMac }
        if (existed) {
            current.removeAll { it.connectMac == device.connectMac }
        } else {
            current.add(0, device)
        }
        val trimmed = current.take(12)
        prefs.edit().putString("favorite_devices", json.encodeToString(trimmed)).apply()
        _state.value = _state.value.copy(
            favoriteDevices = trimmed,
            toastMessage = if (existed) "已取消收藏" else "已收藏：${device.displayName}"
        )
    }

    suspend fun startDevice(device: DeviceInfo, forceBle: Boolean = false) {
        if (_state.value.isStarting || _state.value.activeOrder != null) return
        if (forceBle || device.needsBluetoothControl) {
            startBleDevice(device)
        } else {
            startCloudDevice(device)
        }
    }

    private suspend fun startCloudDevice(device: DeviceInfo) {
        val sn = device.snCode ?: device.connectMac
        _state.value = _state.value.copy(isStarting = true, startingText = "正在查询设备状态…")
        try {
            val using = api.queryUsing(sn)
            if (using.errorCode == 307 || (using.success && !using.data?.orderNo.isNullOrEmpty())) {
                if (using.data?.isOwner == true && !using.data.orderNo.isNullOrEmpty()) {
                    activateOrder(
                        ActiveShowerOrder(
                            device = device,
                            snCode = sn,
                            orderNo = using.data.orderNo,
                            consumeDate = "",
                            startedAtMillis = System.currentTimeMillis(),
                            preDeductMoney = using.data.preDeductMoney,
                            channel = ShowerChannel.CLOUD
                        )
                    )
                    return
                }
                _state.value = _state.value.copy(isStarting = false, errorMessage = "该设备正被他人使用")
                return
            }

            _state.value = _state.value.copy(startingText = "正在下发开阀指令…")
            val rate = api.cloudDownRate(sn)
            if (!rate.success) {
                if (rate.errorCode == 306) {
                    _state.value = _state.value.copy(isStarting = false, bleFallbackDevice = device)
                } else {
                    _state.value = _state.value.copy(isStarting = false, errorMessage = rate.displayMessage ?: "开阀失败")
                }
                return
            }

            _state.value = _state.value.copy(startingText = "正在等待设备响应…")
            var confirmedOrderNo = rate.data?.orderNo.orEmpty()
            var autoDisCon = rate.data?.autoDisConTime ?: 0
            var opened = false
            repeat(9) {
                delay(700)
                val r = runCatching { api.cloudDownRateResult(sn) }.getOrNull()
                if (r?.success == true && r.data?.looksOpened == true) {
                    if (!r.data.orderNo.isNullOrEmpty()) confirmedOrderNo = r.data.orderNo
                    if ((r.data.autoDisConTime ?: 0) > 0) autoDisCon = r.data.autoDisConTime!!
                    opened = true
                    return@repeat
                }
            }
            if (!opened) {
                _state.value = _state.value.copy(isStarting = false, errorMessage = "开启结果未确认，请检查是否出水")
                return
            }
            activateOrder(
                ActiveShowerOrder(
                    device = device,
                    snCode = sn,
                    orderNo = confirmedOrderNo,
                    consumeDate = rate.data?.consumeDate.orEmpty(),
                    startedAtMillis = System.currentTimeMillis(),
                    preDeductMoney = rate.data?.preDeductYuan,
                    channel = ShowerChannel.CLOUD,
                    autoDisConSec = autoDisCon
                )
            )
        } catch (e: Exception) {
            _state.value = _state.value.copy(isStarting = false, errorMessage = e.message ?: "开阀失败")
        }
    }

    private suspend fun startBleDevice(device: DeviceInfo) {
        val deviceId = device.deviceId?.toString()
        if (deviceId.isNullOrEmpty()) {
            _state.value = _state.value.copy(errorMessage = "缺少设备 ID，无法蓝牙开阀")
            return
        }
        _state.value = _state.value.copy(isStarting = true, startingText = "正在连接蓝牙水表…", bleFallbackDevice = null)
        try {
            ble.stopScan()
            if (!ble.connectByMac(device.connectMac)) {
                _state.value = _state.value.copy(isStarting = false, errorMessage = "蓝牙连接失败，请靠近水表重试")
                return
            }
            _state.value = _state.value.copy(startingText = "正在读取水表状态…")
            val devState = ble.queryState()
            if (devState == null) {
                ble.disconnect()
                _state.value = _state.value.copy(isStarting = false, errorMessage = "水表无应答，请重试")
                return
            }
            if (devState.hasPendingSettle) {
                _state.value = _state.value.copy(startingText = "正在清理水表残留账单…")
                settleBleAndClear(devState.protocolType, devState.randomNumber)
            }

            _state.value = _state.value.copy(startingText = "正在申请蓝牙费率包…")
            val macType = ShowerSigner.macType(devState.devType, devState.a1)
            val rateResp = api.bleRateOrder(
                device = device,
                deviceId = deviceId,
                macAddress = device.connectMac,
                randomNumber = devState.randomNumber,
                protocolType = devState.protocolType,
                macType = macType
            )
            val downHex = rateResp.data?.downData
            if (!rateResp.success || downHex.isNullOrEmpty()) {
                ble.disconnect()
                _state.value = _state.value.copy(isStarting = false, errorMessage = rateResp.displayMessage ?: "申请费率包失败")
                return
            }
            val downBytes = BleFrame.fromHex(downHex)
            if (downBytes == null) {
                ble.disconnect()
                _state.value = _state.value.copy(isStarting = false, errorMessage = "费率包格式异常")
                return
            }
            _state.value = _state.value.copy(startingText = "正在下发开阀指令…")
            if (!ble.writeRate(downBytes)) {
                ble.disconnect()
                _state.value = _state.value.copy(isStarting = false, errorMessage = "蓝牙开阀失败，请重试")
                return
            }

            activateOrder(
                ActiveShowerOrder(
                    device = device,
                    snCode = device.snCode ?: device.connectMac,
                    orderNo = rateResp.data.orderNo.orEmpty(),
                    consumeDate = rateResp.data.consumeDate.orEmpty(),
                    protocolType = devState.protocolType,
                    randomNumber = devState.randomNumber,
                    startedAtMillis = System.currentTimeMillis(),
                    preDeductMoney = rateResp.data.preDeductYuan,
                    channel = ShowerChannel.BLE,
                    autoDisConSec = rateResp.data.autoDisConTime ?: 0
                )
            )
        } catch (e: Exception) {
            ble.disconnect()
            _state.value = _state.value.copy(isStarting = false, errorMessage = e.message ?: "蓝牙开阀异常")
        }
    }

    private fun activateOrder(order: ActiveShowerOrder) {
        _state.value = _state.value.copy(
            isStarting = false,
            startingText = "",
            activeOrder = order,
            toastMessage = "已开启：${order.device.displayName}"
        )
        ShowerForegroundService.start(context, order.device.displayName, order.startedAtMillis)
    }

    suspend fun stopActiveOrder() {
        val order = _state.value.activeOrder ?: return
        if (_state.value.isStopping) return
        _state.value = _state.value.copy(isStopping = true)
        try {
            if (order.channel == ShowerChannel.CLOUD) {
                val closeResp = api.cloudCloseOrder(order.snCode, order.orderNo)
                if (!closeResp.success && closeResp.errorCode != 307) {
                    _state.value = _state.value.copy(
                        isStopping = false,
                        errorMessage = closeResp.displayMessage ?: "关阀失败，请重试"
                    )
                    return
                }
                finishOrder("已结束用水")
            } else {
                val closed = ble.closeValve()
                if (!closed) {
                    _state.value = _state.value.copy(isStopping = false, errorMessage = "蓝牙关阀无应答，请靠近设备重试")
                    return
                }
                val yuan = settleBleAndClear(order.protocolType, order.randomNumber)
                ble.disconnect()
                val msg = yuan?.let { "已结束用水 · 消费 ¥%.2f".format(it) } ?: "已结束用水"
                finishOrder(msg)
            }
        } catch (e: Exception) {
            _state.value = _state.value.copy(isStopping = false, errorMessage = e.message ?: "关阀异常")
        }
    }

    private suspend fun settleBleAndClear(protocolType: String, randomNumber: String): Double? {
        val collected = ble.collectConsumeData() ?: return null
        val xfHex = BleFrame.toHex(collected)
        val upload = runCatching { api.bleUploadData(protocolType, randomNumber, xfHex) }.getOrNull()
        val clData = upload?.data?.clData
        if (!clData.isNullOrEmpty()) {
            val plain = KlcxkjCrypto.decryptByAes(clData)
            val clearHex = plain?.substringAfter("-", "")
            val clearBytes = clearHex?.takeIf { it.isNotEmpty() }?.let { BleFrame.fromHex(it) }
            if (clearBytes != null) {
                ble.writeBack(clearBytes)
            }
        }
        return upload?.data?.upMoneyYuan
    }

    private suspend fun finishOrder(toast: String) {
        ShowerForegroundService.stop(context)
        _state.value = _state.value.copy(
            activeOrder = null,
            isStopping = false,
            toastMessage = toast
        )
        refreshAll()
    }

    /**
     * 前台主动挤号检测（对照 iOS KickWatch：每 25 秒问一次 /account/wallet）：
     * - 成功：顺手刷新实时余额；
     * - 401/403 或明确失效关键词：自动登出并触发「趣智校园登录已失效」弹窗；
     * - 网络超时/断网异常：绝不误踢下线。
     */
    suspend fun probeKickIfLoggedIn() {
        if (!session.current.isLoggedIn || _state.value.kickedReason != null) return
        try {
            val wallet = api.probeWallet()
            val money = wallet?.money
            if (money != null) {
                prefs.edit().putString("wallet_balance", money.toString()).apply()
                if (_state.value.walletBalance != money) {
                    _state.value = _state.value.copy(walletBalance = money)
                }
            }
        } catch (e: ShowerApiException.Unauthorized) {
            handleKickedOut("登录已失效，请重新登录")
        } catch (e: ShowerApiException.Business) {
            val msg = e.message.orEmpty()
            val kickKeywords = listOf("登录", "token", "失效", "过期", "认证", "未登录", "请重新")
            if (kickKeywords.any { msg.contains(it, ignoreCase = true) }) {
                handleKickedOut(msg.ifEmpty { "登录已失效，请重新登录" })
            }
        } catch (_: Throwable) {
            // 网络波动或超时不视为挤号
        }
    }

    private fun handleKickedOut(reason: String) {
        if (!session.current.isLoggedIn) return
        AppLog.w("Shower", "检测到趣智校园会话被挤下线：$reason")
        ShowerForegroundService.stop(context)
        ble.stopScan()
        ble.disconnect()
        session.logout(kickedReason = reason)
        prefs.edit().remove("wallet_balance").apply()
        _state.value = ShowerUiState(
            showSpendingTrend = _state.value.showSpendingTrend,
            kickedReason = reason
        )
    }

    fun consumeKickedReason() {
        session.clearKickedReason()
        _state.value = _state.value.copy(kickedReason = null)
    }

    private fun extractMac(input: String): String? {
        val hex12 = Regex("([0-9A-Fa-f]{2}[:-]?){5}[0-9A-Fa-f]{2}").find(input)?.value ?: return null
        return hex12.replace(":", "").replace("-", "").uppercase()
    }
}
