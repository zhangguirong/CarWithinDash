package com.example.carwithin

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SymVanBleProtocolTest {
    private fun hex(s: String): ByteArray {
        val clean = s.replace(" ", "")
        return ByteArray(clean.length / 2) { i -> clean.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
    }

    private fun hexOf(bytes: ByteArray): String =
        bytes.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }

    @Test
    fun buildsF1F2F5SupportFramesMatchingCapturedBytes() {
        assertEquals("24 31 0C 05 06 07 09 0A 0B 0C 11 08 0A", hexOf(SymVanBleProtocol.supportFrame(SymVanBleProtocol.SUPPORT_KEYS_F1)))
        assertEquals(
            "24 31 0D 05 06 07 09 0A 0B 0C 11 0E 07 0A",
            hexOf(SymVanBleProtocol.supportFrame(SymVanBleProtocol.SUPPORT_KEYS_F2)),
        )
        assertEquals(
            "24 31 13 05 06 07 08 09 0A 0B 0C 0D 0E 0F 11 1C 1E 1F 0E 0A",
            hexOf(SymVanBleProtocol.supportFrame(SymVanBleProtocol.SUPPORT_KEYS_F5)),
        )
    }

    @Test
    fun parsesRecorded0x32Payload() {
        val payload = hex("06 64 07 39 0A 00 00 00 00 0B 00 00 00 00")
        val r = SymVanBleProtocol.parseTlv(payload)
        assertNull(r.unknownKey)
        assertFalse(r.truncated)
        assertEquals(100, r.reading.oilPercent)
        assertEquals(57, r.reading.coolantC)
        assertEquals(0 to 0, r.reading.tirePressureKpa)
        assertEquals(-40 to -40, r.reading.tireTempC)
    }

    @Test
    fun parsesRecorded0x33Payload() {
        val payload = hex("0C 1B 02 11 76 00 1E D7 03 1F 00")
        val r = SymVanBleProtocol.parseTlv(payload)
        assertEquals(539, r.reading.rangeKm)
        assertEquals(11.8f, r.reading.voltageV!!, 0.001f)
        assertEquals(983, r.reading.maintenanceRemainKm)
        assertEquals(0, r.reading.fault)
    }

    @Test
    fun parsesOdometer0x0eLittleEndian() {
        val r = SymVanBleProtocol.parseTlv(hex("0E 40 42 0F 00"))
        assertEquals(1_000_000, r.reading.odometerKm)
    }

    @Test
    fun parsesAuxiliaryConversions() {
        // 0x09 raw 80 -> 40℃；0x0F 28 -> 2.8 L/100km；0x1C 1250 -> 125.0 km/h；0x0D 123 -> trip 123
        val r = SymVanBleProtocol.parseTlv(hex("09 50 0F 1C 00 1C E2 04 0D 7B 00"))
        assertEquals(40, r.reading.oilTempC)
        assertEquals(2.8f, r.reading.avgFuelL100!!, 0.001f)
        assertEquals(125.0f, r.reading.maxSpeedKph!!, 0.001f)
        assertEquals(123, r.reading.tripKm)
    }

    @Test
    fun parsesTireBytesInVendorOrder() {
        // 4 字节 LE：b3=240, b1=235 -> 胎压 (240, 235)；胎温 (240-40, 235-40)
        val r = SymVanBleProtocol.parseTlv(hex("0A 00 EB 00 F0 0B 00 EB 00 F0"))
        assertEquals(240 to 235, r.reading.tirePressureKpa)
        assertEquals(200 to 195, r.reading.tireTempC)
    }

    @Test
    fun reassemblesFragmentedFrame() {
        val wire = SymVanBleProtocol.frame(SymVanBleProtocol.Cmd.NON_REALTIME, hex("0C 1B 02 11 76 00 1E D7 03 1F 00"))
        val assembler = SymVanBleProtocol.StreamAssembler()
        assertTrue(assembler.feed(wire.copyOfRange(0, 9)).isEmpty())
        val frames = assembler.feed(wire.copyOfRange(9, wire.size))
        assertEquals(1, frames.size)
        assertEquals(SymVanBleProtocol.Cmd.NON_REALTIME, frames[0].cmd)
        val r = SymVanBleProtocol.parseTlv(frames[0].payload)
        assertEquals(539, r.reading.rangeKm)
        assertEquals(11.8f, r.reading.voltageV!!, 0.001f)
        assertEquals(983, r.reading.maintenanceRemainKm)
    }

    @Test
    fun resynchronizesAfterGarbagePrefixAndBadXor() {
        val valid = SymVanBleProtocol.frame(SymVanBleProtocol.Cmd.REALTIME, hex("06 64 07 39"))
        val bad = valid.copyOf().also { it[it.lastIndex - 1] = (it[it.lastIndex - 1] + 1).toByte() }
        val stream = byteArrayOf(0x00, 0x7F, 0x55, 0x01) + bad + valid
        val assembler = SymVanBleProtocol.StreamAssembler()
        val frames = assembler.feed(stream)
        assertEquals(1, frames.size)
        assertEquals(SymVanBleProtocol.Cmd.REALTIME, frames[0].cmd)
        assertEquals(100, SymVanBleProtocol.parseTlv(frames[0].payload).reading.oilPercent)
    }

    @Test
    fun unknownKeyStopsParsingWithoutCrash() {
        val r = SymVanBleProtocol.parseTlv(hex("06 64 77 01 02 07 39"))
        assertEquals(100, r.reading.oilPercent)
        assertEquals(0x77, r.unknownKey)
        assertNull(r.reading.coolantC)
    }

    @Test
    fun truncatedPayloadStopsCleanly() {
        val r = SymVanBleProtocol.parseTlv(hex("06 64 0C 1B"))
        assertEquals(100, r.reading.oilPercent)
        assertTrue(r.truncated)
        assertNull(r.reading.rangeKm)
    }

    @Test
    fun mergesPartialReadingsFrom0x32And0x33() {
        val realtime = SymVanBleProtocol.parseTlv(hex("06 64 07 39")).reading
        val nonRealtime = SymVanBleProtocol.parseTlv(hex("0C 1B 02 11 76 00")).reading
        val merged = realtime.merge(nonRealtime)
        assertEquals(100, merged.oilPercent)
        assertEquals(57, merged.coolantC)
        assertEquals(539, merged.rangeKm)
        assertEquals(11.8f, merged.voltageV!!, 0.001f)
        // 后续周期帧缺字段时保留旧值
        val next = merged.merge(SymVanBleProtocol.parseTlv(hex("06 5A")).reading)
        assertEquals(90, next.oilPercent)
        assertEquals(539, next.rangeKm)
    }

    @Test
    fun buildsFrameRoundTripForArbitraryCommand() {
        val wire = SymVanBleProtocol.frame(0x31, byteArrayOf(0x05, 0x06))
        assertArrayEquals(hex("24 31 06 05 06 10 0A"), wire)
    }
}
