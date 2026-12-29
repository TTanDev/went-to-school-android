package com.ttandev.wenttoschool.academic

import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class CourseCustomization(
    val colorArgb: Int? = null,
    val displayName: String? = null,
    /** 旧版本单教室备注，保留用于迁移兼容 */
    val roomName: String? = null,
    /** 按原教室分别设置的备注：key 为课表中的原始教室名 */
    val roomAliases: Map<String, String> = emptyMap()
) {
    val normalizedRoomAliases: Map<String, String>
        get() = roomAliases
            .mapValues { (_, value) -> value.trim() }
            .filterValues { it.isNotEmpty() }

    fun roomAliasFor(originalRoom: String): String? {
        val aliases = normalizedRoomAliases
        if (aliases.isNotEmpty()) return aliases[originalRoom]
        return roomName?.trim()?.takeIf { it.isNotEmpty() }
    }

    val isCustomized: Boolean
        get() = colorArgb != null ||
            !displayName.isNullOrBlank() ||
            !roomName.isNullOrBlank() ||
            normalizedRoomAliases.isNotEmpty()
}

object CourseCustomizationStore {
    const val KEY = "course_customizations_json"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun loadFromPrefs(prefs: SharedPreferences): Map<String, CourseCustomization> {
        val raw = prefs.getString(KEY, null) ?: return emptyMap()
        return runCatching {
            json.decodeFromString<Map<String, CourseCustomization>>(raw)
        }.getOrDefault(emptyMap())
    }

    fun saveToPrefs(prefs: SharedPreferences, map: Map<String, CourseCustomization>) {
        prefs.edit().putString(KEY, json.encodeToString(map)).apply()
    }
}

fun ClassSlot.withCustomization(custom: CourseCustomization?): ClassSlot {
    if (custom == null) return this
    val displayName = custom.displayName?.takeIf { it.isNotBlank() } ?: name
    val roomName = custom.roomAliasFor(room)?.takeIf { it.isNotBlank() } ?: room
    if (displayName == name && roomName == room) return this
    return copy(name = displayName, room = roomName)
}

fun Color.isLightForCourseText(): Boolean {
    val luminance = 0.2126f * red + 0.7152f * green + 0.0722f * blue
    return luminance > 0.62f
}
