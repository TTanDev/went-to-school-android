package com.ttandev.wenttoschool.ecard

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.time.OffsetDateTime
import java.util.concurrent.TimeUnit

enum class EndpointState { HEALTHY, QUOTA_LIMITED, UNAVAILABLE }

data class EndpointProbe(
    val baseUrl: String,
    val state: EndpointState,
    val retryAfterMinutes: Int = 0
)

/** 公共端点不可用（可换端点重试）时为 true；400/404 这类参数问题不重试 */
class PublicQueryException(
    message: String,
    val endpointUnusable: Boolean = false,
    val retryAfterSeconds: Long = 0L
) : Exception(message)

data class PublicQueryResult(
    val reading: ElectricityReading,
    val baseUrl: String,
    val cached: Boolean
)

/**
 * 免登录公共电费查询端点客户端。
 *
 * 节点清单由网关 https://cxwg.ttan.xin/port 维护（接口地址不展示给用户），按顺序探测 /healthy 选出第一个可用端点。
 * 端点是全校共享的配额池，客户端只做「不重试、不刷接口」的处理：
 * 429 直接按返回的分钟数冷却，500/502 不自动重试，查询超时留给服务端完成它自己的重试。
 */
object PublicElectricityClient {
    const val PORT_LIST_URL = "https://cxwg.ttan.xin/port"

    private const val NO_ENDPOINT_MESSAGE = "当前无可用查询端点，请稍后再试"
    private const val LIST_CACHE_TTL_MS = 15_000L

    @Volatile private var cachedEndpoints: List<String> = emptyList()
    @Volatile private var cachedAtMillis: Long = 0L

    private val json = Json { ignoreUnknownKeys = true }
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private val listClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val probeClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    // 服务端最坏约 20 秒（10 秒超时 + 自动重试一次），客户端必须等得比它久
    private val queryClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(40, TimeUnit.SECONDS)
        .build()

    /** 从网关拉取节点清单（支持 15 秒本地缓存，节点异常时可跳过缓存重取） */
    suspend fun fetchEndpoints(forceRefresh: Boolean = false): List<String> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!forceRefresh && cachedEndpoints.isNotEmpty() && now - cachedAtMillis < LIST_CACHE_TTL_MS) {
            return@withContext cachedEndpoints
        }
        val req = Request.Builder().url(PORT_LIST_URL).header("Cache-Control", "no-cache").build()
        val text = try {
            listClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw PublicQueryException("获取查询端点列表失败（HTTP ${resp.code}）")
                resp.body?.string().orEmpty()
            }
        } catch (e: IOException) {
            throw PublicQueryException("获取查询端点列表失败，请检查网络后重试")
        }
        val endpoints = parseEndpoints(text)
        if (endpoints.isEmpty()) throw PublicQueryException(NO_ENDPOINT_MESSAGE)
        cachedEndpoints = endpoints
        cachedAtMillis = System.currentTimeMillis()
        endpoints
    }

    private fun parseEndpoints(text: String): List<String> {
        val root = runCatching { json.parseToJsonElement(text) }.getOrNull() ?: return emptyList()
        val raw: List<String> = when (root) {
            is JsonArray -> root.flatMap { collectFromItem(it) }
            is JsonObject -> listOf("port", "ports", "endpoints", "servers", "list")
                .mapNotNull { root[it] }
                .flatMap { value ->
                    when (value) {
                        is JsonArray -> value.flatMap { collectFromItem(it) }
                        else -> collectFromItem(value)
                    }
                }
            else -> collectFromItem(root)
        }
        return raw.mapNotNull { normalizeBaseUrl(it) }.distinct()
    }

    private fun collectFromItem(element: kotlinx.serialization.json.JsonElement): List<String> = when (element) {
        is JsonPrimitive -> listOfNotNull(element.contentOrNull)
        is JsonObject -> listOf("url", "host", "domain", "endpoint", "address", "base", "server", "port")
            .mapNotNull { element[it]?.let { v -> (v as? JsonPrimitive)?.contentOrNull } }
        else -> emptyList()
    }

    private fun normalizeBaseUrl(raw: String): String? {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty()) return null
        val withScheme = when {
            trimmed.startsWith("https://") -> trimmed
            trimmed.startsWith("http://") -> "https://" + trimmed.removePrefix("http://")
            else -> "https://$trimmed"
        }
        return withScheme.takeIf { it.length > "https://".length }
    }

    /** /healthy 只回答「能不能查」，不消耗配额 */
    suspend fun probe(baseUrl: String): EndpointProbe = withContext(Dispatchers.IO) {
        val req = Request.Builder().url("$baseUrl/healthy").build()
        try {
            probeClient.newCall(req).execute().use { resp ->
                val obj = runCatching { json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject }.getOrNull()
                val data = obj?.get("data")?.let { it as? JsonObject }
                val limited = data?.get("limited")?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: false
                val upstreamOk = data?.get("upstream_ok")?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull()
                val minutes = data?.get("retry_after_minutes")?.jsonPrimitive?.intOrNull ?: 0
                val state = when {
                    limited -> EndpointState.QUOTA_LIMITED
                    resp.isSuccessful && upstreamOk == true -> EndpointState.HEALTHY
                    else -> EndpointState.UNAVAILABLE
                }
                EndpointProbe(baseUrl, state, minutes)
            }
        } catch (_: IOException) {
            EndpointProbe(baseUrl, EndpointState.UNAVAILABLE)
        }
    }

    /**
     * 按顺序探测端点列表，返回第一个可用的端点。
     * 一个可用端点都没有时抛异常：全部因配额耗尽不可用时提示「查询人数过多」，否则提示无可用端点。
     */
    suspend fun resolveEndpoint(exclude: Set<String> = emptySet()): String {
        val endpoints = fetchEndpoints(forceRefresh = exclude.isNotEmpty()).filterNot { exclude.contains(it) }
        if (endpoints.isEmpty()) throw PublicQueryException(NO_ENDPOINT_MESSAGE)
        var quotaProbe: EndpointProbe? = null
        for (base in endpoints) {
            val probe = probe(base)
            when (probe.state) {
                EndpointState.HEALTHY -> return base
                EndpointState.QUOTA_LIMITED -> if (quotaProbe == null) quotaProbe = probe
                EndpointState.UNAVAILABLE -> Unit
            }
        }
        val limited = quotaProbe
        if (limited != null) {
            val minutes = limited.retryAfterMinutes.coerceAtLeast(1)
            throw PublicQueryException(
                "当前查询人数过多，请 $minutes 分钟后再试",
                endpointUnusable = true,
                retryAfterSeconds = minutes * 60L
            )
        }
        throw PublicQueryException(NO_ENDPOINT_MESSAGE)
    }

    /**
     * 查询电量。preferredBase 不可用时自动重新拉端点列表并换端点重试一次。
     * 参数类错误（400/404）不重试；配额耗尽（429）不重试同一端点。
     */
    suspend fun query(room: String, fresh: Boolean, preferredBase: String? = null): PublicQueryResult {
        val trimmed = room.trim()
        if (trimmed.isEmpty()) throw PublicQueryException("请先设置宿舍号（如 1-101）")

        var base = preferredBase ?: resolveEndpoint()
        val tried = mutableSetOf(base)
        var retried = false
        while (true) {
            try {
                return post(base, trimmed, fresh)
            } catch (e: PublicQueryException) {
                if (!e.endpointUnusable) throw e
                if (retried) throw e
                retried = true
                base = try {
                    resolveEndpoint(exclude = tried)
                } catch (resolveError: PublicQueryException) {
                    // 没有别的端点可换：配额耗尽保留原提示，其余按「无可用端点」处理
                    if (e.retryAfterSeconds > 0) throw e
                    throw PublicQueryException(
                        resolveError.message ?: NO_ENDPOINT_MESSAGE,
                        retryAfterSeconds = resolveError.retryAfterSeconds
                    )
                }
                tried += base
            }
        }
    }

    private suspend fun post(baseUrl: String, room: String, fresh: Boolean): PublicQueryResult =
        withContext(Dispatchers.IO) {
            val body = buildJsonObject {
                put("room", room)
                put("fresh", fresh)
            }.toString().toRequestBody(JSON_MEDIA)
            val req = Request.Builder()
                .url("$baseUrl/chaxun")
                .post(body)
                .header("Accept", "application/json")
                .build()

            val (status, text) = try {
                queryClient.newCall(req).execute().use { resp ->
                    resp.code to resp.body?.string().orEmpty()
                }
            } catch (_: IOException) {
                throw PublicQueryException("网络异常，请检查网络后重试", endpointUnusable = true)
            }

            val obj = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull()
            val code = obj?.get("code")?.jsonPrimitive?.intOrNull ?: status
            val msg = obj?.get("msg")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val data = obj?.get("data")?.let { it as? JsonObject }

            when {
                status in 200..299 && code == 0 && data != null -> {
                    PublicQueryResult(
                        reading = toReading(room, data),
                        baseUrl = baseUrl,
                        cached = data["cached"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: false
                    )
                }
                code == 400 -> throw PublicQueryException("宿舍号格式有误，请检查栋号-房号（如 1-101）")
                code == 404 -> throw PublicQueryException("未找到该宿舍，请检查栋号-房号（如 1-101）")
                code == 429 -> {
                    val seconds = data?.get("retry_after_seconds")?.jsonPrimitive?.intOrNull?.toLong()
                        ?: (data?.get("retry_after_minutes")?.jsonPrimitive?.intOrNull?.toLong() ?: 0L) * 60L
                    val detail = msg.ifEmpty { "请稍后再试" }
                    throw PublicQueryException(
                        "当前查询人数过多，$detail",
                        endpointUnusable = true,
                        retryAfterSeconds = seconds
                    )
                }
                code == 500 -> throw PublicQueryException("查询服务暂时异常，请稍后重试", endpointUnusable = true)
                code == 502 || code == 503 -> throw PublicQueryException(
                    "学校系统暂时不可用，请稍后重试",
                    endpointUnusable = true
                )
                else -> throw PublicQueryException(
                    "查询失败（HTTP $status）",
                    endpointUnusable = true
                )
            }
        }

    private fun toReading(room: String, data: JsonObject): ElectricityReading {
        val value = data["value"]?.jsonPrimitive?.doubleOrNull
        val unit = data["unit"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifEmpty { "度" }
        val remaining = data["remaining"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            .ifEmpty { value?.let { "$it$unit" } ?: "--" }
        val name = data["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifEmpty { room }
        val unitTitle = data["unit_title"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifEmpty { "剩余电量" }
        val queriedAt = data["queried_at"]?.jsonPrimitive?.contentOrNull?.let { raw ->
            runCatching { OffsetDateTime.parse(raw).toInstant().toEpochMilli() }.getOrNull()
        } ?: System.currentTimeMillis()
        return ElectricityReading(
            roomNo = room,
            roomDisplayName = name,
            unitTitle = unitTitle,
            remainingText = remaining,
            updatedAtMillis = queriedAt,
            value = value
        )
    }
}
