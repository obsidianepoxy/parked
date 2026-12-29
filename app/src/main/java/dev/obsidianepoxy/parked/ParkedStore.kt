package dev.obsidianepoxy.parked

import android.content.Context

/** The spot is one small thing, so it lives in SharedPreferences. */
class ParkedStore(context: Context) {

    data class Spot(val lat: Double, val lon: Double, val at: Long)

    private val prefs = context.getSharedPreferences("parked", Context.MODE_PRIVATE)

    fun load(): Spot? {
        val at = prefs.getLong("at", 0L)
        if (at == 0L) return null

        // stored as text so a double keeps all its digits (~0.1 mm) — float would drift ~1 m
        val latText = prefs.getString("lat_d", null)
        val lonText = prefs.getString("lon_d", null)
        if (latText != null && lonText != null) {
            val lat = latText.toDoubleOrNull() ?: return null
            val lon = lonText.toDoubleOrNull() ?: return null
            return Spot(lat, lon, at)
        }

        // 1.1 and earlier wrote floats
        val lat = prefs.getFloat("lat", Float.NaN).toDouble()
        val lon = prefs.getFloat("lon", Float.NaN).toDouble()
        if (lat.isNaN() || lon.isNaN()) return null
        return Spot(lat, lon, at)
    }

    fun save(lat: Double, lon: Double) {
        prefs.edit()
            .putString("lat_d", lat.toString())
            .putString("lon_d", lon.toString())
            .putLong("at", System.currentTimeMillis())
            .remove("lat")
            .remove("lon")
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }
}
