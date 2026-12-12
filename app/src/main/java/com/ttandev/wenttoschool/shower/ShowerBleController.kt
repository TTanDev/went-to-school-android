package com.ttandev.wenttoschool.shower

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.ttandev.wenttoschool.core.AppLog
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.util.UUID

data class ScannedBleDevice(
    val mac: String,
    val name: String,
    val rssi: Int,
    val snCode: String,
    val device: BluetoothDevice
)

/**
 * 严格按需（Lazy）BLE 扫描与凯路水控 GATT 会话（FF00 / FF01 / FF02）。
 */
@SuppressLint("MissingPermission")
class ShowerBleController(private val context: Context) {
    companion object {
        private val SERVICE_UUID = UUID.fromString("0000ff00-0000-1000-8000-00805f9b34fb")
        private val NOTIFY_UUID = UUID.fromString("0000ff01-0000-1000-8000-00805f9b34fb")
        private val WRITE_UUID = UUID.fromString("0000ff02-0000-1000-8000-00805f9b34fb")
        private val CCCD_UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
        private const val CHUNK_SIZE = 20

        const val CMD_QUERY = 0x23
        const val CMD_RATE = 0x21
        const val CMD_CLOSE = 0x22
        const val CMD_COLLECT = 0x85
        const val CMD_WRITE_BACK = 0x86
        private const val ACK_OK = 0x80
    }

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _discovered = MutableStateFlow<List<ScannedBleDevice>>(emptyList())
    val discovered: StateFlow<List<ScannedBleDevice>> = _discovered.asStateFlow()

    private val discoveredMap = LinkedHashMap<String, ScannedBleDevice>()
    private var scanCallback: ScanCallback? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val stopScanRunnable = Runnable { stopScan() }

    private var gatt: BluetoothGatt? = null
    private var writeChar: BluetoothGattCharacteristic? = null
    private var readyDeferred: CompletableDeferred<Boolean>? = null
    private var writeDeferred: CompletableDeferred<Boolean>? = null
    private val replyWaiters = mutableMapOf<Int, CompletableDeferred<ByteArray?>>()
    private val rxBuffer = ByteArrayOutputStream()

    val isBluetoothReady: Boolean get() = adapter?.isEnabled == true

    fun startScan() {
        val scanner = adapter?.bluetoothLeScanner
        if (scanner == null || adapter?.isEnabled != true) {
            AppLog.w("蓝牙未开启，无法扫描水表")
            return
        }
        stopScan()
        discoveredMap.clear()
        _discovered.value = emptyList()

        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val dev = result.device ?: return
                val name = result.scanRecord?.deviceName ?: runCatching { dev.name }.getOrNull().orEmpty()
                val mfg = result.scanRecord?.getManufacturerSpecificData(0)
                val hasFee7 = result.scanRecord?.serviceUuids?.any {
                    it.uuid.toString().uppercase().contains("FEE7")
                } == true
                val isWaterMeter = name.contains("KLCXKJ-Water", ignoreCase = true) || (hasFee7 && mfg?.size == 6)
                if (!isWaterMeter) return

                val mac = dev.address?.uppercase().orEmpty()
                val sn = if (mfg != null && mfg.size == 6) {
                    BleFrame.toHex(mfg)
                } else {
                    mac.replace(":", "")
                }
                if (sn.isEmpty()) return
                val isNew = !discoveredMap.containsKey(sn)
                discoveredMap[sn] = ScannedBleDevice(
                    mac = mac,
                    name = name.ifEmpty { "凯路水表" },
                    rssi = result.rssi,
                    snCode = sn,
                    device = dev
                )
                // 保持列表顺序稳定，避免因 RSSI 实时波动导致设备列表不停跳动
                if (isNew) {
                    _discovered.value = discoveredMap.values.toList()
                }
            }

            override fun onScanFailed(errorCode: Int) {
                AppLog.w("BLE 扫描失败", "errorCode=$errorCode")
                stopScan()
            }
        }
        scanCallback = cb
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        runCatching {
            scanner.startScan(null, settings, cb)
            _isScanning.value = true
            mainHandler.removeCallbacks(stopScanRunnable)
            mainHandler.postDelayed(stopScanRunnable, 7_000L)
            AppLog.i("开始按需扫描附近蓝牙水表（7秒后自动停止）")
        }.onFailure {
            AppLog.e("BLE 扫描启动失败", it.message.orEmpty())
            _isScanning.value = false
        }
    }

    fun stopScan() {
        mainHandler.removeCallbacks(stopScanRunnable)
        val cb = scanCallback ?: return
        scanCallback = null
        runCatching { adapter?.bluetoothLeScanner?.stopScan(cb) }
        _isScanning.value = false
    }

    suspend fun connectByMac(macOrSn: String, timeoutMs: Long = 15_000L): Boolean {
        val clean = macOrSn.replace(":", "").replace("-", "").uppercase()
        if (clean.length != 12) return false
        val formattedMac = clean.chunked(2).joinToString(":")
        val device = discoveredMap[clean]?.device
            ?: runCatching { adapter?.getRemoteDevice(formattedMac) }.getOrNull()
            ?: return false

        disconnect()
        val deferred = CompletableDeferred<Boolean>()
        readyDeferred = deferred

        val callback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    deferred.complete(false)
                    failAllWaiters()
                    return
                }
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    g.discoverServices()
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    deferred.complete(false)
                    failAllWaiters()
                }
            }

            override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    deferred.complete(false)
                    return
                }
                val service = g.getService(SERVICE_UUID)
                val notify = service?.getCharacteristic(NOTIFY_UUID)
                val write = service?.getCharacteristic(WRITE_UUID)
                if (notify == null || write == null) {
                    deferred.complete(false)
                    return
                }
                writeChar = write
                g.setCharacteristicNotification(notify, true)
                val cccd = notify.getDescriptor(CCCD_UUID)
                if (cccd != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        g.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                    } else {
                        @Suppress("DEPRECATION")
                        cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        @Suppress("DEPRECATION")
                        g.writeDescriptor(cccd)
                    }
                } else {
                    deferred.complete(true)
                }
            }

            override fun onDescriptorWrite(g: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
                deferred.complete(status == BluetoothGatt.GATT_SUCCESS)
            }

            override fun onCharacteristicWrite(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
                writeDeferred?.complete(status == BluetoothGatt.GATT_SUCCESS)
            }

            @Deprecated("Deprecated in API 33")
            override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
                @Suppress("DEPRECATION")
                handleIncoming(characteristic.value ?: return)
            }

            override fun onCharacteristicChanged(
                g: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                value: ByteArray
            ) {
                handleIncoming(value)
            }
        }

        gatt = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
        val ok = withTimeoutOrNull(timeoutMs) { deferred.await() } == true
        if (!ok) disconnect()
        return ok
    }

    fun disconnect() {
        readyDeferred?.complete(false)
        readyDeferred = null
        failAllWaiters()
        synchronized(rxBuffer) { rxBuffer.reset() }
        runCatching { gatt?.disconnect() }
        runCatching { gatt?.close() }
        gatt = null
        writeChar = null
    }

    private fun failAllWaiters() {
        writeDeferred?.complete(false)
        writeDeferred = null
        synchronized(replyWaiters) {
            replyWaiters.values.forEach { it.complete(null) }
            replyWaiters.clear()
        }
    }

    private fun handleIncoming(chunk: ByteArray) {
        synchronized(rxBuffer) {
            for (b in chunk) {
                if (b == BleFrame.WIRE_START) rxBuffer.reset()
                rxBuffer.write(b.toInt() and 0xFF)
                if (b == BleFrame.WIRE_END) {
                    val wire = rxBuffer.toByteArray()
                    rxBuffer.reset()
                    val frame = BleFrame.parseWire(wire) ?: continue
                    val cmd = BleFrame.cmdOf(frame)
                    val payload = BleFrame.payloadOf(frame) ?: continue
                    synchronized(replyWaiters) {
                        replyWaiters.remove(cmd)?.complete(payload)
                    }
                }
            }
        }
    }

    private suspend fun sendAndAwait(cmd: Int, data: ByteArray, timeoutMs: Long = 8_000L): ByteArray? {
        val g = gatt ?: return null
        val ch = writeChar ?: return null
        synchronized(rxBuffer) { rxBuffer.reset() }
        val waiter = CompletableDeferred<ByteArray?>()
        synchronized(replyWaiters) { replyWaiters[cmd] = waiter }

        val wire = BleFrame.cmdToWire(cmd, data)
        var offset = 0
        while (offset < wire.size) {
            val len = minOf(CHUNK_SIZE, wire.size - offset)
            val slice = wire.copyOfRange(offset, offset + len)
            val wd = CompletableDeferred<Boolean>()
            writeDeferred = wd
            val started = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                g.writeCharacteristic(ch, slice, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT) ==
                    android.bluetooth.BluetoothStatusCodes.SUCCESS
            } else {
                @Suppress("DEPRECATION")
                ch.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                @Suppress("DEPRECATION")
                ch.value = slice
                @Suppress("DEPRECATION")
                g.writeCharacteristic(ch)
            }
            if (!started || withTimeoutOrNull(3_000L) { wd.await() } != true) {
                synchronized(replyWaiters) { replyWaiters.remove(cmd) }
                return null
            }
            offset += len
            if (offset < wire.size) delay(20)
        }
        val reply = withTimeoutOrNull(timeoutMs) { waiter.await() }
        synchronized(replyWaiters) { replyWaiters.remove(cmd) }
        return reply
    }

    suspend fun queryState(): DeviceState? {
        val payload = sendAndAwait(CMD_QUERY, byteArrayOf(0), 8_000L) ?: return null
        return DeviceStateParser.parse(payload)
    }

    suspend fun writeRate(downData: ByteArray): Boolean {
        val payload = sendAndAwait(CMD_RATE, downData, 10_000L) ?: return false
        return payload.isNotEmpty() && (payload[0].toInt() and 0xFF) == ACK_OK
    }

    suspend fun closeValve(): Boolean {
        val payload = sendAndAwait(CMD_CLOSE, byteArrayOf(0), 8_000L) ?: return false
        val first = payload.firstOrNull()?.toInt()?.and(0xFF) ?: return false
        return first == ACK_OK || first == 0x81
    }

    suspend fun collectConsumeData(): ByteArray? = sendAndAwait(CMD_COLLECT, byteArrayOf(0), 10_000L)

    suspend fun writeBack(clearData: ByteArray): Boolean {
        val payload = sendAndAwait(CMD_WRITE_BACK, clearData, 10_000L) ?: return false
        return payload.isNotEmpty() && (payload[0].toInt() and 0xFF) == ACK_OK
    }
}
