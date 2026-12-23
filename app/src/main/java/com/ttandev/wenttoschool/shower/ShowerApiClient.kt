package com.ttandev.wenttoschool.shower

import com.ttandev.wenttoschool.core.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

sealed class ShowerApiException(message: String) : Exception(message) {
    class Business(val code: Int, message: String) : ShowerApiException(message)
    class Unauthorized(val status: Int) : ShowerApiException("登录已失效，请重新登录")
    class Transport(message: String) : ShowerApiException(message)
}

enum class UnsettledPreDeductState {
    UNSETTLED,
    SETTLED_OR_OTHER,
    NETWORK_ERROR,
    STALE_SESSION
}

class ShowerApiClient(private val session: ShowerSession) {
    companion object {
        const val BASE_URL = "https://v3-api.china-qzxy.cn"
        private const val CONFIG_KEYS =
            "module_list,advertise_type,question_list,service_phone_list," +
                "banner_list_app,activity_list_app,aliCard_popup_config"

        /** `queryUsing` 因服务端缓存提前过期回空闲后，补发 `closeOrder` 若明确告知订单已收口，仍视为已结束。 */
        fun isAlreadyClosedCloseOrderMessage(message: String?): Boolean {
            val text = message?.trim().orEmpty()
            if (text.isEmpty()) return false
            return listOf("已结束", "已关闭", "不存在", "已完成", "未在使用", "无订单", "已结算")
                .any { text.contains(it) }
        }

        /** 判断 `/order/consumeOrder/result/query` 是否仍处于「原单未结算且预扣全额未退」态（上游 Issue #24）。 */
        fun isUnsettledPreDeductResponse(raw: String): Boolean {
            val root = runCatching { Json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return false
            if (root["success"]?.jsonPrimitive?.booleanOrNull != true) return false
            val data = runCatching { root["data"]?.jsonObject }.getOrNull() ?: return false
            val consume = data["consumeMoney"]?.jsonPrimitive?.doubleOrNull ?: return false
            val preDeduct = data["preDeductMoney"]?.jsonPrimitive?.doubleOrNull ?: return false
            val preAfter = data["preDeductMoneyAfter"]?.jsonPrimitive?.doubleOrNull ?: return false
            return consume == 0.0 && preDeduct > 0.0 && preAfter == preDeduct
        }
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }

    private fun Request.Builder.applyCommonHeaders(): Request.Builder {
        val pid = session.current.projectId
        if (pid.isNotEmpty() && pid != "0") {
            header("Config-Project", pid)
            header("Config-Keys", CONFIG_KEYS)
        }
        return this
    }

    suspend fun postForm(
        path: String,
        form: Map<String, String> = emptyMap(),
        withAuth: Boolean = true,
        tag: String? = null
    ): String = withContext(Dispatchers.IO) {
        val fields = LinkedHashMap<String, String>(form)
        if (withAuth) {
            if (!session.current.isLoggedIn) throw ShowerApiException.Unauthorized(401)
            fields.putAll(session.current.authFields)
        }
        val bodyBuilder = FormBody.Builder(Charsets.UTF_8)
        for ((k, v) in fields) bodyBuilder.add(k, v)
        val req = Request.Builder()
            .url(BASE_URL + path)
            .applyCommonHeaders()
            .post(bodyBuilder.build())
            .build()
        execute(req, "POST", path, tag)
    }

    suspend fun postJson(
        path: String,
        jsonBody: String,
        tag: String? = null
    ): String = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(BASE_URL + path)
            .applyCommonHeaders()
            .post(jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        execute(req, "POST(json)", path, tag)
    }

    suspend fun get(
        path: String,
        query: Map<String, String> = emptyMap(),
        tag: String? = null
    ): String = withContext(Dispatchers.IO) {
        val urlBuilder = (BASE_URL + path).toHttpUrl().newBuilder()
        val fields = LinkedHashMap<String, String>(query)
        if (session.current.isLoggedIn && !path.contains("verification")) {
            fields.putAll(session.current.authFields)
        }
        for ((k, v) in fields) urlBuilder.setQueryParameter(k, v)
        val req = Request.Builder()
            .url(urlBuilder.build())
            .applyCommonHeaders()
            .get()
            .build()
        execute(req, "GET", path, tag)
    }

    private fun execute(req: Request, method: String, path: String, tag: String?): String {
        val start = System.currentTimeMillis()
        try {
            client.newCall(req).execute().use { resp ->
                val ms = System.currentTimeMillis() - start
                val body = resp.body?.string().orEmpty()
                if (tag != "walletHeartbeat" && tag != "queryUsing" && tag != "kickProbe") {
                    val tagSuffix = if (!tag.isNullOrBlank()) " [$tag]" else ""
                    AppLog.i("HTTP ${resp.code} $method $path (${ms}ms)$tagSuffix")
                }
                if (resp.code == 401 || resp.code == 403) {
                    throw ShowerApiException.Unauthorized(resp.code)
                }
                if (resp.code !in 200..299) {
                    throw ShowerApiException.Transport("服务暂不可用（HTTP ${resp.code}）")
                }
                return body
            }
        } catch (e: ShowerApiException) {
            throw e
        } catch (e: Exception) {
            AppLog.e("HTTP FAIL $method $path", e.message.orEmpty())
            throw ShowerApiException.Transport(e.message ?: "网络连接失败")
        }
    }

    inline fun <reified T> decodeShell(raw: String): ApiResponse<T> =
        json.decodeFromString(raw)

    inline fun <reified T> decode(raw: String): ApiResponse<T> {
        val resp = decodeShell<T>(raw)
        if (!resp.success) {
            val code = resp.errorCode ?: -1
            val msg = resp.displayMessage ?: "请求失败"
            if (!(code == 12 && msg.trim() == "无效支付配置")) {
                AppLog.w("接口返回异常（$code）", msg)
            }
            throw ShowerApiException.Business(code, msg)
        }
        return resp
    }

    // --- Auth ---

    suspend fun loginPassword(phone: String, password: String): LoginData {
        val raw = postForm(
            "/user/login",
            form = mapOf(
                "telephone" to phone,
                "password" to ShowerSigner.encryptPassword(password),
                "type" to "0",
                "phoneSystem" to "ios",
                "version" to "6.5.34"
            ),
            withAuth = false,
            tag = "login"
        )
        return decode<LoginData>(raw).data ?: throw ShowerApiException.Transport("登录返回数据为空")
    }

    suspend fun sendSmsCode(phone: String, typeId: Int = 3) {
        if (phone.length != 11) throw ShowerApiException.Transport("请输入 11 位手机号")
        get(
            "/user/verification/code/get",
            query = mapOf(
                "telephone" to phone,
                "secret" to ShowerSigner.smsSecret(phone),
                "typeId" to typeId.toString(),
                "platform" to "1"
            ),
            tag = "smsCode"
        )
    }

    suspend fun loginSms(phone: String, smsCode: String): LoginData {
        val raw = postForm(
            "/user/registerAndLogin",
            form = mapOf(
                "telephone" to phone,
                "smsCode" to smsCode,
                "type" to "5",
                "phoneSystem" to "ios",
                "version" to "6.5.34"
            ),
            withAuth = false,
            tag = "smsLogin"
        )
        return decode<LoginData>(raw).data ?: throw ShowerApiException.Transport("登录返回数据为空")
    }

    // --- Wallet / Campus / Bills / Unpaid ---

    suspend fun loadWallet(): WalletData? = runCatching {
        decode<WalletData>(get("/account/wallet", tag = "wallet")).data
    }.getOrNull()

    /** 主动挤号探测：不吞掉 Unauthorized / Business 异常 */
    suspend fun probeWallet(): WalletData? =
        decode<WalletData>(get("/account/wallet", tag = "kickProbe")).data

    suspend fun loadCampusInfo(): ApiResponse<CampusUserInfo>? = runCatching {
        decodeShell<CampusUserInfo>(get("/settlement/campus/userInfo", tag = "campus"))
    }.getOrNull()

    suspend fun loadAccountInfo(): AccountInfo? = runCatching {
        decode<AccountInfo>(get("/account/info", tag = "accountInfo")).data
    }.getOrNull()

    suspend fun loadRecentBills(): List<BillDTO> {
        val fmt = DateTimeFormatter.ofPattern("yyyy-MM")
        val now = YearMonth.now()
        val all = mutableListOf<BillDTO>()
        for (i in 0..2) {
            val month = now.minusMonths(i.toLong()).format(fmt)
            runCatching {
                val raw = get(
                    "/order/query/account/bill/list",
                    query = mapOf("month" to month, "billRequestType" to "2"),
                    tag = "bills"
                )
                val rows = decode<List<BillItem>>(raw).data.orEmpty()
                all.addAll(rows.mapNotNull { it.validConsume })
            }
        }
        return all.sortedByDescending { it.effectiveDate }
    }

    suspend fun loadUnpaidBills(): List<UnpaidBill>? = runCatching {
        val raw = postForm("/order/weixinScorePay/unPay/queryBill", tag = "unpaid")
        val resp = decodeShell<List<UnpaidBill>>(raw)
        if (resp.success) resp.data.orEmpty() else null
    }.getOrNull()

    suspend fun deductUnpaid(consumeDate: String): Result<String> {
        val s = session.current
        val body = buildJsonObject {
            put("deductType", 7)
            put("consumeDate", consumeDate)
            put("projectId", s.projectId)
            put("accountId", s.accountId)
            put("userId", s.userId)
            put("loginCode", s.loginCode)
            put("telephone", s.telephone)
            put("telPhone", s.telephone)
            put("phoneSystem", "WeChat")
            put("version", "6.5.34")
        }.toString()
        return runCatching {
            val raw = postJson("/order/thirdTrade/single/json/pay", body, tag = "deduct")
            val resp = decodeShell<JsonElement>(raw)
            if (!resp.success) throw ShowerApiException.Business(resp.errorCode ?: -1, resp.displayMessage ?: "代扣失败")
            resp.displayMessage ?: "代扣成功"
        }
    }

    // --- Device Lookup & Cloud / BLE Control ---

    suspend fun lookupDeviceByMac(mac: String): DeviceInfo? {
        val normalized = mac.replace(":", "").replace("-", "").uppercase()
        if (normalized.length != 12) return null
        val candidates = buildList {
            add(normalized)
            val firstByte = normalized.take(2).toIntOrNull(16)
            if (firstByte != null && (firstByte and 0xC0) != 0) {
                val derived = "%02x".format(firstByte and 0x3F) + normalized.drop(2).lowercase()
                if (derived != normalized) add(derived)
            }
        }
        for (c in candidates) {
            val raw = get("/device/info/mac", query = mapOf("macAddress" to c), tag = "deviceInfo")
            val resp = decodeShell<DeviceInfo>(raw)
            if (resp.success && resp.data != null) return resp.data
        }
        return null
    }

    suspend fun queryUsing(snCode: String): ApiResponse<UsingOrderData> {
        val raw = postForm(
            "/order/tcpDevice/query/rateOrder/using",
            mapOf("xfModel" to "0", "snCode" to snCode),
            tag = "queryUsing"
        )
        return decodeShell(raw)
    }

    suspend fun cloudDownRate(snCode: String): ApiResponse<DownRateData> {
        val raw = postForm("/order/tcpDevice/downRate/rateOrder", mapOf("xfModel" to "0", "snCode" to snCode), tag = "downRate")
        return decodeShell(raw)
    }

    suspend fun cloudDownRateResult(snCode: String): ApiResponse<DownRateData> {
        val raw = postForm("/order/tcpDevice/query/downRateResult", mapOf("snCode" to snCode), tag = "downRateResult")
        return decodeShell(raw)
    }

    suspend fun cloudCloseOrder(snCode: String, orderNo: String): ApiResponse<JsonElement> {
        val raw = postForm("/order/tcpDevice/closeOrder", mapOf("snCode" to snCode, "orderNo" to orderNo), tag = "closeOrder")
        return decodeShell(raw)
    }

    suspend fun consumeOrderResultRaw(snCode: String, orderNo: String): String =
        postForm(
            "/order/consumeOrder/result/query",
            mapOf("snCode" to snCode, "orderNo" to orderNo),
            tag = "consumeResult"
        )

    /** 探测原订单是否仍处于「消费为 0 且预扣全额未结算」态，明确区分会话过期与网络异常。 */
    suspend fun probeUnsettledPreDeduct(snCode: String, orderNo: String): UnsettledPreDeductState {
        if (orderNo.isBlank()) return UnsettledPreDeductState.SETTLED_OR_OTHER
        if (!session.current.isLoggedIn) return UnsettledPreDeductState.STALE_SESSION
        return try {
            val raw = consumeOrderResultRaw(snCode, orderNo)
            if (!session.current.isLoggedIn) return UnsettledPreDeductState.STALE_SESSION
            if (isUnsettledPreDeductResponse(raw)) UnsettledPreDeductState.UNSETTLED
            else UnsettledPreDeductState.SETTLED_OR_OTHER
        } catch (_: kotlinx.coroutines.CancellationException) {
            UnsettledPreDeductState.STALE_SESSION
        } catch (_: ShowerApiException.Unauthorized) {
            UnsettledPreDeductState.STALE_SESSION
        } catch (_: Exception) {
            UnsettledPreDeductState.NETWORK_ERROR
        }
    }

    suspend fun bleRateOrder(
        device: DeviceInfo,
        deviceId: String,
        macAddress: String,
        randomNumber: String,
        protocolType: String,
        macType: String
    ): ApiResponse<BluetoothRateOrderData> {
        val s = session.current
        val sig = ShowerSigner.signRateOrder(s.loginCode, s.telephone, deviceId, "0", randomNumber)
            ?: throw ShowerApiException.Transport("蓝牙签名失败")
        val form = mapOf(
            "deviceId" to deviceId,
            "macAddress" to macAddress,
            "macType" to macType,
            "bigTypeId" to (device.bigTypeId ?: 0).toString(),
            "smallTypeId" to (device.smallTypeId ?: 0).toString(),
            "protocolType" to protocolType,
            "randomNumber" to randomNumber.lowercase(),
            "xfModel" to "0",
            "signature" to sig
        )
        val raw = postForm("/order/downRate/bluetooth/rateOrder", form, tag = "bleRateOrder")
        return decodeShell(raw)
    }

    suspend fun bleUploadData(
        protocolType: String,
        randomNumber: String,
        xfDataHex: String
    ): ApiResponse<BluetoothUploadData> {
        val s = session.current
        val lower = xfDataHex.lowercase()
        val sig = ShowerSigner.signUpload(s.loginCode, s.telephone, lower)
            ?: throw ShowerApiException.Transport("蓝牙结算签名失败")
        val raw = postForm(
            "/order/upload/bluetooth/data",
            mapOf(
                "protocolType" to protocolType,
                "randomNumber" to randomNumber.lowercase(),
                "xfData" to lower,
                "signature" to sig
            ),
            tag = "bleUpload"
        )
        return decodeShell(raw)
    }
}
