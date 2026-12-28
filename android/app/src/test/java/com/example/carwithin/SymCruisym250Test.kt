package com.example.carwithin

import org.junit.Assert.*
import org.junit.Test

class SymCruisym250Test {
    @Test fun usesDedicatedSymProfile() {
        val p = requireNotNull(InstrumentModel.SYM_CRUISYM_250.profile)
        assertEquals(StreamProfile.Transport.SYM_YUNMO_TCP, p.transport())
        assertEquals(1600 to 704, p.width() to p.height())
    }
}
