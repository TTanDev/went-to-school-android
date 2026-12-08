package com.ttandev.wenttoschool.ecard

import java.math.BigInteger
import java.security.SecureRandom

/**
 * 纯 Kotlin 国密 SM3（GM/T 0004-2012）与 SM2 公钥加密（GM/T 0003.2-2012，C1||C3||C2，带 04 前缀）。
 * 零第三方依赖（基于 JVM 内置 BigInteger），不引入 BouncyCastle，不增加 APK 体积。
 */
object SM2Crypto {
    private val P = BigInteger("FFFFFFFEFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFF00000000FFFFFFFFFFFFFFFF", 16)
    private val A = BigInteger("FFFFFFFEFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFF00000000FFFFFFFFFFFFFFFC", 16)
    private val N = BigInteger("FFFFFFFEFFFFFFFFFFFFFFFFFFFFFFFF7203DF6B21C6052B53BBF40939D54123", 16)
    private val GX = BigInteger("32C4AE2C1F1981195F9904466A39C9948FE30BBFF2660BE1715A4589334C74C7", 16)
    private val GY = BigInteger("BC3736A2F4F6779C59BDCEE36B692153D0A9877CC62A474002DF32E52139F0A0", 16)
    private val THREE = BigInteger.valueOf(3)
    private val rng = SecureRandom()

    // MARK: - SM3 Hash (GM/T 0004-2012)

    fun sm3(data: ByteArray): ByteArray {
        val bitLen = data.size.toLong() * 8L
        val padLen = ((56 - (data.size + 1) % 64) + 64) % 64
        val msg = ByteArray(data.size + 1 + padLen + 8)
        System.arraycopy(data, 0, msg, 0, data.size)
        msg[data.size] = 0x80.toByte()
        for (i in 0 until 8) {
            msg[msg.size - 8 + i] = ((bitLen ushr ((7 - i) * 8)) and 0xFF).toByte()
        }

        val v = intArrayOf(
            0x7380166F, 0x4914B2B9, 0x172442D7, 0xDA8A0600.toInt(),
            0xA96F30BC.toInt(), 0x163138AA, 0xE38DEE4D.toInt(), 0xB0FB0E4E.toInt()
        )
        val w = IntArray(68)
        val w1 = IntArray(64)

        var offset = 0
        while (offset < msg.size) {
            for (i in 0 until 16) {
                val idx = offset + i * 4
                w[i] = ((msg[idx].toInt() and 0xFF) shl 24) or
                    ((msg[idx + 1].toInt() and 0xFF) shl 16) or
                    ((msg[idx + 2].toInt() and 0xFF) shl 8) or
                    (msg[idx + 3].toInt() and 0xFF)
            }
            for (j in 16 until 68) {
                w[j] = p1(w[j - 16] xor w[j - 9] xor rotl(w[j - 3], 15)) xor
                    rotl(w[j - 13], 7) xor w[j - 6]
            }
            for (j in 0 until 64) {
                w1[j] = w[j] xor w[j + 4]
            }

            var a = v[0]; var b = v[1]; var c = v[2]; var d = v[3]
            var e = v[4]; var f = v[5]; var g = v[6]; var h = v[7]

            for (j in 0 until 64) {
                val tj = if (j < 16) 0x79CC4519 else 0x7A879D8A.toInt()
                val ss1 = rotl(rotl(a, 12) + e + rotl(tj, j % 32), 7)
                val ss2 = ss1 xor rotl(a, 12)
                val ff = if (j < 16) (a xor b xor c) else ((a and b) or (a and c) or (b and c))
                val gg = if (j < 16) (e xor f xor g) else ((e and f) or (e.inv() and g))
                val tt1 = ff + d + ss2 + w1[j]
                val tt2 = gg + h + ss1 + w[j]
                d = c
                c = rotl(b, 9)
                b = a
                a = tt1
                h = g
                g = rotl(f, 19)
                f = e
                e = p0(tt2)
            }

            v[0] = v[0] xor a; v[1] = v[1] xor b; v[2] = v[2] xor c; v[3] = v[3] xor d
            v[4] = v[4] xor e; v[5] = v[5] xor f; v[6] = v[6] xor g; v[7] = v[7] xor h
            offset += 64
        }

        val out = ByteArray(32)
        for (i in 0 until 8) {
            out[i * 4] = (v[i] ushr 24).toByte()
            out[i * 4 + 1] = (v[i] ushr 16).toByte()
            out[i * 4 + 2] = (v[i] ushr 8).toByte()
            out[i * 4 + 3] = v[i].toByte()
        }
        return out
    }

    private fun rotl(x: Int, n: Int): Int {
        val s = n and 31
        return if (s == 0) x else (x shl s) or (x ushr (32 - s))
    }

    private fun p0(x: Int): Int = x xor rotl(x, 9) xor rotl(x, 17)
    private fun p1(x: Int): Int = x xor rotl(x, 15) xor rotl(x, 23)

    // MARK: - Jacobian Point Arithmetic on sm2p256v1

    private class JPoint(val x: BigInteger, val y: BigInteger, val z: BigInteger) {
        val isInfinity: Boolean get() = z.signum() == 0
        companion object {
            val INFINITY = JPoint(BigInteger.ONE, BigInteger.ONE, BigInteger.ZERO)
        }
    }

    private fun modP(v: BigInteger): BigInteger {
        val r = v.mod(P)
        return if (r.signum() < 0) r.add(P) else r
    }

    private fun pointDouble(pt: JPoint): JPoint {
        if (pt.isInfinity || pt.y.signum() == 0) return JPoint.INFINITY
        val z2 = pt.z.multiply(pt.z).mod(P)
        val m = THREE.multiply(pt.x.subtract(z2)).multiply(pt.x.add(z2)).mod(P)
        val y2 = pt.y.multiply(pt.y).mod(P)
        val s = pt.x.multiply(y2).shiftLeft(2).mod(P)
        val x3 = modP(m.multiply(m).subtract(s.shiftLeft(1)))
        val y4 = y2.multiply(y2).mod(P)
        val y3 = modP(m.multiply(s.subtract(x3)).subtract(y4.shiftLeft(3)))
        val z3 = pt.y.multiply(pt.z).shiftLeft(1).mod(P)
        return JPoint(x3, y3, z3)
    }

    private fun pointAdd(p1: JPoint, p2: JPoint): JPoint {
        if (p1.isInfinity) return p2
        if (p2.isInfinity) return p1
        val z1z1 = p1.z.multiply(p1.z).mod(P)
        val z2z2 = p2.z.multiply(p2.z).mod(P)
        val u1 = p1.x.multiply(z2z2).mod(P)
        val u2 = p2.x.multiply(z1z1).mod(P)
        val s1 = p1.y.multiply(p2.z).mod(P).multiply(z2z2).mod(P)
        val s2 = p2.y.multiply(p1.z).mod(P).multiply(z1z1).mod(P)
        if (u1 == u2) {
            return if (s1 == s2) pointDouble(p1) else JPoint.INFINITY
        }
        val h = modP(u2.subtract(u1))
        val r = modP(s2.subtract(s1))
        val h2 = h.multiply(h).mod(P)
        val h3 = h.multiply(h2).mod(P)
        val u1h2 = u1.multiply(h2).mod(P)
        val x3 = modP(r.multiply(r).subtract(h3).subtract(u1h2.shiftLeft(1)))
        val y3 = modP(r.multiply(u1h2.subtract(x3)).subtract(s1.multiply(h3)))
        val z3 = h.multiply(p1.z).mod(P).multiply(p2.z).mod(P)
        return JPoint(x3, y3, z3)
    }

    private fun scalarMul(k: BigInteger, bx: BigInteger, by: BigInteger): Pair<BigInteger, BigInteger>? {
        var acc = JPoint.INFINITY
        val addend = JPoint(bx, by, BigInteger.ONE)
        for (i in k.bitLength() - 1 downTo 0) {
            acc = pointDouble(acc)
            if (k.testBit(i)) acc = pointAdd(acc, addend)
        }
        if (acc.isInfinity) return null
        val zInv = acc.z.modInverse(P)
        val zInv2 = zInv.multiply(zInv).mod(P)
        val zInv3 = zInv2.multiply(zInv).mod(P)
        return Pair(acc.x.multiply(zInv2).mod(P), acc.y.multiply(zInv3).mod(P))
    }

    private fun to32Bytes(v: BigInteger): ByteArray {
        val raw = v.toByteArray()
        val out = ByteArray(32)
        if (raw.size >= 32) {
            System.arraycopy(raw, raw.size - 32, out, 0, 32)
        } else {
            System.arraycopy(raw, 0, out, 32 - raw.size, raw.size)
        }
        return out
    }

    private fun kdf(z: ByteArray, length: Int): ByteArray {
        val out = ByteArray(length)
        var offset = 0
        var ct = 1
        val input = ByteArray(z.size + 4)
        System.arraycopy(z, 0, input, 0, z.size)
        while (offset < length) {
            input[z.size] = (ct ushr 24).toByte()
            input[z.size + 1] = (ct ushr 16).toByte()
            input[z.size + 2] = (ct ushr 8).toByte()
            input[z.size + 3] = ct.toByte()
            val h = sm3(input)
            val copy = minOf(h.size, length - offset)
            System.arraycopy(h, 0, out, offset, copy)
            offset += copy
            ct++
        }
        return out
    }

    private fun randomScalar(): BigInteger {
        val bytes = ByteArray(32)
        while (true) {
            rng.nextBytes(bytes)
            val k = BigInteger(1, bytes)
            if (k.signum() > 0 && k < N) return k
        }
    }

    /**
     * SM2 加密，返回小写十六进制：`04 || C1(x||y) || C3 || C2`。
     */
    fun encryptHex(plain: ByteArray, publicKeyHex: String): String {
        var pk = publicKeyHex.trim()
        if (pk.startsWith("04") && pk.length == 130) pk = pk.substring(2)
        require(pk.length == 128) { "Invalid SM2 public key length" }
        val px = BigInteger(pk.substring(0, 64), 16)
        val py = BigInteger(pk.substring(64, 128), 16)

        repeat(16) {
            val k = randomScalar()
            val c1 = scalarMul(k, GX, GY) ?: return@repeat
            val s = scalarMul(k, px, py) ?: return@repeat
            val x2 = to32Bytes(s.first)
            val y2 = to32Bytes(s.second)
            val t = kdf(x2 + y2, plain.size)
            if (t.all { it == 0.toByte() }) return@repeat

            val c2 = ByteArray(plain.size) { i -> (plain[i].toInt() xor t[i].toInt()).toByte() }
            val c3 = sm3(x2 + plain + y2)

            val full = ByteArray(1 + 64 + 32 + c2.size)
            full[0] = 0x04
            System.arraycopy(to32Bytes(c1.first), 0, full, 1, 32)
            System.arraycopy(to32Bytes(c1.second), 0, full, 33, 32)
            System.arraycopy(c3, 0, full, 65, 32)
            System.arraycopy(c2, 0, full, 97, c2.size)
            return full.joinToString("") { "%02x".format(it) }
        }
        error("SM2 encrypt failed")
    }
}
