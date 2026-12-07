package com.ttandev.wenttoschool.shower

/**
 * 凯路水控 BLE 帧协议与 0x23 状态帧解析。
 */
object BleFrame {
    const val HEAD: Byte = 0x60
    const val TAIL: Byte = 0x16
    const val WIRE_START: Byte = 0x23 // '#'
    const val WIRE_END: Byte = 0x0A   // '\n'
    private const val FLAG: Byte = 0x80.toByte()
    private val HEX_CHARS = "0123456789ABCDEF".toCharArray()

    fun build(cmd: Int, data: ByteArray = ByteArray(0)): ByteArray {
        val len = data.size + 3
        val frame = ByteArray(data.size + 8)
        frame[0] = HEAD
        frame[1] = 0
        frame[2] = (len and 0xFF).toByte()
        frame[3] = FLAG
        frame[4] = (cmd and 0xFF).toByte()
        frame[5] = 0
        System.arraycopy(data, 0, frame, 6, data.size)

        var sum = 0
        for (b in data) sum += (b.toInt() and 0xFF)
        frame[6 + data.size] = ((sum + 0x80 + (cmd and 0xFF)) % 256).toByte()
        frame[7 + data.size] = TAIL
        return frame
    }

    fun toWire(frame: ByteArray): ByteArray {
        val hex = toHex(frame).toByteArray(Charsets.US_ASCII)
        val out = ByteArray(hex.size + 2)
        out[0] = WIRE_START
        System.arraycopy(hex, 0, out, 1, hex.size)
        out[out.size - 1] = WIRE_END
        return out
    }

    fun cmdToWire(cmd: Int, data: ByteArray = ByteArray(0)): ByteArray = toWire(build(cmd, data))

    fun parseWire(wire: ByteArray): ByteArray? {
        if (wire.isEmpty() || wire.last() != WIRE_END) return null
        val start = if (wire.first() == WIRE_START) 1 else 0
        val hexLen = wire.size - start - 1
        if (hexLen <= 0 || hexLen % 2 != 0) return null
        val hexStr = String(wire, start, hexLen, Charsets.US_ASCII)
        val frame = fromHex(hexStr) ?: return null
        return if (verify(frame)) frame else null
    }

    fun verify(frame: ByteArray): Boolean {
        if (frame.size < 8 || frame[0] != HEAD) return false
        val len = frame[2].toInt() and 0xFF
        if (frame.size != len + 5 || frame.last() != TAIL) return false
        val dataLen = len - 3
        if (dataLen < 0) return false
        var sum = 0
        for (i in 0 until dataLen) sum += (frame[6 + i].toInt() and 0xFF)
        val expected = (sum + (frame[3].toInt() and 0xFF) + (frame[4].toInt() and 0xFF)) % 256
        return (frame[frame.size - 2].toInt() and 0xFF) == expected
    }

    fun payloadOf(frame: ByteArray): ByteArray? {
        if (!verify(frame)) return null
        val dataLen = (frame[2].toInt() and 0xFF) - 3
        if (dataLen < 0) return null
        return frame.copyOfRange(6, 6 + dataLen)
    }

    fun cmdOf(frame: ByteArray): Int = frame[4].toInt() and 0xFF

    fun toHex(bytes: ByteArray): String {
        val out = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = HEX_CHARS[v ushr 4]
            out[i * 2 + 1] = HEX_CHARS[v and 0x0F]
        }
        return String(out)
    }

    fun fromHex(hex: String): ByteArray? {
        if (hex.length % 2 != 0) return null
        val out = ByteArray(hex.length / 2)
        for (i in out.indices) {
            val hi = Character.digit(hex[i * 2], 16)
            val lo = Character.digit(hex[i * 2 + 1], 16)
            if (hi < 0 || lo < 0) return null
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }
}

data class DeviceState(
    val protocolType: String,
    val randomNumber: String,
    val state: Int,
    val devType: Int,
    val a1: Int,
    val mac: String,
    val payloadLength: Int
) {
    val isIdle: Boolean get() = state == 0
    val hasPendingSettle: Boolean get() = state == 3 || state == 6
}

object DeviceStateParser {
    fun parse(p: ByteArray): DeviceState? {
        if (p.isEmpty() || (p[0].toInt() and 0xFF) != 0x80) return null
        fun hex(start: Int, endExclusive: Int): String =
            (start until endExclusive).joinToString("") { "%02X".format(p[it].toInt() and 0xFF) }

        return when {
            p.size == 28 -> DeviceState(
                protocolType = "",
                randomNumber = hex(21, 23),
                state = p[19].toInt() and 0xFF,
                devType = p[23].toInt() and 0xFF,
                a1 = p[24].toInt() and 0xFF,
                mac = hex(13, 19),
                payloadLength = p.size
            )
            p.size >= 31 -> DeviceState(
                protocolType = "%02X".format(p[19].toInt() and 0xFF),
                randomNumber = hex(24, 28),
                state = p[28].toInt() and 0xFF,
                devType = p[29].toInt() and 0xFF,
                a1 = p[30].toInt() and 0xFF,
                mac = hex(13, 19),
                payloadLength = p.size
            )
            else -> null
        }
    }
}
