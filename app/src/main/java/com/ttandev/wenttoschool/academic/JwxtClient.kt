package com.ttandev.wenttoschool.academic

import android.util.Base64
import com.ttandev.wenttoschool.core.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class JwxtResult(
    val studentNo: String,
    val studentName: String,
    val className: String,
    val term: String,
    val xn: String,
    val xq: String,
    val slots: List<ClassSlot>,
    val enrollmentDate: String? = null,
    val gender: String? = null,
    val birthday: String? = null
)

class JwxtException(message: String) : Exception(message)

/**
 * 青果教务客户端：同一 Cookie 会话支撑课表、学业成绩与考试安排抓取。
 */
class JwxtClient {
    companion object {
        const val BASE_URL = "https://jwxt.gxzzzy.cn"
        private const val UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    }

    private val cookieStore = ConcurrentHashMap<String, MutableList<Cookie>>()
    private val cookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val list = cookieStore.getOrPut(url.host) { mutableListOf() }
            synchronized(list) {
                for (cookie in cookies) {
                    list.removeAll { it.name == cookie.name && it.path == cookie.path }
                    list.add(cookie)
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val list = cookieStore[url.host] ?: return emptyList()
            val now = System.currentTimeMillis()
            synchronized(list) {
                list.removeAll { it.expiresAt < now }
                return list.toList()
            }
        }
    }

    private val client = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    @Volatile
    private var loggedInUsername: String? = null

    private val hasCookies: Boolean
        get() = cookieStore["jwxt.gxzzzy.cn"]?.isNotEmpty() == true

    fun resetSession() {
        loggedInUsername = null
        cookieStore.clear()
    }

    suspend fun login(username: String, password: String) = withContext(Dispatchers.IO) {
        resetSession()
        val sid = openLoginPage()
        val desKey = getText("/frame/homepage?method=getTempDeskey").trim()
        if (desKey.isEmpty()) throw JwxtException("教务系统未返回加密密钥，可能已改版")
        val timestamp = getText("/frame/homepage?method=getTempNowtime").trim()

        val rand = ""
        val encPassword = md5Hex(md5Hex(password) + md5Hex(rand))
        val encUser = Base64.encodeToString("$username;;$sid".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

        val rawParams = "_u$rand=$encUser" +
            "&_p$rand=$encPassword" +
            "&randnumber=$rand" +
            "&isPasswordPolicy=1" +
            "&txt_mm_expression=&txt_mm_length=&txt_mm_userzh=" +
            "&hid_flag=1&hidlag=1&hid_dxyzm="

        val encParams = Base64.encodeToString(
            KingoDES.encrypt(rawParams, desKey).toByteArray(Charsets.UTF_8),
            Base64.NO_WRAP
        )
        val token = md5Hex(md5Hex(rawParams) + md5Hex(timestamp))

        val body = "params=${urlEncode(encParams)}" +
            "&token=$token" +
            "&timestamp=${urlEncode(timestamp)}" +
            "&deskey=&ssessionid=$sid"

        val loginData = send(
            method = "POST",
            path = "/cas/logon.action",
            body = body,
            referer = "$BASE_URL/cas/login.action",
            xhr = true
        )
        val loginText = JwxtGradesParser.decodeHtml(loginData)
        val obj = runCatching { json.parseToJsonElement(loginText).jsonObject }.getOrNull()
            ?: throw JwxtException("登录返回格式异常")
        val status = obj["status"]?.jsonPrimitive?.content.orEmpty()
        if (status != "200") {
            val msg = obj["message"]?.jsonPrimitive?.content ?: "账号或密码错误"
            throw JwxtException(msg)
        }
        loggedInUsername = username
    }

    private suspend fun ensureLoggedIn(username: String, password: String) {
        if (loggedInUsername != username || !hasCookies) {
            login(username, password)
        }
    }

    suspend fun fetchTimetable(username: String, password: String): JwxtResult = withContext(Dispatchers.IO) {
        ensureLoggedIn(username, password)
        try {
            fetchTimetableWithActiveSession(username)
        } catch (_: Exception) {
            login(username, password)
            fetchTimetableWithActiveSession(username)
        }
    }

    private fun fetchTimetableWithActiveSession(username: String): JwxtResult {
        val main = getText("/frame/home/js/SetMainInfo.jsp")
        val userCode = pick("G_USER_CODE", main).orEmpty()
        val xn = pick("_currentXn", main).orEmpty()
        val xq = pick("_currentXq", main) ?: "0"
        if (userCode.isEmpty()) throw JwxtException("登录态失效，请重试")

        val params = "xn=$xn&xq=$xq&xh=$userCode"
        val encoded = urlEncode(Base64.encodeToString(params.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
        val gridData = send(
            method = "GET",
            path = "/student/wsxk.xskcb10319.jsp?params=$encoded",
            referer = "$BASE_URL/student/xkjg.wdkb.jsp"
        )
        val parsed = JwxtParser.parse(JwxtGradesParser.decodeHtml(gridData))
        if (parsed.courses.isEmpty()) throw JwxtException("该学期没有查询到课程")

        val slots = parsed.courses.map { c ->
            ClassSlot(c.name, c.teacher, c.room, c.day, c.startPeriod, c.endPeriod, c.weeks)
        }
        val (enrollmentDate, gender, birthday) = fetchStudentBaseInfoWithActiveSession()
        return JwxtResult(
            studentNo = parsed.studentNo ?: username,
            studentName = parsed.studentName.orEmpty(),
            className = parsed.className.orEmpty(),
            term = pick("_xnxqDesc", main).orEmpty(),
            xn = xn,
            xq = xq,
            slots = slots,
            enrollmentDate = enrollmentDate,
            gender = gender,
            birthday = birthday
        )
    }

    // MARK: - 历史课表（学期列表复用考试学期下拉 + 指定学期课表接口）

    suspend fun fetchHistoryTerms(username: String, password: String): List<JwxtDropOption> = withContext(Dispatchers.IO) {
        ensureLoggedIn(username, password)
        try {
            fetchHistoryTermOptionsWithActiveSession()
        } catch (_: JwxtExamsParser.ParseException.InvalidSession) {
            login(username, password)
            fetchHistoryTermOptionsWithActiveSession()
        }
    }

    private fun fetchHistoryTermOptionsWithActiveSession(): List<JwxtDropOption> {
        val data = send(
            method = "POST",
            path = "/frame/droplist/getDropLists.action",
            body = "comboBoxName=Ms_COMMON_FBXNXQ&paramValue=xtdm%3Djw%26zxtdm%3D7%26kgmc%3Dkw_fbksap",
            referer = "$BASE_URL/",
            xhr = true
        )
        return decodeDropList(data).sortedByDescending { it.code }
    }

    suspend fun fetchHistoryTimetable(
        username: String,
        password: String,
        termCode: String,
        termName: String
    ): HistoryTimetable = withContext(Dispatchers.IO) {
        ensureLoggedIn(username, password)
        try {
            fetchHistoryTimetableWithActiveSession(termCode, termName)
        } catch (e: JwxtException) {
            val msg = e.message.orEmpty()
            if (msg.contains("没有查询到课程") || msg.contains("学期编码格式异常")) throw e
            login(username, password)
            fetchHistoryTimetableWithActiveSession(termCode, termName)
        } catch (_: Exception) {
            login(username, password)
            fetchHistoryTimetableWithActiveSession(termCode, termName)
        }
    }

    private fun fetchHistoryTimetableWithActiveSession(termCode: String, termName: String): HistoryTimetable {
        val main = getText("/frame/home/js/SetMainInfo.jsp")
        val userCode = pick("G_USER_CODE", main).orEmpty()
        if (userCode.isEmpty()) throw JwxtException("登录态失效，请重试")

        val xn = termCode.take(4)
        val xq = termCode.drop(4)
        if (xn.length != 4 || xq.isEmpty()) throw JwxtException("学期编码格式异常：$termCode")

        val params = "xn=$xn&xq=$xq&xh=$userCode"
        val encoded = urlEncode(Base64.encodeToString(params.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
        val gridData = send(
            method = "GET",
            path = "/student/wsxk.xskcb10319.jsp?params=$encoded",
            referer = "$BASE_URL/student/xkjg.wdkb.jsp"
        )
        val parsed = JwxtParser.parse(JwxtGradesParser.decodeHtml(gridData))
        if (parsed.courses.isEmpty()) throw JwxtException("该学期没有查询到课程")
        val slots = parsed.courses.map { c ->
            ClassSlot(c.name, c.teacher, c.room, c.day, c.startPeriod, c.endPeriod, c.weeks)
        }
        return HistoryTimetable(
            termCode = termCode,
            termName = termName,
            xn = xn,
            xq = xq,
            slots = slots,
            updatedAtMillis = System.currentTimeMillis()
        )
    }

    // MARK: - 查空教室（公共查询 → 分教室查看空闲周次/节次）

    private suspend fun <T> withSessionRetry(
        username: String,
        password: String,
        block: suspend () -> T
    ): T {
        ensureLoggedIn(username, password)
        return try {
            block()
        } catch (_: JwxtExamsParser.ParseException.InvalidSession) {
            login(username, password)
            block()
        }
    }

    private fun fetchEmptyClassroomDropList(
        comboBoxName: String,
        paramValue: String = "",
        isMultiple: Boolean = false
    ): List<JwxtDropOption> {
        val fields = mutableListOf(
            "comboBoxName" to comboBoxName,
            "paramValue" to paramValue,
            "isYXB" to "0",
            "isCDDW" to "0",
            "isSXQ" to "0",
            "isDJKSLB" to "0",
            "isZY" to "0"
        )
        if (isMultiple) fields.add("isMultiple" to "2")
        val body = fields.joinToString("&") { "${urlEncode(it.first)}=${urlEncode(it.second)}" }
        val data = send(
            method = "POST",
            path = "/frame/droplist/getDropLists.action",
            body = body,
            referer = "$BASE_URL/",
            xhr = true
        )
        return decodeDropList(data)
    }

    suspend fun fetchEmptyClassroomTerms(username: String, password: String): List<JwxtDropOption> = withContext(Dispatchers.IO) {
        withSessionRetry(username, password) {
            fetchEmptyClassroomDropList("Ms_KBBP_FBXQLLJXAP")
        }
    }

    suspend fun fetchEmptyClassroomCampuses(username: String, password: String): List<JwxtDropOption> = withContext(Dispatchers.IO) {
        withSessionRetry(username, password) {
            fetchEmptyClassroomDropList("MsSchoolArea")
        }
    }

    suspend fun fetchEmptyClassroomBuildings(
        username: String,
        password: String,
        campusCode: String
    ): List<JwxtDropOption> = withContext(Dispatchers.IO) {
        withSessionRetry(username, password) {
            fetchEmptyClassroomDropList("MsSchoolArea_LF", "ssxq=$campusCode", isMultiple = true)
        }
    }

    suspend fun fetchEmptyClassroomRooms(
        username: String,
        password: String,
        campusCode: String,
        buildingCode: String
    ): List<JwxtDropOption> = withContext(Dispatchers.IO) {
        withSessionRetry(username, password) {
            fetchEmptyClassroomDropList(
                "MsSchoolArea_LF_JS",
                "ssxq=$campusCode&ssjzw_m=$buildingCode",
                isMultiple = true
            )
        }
    }

    suspend fun fetchEmptyClassroomSchedule(
        username: String,
        password: String,
        termCode: String,
        campusCode: String,
        buildingCode: String,
        roomCode: String
    ): EmptyClassroomRoom = withContext(Dispatchers.IO) {
        withSessionRetry(username, password) {
            val parts = termCode.split(",", limit = 2)
            val xn = parts.getOrNull(0)?.trim().orEmpty()
            val xq = parts.getOrNull(1)?.trim() ?: "0"
            val year = xn.toIntOrNull() ?: throw JwxtException("学期编码格式异常：$termCode")
            val fields = listOf(
                "xn" to xn,
                "xn1" to (year + 1).toString(),
                "_xq" to if (xq == "0") "第一学期" else "第二学期",
                "xq_m" to xq,
                "xqskzs" to "18",
                "selXQ" to campusCode,
                "selLF" to buildingCode,
                "selJSI" to roomCode,
                "selJSLX" to "",
                "txtZC" to "",
                "jslx" to "",
                "lowlimit" to "",
                "rad_jc" to "0"
            )
            val body = fields.joinToString("&") { "${urlEncode(it.first)}=${urlEncode(it.second)}" }
            val data = send(
                method = "POST",
                path = "/kbbp/dykb.fjsickkxzcjc_data.jsp",
                body = body,
                referer = "$BASE_URL/kbbp/dykb.fjsickkxzcjc.html?menucode=SB12&bqflag=1",
                xhr = true
            )
            val html = JwxtGradesParser.decodeHtml(data)
            if (html.contains("cas/login.action") || html.contains("无效访问请求")) {
                throw JwxtExamsParser.ParseException.InvalidSession()
            }
            EmptyClassroomParser.parse(html)
        }
    }

    /** 复用当前教务 Cookie 拉取学籍基本信息（入学时间 / 性别 / 出生日期），异常时静默兜底 */
    private fun fetchStudentBaseInfoWithActiveSession(): Triple<String?, String?, String?> {
        return try {
            val data = send(
                method = "POST",
                path = "/STU_BaseInfoAction.do?hidOption=InitData&menucode_current=",
                body = "",
                referer = "$BASE_URL/student/stu.xsxj.xjda.jbxx.html",
                xhr = true
            )
            val xml = JwxtGradesParser.decodeHtml(data)
            val bd = Regex("<bdtime>([^<]*)</bdtime>").find(xml)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val xb = Regex("<xb>([^<]*)</xb>").find(xml)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val csrq = Regex("<csrq>([^<]*)</csrq>").find(xml)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            Triple(
                bd.ifEmpty { null },
                xb.ifEmpty { null },
                csrq.ifEmpty { null }
            )
        } catch (e: Exception) {
            AppLog.w("学籍基本信息拉取跳过", e.message ?: "未知错误")
            Triple(null, null, null)
        }
    }

    suspend fun fetchGrades(username: String, password: String): AcademicGrades = withContext(Dispatchers.IO) {
        ensureLoggedIn(username, password)
        try {
            fetchGradesWithActiveSession()
        } catch (_: JwxtGradesParser.ParseException.InvalidSession) {
            login(username, password)
            fetchGradesWithActiveSession()
        }
    }

    private fun fetchGradesWithActiveSession(): AcademicGrades {
        val data = send(
            method = "POST",
            path = "/student/xscj.stuckcj_data.jsp",
            body = "sjxz=sjxz1&ysyx=yxcj&zx=1&fx=0&wz=0",
            referer = "$BASE_URL/"
        )
        val html = JwxtGradesParser.decodeHtml(data)
        return try {
            JwxtGradesParser.parse(html)
        } catch (e: JwxtGradesParser.ParseException.ParseFailed) {
            AppLog.e("学业成绩解析失败", e.rawSnippet)
            throw e
        }
    }

    suspend fun fetchExams(
        username: String,
        password: String,
        termCode: String? = null
    ): Pair<List<JwxtDropOption>, ExamTerm?> = withContext(Dispatchers.IO) {
        ensureLoggedIn(username, password)
        try {
            fetchExamsWithActiveSession(termCode)
        } catch (_: JwxtExamsParser.ParseException.InvalidSession) {
            login(username, password)
            fetchExamsWithActiveSession(termCode)
        }
    }

    private fun fetchExamsWithActiveSession(termCode: String?): Pair<List<JwxtDropOption>, ExamTerm?> {
        val termsData = send(
            method = "POST",
            path = "/frame/droplist/getDropLists.action",
            body = "comboBoxName=Ms_COMMON_FBXNXQ&paramValue=xtdm%3Djw%26zxtdm%3D7%26kgmc%3Dkw_fbksap",
            referer = "$BASE_URL/",
            xhr = true
        )
        val availableTerms = decodeDropList(termsData).sortedByDescending { it.code }
        if (availableTerms.isEmpty()) return emptyList<JwxtDropOption>() to null

        val target = termCode?.let { code -> availableTerms.firstOrNull { it.code == code } }
            ?: availableTerms[0]

        val roundsData = send(
            method = "POST",
            path = "/frame/droplist/getDropLists.action",
            body = "comboBoxName=Ms_KSSW_FBKSLC&paramValue=xtdm%3Djw%26zxtdm%3D7%26kgmc%3Dkw_fbksap%26xnxq%3D${urlEncode(target.code)}",
            referer = "$BASE_URL/",
            xhr = true
        )
        val roundOptions = decodeDropList(roundsData)
        if (roundOptions.isEmpty()) {
            return availableTerms to ExamTerm(target.code, target.name, emptyList())
        }

        val xn = target.code.take(4)
        val xq = target.code.drop(4)
        if (xn.length != 4 || xq.isEmpty()) {
            throw JwxtException("学期编码格式异常：${target.code}")
        }

        val rounds = mutableListOf<ExamRound>()
        for (option in roundOptions) {
            val detailData = send(
                method = "POST",
                path = "/student/ksap.ksapb_date.jsp",
                body = "xn=${urlEncode(xn)}&xq=${urlEncode(xq)}&kslc=${urlEncode(option.code)}",
                referer = "$BASE_URL/"
            )
            try {
                rounds.add(JwxtExamsParser.parse(detailData, target.code, option.code, option.name))
            } catch (e: JwxtExamsParser.ParseException.ParseFailed) {
                AppLog.e("考试安排解析失败（${target.code}/${option.code}）", e.rawSnippet)
                throw e
            }
        }
        return availableTerms to ExamTerm(target.code, target.name, rounds)
    }

    private fun decodeDropList(data: ByteArray): List<JwxtDropOption> {
        val text = JwxtGradesParser.decodeHtml(data).trim()
        if (text.contains("无效访问请求") || text.contains("请重新登录") || text.contains("/cas/login") || text.startsWith("<")) {
            throw JwxtExamsParser.ParseException.InvalidSession()
        }
        return runCatching {
            json.decodeFromString<List<JwxtDropOption>>(text)
        }.getOrElse {
            AppLog.e("教务下拉列表解析失败", text.take(600))
            throw JwxtException("获取学期或考试轮次失败，返回格式异常")
        }
    }

    private fun openLoginPage(): String {
        val html = String(send("GET", "/cas/login.action"), Charsets.UTF_8)
        val sid = Regex("var\\s+_sessionid\\s*=\\s*\"([^\"]*)\"").find(html)?.groupValues?.getOrNull(1)
        if (sid.isNullOrEmpty()) throw JwxtException("无法连接教务系统")
        return sid
    }

    private fun pick(key: String, html: String): String? =
        Regex("var\\s+$key\\s*=\\s*'([^']*)'").find(html)?.groupValues?.getOrNull(1)

    private fun getText(path: String): String = JwxtGradesParser.decodeHtml(send("GET", path))

    private fun send(
        method: String,
        path: String,
        body: String? = null,
        referer: String? = null,
        xhr: Boolean = false
    ): ByteArray {
        val url = if (path.startsWith("http")) path else BASE_URL + path
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .header("Accept-Language", "zh-CN,zh;q=0.9")
        if (referer != null) builder.header("Referer", referer)
        if (xhr) builder.header("X-Requested-With", "XMLHttpRequest")
        if (method == "POST") {
            val reqBody = (body ?: "").toRequestBody("application/x-www-form-urlencoded; charset=utf-8".toMediaType())
            builder.post(reqBody)
        } else {
            builder.get()
        }
        client.newCall(builder.build()).execute().use { resp ->
            if (resp.code >= 400) throw JwxtException("教务系统返回 HTTP ${resp.code}")
            return resp.body?.bytes() ?: ByteArray(0)
        }
    }

    private fun md5Hex(s: String): String {
        val md = MessageDigest.getInstance("MD5")
        return md.digest(s.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    private fun urlEncode(s: String): String =
        URLEncoder.encode(s, "UTF-8").replace("+", "%20")
}
