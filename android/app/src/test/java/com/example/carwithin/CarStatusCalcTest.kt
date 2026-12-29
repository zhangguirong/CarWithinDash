package com.example.carwithin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CarStatusCalcTest {
    @Test
    fun averageNeedsTwoRefuels() {
        assertNull(CarStatusData().computedAvgConsumption)
        val one = CarStatusData(refuels = listOf(CarRefuelRecord("12-20", "92#", 5.2f, 12486)))
        assertNull(one.computedAvgConsumption)
    }

    @Test
    fun averageUsesLatestLitersOverOdometerDelta() {
        val data = CarStatusData(
            refuels = listOf(
                CarRefuelRecord("12-20", "92#", 5.2f, 12486),
                CarRefuelRecord("11-28", "92#", 4.8f, 12300),
            )
        )
        assertEquals(2.7957f, data.computedAvgConsumption!!, 0.01f)
    }

    @Test
    fun averageRejectsShortOrMissingOdometer() {
        val short = CarStatusData(
            refuels = listOf(
                CarRefuelRecord("12-20", "92#", 5.2f, 12320),
                CarRefuelRecord("11-28", "92#", 4.8f, 12300),
            )
        )
        assertNull(short.computedAvgConsumption)
        val missing = CarStatusData(
            refuels = listOf(
                CarRefuelRecord("12-20", "92#", 5.2f, 0),
                CarRefuelRecord("11-28", "92#", 4.8f, 12300),
            )
        )
        assertNull(missing.computedAvgConsumption)
    }

    @Test
    fun symModelsUseOfficialTankCapacity() {
        assertEquals(15f, InstrumentModel.SYM_HUSKY_150.fuelTankLiters)
        assertEquals(15.2f, InstrumentModel.SYM_HUSKY_150_26.fuelTankLiters)
        assertEquals(16f, InstrumentModel.SYM_HUSKY_300.fuelTankLiters)
        assertEquals(16f, InstrumentModel.SYM_HUSKY_300_26.fuelTankLiters)
        assertEquals(12f, InstrumentModel.SYM_JIUMEI.fuelTankLiters)
        assertEquals(12f, InstrumentModel.SYM_CRUISYM_250.fuelTankLiters)
        assertEquals(14.5f, InstrumentModel.SYM_CRUISYM_400.fuelTankLiters)
        assertEquals(7f, InstrumentModel.SYM_FIDDLE_5.fuelTankLiters)
        assertEquals(7.3f, InstrumentModel.SYM_DRG_250_26.fuelTankLiters)
        assertNull(InstrumentModel.BROWSER.fuelTankLiters)
    }

    @Test
    fun catalogTankMatchesOfficialParameters() {
        assertEquals(16f, fuelTankForCatalog("HUSKY_ADV_300_23", "HUSKY ADV 300（23款）"))
        assertEquals(16f, fuelTankForCatalog("HUSKY_ADV_300_26", "HUSKY ADV 300（26款）"))
        assertEquals(15f, fuelTankForCatalog("HUSKY_ADV_150_23", "HUSKY ADV 150"))
        assertEquals(15.2f, fuelTankForCatalog("HUSKY_ADV_150_26", "HUSKY 150（26款）"))
        assertEquals(12f, fuelTankForCatalog("JOYMAX_Z_PLUS", "九妹 JOYMAX Z Plus"))
        assertEquals(12f, fuelTankForCatalog("CRUISYM_250_26", "巡弋 250（26款）"))
        assertEquals(14.5f, fuelTankForCatalog("CRUISYM_400_26", "巡弋 400（26款）"))
        assertEquals(7f, fuelTankForCatalog("FIDDLE_5_26", "飞度5 小提琴（26款）"))
        assertEquals(7.3f, fuelTankForCatalog("DRG_2_5_26", "DRG 2.5（26款）"))
        assertNull(fuelTankForCatalog("KOVE_800X", "凯越 800X"))
    }
}
