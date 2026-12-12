package com.ttandev.wenttoschool.ecard

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URI
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.random.Random

data class EcardSession(
    val sessionToken: String,
    val merchantId: Int,
    val userInfoId: Int,
    val rechMerMapId: Int,
    val cookies: Map<String, Map<String, String>>
)

private val REMAINING_NUMBER_REGEX = Regex("-?\\d+(?:\\.\\d+)?")

@Serializable
data class ElectricityReading(
    val roomNo: String,
    val roomDisplayName: String,
    val unitTitle: String = "剩余电量",
    val remainingText: String,
    val updatedAtMillis: Long,
    val value: Double? = null
) {
    /** 数值优先用接口给的值；登录查询只有「62.81度」这类文本时从文本里解析 */
    val numericValue: Double?
        get() = value ?: REMAINING_NUMBER_REGEX.find(remainingText)?.value?.toDoubleOrNull()
}

class EcardException(message: String, val isSessionExpired: Boolean = false, val isRoomNotFound: Boolean = false) :
    Exception(message)

/**
 * 广西制造工程职业技术学院 · 缴费一卡通电费查询纯代码客户端（仅包含只读查询接口，不涉及支付/下单）。
 */
class EcardClient(initialCookies: Map<String, Map<String, String>> = emptyMap()) {
    companion object {
        const val DOMAIN = "gxzzgczyjsxy.mp.sinojy.cn"
        const val SSO_HOST = "sso.mp.sinojy.cn"
        const val RESET_PASSWORD_URL = "https://gxzzgczyjsxy.mp.sinojy.cn/SL240000"

        private const val SM2_PUBLIC_KEY =
            "04" +
            "91acf8c37019924eddbeec22867476532f21e3d252e6f2fc422af681dcaffd80" +
            "52bacfe58e0477d293ae78aa5f7b62bb1feaa4cf55f56408e775e7011862b274"
        private const val TOKEN_SALT = "hgf434h767s3r56f"
        private const val UA =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        private val json = Json { ignoreUnknownKeys = true }

        fun md5Hex(input: String): String {
            val md = MessageDigest.getInstance("MD5")
            return md.digest(input.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        }

        fun signToken(bodyStr: String, rand: String): String {
            val suffix = if (rand.length >= 6) rand.takeLast(6) else rand
            return md5Hex(TOKEN_SALT + md5Hex(suffix + md5Hex(bodyStr)))
        }

        private fun rand13(): String {
            val alphabet = "abcdefghijklmnopqrstuvwxyz0123456789"
            return buildString(13) { repeat(13) { append(alphabet[Random.nextInt(alphabet.length)]) } }
        }

        private fun requestId(): String {
            val t = System.currentTimeMillis().toString()
            val tail = t.takeLast(5)
            val r5 = "%05d".format(Random.nextInt(100000))
            return "403$tail$r5"
        }

        private fun escapeJson(s: String): String = buildString(s.length) {
            for (ch in s) {
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(ch)
                }
            }
        }

        private fun urlEnc(s: String): String = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
    }

    private val client = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val jar = mutableMapOf<String, MutableMap<String, String>>().apply {
        initialCookies.forEach { (h, m) -> put(h, m.toMutableMap()) }
    }

    private fun cookieHeader(host: String): String {
        val m = jar[host] ?: return ""
        return m.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    private fun storeCookies(host: String, setCookies: List<String>) {
        if (setCookies.isEmpty()) return
        val bucket = jar.getOrPut(host) { mutableMapOf() }
        for (raw in setCookies) {
            val first = raw.substringBefore(';')
            val eq = first.indexOf('=')
            if (eq > 0) {
                bucket[first.substring(0, eq).trim()] = first.substring(eq + 1).trim()
            }
        }
    }

    private data class RawResp(val status: Int, val location: String?, val body: String)

    private suspend fun req(
        host: String,
        path: String,
        method: String = "GET",
        headers: Map<String, String> = emptyMap(),
        body: String? = null
    ): RawResp = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url("https://$host$path")
            .header("User-Agent", UA)
            .header("Accept", "application/json, text/plain, */*")
        headers.forEach { (k, v) -> builder.header(k, v) }
        val ck = cookieHeader(host)
        if (ck.isNotEmpty()) builder.header("Cookie", ck)
        if (method == "POST") {
            builder.post((body ?: "").toRequestBody(JSON_MEDIA))
        } else {
            builder.get()
        }
        client.newCall(builder.build()).execute().use { resp ->
            storeCookies(host, resp.headers("Set-Cookie"))
            RawResp(
                status = resp.code,
                location = resp.header("Location"),
                body = resp.body?.string().orEmpty()
            )
        }
    }

    private suspend fun api(path: String, bodyStr: String? = null, sessionToken: String? = null): Pair<Int, JsonObject> {
        val rand = rand13()
        val headers = linkedMapOf(
            "requestsitedomain" to DOMAIN,
            "requestid" to requestId(),
            "rand" to rand,
            "token" to (if (bodyStr == null) "" else signToken(bodyStr, rand)),
            "sessiontoken" to (sessionToken ?: "")
        )
        if (bodyStr != null) headers["Content-Type"] = "application/json"
        val res = req(
            host = DOMAIN,
            path = "/api$path",
            method = if (bodyStr == null) "GET" else "POST",
            headers = headers,
            body = bodyStr
        )
        val obj = runCatching { json.parseToJsonElement(res.body).jsonObject }.getOrElse { JsonObject(emptyMap()) }
        return res.status to obj
    }

    suspend fun loginAndPrepare(username: String, password: String): EcardSession {
        val ts = System.currentTimeMillis()
        val userB64 = Base64.encodeToString("$username|$ts".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val pwdB64 = Base64.encodeToString("$password|$ts".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val encUser = SM2Crypto.encryptHex(userB64.toByteArray(Charsets.UTF_8), SM2_PUBLIC_KEY)
        val encPwd = SM2Crypto.encryptHex(pwdB64.toByteArray(Charsets.UTF_8), SM2_PUBLIC_KEY)

        // [1] POST /oauth2.0/loginSubmit
        val loginBody = """{"userName":"$encUser","pwd":"$encPwd","service":"https://$DOMAIN"}"""
        val r1 = req(
            host = SSO_HOST,
            path = "/oauth2.0/loginSubmit",
            method = "POST",
            headers = mapOf("Content-Type" to "application/json", "Referer" to "https://$DOMAIN/"),
            body = loginBody
        )
        val r1Obj = runCatching { json.parseToJsonElement(r1.body).jsonObject }.getOrNull()
        val r1Code = r1Obj?.str("code")
        if (!r1Code.isNullOrEmpty() && r1Code != "00000000" && r1Code != "0") {
            val msg = r1Obj.str("message") ?: r1Obj.str("msg") ?: "学号或密码错误（$r1Code）"
            throw EcardException(msg)
        }

        // [2] GET /oauth2.0/authorize (不跟随 302)
        val serviceEnc = urlEnc("https://$DOMAIN?ssoType=true")
        val redirectUri = "https://$DOMAIN:443/api/user/ssoRedirect.do?service=$serviceEnc"
        val q = "redirect_uri=${urlEnc(redirectUri)}&redirect_uri_domain=$DOMAIN&h5LoginUri=SL200000"
        val r2 = req(host = SSO_HOST, path = "/oauth2.0/authorize?$q", headers = mapOf("Referer" to "https://$DOMAIN/"))
        val loc2 = r2.location
        if (r2.status != 302 || loc2.isNullOrEmpty()) {
            throw EcardException("登录未通过，请检查学号或一卡通密码")
        }
        val code = parseQueryParam(loc2, "code")
            ?: throw EcardException("登录未返回授权码，请重试")

        // [3] GET /api/user/ssoRedirect.do
        val r3 = req(
            host = DOMAIN,
            path = "/api/user/ssoRedirect.do?service=$serviceEnc&code=${urlEnc(code)}",
            headers = mapOf("Referer" to "https://$DOMAIN/")
        )
        val loc3 = r3.location
        if (r3.status != 302 || loc3.isNullOrEmpty()) {
            throw EcardException("一卡通会话建立失败")
        }
        val urlData = runCatching { URI(loc3).rawQuery.orEmpty() }.getOrDefault("")

        // [4] POST /api/pageService/firstInterFace
        val fiBody =
            """{"domain":"$DOMAIN","isPayReturn":null,"merSwicthKeyArray":["payment_others","student_loan_remind"],"ssoType":"true","url_data":"${escapeJson(urlData)}"}"""
        val (_, fiObj) = api("/pageService/firstInterFace", fiBody)
        val sessionToken = fiObj.str("sessionToken")
            ?: throw EcardException("获取一卡通会话令牌失败")
        val merchantId = fiObj.int("current_merchant_id")
            ?: throw EcardException("获取商户信息失败")

        // [5] GET /api/user/getUserBaseInfo
        val (_, ubObj) = api("/user/getUserBaseInfo", null, sessionToken)
        val userInfoId = ubObj.int("userInfoId")
            ?: (ubObj["data_json"] as? JsonObject)?.int("userInfoId")
            ?: (ubObj["datajson"] as? JsonObject)?.int("userInfoId")
            ?: throw EcardException("获取用户信息失败")

        // [6] POST /api/rechargeMobileService/typeList
        val tlBody = """{"merchantId":$merchantId,"userInfoId":$userInfoId}"""
        val (_, tlObj) = api("/rechargeMobileService/typeList", tlBody, sessionToken)
        val types = (tlObj["datajson"] as? JsonArray) ?: (tlObj["data_json"] as? JsonArray)
        if (types == null || types.isEmpty()) throw EcardException("获取充值业务类型失败")
        val elecType = types.mapNotNull { it as? JsonObject }
            .firstOrNull { it.str("rechTypeName") == "电费充值" }
            ?: (types.firstOrNull() as? JsonObject)
            ?: throw EcardException("未找到电费查询入口")
        val rechTypeId = elecType.int("id") ?: throw EcardException("电费业务 ID 缺失")

        // [7] POST /api/rechargeMobileService/merMapList
        val mlBody = """{"merchantId":$merchantId,"rechTypeId":$rechTypeId}"""
        val (_, mlObj) = api("/rechargeMobileService/merMapList", mlBody, sessionToken)
        val groups = (mlObj["datajson"] as? JsonObject) ?: (mlObj["data_json"] as? JsonObject)
            ?: throw EcardException("获取电费商户配置失败")
        val firstKey = groups.keys.sorted().firstOrNull() ?: throw EcardException("电费商户列表为空")
        val firstArr = groups[firstKey] as? JsonArray ?: throw EcardException("电费商户格式异常")
        val billMobile = (firstArr.firstOrNull() as? JsonObject)?.get("rechBillMobile") as? JsonObject
            ?: throw EcardException("电费商户明细缺失")
        val rechMerMapId = billMobile.int("id") ?: throw EcardException("电费商户映射 ID 缺失")

        return EcardSession(
            sessionToken = sessionToken,
            merchantId = merchantId,
            userInfoId = userInfoId,
            rechMerMapId = rechMerMapId,
            cookies = jar.mapValues { it.value.toMap() }
        )
    }

    suspend fun queryElectricity(session: EcardSession, room: String): ElectricityReading {
        val trimmed = room.trim()
        if (trimmed.isEmpty()) throw EcardException("请先设置宿舍号（如 1-101）", isRoomNotFound = true)

        val body =
            """{"merchantId":${session.merchantId},"userInfoId":${session.userInfoId},"rechMerMapId":${session.rechMerMapId},"custRechNo":"${escapeJson(trimmed)}"}"""
        val (status, obj) = api("/rechargeMobileService/selectAndCheckOrder", body, session.sessionToken)
        val code = obj.str("code").orEmpty()
        val dataObj = (obj["datajson"] as? JsonObject) ?: (obj["data_json"] as? JsonObject)
        val deviceInfo = dataObj?.get("deviceInfo") as? JsonArray
        val first = deviceInfo?.firstOrNull() as? JsonObject
        val unitValue = first?.str("unitValue")?.trim().orEmpty()
        if (unitValue.isNotEmpty()) {
            val nameValue = first?.str("nameValue")?.trim().orEmpty()
            val unitTitle = first?.str("unitTitle")?.trim().orEmpty().ifEmpty { "剩余电量" }
            val displayName = nameValue.ifEmpty { trimmed }
            return ElectricityReading(
                roomNo = trimmed,
                roomDisplayName = displayName,
                unitTitle = unitTitle,
                remainingText = unitValue,
                updatedAtMillis = System.currentTimeMillis()
            )
        }

        if (code == "E99999") {
            throw EcardException("未查询到宿舍「$trimmed」的电量信息，请检查宿舍号格式（如 1-101）", isRoomNotFound = true)
        }
        if (status == 401 || code.contains("session", ignoreCase = true) || code.contains("login", ignoreCase = true)) {
            throw EcardException("一卡通会话已失效", isSessionExpired = true)
        }
        val msg = obj.str("message")?.trim().orEmpty()
        if (msg.isNotEmpty()) {
            val expired = msg.contains("登录") || msg.contains("会话") || msg.contains("超时")
            throw EcardException(msg, isSessionExpired = expired)
        }
        throw EcardException("未查询到宿舍「$trimmed」的电量信息", isRoomNotFound = true)
    }

    private fun parseQueryParam(url: String, key: String): String? {
        val q = runCatching { URI(url).rawQuery }.getOrNull() ?: return null
        return q.split('&')
            .mapNotNull { part ->
                val idx = part.indexOf('=')
                if (idx <= 0) null else part.substring(0, idx) to part.substring(idx + 1)
            }
            .firstOrNull { it.first == key }
            ?.second
    }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { !it.isString || it.content != "null" }?.content

    private fun JsonObject.int(key: String): Int? =
        (this[key] as? JsonPrimitive)?.let { it.intOrNull ?: it.content.toIntOrNull() }
}
