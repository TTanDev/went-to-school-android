package com.ttandev.wenttoschool.shower

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

object FlexibleDoubleSerializer : KSerializer<Double?> {
    override val descriptor = PrimitiveSerialDescriptor("FlexibleDouble", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: Double?) {
        if (value == null) encoder.encodeString("") else encoder.encodeDouble(value)
    }

    override fun deserialize(decoder: Decoder): Double? {
        val jsonDecoder = decoder as? JsonDecoder ?: return runCatching { decoder.decodeDouble() }.getOrNull()
        val element = jsonDecoder.decodeJsonElement()
        val prim = element as? JsonPrimitive ?: return null
        return prim.doubleOrNull ?: prim.content.trim().toDoubleOrNull()
    }
}

@Serializable
data class ApiResponse<T>(
    val success: Boolean = false,
    val data: T? = null,
    val errorCode: Int? = null,
    val errorMessage: String? = null,
    val msg: String? = null
) {
    val displayMessage: String?
        get() = (errorMessage ?: msg)?.takeIf { it.isNotBlank() }
}

@Serializable
data class LoginData(
    val userId: Long? = null,
    val loginCode: String? = null,
    val userAccount: UserAccount? = null
)

@Serializable
data class UserAccount(
    val accountId: Long? = null,
    val name: String? = null,
    val projectId: Long? = null
)

@Serializable
data class DeviceInfo(
    val deviceId: Long? = null,
    val deviceName: String? = null,
    val deviceDesc: String? = null,
    val macAddress: String? = null,
    val realMac: String? = null,
    val snCode: String? = null,
    val bigTypeId: Int? = null,
    val bigTypeName: String? = null,
    val smallTypeId: Int? = null,
    val smallTypeName: String? = null,
    val projectId: Long? = null,
    val isBle: Boolean? = null,
    val roomName: String? = null,
    val buildingName: String? = null,
    val floorName: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val withholdMoney: Double? = null,
    val communicationTypeId: Int? = null
) {
    val needsBluetoothControl: Boolean get() = isBle == true

    val isDrinkingWater: Boolean
        get() {
            if (bigTypeId == 5 || bigTypeName?.contains("饮") == true) return true
            val name = deviceName.orEmpty()
            return listOf("饮水", "直饮", "开水机", "开水器", "冷水").any { name.contains(it) }
        }

    val connectMac: String
        get() {
            val raw = realMac?.takeIf { it.isNotEmpty() } ?: macAddress ?: snCode.orEmpty()
            return raw.replace(":", "").replace("-", "").uppercase()
        }

    val displayName: String
        get() {
            val raw = deviceName?.takeIf { it.isNotBlank() }
                ?: listOfNotNull(buildingName, floorName, roomName).filter { it.isNotBlank() }.joinToString(" ")
                .takeIf { it.isNotBlank() }
                ?: snCode
                ?: connectMac
            return formatDeviceName(raw)
        }

    companion object {
        fun formatDeviceName(raw: String): String {
            var s = raw.trim()
            val prefixes = listOf("热水表-", "饮水机-", "直饮水-", "水表-")
            for (p in prefixes) {
                if (s.startsWith(p)) s = s.removePrefix(p)
            }
            return s.trim().ifEmpty { raw }
        }
    }
}

@Serializable
data class DownRateData(
    val orderNo: String? = null,
    val consumeDate: String? = null,
    val autoDisConTime: Int? = null,
    val snCode: String? = null,
    val state: Int? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val preDeductMoney: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val preDeductMoneySend: Double? = null
) {
    val preDeductYuan: Double? get() = preDeductMoney ?: preDeductMoneySend
    val looksOpened: Boolean get() = !orderNo.isNullOrEmpty() || state == 1
}

@Serializable
data class BluetoothRateOrderData(
    val downData: String? = null,
    val consumeDate: String? = null,
    val orderNo: String? = null,
    val preDeductMoney: String? = null,
    val preDeductMoneySend: String? = null,
    val realMoney: String? = null,
    val rate: Int? = null,
    val minTime: Int? = null,
    val minMoney: Int? = null,
    val autoDisConTime: Int? = null,
    val chargeMethod: Int? = null,
    val minChargeUnit: Int? = null
) {
    val preDeductYuan: Double?
        get() = preDeductMoney?.toDoubleOrNull() ?: preDeductMoneySend?.toDoubleOrNull()
}

@Serializable
data class BluetoothUploadData(
    @Serializable(with = FlexibleDoubleSerializer::class)
    val upMoney: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val consumeMoney: Double? = null,
    val orderNo: String? = null,
    val clData: String? = null,
    val consumeDate: String? = null
) {
    /** 服务端单位为厘，换算为元 */
    val upMoneyYuan: Double? get() = (upMoney ?: consumeMoney)?.let { it / 1000.0 }
}

@Serializable
data class UsingOrderData(
    val orderNo: String? = null,
    val isOwner: Boolean? = null,
    val snCode: String? = null,
    val expireTimes: Int? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val preDeductMoney: Double? = null
)

@Serializable
data class WalletData(
    val projectId: Long? = null,
    val accountId: Long? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val accountRealMoney: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val accountGivenMoney: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val money: Double? = null
)

@Serializable
data class CampusUserInfo(
    val studentNumber: String? = null,
    val studentName: String? = null,
    val amount: String? = null,
    val signStatus: Int? = null
) {
    val yuan: Double? get() = amount?.toDoubleOrNull()
}

@Serializable
data class BillItem(
    val consumeBillDTO: BillDTO? = null,
    val rechargeBillDTO: kotlinx.serialization.json.JsonElement? = null,
    val refundBillDTO: kotlinx.serialization.json.JsonElement? = null,
    val monthCardBillDTO: kotlinx.serialization.json.JsonElement? = null,
    val laundryBillDTO: kotlinx.serialization.json.JsonElement? = null
) {
    val validConsume: BillDTO?
        get() {
            if (rechargeBillDTO != null || refundBillDTO != null || monthCardBillDTO != null || laundryBillDTO != null) {
                return null
            }
            return consumeBillDTO
        }
}

@Serializable
data class BillDTO(
    val orderId: String? = null,
    val consumeDate: String? = null,
    val consumeMoney: String? = null,
    val description: String? = null,
    val orderNo: String? = null,
    val preDeductMoney: String? = null,
    val deviceSnCode: String? = null,
    val dealDate: String? = null,
    val createTime: String? = null,
    val uploadDate: String? = null,
    val deviceDescription: String? = null,
    val deviceTypeName: String? = null,
    val thirdTradeMoney: String? = null
) {
    val id: String get() = orderId ?: orderNo ?: consumeDate ?: description.orEmpty()
    val effectiveDate: String get() = (consumeDate ?: dealDate ?: createTime).orEmpty().replace("T", " ")
    val yuan: Double?
        get() = consumeMoney?.toDoubleOrNull()?.takeIf { it > 0 }
            ?: thirdTradeMoney?.toDoubleOrNull()?.takeIf { it > 0 }
            ?: consumeMoney?.toDoubleOrNull()

    val rawNamePart: String
        get() {
            val raw = (description?.takeIf { it.isNotBlank() } ?: deviceDescription).orEmpty()
            return if (raw.contains(":")) raw.substringAfter(":") else raw
        }

    val displayNamePart: String get() = DeviceInfo.formatDeviceName(rawNamePart)

    val isDrinkingWaterBill: Boolean
        get() {
            val markers = listOf("饮水", "直饮", "冷水", "开水机", "开水器")
            val fields = listOfNotNull(description, deviceTypeName, deviceDescription)
            return fields.any { v -> markers.any { v.contains(it) } } ||
                rawNamePart.startsWith("开水") || rawNamePart.startsWith("温水")
        }

    val deviceTypeLabel: String
        get() = when {
            isDrinkingWaterBill -> "饮水机"
            rawNamePart.startsWith("洗手台") || description.orEmpty().contains("洗手台") -> "洗手台热水器"
            else -> "卫生间热水器"
        }
}

@Serializable
data class UnpaidBill(
    val orderId: String? = null,
    val orderNo: String? = null,
    val consumeDate: String? = null,
    val consumeMoney: String? = null,
    val description: String? = null
) {
    val id: String get() = orderId ?: consumeDate ?: orderNo.orEmpty()
    val yuan: Double? get() = consumeMoney?.toDoubleOrNull()
    val displayNamePart: String
        get() {
            val raw = description.orEmpty()
            return DeviceInfo.formatDeviceName(if (raw.contains(":")) raw.substringAfter(":") else raw)
        }
}

@Serializable
data class AccountInfo(
    val name: String? = null,
    val studentNo: String? = null,
    val projectName: String? = null,
    val roomName: String? = null
)

enum class ShowerChannel { CLOUD, BLE }

data class ActiveShowerOrder(
    val device: DeviceInfo,
    val snCode: String,
    val orderNo: String,
    val consumeDate: String,
    val protocolType: String = "",
    val randomNumber: String = "",
    val startedAtMillis: Long,
    val preDeductMoney: Double?,
    val channel: ShowerChannel,
    val autoDisConSec: Int = 0
) {
    fun elapsedSeconds(nowMillis: Long = System.currentTimeMillis()): Int =
        ((nowMillis - startedAtMillis) / 1000L).toInt().coerceAtLeast(0)
}
