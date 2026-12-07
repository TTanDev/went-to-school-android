package com.ttandev.wenttoschool.shower

import com.ttandev.wenttoschool.core.AppLog
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * 蓝牙水表请求签名（嵌套 MD5）与凯路设备域 AES-128-ECB 解密。
 */
object ShowerSigner {
    private const val OUTER_KEY = "&key=sign-kailu-855c74a88b8b494187c99b08b8c9a744"

    fun md5Hex(s: String): String {
        val md = MessageDigest.getInstance("MD5")
        return md.digest(s.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    fun signParams(sessionKey: String, raw: String): String? {
        if (sessionKey.isEmpty()) {
            AppLog.w("签名被拒：sessionKey 为空")
            return null
        }
        val inner = md5Hex("$raw&key=$sessionKey")
        return md5Hex(inner + OUTER_KEY)
    }

    fun raw(params: Map<String, String?>): String =
        params.keys.sorted().joinToString("") { k ->
            val v = params[k]
            if (v == null) "" else k + v
        }

    fun macType(type: Int, a1: Int): String = "%02x%02x".format(type and 0xFF, a1 and 0xFF)

    fun signRateOrder(
        loginCode: String,
        telephone: String,
        deviceId: String,
        xfModel: String,
        randomNumber: String
    ): String? = signParams(
        sessionKey = loginCode,
        raw = raw(
            mapOf(
                "telephone" to telephone,
                "deviceId" to deviceId,
                "xfModel" to xfModel,
                "randomNumber" to randomNumber.lowercase()
            )
        )
    )

    fun signUpload(loginCode: String, telephone: String, xfData: String): String? = signParams(
        sessionKey = loginCode,
        raw = raw(
            mapOf(
                "loginCode" to loginCode,
                "telephone" to telephone,
                "xfData" to xfData.lowercase()
            )
        )
    )

    fun signFail(loginCode: String, telephone: String, consumeDate: String): String? = signParams(
        sessionKey = loginCode,
        raw = raw(
            mapOf(
                "consumeDate" to consumeDate,
                "loginCode" to loginCode,
                "telephone" to telephone
            )
        )
    )

    /** 密码登录加密：MD5 -> 后 10 位 -> 大写 */
    fun encryptPassword(raw: String): String {
        val md5 = md5Hex(raw)
        val tail = if (md5.length >= 10) md5.takeLast(10) else md5
        return tail.uppercase()
    }

    /** 短信验证码 secret：MD5(前3位 + 后4位 + "klcx") */
    fun smsSecret(phone: String): String = md5Hex(phone.take(3) + phone.takeLast(4) + "klcx")
}

object KlcxkjCrypto {
    private const val AES_KEY = "20210118klcx@002"
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    fun decryptByAes(cipherText: String): String? {
        if (cipherText.trim().isEmpty()) return null
        val decoded = base64Decode(cipherText) ?: return null
        val decrypted = if (decoded.size % 16 == 0 && decoded.isNotEmpty()) {
            aesEcbDecrypt(decoded) ?: decoded
        } else {
            decoded
        }
        val text = stripPaddingToText(decrypted)
        return text.ifEmpty { null }
    }

    private fun aesEcbDecrypt(data: ByteArray): ByteArray? = runCatching {
        val cipher = Cipher.getInstance("AES/ECB/NoPadding")
        val keySpec = SecretKeySpec(AES_KEY.toByteArray(Charsets.UTF_8), "AES")
        cipher.init(Cipher.DECRYPT_MODE, keySpec)
        cipher.doFinal(data)
    }.getOrNull()

    private fun stripPaddingToText(data: ByteArray): String {
        val n = data.size
        if (n == 0) return ""
        var effectiveLen = n
        val last = data[n - 1].toInt() and 0xFF
        if (last in 1..n) {
            for (i in (n - 1) downTo (n - last)) {
                if ((data[i].toInt() and 0xFF) != last) return ""
            }
            effectiveLen = n - last
        }
        var zeroIdx = effectiveLen
        for (i in 0 until effectiveLen) {
            if (data[i].toInt() == 0) {
                zeroIdx = i
                break
            }
        }
        return String(data, 0, zeroIdx, Charsets.UTF_8)
    }

    private fun base64Decode(input: String): ByteArray? {
        val out = ArrayList<Byte>(input.length * 3 / 4)
        val quad = IntArray(4)
        var cnt = 0
        for (ch in input) {
            if (ch == '=') break
            val v = ALPHABET.indexOf(ch)
            if (v < 0) break
            quad[cnt++] = v
            if (cnt == 4) {
                out.add((((quad[0] shl 2) or ((quad[1] and 0x30) ushr 4)) and 0xFF).toByte())
                out.add(((((quad[1] and 0x0F) shl 4) or ((quad[2] and 0x3C) ushr 2)) and 0xFF).toByte())
                out.add(((((quad[2] and 0x03) shl 6) or quad[3]) and 0xFF).toByte())
                cnt = 0
            }
        }
        if (cnt == 2) {
            out.add((((quad[0] shl 2) or ((quad[1] and 0x30) ushr 4)) and 0xFF).toByte())
        } else if (cnt == 3) {
            out.add((((quad[0] shl 2) or ((quad[1] and 0x30) ushr 4)) and 0xFF).toByte())
            out.add(((((quad[1] and 0x0F) shl 4) or ((quad[2] and 0x3C) ushr 2)) and 0xFF).toByte())
        }
        return if (out.isEmpty()) null else out.toByteArray()
    }
}
