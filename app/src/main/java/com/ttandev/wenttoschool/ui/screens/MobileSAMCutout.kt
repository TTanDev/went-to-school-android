package com.ttandev.wenttoschool.ui.screens

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Movie
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.nio.FloatBuffer
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// =====================================================================
// 1. MobileSAM 模型 OSS 按需下载与管理
// =====================================================================

object MobileSAMModelManager {
    private val DOWNLOAD_URLS = listOf(
        "https://ttan-wtsa.oss-cn-guangzhou.aliyuncs.com/models/mobilesam-android.zip",
        "https://github.com/TTanDev/went-to-school-android/releases/download/models-mobilesam/mobilesam-android.zip"
    )
    private const val DIR_NAME = "mobilesam"
    private const val ENCODER_FILE = "mobile_sam_image_encoder.onnx"
    private const val DECODER_FILE = "sam_mask_decoder_single.onnx"

    fun modelDir(context: Context): File = File(context.filesDir, DIR_NAME)
    fun encoderFile(context: Context): File = File(modelDir(context), ENCODER_FILE)
    fun decoderFile(context: Context): File = File(modelDir(context), DECODER_FILE)

    fun isDownloaded(context: Context): Boolean {
        val e = encoderFile(context)
        val d = decoderFile(context)
        return e.exists() && e.length() > 1_000_000L && d.exists() && d.length() > 1_000_000L
    }

    fun deleteModel(context: Context) {
        modelDir(context).deleteRecursively()
    }

    suspend fun downloadAndInstall(
        context: Context,
        onProgress: (Float, String) -> Unit
    ) = withContext(Dispatchers.IO) {
        withContext(Dispatchers.Main) { onProgress(0f, "正在连接 OSS 下载抠图模型…") }
        val client = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS)
            .build()

        val tempZip = File(context.cacheDir, "mobilesam_${System.currentTimeMillis()}.zip")
        val staging = File(context.filesDir, "${DIR_NAME}_staging_${System.currentTimeMillis()}")
        try {
            var lastErr: Throwable? = null
            var downloadedOk = false
            for ((idx, url) in DOWNLOAD_URLS.withIndex()) {
                if (idx > 0) {
                    withContext(Dispatchers.Main) { onProgress(0f, "正在切换备用线路下载模型…") }
                }
                try {
                    val req = Request.Builder().url(url).build()
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            error("模型下载失败（HTTP ${resp.code}）")
                        }
                        val body = resp.body ?: error("模型响应为空")
                        val total = body.contentLength().takeIf { it > 0L } ?: (35L * 1024L * 1024L)
                        var downloaded = 0L
                        val buf = ByteArray(64 * 1024)
                        body.byteStream().use { input ->
                            tempZip.outputStream().use { out ->
                                while (true) {
                                    val read = input.read(buf)
                                    if (read <= 0) break
                                    out.write(buf, 0, read)
                                    downloaded += read
                                    val ratio = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) * 0.90f
                                    val mbDone = downloaded / (1024.0 * 1024.0)
                                    val mbTotal = total / (1024.0 * 1024.0)
                                    val text = String.format("正在下载模型 %.1f / %.1f MB", mbDone, mbTotal)
                                    withContext(Dispatchers.Main) { onProgress(ratio, text) }
                                }
                            }
                        }
                    }
                    downloadedOk = true
                    break
                } catch (t: Throwable) {
                    lastErr = t
                }
            }
            if (!downloadedOk) throw lastErr ?: IllegalStateException("模型下载失败")

            withContext(Dispatchers.Main) { onProgress(0.94f, "正在解压并校验模型…") }
            staging.mkdirs()
            val canonicalStaging = staging.canonicalPath + File.separator
            ZipInputStream(tempZip.inputStream().buffered()).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    val name = entry.name
                    if (name.isEmpty() || name.contains("..") || name.startsWith("/") || name.startsWith("__MACOSX/")) {
                        zis.closeEntry()
                        continue
                    }
                    val target = File(staging, name)
                    if (!target.canonicalPath.startsWith(canonicalStaging)) {
                        zis.closeEntry()
                        continue
                    }
                    if (entry.isDirectory) {
                        target.mkdirs()
                    } else {
                        target.parentFile?.mkdirs()
                        target.outputStream().use { out -> zis.copyTo(out) }
                    }
                    zis.closeEntry()
                }
            }

            val finalDir = modelDir(context)
            finalDir.deleteRecursively()
            if (!staging.renameTo(finalDir)) {
                staging.copyRecursively(finalDir, overwrite = true)
                staging.deleteRecursively()
            }
            if (!isDownloaded(context)) {
                error("模型文件不完整，请重试")
            }
            withContext(Dispatchers.Main) { onProgress(1f, "模型准备就绪") }
        } finally {
            tempZip.delete()
            staging.deleteRecursively()
        }
    }
}

// =====================================================================
// 2. 图片/动图解码、透明检测、裁切与透明 GIF89a 编码
// =====================================================================

data class AvatarMediaData(
    val frames: List<Bitmap>,
    val delaysMs: List<Int>,
    val isAlphaCapableFormat: Boolean,
    val isAnimated: Boolean,
    val formatName: String
)

object AvatarMediaCodec {
    private const val MAX_GIF_FRAMES = 28

    fun decode(context: Context, uri: Uri): AvatarMediaData? {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        if (rawBytes.size < 12) return null

        val isPng = rawBytes[0] == 0x89.toByte() && rawBytes[1] == 0x50.toByte() &&
            rawBytes[2] == 0x4E.toByte() && rawBytes[3] == 0x47.toByte()
        val isGif = rawBytes[0] == 0x47.toByte() && rawBytes[1] == 0x49.toByte() &&
            rawBytes[2] == 0x46.toByte() && rawBytes[3] == 0x38.toByte()
        val isWebp = rawBytes[0] == 0x52.toByte() && rawBytes[1] == 0x49.toByte() &&
            rawBytes[2] == 0x46.toByte() && rawBytes[3] == 0x46.toByte() &&
            rawBytes[8] == 0x57.toByte() && rawBytes[9] == 0x45.toByte() &&
            rawBytes[10] == 0x42.toByte() && rawBytes[11] == 0x50.toByte()

        val isAlphaCapable = isPng || isGif || isWebp
        val formatName = when {
            isGif -> "GIF"
            isPng -> "PNG"
            isWebp -> "WebP"
            else -> "常规图片"
        }

        if (isGif) {
            @Suppress("DEPRECATION")
            val movie = Movie.decodeByteArray(rawBytes, 0, rawBytes.size)
            if (movie != null && movie.width() > 0 && movie.height() > 0 && movie.duration() > 0) {
                val totalMs = movie.duration()
                val frameCount = min(MAX_GIF_FRAMES, max(2, ceil(totalMs / 90.0).toInt()))
                val stepMs = max(50, totalMs / frameCount)
                val frames = ArrayList<Bitmap>(frameCount)
                val delays = ArrayList<Int>(frameCount)
                for (i in 0 until frameCount) {
                    val bmp = Bitmap.createBitmap(movie.width(), movie.height(), Bitmap.Config.ARGB_8888)
                    val c = AndroidCanvas(bmp)
                    movie.setTime((i * stepMs) % totalMs)
                    movie.draw(c, 0f, 0f)
                    frames.add(bmp)
                    delays.add(stepMs)
                }
                return AvatarMediaData(frames, delays, isAlphaCapableFormat = true, isAnimated = true, formatName = "GIF")
            }
        }

        val bmp = runCatching {
            val src = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = true
                val maxDim = max(info.size.width, info.size.height)
                if (maxDim > 1600) {
                    val s = 1600f / maxDim.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * s).roundToInt().coerceAtLeast(1),
                        (info.size.height * s).roundToInt().coerceAtLeast(1)
                    )
                }
            }
        }.getOrNull() ?: BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return null

        val argb = if (bmp.config == Bitmap.Config.ARGB_8888) bmp else bmp.copy(Bitmap.Config.ARGB_8888, true)
        return AvatarMediaData(
            frames = listOf(argb),
            delaysMs = listOf(100),
            isAlphaCapableFormat = isAlphaCapable,
            isAnimated = false,
            formatName = formatName
        )
    }

    fun crop(bitmap: Bitmap, normRect: RectF, maxSide: Int): Bitmap {
        val cropW = max(1f, normRect.width() * bitmap.width)
        val cropH = max(1f, normRect.height() * bitmap.height)
        val scale = maxSide.toFloat() / max(cropW, cropH)
        val outW = (cropW * scale).roundToInt().coerceAtLeast(1)
        val outH = (cropH * scale).roundToInt().coerceAtLeast(1)

        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(out)
        val w = normRect.width().coerceAtLeast(0.001f)
        val h = normRect.height().coerceAtLeast(0.001f)
        val dst = RectF(
            -normRect.left / w * outW,
            -normRect.top / h * outH,
            (1f - normRect.left) / w * outW,
            (1f - normRect.top) / h * outH
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bitmap, null, dst, paint)
        return out
    }

    fun hasTransparentPixels(bitmap: Bitmap): Boolean {
        if (!bitmap.hasAlpha()) return false
        val sample = Bitmap.createScaledBitmap(bitmap, 64, 64, true)
        val pixels = IntArray(64 * 64)
        sample.getPixels(pixels, 0, 64, 0, 0, 64, 64)
        if (sample !== bitmap) sample.recycle()
        var count = 0
        for (px in pixels) {
            val a = (px ushr 24) and 0xFF
            if (a < 245) {
                count++
                if (count >= 4) return true
            }
        }
        return false
    }

    fun encodePng(bitmap: Bitmap): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        return out.toByteArray()
    }

    /**
     * 轻量纯 Kotlin 透明 GIF89a 编码器（6×6×6 彩色 + 39 灰阶 + 索引 255 透明色，零外部依赖）。
     */
    fun encodeTransparentGif(frames: List<Bitmap>, delaysMs: List<Int>): ByteArray {
        if (frames.isEmpty()) return ByteArray(0)
        val w = frames[0].width
        val h = frames[0].height
        val out = ByteArrayOutputStream()

        // 256 色全局调色板：0..215 为 6x6x6 RGB 立方，216..254 为 39 级灰阶，255 为透明占位
        val palette = ByteArray(256 * 3)
        var idx = 0
        for (r in 0..5) {
            for (g in 0..5) {
                for (b in 0..5) {
                    palette[idx * 3] = (r * 51).toByte()
                    palette[idx * 3 + 1] = (g * 51).toByte()
                    palette[idx * 3 + 2] = (b * 51).toByte()
                    idx++
                }
            }
        }
        for (i in 0 until 39) {
            val v = ((i + 1) * 255 / 40).toByte()
            palette[(216 + i) * 3] = v
            palette[(216 + i) * 3 + 1] = v
            palette[(216 + i) * 3 + 2] = v
        }

        // Header + Logical Screen Descriptor
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        writeU16(out, w)
        writeU16(out, h)
        out.write(0xF7) // Global Color Table = 1, 8-bit color res, 256 entries
        out.write(255)  // Background color index (transparent)
        out.write(0)
        out.write(palette)

        // NETSCAPE2.0 无限循环扩展
        out.write(byteArrayOf(
            0x21, 0xFF.toByte(), 0x0B,
            'N'.code.toByte(), 'E'.code.toByte(), 'T'.code.toByte(), 'S'.code.toByte(),
            'C'.code.toByte(), 'A'.code.toByte(), 'P'.code.toByte(), 'E'.code.toByte(),
            '2'.code.toByte(), '.'.code.toByte(), '0'.code.toByte(),
            0x03, 0x01, 0x00, 0x00, 0x00
        ))

        val pixels = IntArray(w * h)
        val indexed = ByteArray(w * h)

        for ((fIdx, bmp) in frames.withIndex()) {
            val scaled = if (bmp.width == w && bmp.height == h) bmp else Bitmap.createScaledBitmap(bmp, w, h, true)
            scaled.getPixels(pixels, 0, w, 0, 0, w, h)
            if (scaled !== bmp) scaled.recycle()

            for (p in pixels.indices) {
                val argb = pixels[p]
                val a = (argb ushr 24) and 0xFF
                if (a < 110) {
                    indexed[p] = 255.toByte()
                } else {
                    val r = (argb ushr 16) and 0xFF
                    val g = (argb ushr 8) and 0xFF
                    val b = argb and 0xFF
                    val ri = (r * 5 + 127) / 255
                    val gi = (g * 5 + 127) / 255
                    val bi = (b * 5 + 127) / 255
                    indexed[p] = (ri * 36 + gi * 6 + bi).toByte()
                }
            }

            val delayCs = max(3, (delaysMs.getOrElse(fIdx) { 100 } / 10))
            // Graphic Control Extension: disposal = 2 (restore to background), transparent flag = 1, index = 255
            out.write(0x21)
            out.write(0xF9)
            out.write(0x04)
            out.write(0x09) // disposal 2 (0b000_010_0_1)
            writeU16(out, delayCs)
            out.write(255)
            out.write(0x00)

            // Image Descriptor
            out.write(0x2C)
            writeU16(out, 0)
            writeU16(out, 0)
            writeU16(out, w)
            writeU16(out, h)
            out.write(0x00)

            writeLzwImageData(out, indexed, minCodeSize = 8)
        }

        out.write(0x3B) // Trailer
        return out.toByteArray()
    }

    private fun writeU16(out: OutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
    }

    private fun writeLzwImageData(out: OutputStream, data: ByteArray, minCodeSize: Int) {
        out.write(minCodeSize)
        val clearCode = 1 shl minCodeSize
        val eoiCode = clearCode + 1

        val subBlock = ByteArray(255)
        var subLen = 0
        var bitBuf = 0
        var bitCount = 0

        fun flushSubBlock() {
            if (subLen > 0) {
                out.write(subLen)
                out.write(subBlock, 0, subLen)
                subLen = 0
            }
        }

        fun emitCode(code: Int, codeSize: Int) {
            bitBuf = bitBuf or (code shl bitCount)
            bitCount += codeSize
            while (bitCount >= 8) {
                subBlock[subLen++] = (bitBuf and 0xFF).toByte()
                if (subLen == 255) flushSubBlock()
                bitBuf = bitBuf ushr 8
                bitCount -= 8
            }
        }

        val table = HashMap<Int, Int>(4096)
        var codeSize = minCodeSize + 1
        var nextCode = eoiCode + 1

        emitCode(clearCode, codeSize)
        if (data.isEmpty()) {
            emitCode(eoiCode, codeSize)
        } else {
            var prefix = data[0].toInt() and 0xFF
            for (i in 1 until data.size) {
                val k = data[i].toInt() and 0xFF
                val key = (prefix shl 8) or k
                val existing = table[key]
                if (existing != null) {
                    prefix = existing
                } else {
                    emitCode(prefix, codeSize)
                    if (nextCode < 4096) {
                        table[key] = nextCode++
                        if (nextCode > (1 shl codeSize) && codeSize < 12) {
                            codeSize++
                        }
                    } else {
                        emitCode(clearCode, codeSize)
                        table.clear()
                        codeSize = minCodeSize + 1
                        nextCode = eoiCode + 1
                    }
                    prefix = k
                }
            }
            emitCode(prefix, codeSize)
            emitCode(eoiCode, codeSize)
        }

        if (bitCount > 0) {
            subBlock[subLen++] = (bitBuf and 0xFF).toByte()
        }
        flushSubBlock()
        out.write(0) // Block Terminator
    }
}

// =====================================================================
// 3. MobileSAM ONNX Runtime 推理引擎
// =====================================================================

data class SamPoint(
    val x: Float,
    val y: Float,
    val isForeground: Boolean
)

data class SamEncodedState(
    val embeddings: FloatArray,
    val embeddingsShape: LongArray,
    val origW: Int,
    val origH: Int,
    val resizedW: Int,
    val resizedH: Int
)

class MobileSAMOnnxEngine(context: Context) : AutoCloseable {
    private val env = OrtEnvironment.getEnvironment()
    private val encoderSession: OrtSession
    private val decoderSession: OrtSession
    private val encoderInputName: String
    private val encoderExpectsHwc: Boolean

    init {
        val opts = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(4)
        }
        encoderSession = env.createSession(MobileSAMModelManager.encoderFile(context).absolutePath, opts)
        decoderSession = env.createSession(MobileSAMModelManager.decoderFile(context).absolutePath, opts)
        encoderInputName = encoderSession.inputNames.firstOrNull() ?: "input_image"
        val info = encoderSession.inputInfo[encoderInputName]?.info as? TensorInfo
        encoderExpectsHwc = (info?.shape?.size == 3)
    }

    fun encode(bitmap: Bitmap): SamEncodedState {
        val origW = max(1, bitmap.width)
        val origH = max(1, bitmap.height)
        val scale = 1024f / max(origW, origH).toFloat()
        val resizedW = (origW * scale).roundToInt().coerceIn(1, 1024)
        val resizedH = (origH * scale).roundToInt().coerceIn(1, 1024)

        val resized = Bitmap.createScaledBitmap(bitmap, resizedW, resizedH, true)
        val pixels = IntArray(resizedW * resizedH)
        resized.getPixels(pixels, 0, resizedW, 0, 0, resizedW, resizedH)
        if (resized !== bitmap) resized.recycle()

        val inputTensor = if (encoderExpectsHwc) {
            val floats = FloatArray(resizedH * resizedW * 3)
            for (i in pixels.indices) {
                val px = pixels[i]
                floats[i * 3] = ((px ushr 16) and 0xFF).toFloat()
                floats[i * 3 + 1] = ((px ushr 8) and 0xFF).toFloat()
                floats[i * 3 + 2] = (px and 0xFF).toFloat()
            }
            OnnxTensor.createTensor(
                env,
                FloatBuffer.wrap(floats),
                longArrayOf(resizedH.toLong(), resizedW.toLong(), 3L)
            )
        } else {
            val floats = FloatArray(3 * 1024 * 1024)
            val plane = 1024 * 1024
            val meanR = 123.675f; val meanG = 116.28f; val meanB = 103.53f
            val stdR = 58.395f; val stdG = 57.12f; val stdB = 57.375f
            for (y in 0 until resizedH) {
                val srcRow = y * resizedW
                val dstRow = y * 1024
                for (x in 0 until resizedW) {
                    val px = pixels[srcRow + x]
                    val dst = dstRow + x
                    floats[dst] = (((px ushr 16) and 0xFF) - meanR) / stdR
                    floats[plane + dst] = (((px ushr 8) and 0xFF) - meanG) / stdG
                    floats[2 * plane + dst] = ((px and 0xFF) - meanB) / stdB
                }
            }
            OnnxTensor.createTensor(env, FloatBuffer.wrap(floats), longArrayOf(1, 3, 1024, 1024))
        }

        inputTensor.use { tensor ->
            encoderSession.run(mapOf(encoderInputName to tensor)).use { result ->
                val outTensor = result[0] as OnnxTensor
                val shape = outTensor.info.shape
                val fb = outTensor.floatBuffer
                val emb = FloatArray(fb.remaining())
                fb.get(emb)
                return SamEncodedState(
                    embeddings = emb,
                    embeddingsShape = shape,
                    origW = origW,
                    origH = origH,
                    resizedW = resizedW,
                    resizedH = resizedH
                )
            }
        }
    }

    fun decodeAndComposite(bitmap: Bitmap, encoded: SamEncodedState, points: List<SamPoint>): Bitmap {
        val activePts = if (points.isEmpty()) listOf(SamPoint(0.5f, 0.5f, true)) else points
        val n = activePts.size + 1 // +1 SAM padding point
        val coords = FloatArray(n * 2)
        val labels = FloatArray(n)
        for (i in activePts.indices) {
            coords[i * 2] = activePts[i].x * encoded.resizedW.toFloat()
            coords[i * 2 + 1] = activePts[i].y * encoded.resizedH.toFloat()
            labels[i] = if (activePts[i].isForeground) 1f else 0f
        }
        coords[(n - 1) * 2] = 0f
        coords[(n - 1) * 2 + 1] = 0f
        labels[n - 1] = -1f

        val tEmb = OnnxTensor.createTensor(env, FloatBuffer.wrap(encoded.embeddings), encoded.embeddingsShape)
        val tCoords = OnnxTensor.createTensor(env, FloatBuffer.wrap(coords), longArrayOf(1, n.toLong(), 2))
        val tLabels = OnnxTensor.createTensor(env, FloatBuffer.wrap(labels), longArrayOf(1, n.toLong()))
        val tMaskIn = OnnxTensor.createTensor(env, FloatBuffer.wrap(FloatArray(256 * 256)), longArrayOf(1, 1, 256, 256))
        val tHasMask = OnnxTensor.createTensor(env, FloatBuffer.wrap(floatArrayOf(0f)), longArrayOf(1))
        val tOrigSize = OnnxTensor.createTensor(
            env,
            FloatBuffer.wrap(floatArrayOf(encoded.origH.toFloat(), encoded.origW.toFloat())),
            longArrayOf(2)
        )

        try {
            val inputs = mapOf(
                "image_embeddings" to tEmb,
                "point_coords" to tCoords,
                "point_labels" to tLabels,
                "mask_input" to tMaskIn,
                "has_mask_input" to tHasMask,
                "orig_im_size" to tOrigSize
            )
            decoderSession.run(inputs).use { result ->
                val masksTensor = result.get("masks").orElse(result[0]) as OnnxTensor
                val shape = masksTensor.info.shape
                val mh = shape[shape.size - 2].toInt()
                val mw = shape[shape.size - 1].toInt()
                val fb = masksTensor.floatBuffer
                val maskFloats = FloatArray(mh * mw)
                fb.get(maskFloats, 0, min(maskFloats.size, fb.remaining()))
                return applyMaskToBitmap(bitmap, maskFloats, mw, mh)
            }
        } finally {
            tEmb.close()
            tCoords.close()
            tLabels.close()
            tMaskIn.close()
            tHasMask.close()
            tOrigSize.close()
        }
    }

    private fun applyMaskToBitmap(bitmap: Bitmap, logits: FloatArray, mw: Int, mh: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        for (y in 0 until h) {
            val my = (y + 0.5f) / h * mh - 0.5f
            val y0 = floor(my).toInt().coerceIn(0, mh - 1)
            val y1 = (y0 + 1).coerceAtMost(mh - 1)
            val fy = (my - y0).coerceIn(0f, 1f)
            val rowOff = y * w
            for (x in 0 until w) {
                val mx = (x + 0.5f) / w * mw - 0.5f
                val x0 = floor(mx).toInt().coerceIn(0, mw - 1)
                val x1 = (x0 + 1).coerceAtMost(mw - 1)
                val fx = (mx - x0).coerceIn(0f, 1f)

                val v00 = logits[y0 * mw + x0]
                val v10 = logits[y0 * mw + x1]
                val v01 = logits[y1 * mw + x0]
                val v11 = logits[y1 * mw + x1]
                val top = v00 + (v10 - v00) * fx
                val bot = v01 + (v11 - v01) * fx
                val logit = top + (bot - top) * fy

                val alphaF = ((logit + 0.35f) / 0.70f).coerceIn(0f, 1f)
                val px = pixels[rowOff + x]
                val origA = (px ushr 24) and 0xFF
                val newA = (origA * alphaF).roundToInt().coerceIn(0, 255)
                pixels[rowOff + x] = (newA shl 24) or (px and 0x00FFFFFF)
            }
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    override fun close() {
        runCatching { encoderSession.close() }
        runCatching { decoderSession.close() }
    }
}

// =====================================================================
// 4. 全屏流水线：裁选 → 透明/格式检测 → OSS 下载模型 → MobileSAM 交互抠图
// =====================================================================

private sealed interface ImportStage {
    data object Loading : ImportStage
    data class Crop(val media: AvatarMediaData) : ImportStage
    data class DownloadModel(
        val frames: List<Bitmap>,
        val delaysMs: List<Int>,
        val isAnimated: Boolean,
        val reason: String
    ) : ImportStage
    data class Cutout(
        val frames: List<Bitmap>,
        val delaysMs: List<Int>,
        val isAnimated: Boolean
    ) : ImportStage
    data class Error(val message: String) : ImportStage
}

@Composable
fun AvatarImportFlowDialog(
    sourceUri: Uri,
    onCancel: () -> Unit,
    onComplete: (ByteArray) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var stage by remember { mutableStateOf<ImportStage>(ImportStage.Loading) }

    LaunchedEffect(sourceUri) {
        val media = withContext(Dispatchers.IO) { AvatarMediaCodec.decode(context, sourceUri) }
        stage = if (media != null && media.frames.isNotEmpty()) {
            ImportStage.Crop(media)
        } else {
            ImportStage.Error("无法读取该图片，请换一张重试。")
        }
    }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding()
        ) {
            when (val cur = stage) {
                ImportStage.Loading -> {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                is ImportStage.Error -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(cur.message, color = Color.White, textAlign = TextAlign.Center)
                        Button(onClick = onCancel) { Text("返回") }
                    }
                }

                is ImportStage.Crop -> {
                    AvatarCropStage(
                        media = cur.media,
                        onCancel = onCancel,
                        onConfirmRect = { normRect ->
                            stage = ImportStage.Loading
                            scope.launch {
                                val maxSide = if (cur.media.isAnimated) 320 else 512
                                val cropped = withContext(Dispatchers.IO) {
                                    cur.media.frames.map { AvatarMediaCodec.crop(it, normRect, maxSide) }
                                }
                                val hasAlpha = withContext(Dispatchers.IO) {
                                    AvatarMediaCodec.hasTransparentPixels(cropped.first())
                                }

                                if (cur.media.isAlphaCapableFormat && hasAlpha) {
                                    val bytes = withContext(Dispatchers.IO) {
                                        if (cur.media.isAnimated) {
                                            AvatarMediaCodec.encodeTransparentGif(cropped, cur.media.delaysMs)
                                        } else {
                                            AvatarMediaCodec.encodePng(cropped.first())
                                        }
                                    }
                                    onComplete(bytes)
                                    return@launch
                                }

                                val reason = if (!cur.media.isAlphaCapableFormat) {
                                    "当前图片格式不支持透明通道，已转为 PNG，需使用 MobileSAM 抠图去除背景底色。"
                                } else {
                                    "检测到该 ${cur.media.formatName} 图片不含透明区域，需使用 MobileSAM 抠图去除背景底色。"
                                }

                                stage = if (MobileSAMModelManager.isDownloaded(context)) {
                                    ImportStage.Cutout(cropped, cur.media.delaysMs, cur.media.isAnimated)
                                } else {
                                    ImportStage.DownloadModel(cropped, cur.media.delaysMs, cur.media.isAnimated, reason)
                                }
                            }
                        }
                    )
                }

                is ImportStage.DownloadModel -> {
                    ModelDownloadStage(
                        reason = cur.reason,
                        onCancel = onCancel,
                        onDownloaded = {
                            stage = ImportStage.Cutout(cur.frames, cur.delaysMs, cur.isAnimated)
                        }
                    )
                }

                is ImportStage.Cutout -> {
                    MobileSAMCutoutStage(
                        frames = cur.frames,
                        delaysMs = cur.delaysMs,
                        isAnimated = cur.isAnimated,
                        onCancel = onCancel,
                        onComplete = onComplete
                    )
                }
            }
        }
    }
}

private enum class CropHandle {
    TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT,
    TOP, BOTTOM, LEFT, RIGHT, MOVE
}

@Composable
private fun AvatarCropStage(
    media: AvatarMediaData,
    onCancel: () -> Unit,
    onConfirmRect: (RectF) -> Unit
) {
    val first = media.frames.first()
    val density = LocalDensity.current
    var leftN by remember { mutableFloatStateOf(0f) }
    var topN by remember { mutableFloatStateOf(0f) }
    var rightN by remember { mutableFloatStateOf(1f) }
    var bottomN by remember { mutableFloatStateOf(1f) }
    var activeHandle by remember { mutableStateOf<CropHandle?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onCancel) { Text("取消", color = Color.White) }
            Spacer(Modifier.weight(1f))
            Text(
                text = if (media.isAnimated) "裁选动图区域" else "裁选人物区域",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { onConfirmRect(RectF(leftN, topN, rightN, bottomN)) }) {
                Text("下一步", color = Color(0xFF0A84FF), fontWeight = FontWeight.SemiBold)
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .systemGestureExclusion(),
            contentAlignment = Alignment.Center
        ) {
            // 左右留足 40dp 安全边距并禁用系统边缘侧滑返回，防止拖动四角时误触返回
            val containerW = with(density) { maxWidth.toPx() }
            val containerH = with(density) { maxHeight.toPx() }
            val availW = with(density) { (maxWidth - 80.dp).coerceAtLeast(120.dp).toPx() }
            val availH = with(density) { (maxHeight - 32.dp).coerceAtLeast(120.dp).toPx() }
            val fitScale = min(availW / first.width.toFloat(), availH / first.height.toFloat())
            val dispW = first.width * fitScale
            val dispH = first.height * fitScale
            val dispWDp = with(density) { dispW.toDp() }
            val dispHDp = with(density) { dispH.toDp() }
            val originX = (containerW - dispW) / 2f
            val originY = (containerH - dispH) / 2f

            // 手势挂在全屏容器上（支持手指落在四角外侧也能轻松抓住），并按最近距离竞态避让
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(dispW, dispH, originX, originY) {
                        val baseCornerR = 48.dp.toPx()
                        val edgeR = 30.dp.toPx()
                        detectDragGestures(
                            onDragStart = { rawPos ->
                                val px = rawPos.x - originX
                                val py = rawPos.y - originY
                                val l = leftN * dispW
                                val t = topN * dispH
                                val r = rightN * dispW
                                val b = bottomN * dispH
                                val cw = r - l
                                val ch = b - t

                                // 1. 四角优先：按欧氏距离选最近角，且半径随选区缩小自适应收敛，避免四角互相抢手势
                                val cornerLimit = min(baseCornerR, min(cw, ch) * 0.45f).coerceAtLeast(22.dp.toPx())
                                val corners = listOf(
                                    CropHandle.TOP_LEFT to hypot(px - l, py - t),
                                    CropHandle.TOP_RIGHT to hypot(px - r, py - t),
                                    CropHandle.BOTTOM_LEFT to hypot(px - l, py - b),
                                    CropHandle.BOTTOM_RIGHT to hypot(px - r, py - b)
                                )
                                val nearestCorner = corners.minBy { it.second }
                                if (nearestCorner.second <= cornerLimit) {
                                    activeHandle = nearestCorner.first
                                    return@detectDragGestures
                                }

                                // 2. 四边次之：选距离最近的有效边
                                val edgeCandidates = buildList {
                                    if (px in (l - edgeR)..(r + edgeR)) {
                                        add(CropHandle.TOP to abs(py - t))
                                        add(CropHandle.BOTTOM to abs(py - b))
                                    }
                                    if (py in (t - edgeR)..(b + edgeR)) {
                                        add(CropHandle.LEFT to abs(px - l))
                                        add(CropHandle.RIGHT to abs(px - r))
                                    }
                                }
                                val nearestEdge = edgeCandidates.minByOrNull { it.second }
                                if (nearestEdge != null && nearestEdge.second <= edgeR) {
                                    activeHandle = nearestEdge.first
                                    return@detectDragGestures
                                }

                                // 3. 框内空白处整体平移
                                activeHandle = if (px in l..r && py in t..b) CropHandle.MOVE else null
                            },
                            onDragEnd = { activeHandle = null },
                            onDragCancel = { activeHandle = null },
                            onDrag = { change, drag ->
                                change.consume()
                                val h = activeHandle ?: return@detectDragGestures
                                val dx = drag.x / dispW.coerceAtLeast(1f)
                                val dy = drag.y / dispH.coerceAtLeast(1f)
                                val minS = 0.12f
                                when (h) {
                                    CropHandle.TOP_LEFT -> {
                                        leftN = (leftN + dx).coerceIn(0f, rightN - minS)
                                        topN = (topN + dy).coerceIn(0f, bottomN - minS)
                                    }
                                    CropHandle.TOP_RIGHT -> {
                                        rightN = (rightN + dx).coerceIn(leftN + minS, 1f)
                                        topN = (topN + dy).coerceIn(0f, bottomN - minS)
                                    }
                                    CropHandle.BOTTOM_LEFT -> {
                                        leftN = (leftN + dx).coerceIn(0f, rightN - minS)
                                        bottomN = (bottomN + dy).coerceIn(topN + minS, 1f)
                                    }
                                    CropHandle.BOTTOM_RIGHT -> {
                                        rightN = (rightN + dx).coerceIn(leftN + minS, 1f)
                                        bottomN = (bottomN + dy).coerceIn(topN + minS, 1f)
                                    }
                                    CropHandle.TOP -> topN = (topN + dy).coerceIn(0f, bottomN - minS)
                                    CropHandle.BOTTOM -> bottomN = (bottomN + dy).coerceIn(topN + minS, 1f)
                                    CropHandle.LEFT -> leftN = (leftN + dx).coerceIn(0f, rightN - minS)
                                    CropHandle.RIGHT -> rightN = (rightN + dx).coerceIn(leftN + minS, 1f)
                                    CropHandle.MOVE -> {
                                        val w = rightN - leftN
                                        val hh = bottomN - topN
                                        val nl = (leftN + dx).coerceIn(0f, 1f - w)
                                        val nt = (topN + dy).coerceIn(0f, 1f - hh)
                                        leftN = nl; topN = nt; rightN = nl + w; bottomN = nt + hh
                                    }
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(modifier = Modifier.size(dispWDp, dispHDp)) {
                    Image(
                        bitmap = first.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )

                    // 外部暗遮罩 + 三分线 + 四角加粗 L 型拖拽手柄
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val l = leftN * size.width
                        val t = topN * size.height
                        val r = rightN * size.width
                        val b = bottomN * size.height
                        val cw = r - l
                        val ch = b - t
                        val mask = Color.Black.copy(alpha = 0.62f)

                        if (t > 0f) drawRect(mask, Offset(0f, 0f), Size(size.width, t))
                        if (b < size.height) drawRect(mask, Offset(0f, b), Size(size.width, size.height - b))
                        if (l > 0f) drawRect(mask, Offset(0f, t), Size(l, ch))
                        if (r < size.width) drawRect(mask, Offset(r, t), Size(size.width - r, ch))

                        // 边框
                        drawRect(
                            color = Color.White.copy(alpha = 0.95f),
                            topLeft = Offset(l, t),
                            size = Size(cw, ch),
                            style = Stroke(width = 1.4.dp.toPx())
                        )

                        // 三分线
                        val gridColor = Color.White.copy(alpha = 0.32f)
                        val gridW = 0.7.dp.toPx()
                        drawLine(gridColor, Offset(l + cw / 3f, t), Offset(l + cw / 3f, b), gridW)
                        drawLine(gridColor, Offset(l + cw * 2f / 3f, t), Offset(l + cw * 2f / 3f, b), gridW)
                        drawLine(gridColor, Offset(l, t + ch / 3f), Offset(r, t + ch / 3f), gridW)
                        drawLine(gridColor, Offset(l, t + ch * 2f / 3f), Offset(r, t + ch * 2f / 3f), gridW)

                        // 四角 L 型手柄
                        val arm = min(22.dp.toPx(), min(cw, ch) * 0.35f)
                        val sw = 3.4.dp.toPx()
                        drawLine(Color.White, Offset(l, t), Offset(l + arm, t), sw, StrokeCap.Square)
                        drawLine(Color.White, Offset(l, t), Offset(l, t + arm), sw, StrokeCap.Square)
                        drawLine(Color.White, Offset(r, t), Offset(r - arm, t), sw, StrokeCap.Square)
                        drawLine(Color.White, Offset(r, t), Offset(r, t + arm), sw, StrokeCap.Square)
                        drawLine(Color.White, Offset(l, b), Offset(l + arm, b), sw, StrokeCap.Square)
                        drawLine(Color.White, Offset(l, b), Offset(l, b - arm), sw, StrokeCap.Square)
                        drawLine(Color.White, Offset(r, b), Offset(r - arm, b), sw, StrokeCap.Square)
                        drawLine(Color.White, Offset(r, b), Offset(r, b - arm), sw, StrokeCap.Square)
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "拖动四角或边框自由裁选",
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 13.sp
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { leftN = 0f; topN = 0f; rightN = 1f; bottomN = 1f }) {
                Text("还原全图", color = Color.White.copy(alpha = 0.92f), fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun ModelDownloadStage(
    reason: String,
    onCancel: () -> Unit,
    onDownloaded: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isDownloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var statusText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onCancel, enabled = !isDownloading) { Text("取消", color = Color.White) }
            Spacer(Modifier.weight(1f))
            Text("下载抠图模型", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.width(56.dp))
        }

        Spacer(Modifier.weight(1f))

        Text(
            text = "需要下载 MobileSAM 抠图模型",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "$reason\n\n模型包约 35 MB，仅首次下载，后续离线秒抠。",
            color = Color.White.copy(alpha = 0.78f),
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 28.dp)
        )
        Spacer(Modifier.height(26.dp))

        if (isDownloading) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 36.dp)
                    .height(6.dp)
                    .clip(CircleShape),
                color = Color(0xFF0A84FF)
            )
            Spacer(Modifier.height(10.dp))
            Text(statusText, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
        } else {
            Button(
                onClick = {
                    errorText = null
                    isDownloading = true
                    scope.launch {
                        runCatching {
                            MobileSAMModelManager.downloadAndInstall(context) { p, t ->
                                progress = p
                                statusText = t
                            }
                        }.onSuccess {
                            isDownloading = false
                            onDownloaded()
                        }.onFailure { err ->
                            isDownloading = false
                            errorText = err.message ?: "模型下载失败，请检查网络后重试"
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0A84FF)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp)
                    .height(48.dp)
            ) {
                Text("从云端下载模型 (~35 MB)", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
        }

        if (errorText != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = errorText!!,
                color = Color(0xFFFF453A),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 28.dp)
            )
        }

        Spacer(Modifier.weight(1.2f))
    }
}

@Composable
private fun MobileSAMCutoutStage(
    frames: List<Bitmap>,
    delaysMs: List<Int>,
    isAnimated: Boolean,
    onCancel: () -> Unit,
    onComplete: (ByteArray) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var engine by remember { mutableStateOf<MobileSAMOnnxEngine?>(null) }
    var firstEncoded by remember { mutableStateOf<SamEncodedState?>(null) }
    var points by remember { mutableStateOf<List<SamPoint>>(emptyList()) }
    var isFineTuneMode by remember { mutableStateOf(false) }
    var isForegroundMode by remember { mutableStateOf(true) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isBusy by remember { mutableStateOf(true) }
    var statusText by remember { mutableStateOf("正在准备智能抠图…") }
    var errorText by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose { engine?.close() }
    }

    LaunchedEffect(frames) {
        isBusy = true
        statusText = "正在准备智能抠图…"
        errorText = null
        runCatching {
            withContext(Dispatchers.IO) {
                val eng = MobileSAMOnnxEngine(context)
                val enc = eng.encode(frames.first())
                eng to enc
            }
        }.onSuccess { (eng, enc) ->
            engine = eng
            firstEncoded = enc
            points = emptyList()
            previewBitmap = null
            isBusy = false
            statusText = ""
        }.onFailure { err ->
            isBusy = false
            statusText = ""
            errorText = "抠图初始化失败：${err.message}"
        }
    }

    fun rerunDecode(nextPoints: List<SamPoint>, loadingLabel: String = "正在精细抠图…") {
        val eng = engine ?: return
        val enc = firstEncoded ?: return
        isBusy = true
        statusText = loadingLabel
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) { eng.decodeAndComposite(frames.first(), enc, nextPoints) }
            }.onSuccess { out ->
                previewBitmap = out
                isBusy = false
                statusText = ""
            }.onFailure { err ->
                isBusy = false
                statusText = ""
                errorText = err.message
            }
        }
    }

    fun runSmartCutout() {
        val smart = listOf(SamPoint(0.5f, 0.5f, true))
        points = smart
        rerunDecode(smart, loadingLabel = "正在智能抠图…")
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onCancel, enabled = !isBusy) { Text("取消", color = Color.White) }
            Spacer(Modifier.weight(1f))
            Text(
                text = if (isAnimated) "去除背景（动图）" else "去除背景",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.weight(1f))
            TextButton(
                enabled = !isBusy && previewBitmap != null,
                onClick = {
                    val eng = engine ?: return@TextButton
                    if (!isAnimated) {
                        val bmp = previewBitmap ?: return@TextButton
                        scope.launch {
                            val bytes = withContext(Dispatchers.IO) { AvatarMediaCodec.encodePng(bmp) }
                            onComplete(bytes)
                        }
                    } else {
                        val finalPts = if (points.isEmpty()) listOf(SamPoint(0.5f, 0.5f, true)) else points
                        isBusy = true
                        scope.launch {
                            val bytes = withContext(Dispatchers.IO) {
                                val cutoutFrames = ArrayList<Bitmap>(frames.size)
                                for ((idx, frame) in frames.withIndex()) {
                                    withContext(Dispatchers.Main) {
                                        statusText = "正在逐帧抠图 ${idx + 1} / ${frames.size}…"
                                    }
                                    val cut = runCatching {
                                        val enc = eng.encode(frame)
                                        eng.decodeAndComposite(frame, enc, finalPts)
                                    }.getOrDefault(frame)
                                    cutoutFrames.add(cut)
                                }
                                withContext(Dispatchers.Main) { statusText = "正在合成透明 GIF…" }
                                AvatarMediaCodec.encodeTransparentGif(cutoutFrames, delaysMs)
                            }
                            isBusy = false
                            onComplete(bytes)
                        }
                    }
                }
            ) {
                Text(
                    "完成",
                    color = if (previewBitmap != null) Color(0xFF0A84FF) else Color.White.copy(alpha = 0.35f),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Text(
            text = when {
                isFineTuneMode -> "点击画面标记需要保留或擦除的区域"
                previewBitmap == null -> "点击下方「智能抠图」一键去除背景"
                isAnimated -> "抠图完成，点右上角「完成」套用到全部 ${frames.size} 帧，或点「精细调整」微调"
                else -> "不满意可点击下方「精细调整」继续微调"
            },
            color = Color.White.copy(alpha = 0.74f),
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        )

        Spacer(Modifier.height(10.dp))

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val showBmp = previewBitmap ?: frames.first()
            val maxW = with(LocalDensity.current) { (maxWidth - 32.dp).coerceAtLeast(120.dp).toPx() }
            val maxH = with(LocalDensity.current) { (maxHeight - 16.dp).coerceAtLeast(120.dp).toPx() }
            val fit = min(maxW / max(1, showBmp.width).toFloat(), maxH / max(1, showBmp.height).toFloat())
            val dispW = showBmp.width * fit
            val dispH = showBmp.height * fit
            val dispWDp = with(LocalDensity.current) { dispW.toDp() }
            val dispHDp = with(LocalDensity.current) { dispH.toDp() }

            Box(
                modifier = Modifier
                    .size(dispWDp, dispHDp)
                    .clip(RoundedCornerShape(16.dp))
                    .pointerInput(isFineTuneMode, isBusy, firstEncoded, isForegroundMode, points, dispW, dispH) {
                        detectTapGestures { offset ->
                            if (!isFineTuneMode || isBusy || firstEncoded == null) return@detectTapGestures
                            val nx = (offset.x / dispW.coerceAtLeast(1f)).coerceIn(0.01f, 0.99f)
                            val ny = (offset.y / dispH.coerceAtLeast(1f)).coerceIn(0.01f, 0.99f)
                            val next = points.toMutableList()
                            if (next.size >= 9) next.removeAt(0)
                            next.add(SamPoint(nx, ny, isForegroundMode))
                            points = next
                            rerunDecode(next)
                        }
                    }
            ) {
                // 棋盘格透明预览底纹
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val tile = 12.dp.toPx()
                    val cols = ceil(size.width / tile).toInt()
                    val rows = ceil(size.height / tile).toInt()
                    val light = Color(0xFFE6E6E6)
                    val dark = Color(0xFFC8C8C8)
                    for (r in 0 until rows) {
                        for (c in 0 until cols) {
                            drawRect(
                                color = if ((r + c) % 2 == 0) light else dark,
                                topLeft = Offset(c * tile, r * tile),
                                size = Size(tile, tile)
                            )
                        }
                    }
                }

                Image(
                    bitmap = showBmp.asImageBitmap(),
                    contentDescription = "抠图预览",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )

                // 仅在展开「精细调整」时显示标点
                if (isFineTuneMode) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        for (pt in points) {
                            val cx = pt.x * size.width
                            val cy = pt.y * size.height
                            drawCircle(Color.White, radius = 8.dp.toPx(), center = Offset(cx, cy))
                            drawCircle(
                                color = if (pt.isForeground) Color(0xFF34C759) else Color(0xFFFF3B30),
                                radius = 6.dp.toPx(),
                                center = Offset(cx, cy)
                            )
                        }
                    }
                }

                if (isBusy) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.48f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = Color.White)
                            if (statusText.isNotEmpty()) {
                                Text(statusText, color = Color.White, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }

        if (errorText != null) {
            Text(
                text = errorText!!,
                color = Color(0xFFFF453A),
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!isFineTuneMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        enabled = !isBusy && firstEncoded != null,
                        onClick = { runSmartCutout() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0A84FF)),
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) {
                        Text(
                            text = if (previewBitmap == null) "智能抠图" else "重新智能抠图",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (previewBitmap != null) {
                        Box(
                            modifier = Modifier
                                .height(46.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .clickable(enabled = !isBusy) { isFineTuneMode = true }
                                .padding(horizontal = 18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "精细调整",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ModePill(
                        title = "保留 (+)",
                        selected = isForegroundMode,
                        activeColor = Color(0xFF34C759),
                        modifier = Modifier.weight(1f),
                        onClick = { isForegroundMode = true }
                    )
                    ModePill(
                        title = "擦除 (-)",
                        selected = !isForegroundMode,
                        activeColor = Color(0xFFFF3B30),
                        modifier = Modifier.weight(1f),
                        onClick = { isForegroundMode = false }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TextButton(
                        enabled = points.isNotEmpty() && !isBusy,
                        onClick = {
                            val next = points.dropLast(1)
                            points = next
                            if (next.isEmpty()) {
                                previewBitmap = null
                            } else {
                                rerunDecode(next)
                            }
                        }
                    ) {
                        Text("撤销", color = Color.White.copy(alpha = if (points.isNotEmpty()) 0.92f else 0.4f))
                    }
                    TextButton(
                        enabled = !isBusy,
                        onClick = { runSmartCutout() }
                    ) {
                        Text("重置", color = Color.White.copy(alpha = 0.92f))
                    }
                    TextButton(
                        onClick = { isFineTuneMode = false }
                    ) {
                        Text("收起", color = Color.White.copy(alpha = 0.92f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ModePill(
    title: String,
    selected: Boolean,
    activeColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(if (selected) activeColor.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
