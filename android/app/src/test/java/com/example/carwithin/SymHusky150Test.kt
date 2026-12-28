package com.example.carwithin

import org.junit.Assert.*
import org.junit.Test

class SymHusky150Test {
    @Test fun usesDedicatedSymProfile() {
        val p = requireNotNull(InstrumentModel.SYM_HUSKY_150_26.profile)
        assertEquals(StreamProfile.Transport.SYM_YUNMO_TCP, p.transport())
        assertEquals(1600 to 704, p.width() to p.height())
    }

    @Test fun separatesBssidWithoutCuttingPasswords() {
        val q = InstrumentQr.parse("https://example.test/?Wifi=SmartWF-DEMO#abc#def%23g#1234567890AB&ProductID=0024")
        assertEquals("SmartWF-DEMO", q.ssid)
        assertEquals("abc#def#g", q.password)
        assertEquals("12:34:56:78:90:ab", q.mac)
        assertEquals("abc#def", InstrumentQr.parse("Wifi=SmartWF-DEMO#abc#def").password)
        assertEquals("abc#1234567890ab", InstrumentQr.parse("Wifi=MOTO-TEST#abc#1234567890ab").password)
    }
}
