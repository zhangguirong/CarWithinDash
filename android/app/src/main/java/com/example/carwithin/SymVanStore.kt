package com.example.carwithin

import android.content.Context
import org.json.JSONObject

/** VAN 车机设备选择与上次快照的本机存储。 */
internal data class SymVanDevice(val address: String, val name: String)

internal class SymVanStore(context: Context) {
    private val prefs = context.getSharedPreferences("sym_van_prefs", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(value) = prefs.edit().putBoolean("enabled", value).apply()

    fun device(): SymVanDevice? {
        val address = prefs.getString("address", null)?.takeIf { it.isNotBlank() } ?: return null
        val name = prefs.getString("name", null)?.takeIf { it.isNotBlank() } ?: address
        return SymVanDevice(address, name)
    }

    fun saveDevice(device: SymVanDevice) {
        prefs.edit()
            .putString("address", device.address)
            .putString("name", device.name)
            .putBoolean("enabled", true)
            .apply()
    }

    fun clearDevice() {
        prefs.edit().remove("address").remove("name").putBoolean("enabled", false).apply()
    }

    fun saveSnapshot(reading: SymVanBleProtocol.SymVanReading, updatedAt: Long) {
        val o = JSONObject()
        reading.oilPercent?.let { o.put("oilPercent", it) }
        reading.coolantC?.let { o.put("coolantC", it) }
        reading.gear?.let { o.put("gear", it) }
        reading.oilTempC?.let { o.put("oilTempC", it) }
        reading.tirePressureKpa?.let { o.put("tirePressureKpa", listOf(it.first, it.second)) }
        reading.tireTempC?.let { o.put("tireTempC", listOf(it.first, it.second)) }
        reading.rangeKm?.let { o.put("rangeKm", it) }
        reading.tripKm?.let { o.put("tripKm", it) }
        reading.odometerKm?.let { o.put("odometerKm", it) }
        reading.avgFuelL100?.let { o.put("avgFuelL100", it.toDouble()) }
        reading.voltageV?.let { o.put("voltageV", it.toDouble()) }
        reading.maxSpeedKph?.let { o.put("maxSpeedKph", it.toDouble()) }
        reading.maintenanceRemainKm?.let { o.put("maintenanceRemainKm", it) }
        reading.fault?.let { o.put("fault", it) }
        reading.speedKph?.let { o.put("speedKph", it) }
        reading.rpm?.let { o.put("rpm", it) }
        o.put("updatedAt", updatedAt)
        prefs.edit().putString("snapshot", o.toString()).apply()
    }

    fun snapshot(): Pair<SymVanBleProtocol.SymVanReading, Long>? {
        val raw = prefs.getString("snapshot", null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            fun pair(key: String): Pair<Int, Int>? {
                val arr = o.optJSONArray(key) ?: return null
                if (arr.length() != 2) return null
                return arr.optInt(0) to arr.optInt(1)
            }
            val r = SymVanBleProtocol.SymVanReading(
                oilPercent = if (o.has("oilPercent")) o.optInt("oilPercent") else null,
                coolantC = if (o.has("coolantC")) o.optInt("coolantC") else null,
                gear = if (o.has("gear")) o.optInt("gear") else null,
                oilTempC = if (o.has("oilTempC")) o.optInt("oilTempC") else null,
                tirePressureKpa = pair("tirePressureKpa"),
                tireTempC = pair("tireTempC"),
                rangeKm = if (o.has("rangeKm")) o.optInt("rangeKm") else null,
                tripKm = if (o.has("tripKm")) o.optInt("tripKm") else null,
                odometerKm = if (o.has("odometerKm")) o.optInt("odometerKm") else null,
                avgFuelL100 = if (o.has("avgFuelL100")) o.optDouble("avgFuelL100").toFloat() else null,
                voltageV = if (o.has("voltageV")) o.optDouble("voltageV").toFloat() else null,
                maxSpeedKph = if (o.has("maxSpeedKph")) o.optDouble("maxSpeedKph").toFloat() else null,
                maintenanceRemainKm = if (o.has("maintenanceRemainKm")) o.optInt("maintenanceRemainKm") else null,
                fault = if (o.has("fault")) o.optInt("fault") else null,
                speedKph = if (o.has("speedKph")) o.optInt("speedKph") else null,
                rpm = if (o.has("rpm")) o.optInt("rpm") else null,
            )
            r to o.optLong("updatedAt", 0L)
        }.getOrNull()
    }
}
