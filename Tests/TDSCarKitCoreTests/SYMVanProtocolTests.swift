import XCTest
@testable import TDSCarKitCore

final class SYMVanProtocolTests: XCTestCase {
    private func hex(_ s: String) -> [UInt8] {
        let clean = s.replacingOccurrences(of: " ", with: "")
        var out: [UInt8] = []
        var i = clean.startIndex
        while i < clean.endIndex {
            let next = clean.index(i, offsetBy: 2)
            out.append(UInt8(clean[i..<next], radix: 16)!)
            i = next
        }
        return out
    }

    private func hexString(_ bytes: [UInt8]) -> String {
        bytes.map { String(format: "%02X", $0) }.joined(separator: " ")
    }

    func testSupportFramesMatchCapturedBytes() {
        XCTAssertEqual(hexString(SYMVanProtocol.supportFrame(SYMVanProtocol.supportKeysF1)),
                       "24 31 0C 05 06 07 09 0A 0B 0C 11 08 0A")
        XCTAssertEqual(hexString(SYMVanProtocol.supportFrame(SYMVanProtocol.supportKeysF2)),
                       "24 31 0D 05 06 07 09 0A 0B 0C 11 0E 07 0A")
        XCTAssertEqual(hexString(SYMVanProtocol.supportFrame(SYMVanProtocol.supportKeysF5)),
                       "24 31 13 05 06 07 08 09 0A 0B 0C 0D 0E 0F 11 1C 1E 1F 0E 0A")
    }

    func testParsesRecorded0x32Payload() {
        let r = SYMVanProtocol.parseTLV(hex("06 64 07 39 0A 00 00 00 00 0B 00 00 00 00"))
        XCTAssertNil(r.unknownKey)
        XCTAssertFalse(r.truncated)
        XCTAssertEqual(r.reading.oilPercent, 100)
        XCTAssertEqual(r.reading.coolantC, 57)
        XCTAssertEqual(r.reading.tirePressureKpa?.0, 0)
        XCTAssertEqual(r.reading.tirePressureKpa?.1, 0)
        XCTAssertEqual(r.reading.tireTempC?.0, -40)
        XCTAssertEqual(r.reading.tireTempC?.1, -40)
    }

    func testParsesRecorded0x33Payload() {
        let r = SYMVanProtocol.parseTLV(hex("0C 1B 02 11 76 00 1E D7 03 1F 00"))
        XCTAssertEqual(r.reading.rangeKm, 539)
        XCTAssertEqual(r.reading.voltageV ?? 0, 11.8, accuracy: 0.001)
        XCTAssertEqual(r.reading.maintenanceRemainKm, 983)
        XCTAssertEqual(r.reading.fault, 0)
    }

    func testParsesOdometer0x0eLittleEndian() {
        XCTAssertEqual(SYMVanProtocol.parseTLV(hex("0E 40 42 0F 00")).reading.odometerKm, 1_000_000)
    }

    func testParsesAuxiliaryConversions() {
        let r = SYMVanProtocol.parseTLV(hex("09 50 0F 1C 00 1C E2 04 0D 7B 00")).reading
        XCTAssertEqual(r.oilTempC, 40)
        XCTAssertEqual(r.avgFuelL100 ?? 0, 2.8, accuracy: 0.001)
        XCTAssertEqual(r.maxSpeedKph ?? 0, 125.0, accuracy: 0.001)
        XCTAssertEqual(r.tripKm, 123)
    }

    func testParsesTireBytesInVendorOrder() {
        let r = SYMVanProtocol.parseTLV(hex("0A 00 EB 00 F0 0B 00 EB 00 F0")).reading
        XCTAssertEqual(r.tirePressureKpa?.0, 240)
        XCTAssertEqual(r.tirePressureKpa?.1, 235)
        XCTAssertEqual(r.tireTempC?.0, 200)
        XCTAssertEqual(r.tireTempC?.1, 195)
    }

    func testReassemblesFragmentedFrame() {
        let wire = SYMVanProtocol.frame(cmd: SYMVanCommand.nonRealtime,
                                        payload: hex("0C 1B 02 11 76 00 1E D7 03 1F 00"))
        let assembler = SYMVanProtocol.StreamAssembler()
        XCTAssertTrue(assembler.feed(Array(wire[0..<9])).isEmpty)
        let frames = assembler.feed(Array(wire[9...]))
        XCTAssertEqual(frames.count, 1)
        XCTAssertEqual(frames[0].cmd, SYMVanCommand.nonRealtime)
        let r = SYMVanProtocol.parseTLV(frames[0].payload).reading
        XCTAssertEqual(r.rangeKm, 539)
        XCTAssertEqual(r.voltageV ?? 0, 11.8, accuracy: 0.001)
        XCTAssertEqual(r.maintenanceRemainKm, 983)
    }

    func testResynchronizesAfterGarbagePrefixAndBadXor() {
        let valid = SYMVanProtocol.frame(cmd: SYMVanCommand.realtime, payload: hex("06 64 07 39"))
        var bad = valid
        bad[bad.count - 2] = bad[bad.count - 2] &+ 1
        let stream = hex("00 7F 55 01") + bad + valid
        let frames = SYMVanProtocol.StreamAssembler().feed(stream)
        XCTAssertEqual(frames.count, 1)
        XCTAssertEqual(frames[0].cmd, SYMVanCommand.realtime)
        XCTAssertEqual(SYMVanProtocol.parseTLV(frames[0].payload).reading.oilPercent, 100)
    }

    func testUnknownKeyStopsParsing() {
        let r = SYMVanProtocol.parseTLV(hex("06 64 77 01 02 07 39"))
        XCTAssertEqual(r.reading.oilPercent, 100)
        XCTAssertEqual(r.unknownKey, 0x77)
        XCTAssertNil(r.reading.coolantC)
    }

    func testTruncatedPayloadStopsCleanly() {
        let r = SYMVanProtocol.parseTLV(hex("06 64 0C 1B"))
        XCTAssertEqual(r.reading.oilPercent, 100)
        XCTAssertTrue(r.truncated)
        XCTAssertNil(r.reading.rangeKm)
    }

    func testMergeKeepsPreviousValuesForAbsentFields() {
        let realtime = SYMVanProtocol.parseTLV(hex("06 64 07 39")).reading
        let nonRealtime = SYMVanProtocol.parseTLV(hex("0C 1B 02 11 76 00")).reading
        let merged = realtime.merge(nonRealtime)
        XCTAssertEqual(merged.oilPercent, 100)
        XCTAssertEqual(merged.coolantC, 57)
        XCTAssertEqual(merged.rangeKm, 539)
        XCTAssertEqual(merged.voltageV ?? 0, 11.8, accuracy: 0.001)
        let next = merged.merge(SYMVanProtocol.parseTLV(hex("06 5A")).reading)
        XCTAssertEqual(next.oilPercent, 90)
        XCTAssertEqual(next.rangeKm, 539)
    }
}
