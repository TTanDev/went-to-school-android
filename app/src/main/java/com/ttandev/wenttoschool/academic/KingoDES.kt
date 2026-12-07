package com.ttandev.wenttoschool.academic

/**
 * 青果教务的 DES 变体。
 * 注意：密钥扩展用了列转置写法的 PC1，与标准 DES 不同，不能用 javax.crypto DES 替代。
 */
object KingoDES {
    private val ipTable = intArrayOf(
        58, 50, 42, 34, 26, 18, 10, 2, 60, 52, 44, 36, 28, 20, 12, 4,
        62, 54, 46, 38, 30, 22, 14, 6, 64, 56, 48, 40, 32, 24, 16, 8,
        57, 49, 41, 33, 25, 17, 9, 1, 59, 51, 43, 35, 27, 19, 11, 3,
        61, 53, 45, 37, 29, 21, 13, 5, 63, 55, 47, 39, 31, 23, 15, 7
    )

    private val fpTable = intArrayOf(
        40, 8, 48, 16, 56, 24, 64, 32, 39, 7, 47, 15, 55, 23, 63, 31,
        38, 6, 46, 14, 54, 22, 62, 30, 37, 5, 45, 13, 53, 21, 61, 29,
        36, 4, 44, 12, 52, 20, 60, 28, 35, 3, 43, 11, 51, 19, 59, 27,
        34, 2, 42, 10, 50, 18, 58, 26, 33, 1, 41, 9, 49, 17, 57, 25
    )

    private val pTable = intArrayOf(
        15, 6, 19, 20, 28, 11, 27, 16, 0, 14, 22, 25, 4, 17, 30, 9,
        1, 7, 23, 13, 31, 26, 2, 8, 18, 12, 29, 5, 21, 10, 3, 24
    )

    private val pc2Table = intArrayOf(
        13, 16, 10, 23, 0, 4, 2, 27, 14, 5, 20, 9, 22, 18, 11, 3,
        25, 7, 15, 6, 26, 19, 12, 1, 40, 51, 30, 36, 46, 54, 29, 39,
        50, 44, 32, 47, 43, 48, 38, 55, 33, 52, 45, 41, 49, 35, 28, 31
    )

    private val loopTable = intArrayOf(
        1, 1, 2, 2, 2, 2, 2, 2, 1, 2, 2, 2, 2, 2, 2, 1
    )

    private val sBoxTable = arrayOf(
        arrayOf(
            intArrayOf(14, 4, 13, 1, 2, 15, 11, 8, 3, 10, 6, 12, 5, 9, 0, 7),
            intArrayOf(0, 15, 7, 4, 14, 2, 13, 1, 10, 6, 12, 11, 9, 5, 3, 8),
            intArrayOf(4, 1, 14, 8, 13, 6, 2, 11, 15, 12, 9, 7, 3, 10, 5, 0),
            intArrayOf(15, 12, 8, 2, 4, 9, 1, 7, 5, 11, 3, 14, 10, 0, 6, 13)
        ),
        arrayOf(
            intArrayOf(15, 1, 8, 14, 6, 11, 3, 4, 9, 7, 2, 13, 12, 0, 5, 10),
            intArrayOf(3, 13, 4, 7, 15, 2, 8, 14, 12, 0, 1, 10, 6, 9, 11, 5),
            intArrayOf(0, 14, 7, 11, 10, 4, 13, 1, 5, 8, 12, 6, 9, 3, 2, 15),
            intArrayOf(13, 8, 10, 1, 3, 15, 4, 2, 11, 6, 7, 12, 0, 5, 14, 9)
        ),
        arrayOf(
            intArrayOf(10, 0, 9, 14, 6, 3, 15, 5, 1, 13, 12, 7, 11, 4, 2, 8),
            intArrayOf(13, 7, 0, 9, 3, 4, 6, 10, 2, 8, 5, 14, 12, 11, 15, 1),
            intArrayOf(13, 6, 4, 9, 8, 15, 3, 0, 11, 1, 2, 12, 5, 10, 14, 7),
            intArrayOf(1, 10, 13, 0, 6, 9, 8, 7, 4, 15, 14, 3, 11, 5, 2, 12)
        ),
        arrayOf(
            intArrayOf(7, 13, 14, 3, 0, 6, 9, 10, 1, 2, 8, 5, 11, 12, 4, 15),
            intArrayOf(13, 8, 11, 5, 6, 15, 0, 3, 4, 7, 2, 12, 1, 10, 14, 9),
            intArrayOf(10, 6, 9, 0, 12, 11, 7, 13, 15, 1, 3, 14, 5, 2, 8, 4),
            intArrayOf(3, 15, 0, 6, 10, 1, 13, 8, 9, 4, 5, 11, 12, 7, 2, 14)
        ),
        arrayOf(
            intArrayOf(2, 12, 4, 1, 7, 10, 11, 6, 8, 5, 3, 15, 13, 0, 14, 9),
            intArrayOf(14, 11, 2, 12, 4, 7, 13, 1, 5, 0, 15, 10, 3, 9, 8, 6),
            intArrayOf(4, 2, 1, 11, 10, 13, 7, 8, 15, 9, 12, 5, 6, 3, 0, 14),
            intArrayOf(11, 8, 12, 7, 1, 14, 2, 13, 6, 15, 0, 9, 10, 4, 5, 3)
        ),
        arrayOf(
            intArrayOf(12, 1, 10, 15, 9, 2, 6, 8, 0, 13, 3, 4, 14, 7, 5, 11),
            intArrayOf(10, 15, 4, 2, 7, 12, 9, 5, 6, 1, 13, 14, 0, 11, 3, 8),
            intArrayOf(9, 14, 15, 5, 2, 8, 12, 3, 7, 0, 4, 10, 1, 13, 11, 6),
            intArrayOf(4, 3, 2, 12, 9, 5, 15, 10, 11, 14, 1, 7, 6, 0, 8, 13)
        ),
        arrayOf(
            intArrayOf(4, 11, 2, 14, 15, 0, 8, 13, 3, 12, 9, 7, 5, 10, 6, 1),
            intArrayOf(13, 0, 11, 7, 4, 9, 1, 10, 14, 3, 5, 12, 2, 15, 8, 6),
            intArrayOf(1, 4, 11, 13, 12, 3, 7, 14, 10, 15, 6, 8, 0, 5, 9, 2),
            intArrayOf(6, 11, 13, 8, 1, 4, 10, 7, 9, 5, 0, 15, 14, 2, 3, 12)
        ),
        arrayOf(
            intArrayOf(13, 2, 8, 4, 6, 15, 11, 1, 10, 9, 3, 14, 5, 0, 12, 7),
            intArrayOf(1, 15, 13, 8, 10, 3, 7, 4, 12, 5, 6, 11, 0, 14, 9, 2),
            intArrayOf(7, 11, 4, 1, 9, 12, 14, 2, 0, 6, 10, 13, 15, 3, 5, 8),
            intArrayOf(2, 1, 14, 7, 4, 10, 8, 13, 15, 12, 9, 0, 3, 5, 6, 11)
        )
    )

    fun encrypt(plain: String, key: String): String {
        val keys = keyBlocks(key)
        if (keys.isEmpty()) return ""
        val sb = StringBuilder()
        var i = 0
        while (i < plain.length) {
            val end = minOf(i + 4, plain.length)
            val block = ByteArray(8)
            for (j in 0 until (end - i)) {
                val u = plain[i + j].code
                block[j * 2] = ((u ushr 8) and 0xFF).toByte()
                block[j * 2 + 1] = (u and 0xFF).toByte()
            }
            var bits = strToBt(block)
            for (k in keys) {
                bits = enc(bits, k)
            }
            sb.append(btToHex(bits))
            i = end
        }
        return sb.toString()
    }

    private fun keyBlocks(key: String): List<IntArray> {
        if (key.isEmpty()) return emptyList()
        val blocks = mutableListOf<IntArray>()
        var i = 0
        while (i < key.length) {
            val end = minOf(i + 4, key.length)
            val block = ByteArray(8)
            for (j in 0 until (end - i)) {
                val u = key[i + j].code
                block[j * 2] = ((u ushr 8) and 0xFF).toByte()
                block[j * 2 + 1] = (u and 0xFF).toByte()
            }
            blocks.add(strToBt(block))
            i = end
        }
        return blocks
    }

    private fun strToBt(bytes: ByteArray): IntArray {
        val bits = IntArray(64)
        for (i in 0 until 8) {
            val b = bytes[i].toInt() and 0xFF
            for (j in 0 until 8) {
                bits[i * 8 + j] = (b ushr (7 - j)) and 1
            }
        }
        return bits
    }

    private fun btToHex(bits: IntArray): String {
        val hexChars = "0123456789ABCDEF"
        val sb = StringBuilder(16)
        for (i in 0 until 16) {
            var v = 0
            for (j in 0 until 4) {
                v = (v shl 1) or bits[i * 4 + j]
            }
            sb.append(hexChars[v])
        }
        return sb.toString()
    }

    private fun initPermute(d: IntArray): IntArray = IntArray(64) { i -> d[ipTable[i] - 1] }
    private fun finallyPermute(d: IntArray): IntArray = IntArray(64) { i -> d[fpTable[i] - 1] }

    private fun expand(right: IntArray): IntArray {
        val out = IntArray(48)
        for (i in 0 until 8) {
            out[i * 6 + 0] = if (i == 0) right[31] else right[i * 4 - 1]
            out[i * 6 + 1] = right[i * 4 + 0]
            out[i * 6 + 2] = right[i * 4 + 1]
            out[i * 6 + 3] = right[i * 4 + 2]
            out[i * 6 + 4] = right[i * 4 + 3]
            out[i * 6 + 5] = if (i == 7) right[0] else right[i * 4 + 4]
        }
        return out
    }

    private fun sBoxPermute(e: IntArray): IntArray {
        val out = IntArray(32)
        for (m in 0 until 8) {
            val row = e[m * 6 + 0] * 2 + e[m * 6 + 5]
            val col = e[m * 6 + 1] * 8 + e[m * 6 + 2] * 4 + e[m * 6 + 3] * 2 + e[m * 6 + 4]
            val v = sBoxTable[m][row][col]
            for (n in 0 until 4) {
                out[m * 4 + n] = (v ushr (3 - n)) and 1
            }
        }
        return out
    }

    private fun pPermute(s: IntArray): IntArray = IntArray(32) { i -> s[pTable[i]] }

    private fun xor(a: IntArray, b: IntArray): IntArray = IntArray(a.size) { i -> a[i] xor b[i] }

    private fun generateKeys(keyByte: IntArray): Array<IntArray> {
        val key = IntArray(56)
        for (i in 0 until 7) {
            var j = 0
            var k = 7
            while (j < 8) {
                key[i * 8 + j] = keyByte[8 * k + i]
                j++
                k--
            }
        }
        return Array(16) { i ->
            repeat(loopTable[i]) {
                val tempLeft = key[0]
                val tempRight = key[28]
                for (k in 0 until 27) {
                    key[k] = key[k + 1]
                    key[28 + k] = key[29 + k]
                }
                key[27] = tempLeft
                key[55] = tempRight
            }
            IntArray(48) { m -> key[pc2Table[m]] }
        }
    }

    private fun enc(dataByte: IntArray, keyByte: IntArray): IntArray {
        val keys = generateKeys(keyByte)
        val ipByte = initPermute(dataByte)
        var left = ipByte.copyOfRange(0, 32)
        var right = ipByte.copyOfRange(32, 64)
        for (i in 0 until 16) {
            val tempLeft = left
            left = right
            right = xor(pPermute(sBoxPermute(xor(expand(right), keys[i]))), tempLeft)
        }
        return finallyPermute(right + left)
    }
}
