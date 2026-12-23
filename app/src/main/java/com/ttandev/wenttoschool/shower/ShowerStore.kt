package com.ttandev.wenttoschool.shower

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.ttandev.wenttoschool.core.AppLog
import com.ttandev.wenttoschool.widget.ShowerGlanceWidget
import com.ttandev.wenttoschool.widget.ShowerMediumGlanceWidget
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
    val silentRefreshBalance: Boolean = true,
    val notifyEnabled: Boolean = true,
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

    /** 已经成功发过关阀指令的设备：结算失败后重试时不再重复关阀 */
    private var bleValveClosedSn: String? = null

    private companion object {
        /** 服务端已受理的结算上传错误码（0 成功，206/209 已结算或重复结算） */
        val UPLOAD_OK_CODES = setOf(0, 206, 209)
    }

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

    fun setSilentRefreshBalance(enabled: Boolean) {
        prefs.edit().putBoolean("silent_refresh_balance", enabled).apply()
        _state.value = _state.value.copy(silentRefreshBalance = enabled)
    }

    /** 「用水状态通知」开关：关闭后用水期间不再挂常驻通知（前台服务一并停止） */
    fun setNotifyEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("notify_enabled", enabled).apply()
        _state.value = _state.value.copy(notifyEnabled = enabled)
        val order = _state.value.activeOrder ?: return
        if (enabled) {
            ShowerForegroundService.start(context, order.device.displayName, order.startedAtMillis)
        } else {
            ShowerForegroundService.stop(context)
        }
    }

    /** 只刷新余额，不拉账单；供「打开时静默刷新 · 趣智校园余额」使用 */
    suspend fun refreshBalanceSilently() {
        if (!session.current.isLoggedIn || !_state.value.silentRefreshBalance) return
        val gen = session.generation
        val wallet = api.loadWallet() ?: return
        if (session.generation != gen) return
        val money = wallet.money ?: return
        prefs.edit().putString("wallet_balance", money.toString()).apply()
        AppLog.i("钱包余额：$money")
        if (_state.value.walletBalance != money) {
            _state.value = _state.value.copy(walletBalance = money)
        }
        scope.launch(Dispatchers.IO) {
            runCatching { ShowerGlanceWidget().updateAll(context.applicationContext) }
            runCatching { ShowerMediumGlanceWidget().updateAll(context.applicationContext) }
        }
    }

    private fun loadInitial(): ShowerUiState {
        val s = session.current
        val favorites = prefs.getString("favorite_devices", null)?.let {
            runCatching { json.decodeFromString<List<DeviceInfo>>(it) }.getOrNull()
        }.orEmpty()
        val wallet = prefs.getString("wallet_balance", null)?.toDoubleOrNull()
        val showTrend = prefs.getBoolean("show_spending_trend", true)
        val silentBalance = prefs.getBoolean("silent_refresh_balance", true)
        val notify = prefs.getBoolean("notify_enabled", true)
        return ShowerUiState(
            isLoggedIn = s.isLoggedIn,
            telephone = s.telephone,
            displayName = s.displayName,
            walletBalance = wallet,
            favoriteDevices = favorites,
            showSpendingTrend = showTrend,
            silentRefreshBalance = silentBalance,
            notifyEnabled = notify
        )
    }

    fun clearToast() { _state.value = _state.value.copy(toastMessage = null) }
    fun clearError() { _state.value = _state.value.copy(errorMessage = null) }
    fun dismissBleFallback() { _state.value = _state.value.copy(bleFallbackDevice = null) }

    suspend fun loginPassword(phone: String, password: String, rememberPassword: Boolean = true): Result<Unit> = runCatching {
        val trimmedPhone = phone.trim()
        val data = api.loginPassword(trimmedPhone, password)
        session.savePasswordCredentials(trimmedPhone, password, rememberPassword)
        persistLogin(data, trimmedPhone)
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
        bleValveClosedSn = null
        prefs.edit().remove("wallet_balance").remove("campus_balance").apply()
        _state.value = ShowerUiState(
            favoriteDevices = _state.value.favoriteDevices,
            showSpendingTrend = _state.value.showSpendingTrend,
            silentRefreshBalance = _state.value.silentRefreshBalance,
            notifyEnabled = _state.value.notifyEnabled
        )
    }

    suspend fun refreshAll(refreshWallet: Boolean = true) {
        if (!session.current.isLoggedIn) return
        val gen = session.generation
        _state.value = _state.value.copy(isRefreshing = true)
        coroutineScope {
            val walletDef = async { if (refreshWallet) api.loadWallet() else null }
            val billsDef = async { api.loadRecentBills() }
            val unpaidDef = async { api.loadUnpaidBills() }
            val accountDef = async { api.loadAccountInfo() }

            val wallet = walletDef.await()
            val bills = billsDef.await()
            val unpaid = unpaidDef.await()
            val account = accountDef.await()

            if (session.generation != gen) return@coroutineScope

            val walletYuan = wallet?.money ?: _state.value.walletBalance
            prefs.edit().apply {
                if (refreshWallet) putString("wallet_balance", walletYuan?.toString().orEmpty())
                putString("widget_recent_bills_json", json.encodeToString(bills.take(3)))
                putLong("widget_sync_ms", System.currentTimeMillis())
            }.apply()

            _state.value = _state.value.copy(
                walletBalance = walletYuan,
                bills = bills,
                unpaidBills = unpaid ?: _state.value.unpaidBills,
                displayName = account?.name?.takeIf { it.isNotBlank() } ?: _state.value.displayName,
                isRefreshing = false
            )
            scope.launch(Dispatchers.IO) {
            runCatching { ShowerGlanceWidget().updateAll(context.applicationContext) }
            runCatching { ShowerMediumGlanceWidget().updateAll(context.applicationContext) }
        }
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

    /**
     * 小组件点击「开阀 / 启动」触发：
     * 先启动蓝牙扫描刷新附近水阀（最多 6 秒），匹配到目标设备后自动开水；若未搜到则弹窗提示。
     */
    suspend fun quickStartFromWidget() {
        if (!session.current.isLoggedIn) {
            _state.value = _state.value.copy(errorMessage = "请先登录趣智校园账号")
            return
        }
        if (_state.value.isStarting || _state.value.activeOrder != null) return
        val target = _state.value.favoriteDevices.firstOrNull()
        _state.value = _state.value.copy(isStarting = true, startingText = "正在刷新附近水阀…")
        ble.startScan()
        var matched: DeviceInfo? = null
        try {
            val targetKey = target?.connectMac?.uppercase()
            repeat(30) {
                delay(200)
                val discovered = ble.discovered.value
                val resolved = _state.value.resolvedBleDevices
                if (target != null && !targetKey.isNullOrEmpty()) {
                    val seen = discovered.any { it.snCode.equals(targetKey, ignoreCase = true) }
                    if (seen) {
                        matched = resolved[targetKey] ?: target
                        return@repeat
                    }
                } else if (resolved.isNotEmpty()) {
                    matched = resolved.values.first()
                    return@repeat
                }
            }
        } finally {
            ble.stopScan()
        }

        val deviceToStart = matched
        if (deviceToStart == null) {
            _state.value = _state.value.copy(
                isStarting = false,
                startingText = "",
                errorMessage = "未搜到附近水阀，请靠近热水器并开启蓝牙后重试"
            )
            return
        }
        _state.value = _state.value.copy(isStarting = false, startingText = "")
        startDevice(deviceToStart)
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
            var preDeductYuan = rate.data?.preDeductYuan
            var opened = false
            // 从 downRate 成功返回后起算 12 秒轮询预算，避免服务端偶发慢响应吃光窗口（上游 Issue #28）
            val deadlineMs = System.currentTimeMillis() + 12_000L
            for (i in 0 until 12) {
                if (i > 0 && System.currentTimeMillis() >= deadlineMs) {
                    AppLog.w("云端开阀确认超时（12s 预算用完）")
                    break
                }
                delay(700)
                val r = runCatching { api.cloudDownRateResult(sn) }.getOrNull()
                if (r?.success == true && r.data?.looksOpened == true) {
                    if (!r.data.orderNo.isNullOrEmpty()) confirmedOrderNo = r.data.orderNo
                    if ((r.data.autoDisConTime ?: 0) > 0) autoDisCon = r.data.autoDisConTime!!
                    opened = true
                    break
                }
            }
            // 轮询未拿到回执时用 queryUsing 兜底核对一次，防止设备已出水却误报失败
            if (!opened) {
                val fallbackUsing = runCatching { api.queryUsing(sn) }.getOrNull()
                if (fallbackUsing != null &&
                    (fallbackUsing.errorCode == 307 || (fallbackUsing.success && !fallbackUsing.data?.orderNo.isNullOrEmpty())) &&
                    fallbackUsing.data?.isOwner == true &&
                    !fallbackUsing.data.orderNo.isNullOrEmpty()
                ) {
                    confirmedOrderNo = fallbackUsing.data.orderNo
                    preDeductYuan = fallbackUsing.data.preDeductMoney ?: preDeductYuan
                    opened = true
                    AppLog.i("云端开阀结果由 queryUsing 兜底确认 orderNo=$confirmedOrderNo")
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
                    preDeductMoney = preDeductYuan,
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
                // 设备里有上一笔未结算的记录：先补结算并确认记录已清，再让用户重新开启。
                // 不能在同一连接上接着申请费率包——设备运行态拒收 0x21，服务端却已建单扣预扣，会制造挂单。
                _state.value = _state.value.copy(startingText = "正在结清设备遗留账单…")
                val outcome = settleBleAndClear(devState.protocolType, devState.randomNumber)
                ble.disconnect()
                _state.value = _state.value.copy(
                    isStarting = false,
                    errorMessage = when {
                        !outcome.uploaded -> "设备有未结算记录，自动补结算失败，请稍后重试"
                        !outcome.recordCleared -> "账单已结清，设备清理未确认，请靠近后重试"
                        else -> "上笔账单已结清，请重新开启"
                    }
                )
                return
            }
            if (!devState.isIdle) {
                ble.disconnect()
                _state.value = _state.value.copy(isStarting = false, errorMessage = "设备当前正在使用中")
                return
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
        bleValveClosedSn = null
        _state.value = _state.value.copy(
            isStarting = false,
            startingText = "",
            activeOrder = order,
            toastMessage = "已开启：${order.device.displayName}"
        )
        if (_state.value.notifyEnabled) {
            ShowerForegroundService.start(context, order.device.displayName, order.startedAtMillis)
        }
    }

    suspend fun stopActiveOrder() {
        val order = _state.value.activeOrder ?: return
        if (_state.value.isStopping) return
        _state.value = _state.value.copy(isStopping = true)
        try {
            if (order.channel == ShowerChannel.CLOUD) {
                // 关阀前核对在用态：仅当确认已被他人/新单替换才跳过 closeOrder；
                // 若 queryUsing 因 4G 缓存提前过期返回空闲但本地持有原单号（上游 Issue #24），仍补发一次 closeOrder 保底停水。
                val preUsing = runCatching { api.queryUsing(order.snCode) }.getOrNull()
                val inUse = preUsing != null &&
                    (preUsing.errorCode == 307 || (preUsing.success && !preUsing.data?.orderNo.isNullOrEmpty()))
                var targetOrderNo = order.orderNo
                var initialWasIdle = false
                if (inUse) {
                    val activeNo = preUsing?.data?.orderNo.orEmpty()
                    val isOwner = preUsing?.data?.isOwner == true
                    if (!isOwner || (targetOrderNo.isNotEmpty() && activeNo.isNotEmpty() && activeNo != targetOrderNo)) {
                        finishOrder("本次用水已结束")
                        return
                    }
                    if (targetOrderNo.isEmpty() && activeNo.isNotEmpty()) {
                        targetOrderNo = activeNo
                    }
                } else if (preUsing?.success == true) {
                    if (targetOrderNo.isEmpty()) {
                        finishOrder("已结束用水")
                        return
                    }
                    initialWasIdle = true
                    AppLog.w("关阀前 queryUsing 返回空闲，但本地持有原单 $targetOrderNo，补发一次 closeOrder 保底停水")
                }

                val closeResp = try {
                    api.cloudCloseOrder(order.snCode, targetOrderNo)
                } catch (e: Exception) {
                    val afterUsing = runCatching { api.queryUsing(order.snCode) }.getOrNull()
                    val stillInUse = afterUsing != null &&
                        (afterUsing.errorCode == 307 || (afterUsing.success && !afterUsing.data?.orderNo.isNullOrEmpty()))
                    if (!initialWasIdle && afterUsing?.success == true && !stillInUse &&
                        api.probeUnsettledPreDeduct(order.snCode, targetOrderNo) == UnsettledPreDeductState.SETTLED_OR_OTHER
                    ) {
                        finishOrder("已结束用水")
                        return
                    }
                    _state.value = _state.value.copy(
                        isStopping = false,
                        errorMessage = e.message ?: "关闭结果未确认，设备可能仍在出水"
                    )
                    return
                }

                val msg = closeResp.displayMessage
                val accepted = closeResp.success ||
                    closeResp.errorCode == 307 ||
                    msg?.contains("已在") == true ||
                    (initialWasIdle && ShowerApiClient.isAlreadyClosedCloseOrderMessage(msg))
                if (!accepted) {
                    _state.value = _state.value.copy(
                        isStopping = false,
                        errorMessage = msg ?: "关阀失败，请重试"
                    )
                    return
                }
                finishOrder("已结束用水")
            } else {
                // 关阀只发一次：结算失败后用户再点「结束用水」时直接进入结算，不再重复关阀
                if (bleValveClosedSn != order.snCode) {
                    val closed = ble.closeValve()
                    if (!closed) {
                        _state.value = _state.value.copy(isStopping = false, errorMessage = "蓝牙关阀无应答，请靠近设备重试")
                        return
                    }
                    bleValveClosedSn = order.snCode
                }
                var reconnected = reconnectBle(order.device.connectMac)
                if (!reconnected) {
                    delay(500)
                    reconnected = reconnectBle(order.device.connectMac)
                }
                if (!reconnected) {
                    _state.value = _state.value.copy(isStopping = false, errorMessage = "已关闭，结算待完成；请靠近设备后重试")
                    return
                }
                var st = queryStateWithRetry()
                if (st != null && st.state == 1) {
                    // 刚发完关阀时机械阀可能还在转，轮询等它落到待结算态
                    for (poll in 1..4) {
                        delay(600)
                        val again = ble.queryState() ?: continue
                        st = again
                        if (again.state != 1) break
                    }
                }
                if (st == null) {
                    ble.disconnect()
                    _state.value = _state.value.copy(isStopping = false, errorMessage = "已关闭，结算待完成；请靠近设备后重试")
                    return
                }
                if (st.state == 0) {
                    ble.disconnect()
                    finishOrder("已结束用水")
                    return
                }
                val outcome = settleBleAndClear(st.protocolType, st.randomNumber)
                ble.disconnect()
                if (!outcome.uploaded) {
                    _state.value = _state.value.copy(
                        isStopping = false,
                        errorMessage = "已关闭，结算未完成（${outcome.message ?: "上传失败"}）；请靠近设备后重试"
                    )
                    return
                }
                if (!outcome.recordCleared) {
                    _state.value = _state.value.copy(
                        isStopping = false,
                        errorMessage = "已结束用水，但设备记录清理未确认；请靠近设备后重试"
                    )
                    return
                }
                val msg = outcome.upMoneyYuan?.let { "已结束用水 · 消费 ¥%.2f".format(it) } ?: "已结束用水"
                finishOrder(msg)
            }
        } catch (e: Exception) {
            _state.value = _state.value.copy(isStopping = false, errorMessage = e.message ?: "关阀异常")
        }
    }

    private suspend fun settleBleAndClear(protocolType: String, randomNumber: String): BleSettleOutcome {
        val collected = ble.collectConsumeData()
        if (collected == null) {
            AppLog.w("蓝牙结算：采集消费数据失败")
            return BleSettleOutcome(uploaded = false, recordCleared = false, message = "未能读取消费数据")
        }
        val xfHex = BleFrame.toHex(collected)
        val upload = runCatching { api.bleUploadData(protocolType, randomNumber, xfHex) }.getOrNull()
        if (upload == null) {
            AppLog.w("蓝牙结算：上传失败")
            return BleSettleOutcome(uploaded = false, recordCleared = false, message = "结算上传失败")
        }
        // 已结算 / 重复结算（206、209）同样算受理：服务端已经记账，必须继续写回清掉设备记录
        val accepted = upload.success || upload.errorCode in UPLOAD_OK_CODES
        val allowNullData = upload.errorCode == 206 || upload.errorCode == 209
        if (!accepted || (upload.data == null && !allowNullData)) {
            AppLog.w("蓝牙结算上传失败", "errorCode=${upload.errorCode} ${upload.displayMessage.orEmpty()}")
            return BleSettleOutcome(
                uploaded = false,
                recordCleared = false,
                message = upload.displayMessage ?: "结算上传失败"
            )
        }

        val clData = upload.data?.clData.orEmpty()
        val plain = KlcxkjCrypto.decryptByAes(clData)
        // 明文里没有 '-' 时不能按分隔符切：旧写法会得到空串，写回被跳过，设备记录永远卡在待结算态
        val clearHex = plain?.let { if ('-' in it) it.substringAfter("-") else it }?.takeIf { it.isNotBlank() }
        val clearBytes = clearHex?.let { BleFrame.fromHex(it) }
        if (clearBytes == null) AppLog.w("蓝牙结算：写回数据无效（服务端已记账）")
        val recordCleared = confirmRecordCleared(clearBytes)
        AppLog.i(if (recordCleared) "蓝牙结算：设备记录已清" else "蓝牙结算：账单已结清，设备清理未确认")
        return BleSettleOutcome(uploaded = true, recordCleared = recordCleared, upMoneyYuan = upload.data?.upMoneyYuan)
    }

    /** 上传成功不代表设备记录已清除；写回 0x86 后回读状态，仍不是空闲就再写一次 */
    private suspend fun confirmRecordCleared(clearBytes: ByteArray?): Boolean {
        if (clearBytes == null || clearBytes.isEmpty()) return false
        repeat(2) { attempt ->
            if (!ble.writeBack(clearBytes)) {
                AppLog.w("蓝牙结算：写回应答未确认（服务端已记账）")
            }
            val state = ble.queryState()?.state
            if (state == 0) return true
            if (attempt == 0) delay(400)
        }
        return false
    }

    /** 关阀后必须断开重连再采集：同一条连接里「关阀后立刻采集」的数据会被服务端判 226 */
    private suspend fun reconnectBle(mac: String): Boolean {
        ble.disconnect()
        delay(600)
        return ble.connectByMac(mac)
    }

    private suspend fun queryStateWithRetry(): DeviceState? {
        repeat(3) { attempt ->
            val st = ble.queryState()
            if (st != null) return st
            if (attempt < 2) delay(600)
        }
        return null
    }

    private data class BleSettleOutcome(
        val uploaded: Boolean,
        val recordCleared: Boolean,
        val upMoneyYuan: Double? = null,
        val message: String? = null
    )

    private suspend fun finishOrder(toast: String) {
        bleValveClosedSn = null
        ShowerForegroundService.stop(context)
        _state.value = _state.value.copy(
            activeOrder = null,
            isStopping = false,
            toastMessage = toast
        )
        refreshAll()
    }

    /**
     * 前台主动挤号检测（每 25 秒探测一次 /account/wallet）：
     * - 成功：顺手刷新实时余额；
     * - 401/403 或明确失效关键词：自动登出并触发「趣智校园登录已失效」弹窗；
     * - 网络超时/断网异常：绝不误踢下线。
     */
    suspend fun probeKickIfLoggedIn() {
        if (!session.current.isLoggedIn || _state.value.kickedReason != null) return
        try {
            val wallet = api.probeWallet()
            val money = wallet?.money
            if (money != null && _state.value.silentRefreshBalance) {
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
            silentRefreshBalance = _state.value.silentRefreshBalance,
            notifyEnabled = _state.value.notifyEnabled,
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
