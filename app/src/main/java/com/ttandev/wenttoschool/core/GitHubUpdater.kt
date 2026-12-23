package com.ttandev.wenttoschool.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.ttandev.wenttoschool.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

@Serializable
data class GitHubRelease(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    @SerialName("published_at") val publishedAt: String = "",
    @SerialName("created_at") val createdAt: String = "",
    val assets: List<GitHubAsset> = emptyList()
)

@Serializable
data class ReleaseHistoryItem(
    val version: String,
    val dateText: String,
    val notes: String
) {
    val title: String get() = "上了个学 $version 主要更新"
}

@Serializable
data class GitHubAsset(
    val name: String = "",
    @SerialName("browser_download_url") val downloadUrl: String = "",
    val size: Long = 0L
)

data class UpdateCheckResult(
    val currentVersion: String,
    val latestVersion: String,
    val hasUpdate: Boolean,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?
)

data class UpdateUiState(
    val latestAvailable: UpdateCheckResult? = null,
    val cachedAvailableVersion: String? = null,
    val showPopupOnce: Boolean = false
) {
    val hasAvailableUpdate: Boolean
        get() = latestAvailable?.hasUpdate == true || !cachedAvailableVersion.isNullOrBlank()
    val displayLatestVersion: String?
        get() = latestAvailable?.latestVersion ?: cachedAvailableVersion
}

/**
 * GitHub Release 更新检测 + 安卓端直接下载 APK 并通过 FileProvider 调起系统安装。
 */
object GitHubUpdater {
    const val REPO = "TTanDev/went-to-school-android"
    const val REPO_URL = "https://github.com/$REPO"
    const val OSS_MIRROR_1_URL =
        "https://ttan-wtsa.oss-cn-guangzhou.aliyuncs.com/app-release.zip"
    private const val LATEST_API = "https://api.github.com/repos/$REPO/releases/latest"
    private const val RELEASES_API = "https://api.github.com/repos/$REPO/releases?per_page=30"
    private const val PREFS_NAME = "wts_update_prefs"
    private const val KEY_PROMPTED_VERSION = "prompted_version"
    private const val KEY_CACHED_VERSION = "cached_available_version"
    private const val KEY_CACHED_HISTORY = "cached_release_history_v1"
    private const val MIN_SILENT_INTERVAL_MS = 15L * 60L * 1000L

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    private val _state = MutableStateFlow(UpdateUiState())
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    @Volatile
    private var lastSilentCheckAtMs: Long = 0L

    @Volatile
    private var silentChecking: Boolean = false

    @Volatile
    private var activeDownloadCall: Call? = null

    fun cancelActiveDownload(context: Context) {
        activeDownloadCall?.cancel()
        activeDownloadCall = null
        runCatching {
            val dir = File(context.cacheDir, "updates")
            if (dir.exists()) {
                dir.listFiles()?.forEach { it.delete() }
            }
        }
    }

    fun hydrateCachedState(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cached = prefs.getString(KEY_CACHED_VERSION, null)?.trim().orEmpty()
        if (cached.isNotEmpty() && isNewer(cached, BuildConfig.VERSION_NAME)) {
            if (_state.value.cachedAvailableVersion != cached) {
                _state.value = _state.value.copy(cachedAvailableVersion = cached)
            }
        } else if (cached.isNotEmpty()) {
            prefs.edit().remove(KEY_CACHED_VERSION).apply()
            _state.value = _state.value.copy(latestAvailable = null, cachedAvailableVersion = null, showPopupOnce = false)
        }
    }

    /**
     * 静默检测新版本。
     * - [allowPopup]：是否允许弹新版本提示。进「版本」页时传 false，只刷新页面数据不重复弹窗。
     * - [force]：跳过 15 分钟节流（进「版本」页时用，保证页面展示的永远是最新 Release）。
     */
    suspend fun checkSilentlyIfNeeded(context: Context, force: Boolean = false, allowPopup: Boolean = true) {
        hydrateCachedState(context)
        val now = System.currentTimeMillis()
        if (silentChecking) return
        if (!force && now - lastSilentCheckAtMs < MIN_SILENT_INTERVAL_MS) return
        silentChecking = true
        lastSilentCheckAtMs = now
        try {
            val res = checkLatest()
            res.onSuccess { info ->
                applyCheckResult(context, info, allowPopup = allowPopup)
            }
        } finally {
            silentChecking = false
        }
    }

    fun loadCachedReleaseHistory(context: Context): List<ReleaseHistoryItem> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CACHED_HISTORY, null)
            .orEmpty()
        if (raw.isBlank()) return emptyList()
        val decoded = runCatching { json.decodeFromString<List<ReleaseHistoryItem>>(raw) }.getOrDefault(emptyList())
        return filterAndSortHistory(decoded)
    }

    /** 拉取全部发行版更新说明，并过滤掉高于当前 App 版本的发行版（最高仅展示到当前版本）。 */
    suspend fun fetchReleaseHistory(context: Context): Result<List<ReleaseHistoryItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(RELEASES_API)
                .header("Accept", "application/vnd.github+json")
                .build()
            val bodyStr = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                resp.body?.string().orEmpty()
            }
            val releases = json.decodeFromString<List<GitHubRelease>>(bodyStr)
            val mapped = releases.mapNotNull { rel ->
                if (rel.draft || rel.prerelease) return@mapNotNull null
                val ver = rel.tagName.trim().removePrefix("v").removePrefix("V")
                if (ver.isBlank()) return@mapNotNull null
                val rawDate = rel.publishedAt.ifBlank { rel.createdAt }
                val dateText = if (rawDate.length >= 10) rawDate.substring(0, 10) else ""
                ReleaseHistoryItem(version = ver, dateText = dateText, notes = rel.body.trim())
            }
            val filtered = filterAndSortHistory(mapped)
            runCatching {
                val encoded = kotlinx.serialization.json.Json.encodeToString(
                    kotlinx.serialization.builtins.ListSerializer(ReleaseHistoryItem.serializer()),
                    filtered
                )
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_CACHED_HISTORY, encoded)
                    .apply()
            }
            filtered
        }
    }

    private fun filterAndSortHistory(items: List<ReleaseHistoryItem>): List<ReleaseHistoryItem> {
        val current = BuildConfig.VERSION_NAME
        return items
            .filter { !isNewer(it.version, current) }
            .sortedWith { a, b ->
                when {
                    isNewer(a.version, b.version) -> -1
                    isNewer(b.version, a.version) -> 1
                    else -> 0
                }
            }
    }

    fun applyCheckResult(context: Context, info: UpdateCheckResult, allowPopup: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (info.hasUpdate) {
            prefs.edit().putString(KEY_CACHED_VERSION, info.latestVersion).apply()
            val prompted = prefs.getString(KEY_PROMPTED_VERSION, null)
            val shouldPopup = allowPopup && prompted != info.latestVersion
            _state.value = UpdateUiState(
                latestAvailable = info,
                cachedAvailableVersion = info.latestVersion,
                showPopupOnce = shouldPopup || _state.value.showPopupOnce
            )
        } else {
            prefs.edit().remove(KEY_CACHED_VERSION).apply()
            _state.value = UpdateUiState()
        }
    }

    fun markPopupRead(context: Context) {
        val ver = _state.value.displayLatestVersion
        if (!ver.isNullOrBlank()) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_PROMPTED_VERSION, ver)
                .apply()
        }
        _state.value = _state.value.copy(showPopupOnce = false)
    }

    suspend fun checkLatest(): Result<UpdateCheckResult> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(LATEST_API)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "WentToSchool-Android/${BuildConfig.VERSION_NAME}")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    if (resp.code == 404) {
                        return@runCatching UpdateCheckResult(
                            currentVersion = BuildConfig.VERSION_NAME,
                            latestVersion = BuildConfig.VERSION_NAME,
                            hasUpdate = false,
                            releaseNotes = "当前已是最新版本",
                            htmlUrl = "https://github.com/$REPO/releases",
                            apkDownloadUrl = null
                        )
                    }
                    throw IllegalStateException("GitHub 返回 HTTP ${resp.code}")
                }
                val release = json.decodeFromString<GitHubRelease>(resp.body?.string().orEmpty())
                val latest = release.tagName.removePrefix("v").removePrefix("V").trim()
                val current = BuildConfig.VERSION_NAME
                val apkAsset = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                UpdateCheckResult(
                    currentVersion = current,
                    latestVersion = latest.ifEmpty { current },
                    hasUpdate = isNewer(latest, current),
                    releaseNotes = release.body,
                    htmlUrl = release.htmlUrl,
                    apkDownloadUrl = apkAsset?.downloadUrl
                )
            }
        }
    }

    suspend fun downloadAndInstallApk(
        context: Context,
        url: String,
        version: String,
        onProgress: (Float) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val isZip = url.substringBefore('?').endsWith(".zip", ignoreCase = true)
        val tmpFile = File(dir, if (isZip) "WentToSchool-$version.zip.tmp" else "WentToSchool-$version.apk.tmp")
        val outFile = File(dir, "WentToSchool-$version.apk")
        try {
            if (tmpFile.exists()) tmpFile.delete()
            val req = Request.Builder()
                .url(url)
                .header("Cache-Control", "no-cache")
                .build()
            val call = client.newCall(req)
            activeDownloadCall = call
            try {
                call.execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("下载失败（HTTP ${resp.code}）")
                    val body = resp.body ?: throw IllegalStateException("下载内容为空")
                    val total = body.contentLength()
                    val downloadWeight = if (isZip) 0.92f else 1f
                    body.byteStream().use { input ->
                        tmpFile.outputStream().use { output ->
                            val buf = ByteArray(8192)
                            var downloaded = 0L
                            while (true) {
                                ensureActive()
                                val read = input.read(buf)
                                if (read <= 0) break
                                output.write(buf, 0, read)
                                downloaded += read
                                if (total > 0) {
                                    onProgress(((downloaded.toFloat() / total.toFloat()) * downloadWeight).coerceIn(0f, downloadWeight))
                                }
                            }
                        }
                    }
                }
            } finally {
                if (activeDownloadCall === call) activeDownloadCall = null
            }
            ensureActive()
            if (outFile.exists()) outFile.delete()
            if (isZip) {
                extractApkFromZip(tmpFile, outFile) { ensureActive() }
                tmpFile.delete()
                onProgress(1f)
            } else if (!tmpFile.renameTo(outFile)) {
                tmpFile.copyTo(outFile, overwrite = true)
                tmpFile.delete()
            }
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success(Unit)
        } catch (ce: CancellationException) {
            runCatching { tmpFile.delete() }
            runCatching { outFile.delete() }
            throw ce
        } catch (t: Throwable) {
            runCatching { tmpFile.delete() }
            Result.failure(t)
        }
    }

    private fun extractApkFromZip(zipFile: File, outApk: File, checkActive: () -> Unit) {
        ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                checkActive()
                if (!entry.isDirectory && entry.name.endsWith(".apk", ignoreCase = true)) {
                    outApk.outputStream().buffered().use { output ->
                        val buf = ByteArray(16384)
                        while (true) {
                            checkActive()
                            val read = zis.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                        }
                    }
                    return
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        throw IllegalStateException("更新压缩包内未找到 APK 文件")
    }

    private fun isNewer(remote: String, current: String): Boolean {
        val r = remote.split(".").mapNotNull { it.toIntOrNull() }
        val c = current.split(".").mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(r.size, c.size)
        for (i in 0 until maxLen) {
            val rv = r.getOrElse(i) { 0 }
            val cv = c.getOrElse(i) { 0 }
            if (rv != cv) return rv > cv
        }
        return false
    }
}
