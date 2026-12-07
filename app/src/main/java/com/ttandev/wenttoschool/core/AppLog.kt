package com.ttandev.wenttoschool.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LogLevel { INFO, WARN, ERROR }

data class LogEntry(
    val id: Long,
    val timestamp: Long,
    val level: LogLevel,
    val title: String,
    val detail: String = ""
)

object AppLog {
    private const val MAX_ENTRIES = 400
    private val lock = Any()
    private var nextId = 1L
    private val _entries = MutableStateFlow<List<LogEntry>>(emptyList())
    val entries: StateFlow<List<LogEntry>> = _entries.asStateFlow()

    fun i(title: String, detail: String = "") = append(LogLevel.INFO, title, detail)
    fun w(title: String, detail: String = "") = append(LogLevel.WARN, title, detail)
    fun e(title: String, detail: String = "") = append(LogLevel.ERROR, title, detail)

    private fun append(level: LogLevel, title: String, detail: String) {
        val redacted = redact(detail)
        synchronized(lock) {
            val entry = LogEntry(
                id = nextId++,
                timestamp = System.currentTimeMillis(),
                level = level,
                title = title,
                detail = redacted
            )
            val current = _entries.value
            val updated = (listOf(entry) + current).take(MAX_ENTRIES)
            _entries.value = updated
        }
    }

    fun clear() {
        synchronized(lock) { _entries.value = emptyList() }
    }

    fun exportText(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
        return _entries.value.reversed().joinToString("\n") { e ->
            val ts = fmt.format(Date(e.timestamp))
            val tag = when (e.level) {
                LogLevel.INFO -> "INFO"
                LogLevel.WARN -> "WARN"
                LogLevel.ERROR -> "ERR "
            }
            if (e.detail.isBlank()) "[$ts] [$tag] ${e.title}"
            else "[$ts] [$tag] ${e.title} | ${e.detail}"
        }
    }

    private val phoneRegex = Regex("(?<!\\d)(1[3-9]\\d)\\d{4}(\\d{4})(?!\\d)")
    private val tokenRegex = Regex("(token|password|pwd|secret|authorization|cookie)([\"'=:\\s]+)([^\\s,\"'&;]+)", RegexOption.IGNORE_CASE)

    fun redact(text: String): String {
        if (text.isEmpty()) return text
        var s = phoneRegex.replace(text, "$1****$2")
        s = tokenRegex.replace(s, "$1$2***")
        return s
    }
}
