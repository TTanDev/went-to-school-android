package com.ttandev.wenttoschool.academic

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.ttandev.wenttoschool.core.AppLog
import com.ttandev.wenttoschool.core.SecurePrefs
import com.ttandev.wenttoschool.widget.CourseGlanceWidget
import com.ttandev.wenttoschool.widget.CourseMediumGlanceWidget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class AcademicUiState(
    val timetable: Timetable? = null,
    val grades: AcademicGrades? = null,
    val exams: ExamSchedule? = null,
    val isRefreshingTimetable: Boolean = false,
    val isRefreshingGrades: Boolean = false,
    val isRefreshingExams: Boolean = false,
    val isRefreshingAll: Boolean = false,
    val isRefreshingSilently: Boolean = false,
    val refreshResultMessage: String? = null,
    val savedUsername: String = "",
    val silentRefresh: Boolean = true,
    val appearance: AppAppearance = AppAppearance.SYSTEM,
    val widgetMode: Int = 0,
    val showStudentLevelCard: Boolean = true,
    val isFirstMondayAuto: Boolean = true,
    val autoFirstMonday: LocalDate? = null,
    val courseCustomizations: Map<String, CourseCustomization> = emptyMap(),
    val errorMessage: String? = null
) {
    val isLoggedIn: Boolean get() = savedUsername.isNotEmpty()
}

class AcademicStore(private val appContext: Context) {
    private val prefs = appContext.getSharedPreferences("wts_academic", Context.MODE_PRIVATE)
    private val secure = SecurePrefs(appContext)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val client = JwxtClient()
    private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var historyTermsCache: List<JwxtDropOption>? =
        prefs.getString("history_terms_json", null)?.let {
            runCatching { json.decodeFromString<List<JwxtDropOption>>(it) }.getOrNull()
        }
    private val historyTimetableCache = java.util.concurrent.ConcurrentHashMap<String, HistoryTimetable>().apply {
        prefs.getString("history_timetables_json", null)?.let { raw ->
            runCatching { json.decodeFromString<Map<String, HistoryTimetable>>(raw) }.getOrNull()?.let(::putAll)
        }
    }

    private val _state = MutableStateFlow(loadInitial())
    val state: StateFlow<AcademicUiState> = _state.asStateFlow()

    private fun loadInitial(): AcademicUiState {
        var timetable = prefs.getString("timetable_json", null)?.let {
            runCatching { json.decodeFromString<Timetable>(it) }.getOrNull()
        }
        val grades = prefs.getString("grades_json", null)?.let {
            runCatching { json.decodeFromString<AcademicGrades>(it) }.getOrNull()
        }
        val exams = prefs.getString("exams_json", null)?.let {
            runCatching { json.decodeFromString<ExamSchedule>(it) }.getOrNull()
        }
        val username = secure.getSecret("jwxt_user").orEmpty()
        val silent = prefs.getBoolean("silent_refresh", true)
        val appearance = AppAppearance.fromValue(prefs.getInt("appearance", 0))
        val widgetMode = prefs.getInt("widget_mode", 0).coerceIn(0, 2)
        val showLevelCard = prefs.getBoolean("show_student_level_card", true)
        val courseCustomizations = CourseCustomizationStore.loadFromPrefs(prefs)
        val autoMonday = timetable?.let { defaultFirstMonday(it.xn, it.xq) }
        val override = timetable?.let { firstMondayOverride(it.term) }
        val isAuto = override == null
        if (timetable != null && isAuto && autoMonday != null && timetable.firstMondayEpochDay != autoMonday.toEpochDay()) {
            timetable = timetable.copy(firstMondayEpochDay = autoMonday.toEpochDay())
            prefs.edit().putString("timetable_json", json.encodeToString(timetable)).apply()
        }
        return AcademicUiState(
            timetable = timetable,
            grades = grades,
            exams = exams,
            savedUsername = username,
            silentRefresh = silent,
            appearance = appearance,
            widgetMode = widgetMode,
            showStudentLevelCard = showLevelCard,
            isFirstMondayAuto = isAuto,
            autoFirstMonday = autoMonday,
            courseCustomizations = courseCustomizations
        )
    }

    private fun firstMondayOverride(term: String): Long? {
        val savedTerm = prefs.getString("first_monday_override_term", null)
        if (savedTerm != term || !prefs.contains("first_monday_override_day")) return null
        return prefs.getLong("first_monday_override_day", 0L)
    }

    fun setShowStudentLevelCard(enabled: Boolean) {
        prefs.edit().putBoolean("show_student_level_card", enabled).apply()
        _state.value = _state.value.copy(showStudentLevelCard = enabled)
    }

    fun updateFirstMonday(date: LocalDate) {
        val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val current = _state.value.timetable ?: return
        prefs.edit()
            .putString("first_monday_override_term", current.term)
            .putLong("first_monday_override_day", monday.toEpochDay())
            .apply()
        val updated = current.copy(firstMondayEpochDay = monday.toEpochDay())
        saveTimetable(updated, isAuto = false)
    }

    fun resetFirstMondayToAuto() {
        val current = _state.value.timetable ?: return
        prefs.edit()
            .remove("first_monday_override_term")
            .remove("first_monday_override_day")
            .apply()
        val autoMonday = defaultFirstMonday(current.xn, current.xq)
        val updated = current.copy(firstMondayEpochDay = autoMonday.toEpochDay())
        saveTimetable(updated, isAuto = true)
    }

    fun savedPassword(): String = secure.getSecret("jwxt_pass").orEmpty()

    // 教务记住密码（独立于当前登录态，退出登录后仍可在登录页自动回填）
    fun isRememberPassword(): Boolean = prefs.getBoolean("jwxt_remember_password", true)

    fun rememberedUsername(): String =
        if (isRememberPassword()) secure.getSecret("jwxt_remembered_user").orEmpty() else ""

    fun rememberedPassword(): String =
        if (isRememberPassword()) secure.getSecret("jwxt_remembered_pass").orEmpty() else ""

    fun saveRememberedCredential(username: String, password: String) {
        prefs.edit().putBoolean("jwxt_remember_password", true).apply()
        secure.putSecret("jwxt_remembered_user", username.trim())
        secure.putSecret("jwxt_remembered_pass", password)
    }

    fun clearRememberedCredential() {
        prefs.edit().putBoolean("jwxt_remember_password", false).apply()
        secure.putSecret("jwxt_remembered_user", null)
        secure.putSecret("jwxt_remembered_pass", null)
    }

    fun setAppearance(appearance: AppAppearance) {
        prefs.edit().putInt("appearance", appearance.value).apply()
        _state.value = _state.value.copy(appearance = appearance)
    }

    fun setWidgetMode(mode: Int) {
        val clamped = mode.coerceIn(0, 2)
        prefs.edit().putInt("widget_mode", clamped).apply()
        _state.value = _state.value.copy(widgetMode = clamped)
        widgetScope.launch {
            runCatching { CourseGlanceWidget().updateAll(appContext) }
            runCatching { CourseMediumGlanceWidget().updateAll(appContext) }
        }
    }

    fun setCourseColor(courseName: String, colorArgb: Int?) {
        updateCourseCustomization(courseName) { it.copy(colorArgb = colorArgb) }
    }

    fun setCourseAliases(courseName: String, displayName: String, roomAliases: Map<String, String>) {
        val d = displayName.trim().takeIf { it.isNotEmpty() }
        val normalized = roomAliases
            .mapValues { (_, value) -> value.trim() }
            .filterValues { it.isNotEmpty() }
        updateCourseCustomization(courseName) {
            it.copy(displayName = d, roomAliases = normalized, roomName = null)
        }
    }

    fun resetCourseCustomization(courseName: String) {
        val before = _state.value.courseCustomizations[courseName]
        if (before == null) return
        val map = _state.value.courseCustomizations.toMutableMap()
        map.remove(courseName)
        CourseCustomizationStore.saveToPrefs(prefs, map)
        _state.value = _state.value.copy(courseCustomizations = map)
        if (!before.displayName.isNullOrBlank() || !before.roomName.isNullOrBlank() || before.normalizedRoomAliases.isNotEmpty()) {
            refreshCourseWidgets()
        }
    }

    private fun updateCourseCustomization(
        courseName: String,
        transform: (CourseCustomization) -> CourseCustomization
    ) {
        val current = _state.value.courseCustomizations[courseName] ?: CourseCustomization()
        val updated = transform(current)
        if (updated == current) return
        val map = _state.value.courseCustomizations.toMutableMap()
        if (updated.isCustomized) {
            map[courseName] = updated
        } else {
            map.remove(courseName)
        }
        CourseCustomizationStore.saveToPrefs(prefs, map)
        _state.value = _state.value.copy(courseCustomizations = map)
        val aliasesChanged = current.displayName != updated.displayName ||
            current.roomName != updated.roomName ||
            current.roomAliases != updated.roomAliases
        if (aliasesChanged) {
            refreshCourseWidgets()
        }
    }

    private fun refreshCourseWidgets() {
        widgetScope.launch {
            runCatching { CourseGlanceWidget().updateAll(appContext) }
            runCatching { CourseMediumGlanceWidget().updateAll(appContext) }
            runCatching { com.ttandev.wenttoschool.widget.CourseWidgetScheduler.scheduleNext(appContext) }
        }
    }

    fun setSilentRefresh(enabled: Boolean) {
        prefs.edit().putBoolean("silent_refresh", enabled).apply()
        _state.value = _state.value.copy(silentRefresh = enabled)
    }

    fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }

    fun clearRefreshResult() {
        _state.value = _state.value.copy(refreshResultMessage = null)
    }

    suspend fun loginAndFetch(username: String, password: String): Result<Unit> {
        val u = username.trim()
        if (u.isEmpty() || password.isEmpty()) {
            return Result.failure(IllegalArgumentException("请输入学号和密码"))
        }
        _state.value = _state.value.copy(isRefreshingTimetable = true, errorMessage = null)
        return try {
            val res = client.fetchTimetable(u, password)
            secure.putSecret("jwxt_user", u)
            secure.putSecret("jwxt_pass", password)
            val overrideDay = firstMondayOverride(res.term)
            val prev = _state.value.timetable
            val sameStudent = prev?.studentNo == res.studentNo
            val timetable = Timetable(
                term = res.term,
                studentName = res.studentName,
                studentNo = res.studentNo,
                className = res.className,
                firstMondayEpochDay = overrideDay ?: defaultFirstMonday(res.xn, res.xq).toEpochDay(),
                slots = res.slots,
                updatedAtMillis = System.currentTimeMillis(),
                xn = res.xn,
                xq = res.xq,
                enrollmentDate = res.enrollmentDate ?: if (sameStudent) prev?.enrollmentDate else null,
                gender = res.gender ?: if (sameStudent) prev?.gender else null,
                birthday = res.birthday ?: if (sameStudent) prev?.birthday else null
            )
            saveTimetable(timetable, isAuto = overrideDay == null)
            clearHistoryTimetableCache()
            _state.value = _state.value.copy(savedUsername = u, isRefreshingTimetable = false)
            AppLog.i("教务课表同步成功", "${res.term} · ${res.slots.size} 条课程")
            Result.success(Unit)
        } catch (e: Exception) {
            val msg = e.message ?: "教务同步失败"
            AppLog.e("教务课表同步失败", msg)
            _state.value = _state.value.copy(isRefreshingTimetable = false, errorMessage = msg)
            Result.failure(e)
        }
    }

    /**
     * 静默刷新课表：与宿舍电费、趣智校园余额共用同一条静默刷新通道，
     * 失败时不弹提示、不改错误态，只更新本地课表与小组件。
     */
    suspend fun refreshTimetableSilently() {
        val cur = _state.value
        if (!cur.silentRefresh || cur.savedUsername.isEmpty()) return
        if (cur.isRefreshingTimetable || cur.isRefreshingAll || cur.isRefreshingSilently) return
        val password = savedPassword()
        if (password.isEmpty()) return
        _state.value = _state.value.copy(isRefreshingSilently = true)
        try {
            val res = client.fetchTimetable(cur.savedUsername, password)
            val overrideDay = firstMondayOverride(res.term)
            val prev = _state.value.timetable
            val sameStudent = prev?.studentNo == res.studentNo
            val timetable = Timetable(
                term = res.term,
                studentName = res.studentName,
                studentNo = res.studentNo,
                className = res.className,
                firstMondayEpochDay = overrideDay ?: defaultFirstMonday(res.xn, res.xq).toEpochDay(),
                slots = res.slots,
                updatedAtMillis = System.currentTimeMillis(),
                xn = res.xn,
                xq = res.xq,
                enrollmentDate = res.enrollmentDate ?: if (sameStudent) prev?.enrollmentDate else null,
                gender = res.gender ?: if (sameStudent) prev?.gender else null,
                birthday = res.birthday ?: if (sameStudent) prev?.birthday else null
            )
            saveTimetable(timetable, isAuto = overrideDay == null)
            AppLog.i("课表静默刷新完成", "${res.term} · ${res.slots.size} 条课程")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.w("课表静默刷新失败", e.message ?: "未知错误")
        } finally {
            _state.value = _state.value.copy(isRefreshingSilently = false)
        }
    }

    suspend fun refreshTimetable(): Result<Unit> {
        val u = _state.value.savedUsername
        val p = savedPassword()
        if (u.isEmpty() || p.isEmpty()) return Result.failure(IllegalStateException("请先登录教务账号"))
        return loginAndFetch(u, p)
    }

    suspend fun refreshGrades(): Result<Unit> {
        val u = _state.value.savedUsername
        val p = savedPassword()
        if (u.isEmpty() || p.isEmpty()) return Result.failure(IllegalStateException("请先登录教务账号"))
        _state.value = _state.value.copy(isRefreshingGrades = true, errorMessage = null)
        return try {
            val grades = client.fetchGrades(u, p)
            prefs.edit().putString("grades_json", json.encodeToString(grades)).apply()
            _state.value = _state.value.copy(grades = grades, isRefreshingGrades = false)
            AppLog.i("学业成绩同步成功", "${grades.terms.size} 个学期 · ${grades.allCourses.size} 门课程")
            Result.success(Unit)
        } catch (e: Exception) {
            val msg = e.message ?: "学业成绩刷新失败"
            AppLog.e("学业成绩刷新失败", msg)
            _state.value = _state.value.copy(isRefreshingGrades = false, errorMessage = msg)
            Result.failure(e)
        }
    }

    suspend fun refreshExams(termCode: String? = null): Result<Unit> {
        val u = _state.value.savedUsername
        val p = savedPassword()
        if (u.isEmpty() || p.isEmpty()) return Result.failure(IllegalStateException("请先登录教务账号"))
        _state.value = _state.value.copy(isRefreshingExams = true, errorMessage = null)
        return try {
            val (availableTerms, fetchedTerm) = client.fetchExams(u, p, termCode)
            val existingTerms = _state.value.exams?.terms.orEmpty().toMutableList()
            if (fetchedTerm != null) {
                existingTerms.removeAll { it.xnxq == fetchedTerm.xnxq }
                existingTerms.add(fetchedTerm)
            }
            val schedule = ExamSchedule(
                availableTerms = availableTerms,
                terms = existingTerms.sortedByDescending { it.xnxq },
                updatedAtMillis = System.currentTimeMillis()
            )
            prefs.edit().putString("exams_json", json.encodeToString(schedule)).apply()
            _state.value = _state.value.copy(exams = schedule, isRefreshingExams = false)
            AppLog.i("考试安排同步成功", "${fetchedTerm?.termName ?: "无已发布考试"}")
            Result.success(Unit)
        } catch (e: Exception) {
            val msg = e.message ?: "考试安排刷新失败"
            AppLog.e("考试安排刷新失败", msg)
            _state.value = _state.value.copy(isRefreshingExams = false, errorMessage = msg)
            Result.failure(e)
        }
    }

    suspend fun refreshAll(): Result<Unit> {
        if (_state.value.isRefreshingAll) return Result.success(Unit)
        _state.value = _state.value.copy(isRefreshingAll = true, refreshResultMessage = null)
        val oldSlots = _state.value.timetable?.slots
        val lines = mutableListOf<String>()
        var outcome: Result<Unit> = Result.success(Unit)
        try {
            // 1. 课表及变动对比
            val r1 = refreshTimetable()
            outcome = r1
            if (r1.isSuccess) {
                val newSlots = _state.value.timetable?.slots.orEmpty()
                if (oldSlots == null) {
                    lines.add("课表：已导入（共 ${newSlots.size} 条课程）")
                } else {
                    val oldIds = oldSlots.map { it.id }.toSet()
                    val newIds = newSlots.map { it.id }.toSet()
                    val added = (newIds - oldIds).size
                    val removed = (oldIds - newIds).size
                    if (added == 0 && removed == 0) {
                        lines.add("课表：已是最新，无变化")
                    } else {
                        lines.add("课表：已更新（新增 $added 条，变动/移除 $removed 条）")
                    }
                }
            } else {
                lines.add("课表：刷新失败（${r1.exceptionOrNull()?.message ?: "未知错误"}）")
            }

            if (r1.isFailure && isConnectivityFailure(r1.exceptionOrNull())) {
                lines.add("成绩：未刷新（教务系统无法连接）")
                lines.add("考试：未刷新（教务系统无法连接）")
            } else {
                // 2. 学业成绩
                val r2 = refreshGrades()
                if (r2.isSuccess) {
                    val count = _state.value.grades?.allCourses?.size ?: 0
                    lines.add("成绩：已更新（共 $count 门课程）")
                } else {
                    lines.add("成绩：获取失败（${r2.exceptionOrNull()?.message ?: "未知错误"}）")
                }

                // 3. 考试安排
                val r3 = refreshExams()
                if (r3.isSuccess) {
                    val count = _state.value.exams?.latestTerm?.allEntriesSorted?.size ?: 0
                    lines.add("考试：已更新（最新学期共 $count 门）")
                } else {
                    lines.add("考试：获取失败（${r3.exceptionOrNull()?.message ?: "未知错误"}）")
                }
            }

            return outcome
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            lines.add("刷新已中断：${e.message ?: "未知错误"}")
            return Result.failure(e)
        } finally {
            _state.value = _state.value.copy(
                isRefreshingAll = false,
                isRefreshingTimetable = false,
                isRefreshingGrades = false,
                isRefreshingExams = false,
                errorMessage = null,
                refreshResultMessage = lines.takeIf { it.isNotEmpty() }?.joinToString("\n")
            )
        }
    }

    suspend fun fetchHistoryTimetableTerms(): Result<List<JwxtDropOption>> {
        historyTermsCache?.let { return Result.success(it) }
        val username = _state.value.savedUsername
        val password = savedPassword()
        if (username.isEmpty() || password.isEmpty()) {
            return Result.failure(JwxtException("请先登录教务账号"))
        }
        return runCatching { client.fetchHistoryTerms(username, password) }
            .onSuccess {
                historyTermsCache = it
                prefs.edit().putString("history_terms_json", json.encodeToString(it)).apply()
            }
            .onFailure { AppLog.w("历史学期列表获取失败", it.message ?: "未知错误") }
    }

    suspend fun fetchHistoryTimetable(termCode: String, termName: String): Result<HistoryTimetable> {
        historyTimetableCache[termCode]?.let { return Result.success(it) }
        val username = _state.value.savedUsername
        val password = savedPassword()
        if (username.isEmpty() || password.isEmpty()) {
            return Result.failure(JwxtException("请先登录教务账号"))
        }
        return runCatching { client.fetchHistoryTimetable(username, password, termCode, termName) }
            .onSuccess {
                historyTimetableCache[termCode] = it
                prefs.edit()
                    .putString(
                        "history_timetables_json",
                        json.encodeToString<Map<String, HistoryTimetable>>(historyTimetableCache.toMap())
                    )
                    .apply()
            }
            .onFailure { AppLog.w("历史课表获取失败", "${termName}：${it.message ?: "未知错误"}") }
    }

    private fun isConnectivityFailure(error: Throwable?): Boolean {
        var current = error
        while (current != null) {
            if (current is ConnectException ||
                current is SocketTimeoutException ||
                current is UnknownHostException
            ) return true
            current = current.cause
        }
        return false
    }

    private suspend fun <T> emptyClassroomCall(block: suspend (String, String) -> T): Result<T> {
        val username = _state.value.savedUsername
        val password = savedPassword()
        if (username.isEmpty() || password.isEmpty()) {
            return Result.failure(JwxtException("请先登录教务账号"))
        }
        return runCatching { block(username, password) }
            .onFailure { AppLog.w("空教室查询失败", it.message ?: "未知错误") }
    }

    suspend fun fetchEmptyClassroomTerms(): Result<List<JwxtDropOption>> =
        emptyClassroomCall { u, p -> client.fetchEmptyClassroomTerms(u, p) }

    suspend fun fetchEmptyClassroomCampuses(): Result<List<JwxtDropOption>> =
        emptyClassroomCall { u, p -> client.fetchEmptyClassroomCampuses(u, p) }

    suspend fun fetchEmptyClassroomBuildings(campusCode: String): Result<List<JwxtDropOption>> =
        emptyClassroomCall { u, p -> client.fetchEmptyClassroomBuildings(u, p, campusCode) }

    suspend fun fetchEmptyClassroomRooms(campusCode: String, buildingCode: String): Result<List<JwxtDropOption>> =
        emptyClassroomCall { u, p -> client.fetchEmptyClassroomRooms(u, p, campusCode, buildingCode) }

    suspend fun fetchEmptyClassroomSchedule(
        termCode: String,
        campusCode: String,
        buildingCode: String,
        roomCode: String
    ): Result<EmptyClassroomRoom> =
        emptyClassroomCall { u, p ->
            client.fetchEmptyClassroomSchedule(u, p, termCode, campusCode, buildingCode, roomCode)
        }

    private fun clearHistoryTimetableCache() {
        historyTermsCache = null
        historyTimetableCache.clear()
        prefs.edit()
            .remove("history_terms_json")
            .remove("history_timetables_json")
            .apply()
    }

    fun logout() {
        client.resetSession()
        clearHistoryTimetableCache()
        secure.putSecret("jwxt_user", null)
        secure.putSecret("jwxt_pass", null)
        prefs.edit()
            .remove("timetable_json")
            .remove("grades_json")
            .remove("exams_json")
            .apply()
        _state.value = _state.value.copy(
            timetable = null,
            grades = null,
            exams = null,
            savedUsername = "",
            errorMessage = null
        )
    }

    private fun saveTimetable(timetable: Timetable, isAuto: Boolean) {
        prefs.edit().putString("timetable_json", json.encodeToString(timetable)).apply()
        _state.value = _state.value.copy(
            timetable = timetable,
            isFirstMondayAuto = isAuto,
            autoFirstMonday = defaultFirstMonday(timetable.xn, timetable.xq)
        )
        widgetScope.launch {
            runCatching { CourseGlanceWidget().updateAll(appContext) }
            runCatching { CourseMediumGlanceWidget().updateAll(appContext) }
            com.ttandev.wenttoschool.widget.CourseWidgetScheduler.scheduleNext(appContext)
        }
    }

    /**
     * 默认开学第一周周一：
     * - 第一学期（xq != "1"）：当年 9 月 1 日及之后的第一个周一
     * - 第二学期（xq == "1"）：次年 2 月 20 日及之后的第一个周一
     */
    fun defaultFirstMonday(xn: String?, xq: String?): LocalDate {
        val year = xn?.toIntOrNull() ?: LocalDate.now().year
        val anchor = if (xq == "1") {
            LocalDate.of(year + 1, 2, 20)
        } else {
            LocalDate.of(year, 9, 1)
        }
        return anchor.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY))
    }
}
