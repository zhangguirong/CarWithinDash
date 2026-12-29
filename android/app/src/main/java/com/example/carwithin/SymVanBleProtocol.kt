package com.example.carwithin

/**
 * 三阳 HUSKY ADV 300（23 款）本地 BLE VAN 协议实现（只读车况）。
 *
 * 依据 `docs/VAN-BLE-Protocol.md` 与 `docs/CarWithinDash-VAN-Integration.md` 独立实现：
 * 帧格式 `24 | cmd | len | payload | xor | 0A`，`len = payload.size + 4`，`xor = XOR(24..payload)`；
 * 0x31 下发支持字段 key 列表，设备通过 0x32（实时）/0x33（非实时）上报 TLV。
 * 本文件不依赖任何 android.* 类型，可在 JVM 单测中直接运行。
 */
internal object SymVanBleProtocol {

    /** 协议布局版本：默认 5.4.0（固定小端）。1.0.1 的 1 字节电压等差异预留扩展。 */
    enum class LayoutVersion { V5_4_0 }

    object Cmd {
        const val HANDSHAKE = 0x30
        const val SUPPORT = 0x31
        const val REALTIME = 0x32
        const val NON_REALTIME = 0x33
        const val OIL_HISTORY = 0x35
    }

    object Key {
        const val SPEED = 0x01
        const val RPM = 0x02
        const val LIGHT = 0x03
        const val STATUS = 0x04
        const val WARNING = 0x05
        const val OIL = 0x06
        const val WATER_T = 0x07
        const val GEAR = 0x08
        const val OIL_T = 0x09
        const val TIRE_P = 0x0A
        const val TIRE_T = 0x0B
        const val ENDURANCE = 0x0C
        const val MILEAGE_SUB = 0x0D
        const val MILEAGE = 0x0E
        const val CONSUME_OIL = 0x0F
        const val CONSUME_ELEC = 0x10
        const val BATTERY_V = 0x11
        const val MAX_SPEED = 0x1C
        const val SURPLUS_MAINTAIN = 0x1E
        const val FAULT = 0x1F
        const val CHARGE_REMAINS = 0x20
    }

    /** 归一化车况读数；字段为 null 表示本次/当前未上报，展示层需回退手动值。 */
    data class SymVanReading(
        val oilPercent: Int? = null,
        val coolantC: Int? = null,
        val gear: Int? = null,
        val oilTempC: Int? = null,
        val tirePressureKpa: Pair<Int, Int>? = null,
        val tireTempC: Pair<Int, Int>? = null,
        val rangeKm: Int? = null,
        val tripKm: Int? = null,
        val odometerKm: Int? = null,
        val avgFuelL100: Float? = null,
        val voltageV: Float? = null,
        val maxSpeedKph: Float? = null,
        val maintenanceRemainKm: Int? = null,
        val fault: Int? = null,
        val speedKph: Int? = null,
        val rpm: Int? = null,
    ) {
        /** 新值覆盖旧值，缺失字段保留旧值。 */
        fun merge(other: SymVanReading): SymVanReading = SymVanReading(
            oilPercent = other.oilPercent ?: oilPercent,
            coolantC = other.coolantC ?: coolantC,
            gear = other.gear ?: gear,
            oilTempC = other.oilTempC ?: oilTempC,
            tirePressureKpa = other.tirePressureKpa ?: tirePressureKpa,
            tireTempC = other.tireTempC ?: tireTempC,
            rangeKm = other.rangeKm ?: rangeKm,
            tripKm = other.tripKm ?: tripKm,
            odometerKm = other.odometerKm ?: odometerKm,
            avgFuelL100 = other.avgFuelL100 ?: avgFuelL100,
            voltageV = other.voltageV ?: voltageV,
            maxSpeedKph = other.maxSpeedKph ?: maxSpeedKph,
            maintenanceRemainKm = other.maintenanceRemainKm ?: maintenanceRemainKm,
            fault = other.fault ?: fault,
            speedKph = other.speedKph ?: speedKph,
            rpm = other.rpm ?: rpm,
        )

        fun hasAny(): Boolean = oilPercent != null || coolantC != null || rangeKm != null ||
            voltageV != null || maintenanceRemainKm != null || fault != null || odometerKm != null ||
            avgFuelL100 != null || tripKm != null || tirePressureKpa != null || tireTempC != null
    }

    data class Frame(val cmd: Int, val payload: ByteArray, val wire: ByteArray)

    data class TlvResult(val reading: SymVanReading, val unknownKey: Int? = null, val truncated: Boolean = false)

    /** F1：旧版 8 键列表。 */
    val SUPPORT_KEYS_F1 = byteArrayOf(0x05, 0x06, 0x07, 0x09, 0x0A, 0x0B, 0x0C, 0x11)

    /** F2：F1 + 0x0E（总里程）。 */
    val SUPPORT_KEYS_F2 = byteArrayOf(0x05, 0x06, 0x07, 0x09, 0x0A, 0x0B, 0x0C, 0x11, 0x0E)

    /** F5：全字段列表。 */
    val SUPPORT_KEYS_F5 = byteArrayOf(
        0x05, 0x06, 0x07, 0x08, 0x09, 0x0A, 0x0B, 0x0C, 0x0D, 0x0E, 0x0F, 0x11, 0x1C, 0x1E, 0x1F,
    )

    /** 组帧：24 | cmd | len | payload | xor | 0A。 */
    fun frame(cmd: Int, payload: ByteArray): ByteArray {
        val len = payload.size + 4
        val out = ByteArray(payload.size + 5)
        out[0] = 0x24
        out[1] = (cmd and 0xFF).toByte()
        out[2] = (len and 0xFF).toByte()
        payload.copyInto(out, destinationOffset = 3)
        var x = 0
        for (i in 0 until 3 + payload.size) x = x xor (out[i].toInt() and 0xFF)
        out[3 + payload.size] = (x and 0xFF).toByte()
        out[out.lastIndex] = 0x0A
        return out
    }

    fun supportFrame(keys: ByteArray): ByteArray = frame(Cmd.SUPPORT, keys)

    /** 字段长度表（5.4.0 全部小端）。未知 key 返回 null。 */
    private fun lengthOf(key: Int): Int? = when (key) {
        0x01, 0x02, 0x03, 0x04 -> 2
        0x05 -> 4
        0x06, 0x07, 0x08, 0x09 -> 1
        0x0A, 0x0B -> 4
        0x0C, 0x0D -> 2
        0x0E -> 4
        0x0F, 0x10, 0x11 -> 2
        0x12, 0x13, 0x14, 0x15, 0x16, 0x17, 0x18, 0x19 -> 1
        0x1A, 0x1B, 0x1D -> 1
        0x1C -> 2
        0x1E -> 2
        0x1F -> 1
        0x20 -> 2
        else -> null
    }

    /**
     * 解析 0x32 / 0x33 共用的 TLV payload。
     * 未知 key 按 MotoFUN 行为停止解析并返回 unknownKey（不盲目跳过长度）。
     */
    fun parseTlv(payload: ByteArray, version: LayoutVersion = LayoutVersion.V5_4_0): TlvResult {
        var reading = SymVanReading()
        var i = 0
        while (i < payload.size) {
            val key = payload[i].toInt() and 0xFF
            val len = lengthOf(key) ?: return TlvResult(reading, unknownKey = key)
            val start = i + 1
            if (start + len > payload.size) return TlvResult(reading, truncated = true)
            val p = start
            when (key) {
                Key.SPEED -> reading = reading.copy(speedKph = u16(payload, p))
                Key.RPM -> reading = reading.copy(rpm = u16(payload, p))
                Key.OIL -> reading = reading.copy(oilPercent = u8(payload, p))
                Key.WATER_T -> reading = reading.copy(coolantC = u8(payload, p))
                Key.GEAR -> reading = reading.copy(gear = u8(payload, p))
                Key.OIL_T -> reading = reading.copy(oilTempC = u8(payload, p) - 40)
                Key.TIRE_P -> {
                    val v = u32(payload, p)
                    reading = reading.copy(tirePressureKpa = ((v ushr 24) and 0xFF) to ((v ushr 8) and 0xFF))
                }
                Key.TIRE_T -> {
                    val v = u32(payload, p)
                    reading = reading.copy(
                        tireTempC = (((v ushr 24) and 0xFF) - 40) to (((v ushr 8) and 0xFF) - 40)
                    )
                }
                Key.ENDURANCE -> reading = reading.copy(rangeKm = u16(payload, p))
                Key.MILEAGE_SUB -> reading = reading.copy(tripKm = u16(payload, p))
                Key.MILEAGE -> reading = reading.copy(odometerKm = u32(payload, p))
                Key.CONSUME_OIL -> reading = reading.copy(avgFuelL100 = u16(payload, p) / 10f)
                Key.BATTERY_V -> reading = reading.copy(
                    voltageV = when (version) {
                        LayoutVersion.V5_4_0 -> u16(payload, p) / 10f
                    }
                )
                Key.MAX_SPEED -> reading = reading.copy(maxSpeedKph = u16(payload, p) / 10f)
                Key.SURPLUS_MAINTAIN -> reading = reading.copy(maintenanceRemainKm = u16(payload, p))
                Key.FAULT -> reading = reading.copy(fault = u8(payload, p))
            }
            i = start + len
        }
        return TlvResult(reading)
    }

    private fun u8(b: ByteArray, p: Int): Int = b[p].toInt() and 0xFF
    private fun u16(b: ByteArray, p: Int): Int = (b[p].toInt() and 0xFF) or ((b[p + 1].toInt() and 0xFF) shl 8)
    private fun u32(b: ByteArray, p: Int): Int =
        (b[p].toInt() and 0xFF) or ((b[p + 1].toInt() and 0xFF) shl 8) or
            ((b[p + 2].toInt() and 0xFF) shl 16) or ((b[p + 3].toInt() and 0xFF) shl 24)

    /**
     * 流式拼帧器：通知可能按 20 字节分片；按 `24 … 0A` 切帧并校验 XOR，
     * 不合法丢 1 字节重同步。
     */
    class StreamAssembler {
        private var buffer = ByteArray(0)

        fun reset() {
            buffer = ByteArray(0)
        }

        fun feed(bytes: ByteArray): List<Frame> {
            if (bytes.isEmpty()) return emptyList()
            buffer += bytes
            val out = mutableListOf<Frame>()
            while (buffer.isNotEmpty()) {
                val start = buffer.indexOf(0x24.toByte())
                if (start < 0) {
                    buffer = ByteArray(0)
                    break
                }
                if (start > 0) buffer = buffer.copyOfRange(start, buffer.size)
                if (buffer.size < 3) break
                val len = buffer[2].toInt() and 0xFF
                if (len < 4) {
                    buffer = buffer.copyOfRange(1, buffer.size)
                    continue
                }
                val total = len + 1
                if (buffer.size < total) break
                val end = buffer[total - 1].toInt() and 0xFF
                var x = 0
                for (i in 0 until total - 2) x = x xor (buffer[i].toInt() and 0xFF)
                val xorOk = (x and 0xFF) == (buffer[total - 2].toInt() and 0xFF)
                if (end != 0x0A || !xorOk) {
                    buffer = buffer.copyOfRange(1, buffer.size)
                    continue
                }
                val cmd = buffer[1].toInt() and 0xFF
                val payload = buffer.copyOfRange(3, 3 + (len - 4))
                out += Frame(cmd, payload, buffer.copyOfRange(0, total))
                buffer = buffer.copyOfRange(total, buffer.size)
            }
            return out
        }
    }
}
