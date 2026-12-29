package dev.obsidianepoxy.parked

import android.content.Context

/** The spot is one small thing, so it lives in SharedPreferences. */
class ParkedStore(context: Context) {

    data class Spot(val lat: Double, val lon: Double, val at: Long)

    private val prefs = context.getSharedPreferences("parked", Context.MODE_PRIVATE)

    fun load(): Spot? {
        val lat = prefs.getFloat("lat", Float.NaN).toDouble()
        val lon = prefs.getFloat("lon", Float.NaN).toDouble()
        val at = prefs.getLong("at", 0L)
        if (lat.isNaN() || lon.isNaN() || at == 0L) return null
        return Spot(lat, lon, at)
    }

    fun save(lat: Double, lon: Double) {
        prefs.edit()
            .putFloat("lat", lat.toFloat())
            .putFloat("lon", lon.toFloat())
            .putLong("at", System.currentTimeMillis())
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }
}
