package com.pixelexperience.ui.lockscreen

import android.Manifest
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import com.pixelexperience.ui.common.Perm
import com.pixelexperience.ui.data.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume

data class Weather(
    val tempC: Double,
    val code: Int,
    val isDay: Boolean,
    val fetchedAt: Long,
    val highC: Double = tempC,
    val lowC: Double = tempC,
) {

    fun temperature(unit: com.pixelexperience.ui.data.TempUnit): Int = when (unit) {
        com.pixelexperience.ui.data.TempUnit.CELSIUS -> Math.round(tempC).toInt()
        com.pixelexperience.ui.data.TempUnit.FAHRENHEIT -> Math.round(tempC * 9 / 5 + 32).toInt()
    }

    fun high(unit: com.pixelexperience.ui.data.TempUnit): Int = when (unit) {
        com.pixelexperience.ui.data.TempUnit.CELSIUS -> Math.round(highC).toInt()
        com.pixelexperience.ui.data.TempUnit.FAHRENHEIT -> Math.round(highC * 9 / 5 + 32).toInt()
    }

    fun low(unit: com.pixelexperience.ui.data.TempUnit): Int = when (unit) {
        com.pixelexperience.ui.data.TempUnit.CELSIUS -> Math.round(lowC).toInt()
        com.pixelexperience.ui.data.TempUnit.FAHRENHEIT -> Math.round(lowC * 9 / 5 + 32).toInt()
    }

    /** Emoji do código WMO (sem depender de fontes/ícones extras). */
    val glyph: String
        get() = when (code) {
            0 -> if (isDay) "☀️" else "🌙"
            1, 2 -> if (isDay) "🌤️" else "☁️"
            3 -> "☁️"
            45, 48 -> "🌫️"
            in 51..57 -> "🌦️"
            in 61..67, in 80..82 -> "🌧️"
            in 71..77, 85, 86 -> "❄️"
            in 95..99 -> "⛈️"
            else -> "🌡️"
        }

    val label: String
        get() = when (code) {
            0 -> "Céu limpo"
            1, 2 -> "Parcialmente nublado"
            3 -> "Nublado"
            45, 48 -> "Neblina"
            in 51..57 -> "Garoa"
            in 61..67, in 80..82 -> "Chuva"
            in 71..77, 85, 86 -> "Neve"
            in 95..99 -> "Tempestade"
            else -> "Clima"
        }
}

/**
 * Clima real via Open-Meteo (gratuito, sem chave de API). A localização é APROXIMADA
 * (ACCESS_COARSE_LOCATION) e fica só no aparelho; só latitude/longitude vão na requisição.
 * Resultado em cache por 20 minutos.
 */
class WeatherRepository(context: Context) {

    private val ctx = context.applicationContext
    private val prefs = Prefs.get(ctx)

    suspend fun get(force: Boolean = false): Weather? {
        val cached = readCache()
        val fresh = cached != null && System.currentTimeMillis() - cached.fetchedAt < CACHE_MS
        if (fresh && !force) return cached

        val (lat, lon) = location() ?: return cached
        return withContext(Dispatchers.IO) {
            runCatching { fetch(lat, lon) }.getOrNull()?.also { writeCache(it, lat, lon) } ?: cached
        }
    }

    private fun fetch(lat: Double, lon: Double): Weather {
        val url = URL(
            "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,weather_code,is_day&daily=temperature_2m_max,temperature_2m_min&forecast_days=1&timezone=auto"
        )
        val conn = url.openConnection() as HttpURLConnection
        conn.connectTimeout = 8_000
        conn.readTimeout = 8_000
        try {
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val current = JSONObject(body).getJSONObject("current")
            val daily = JSONObject(body).getJSONObject("daily")
            return Weather(
                tempC = current.getDouble("temperature_2m"),
                code = current.getInt("weather_code"),
                isDay = current.getInt("is_day") == 1,
                fetchedAt = System.currentTimeMillis(),
                highC = daily.getJSONArray("temperature_2m_max").getDouble(0),
                lowC = daily.getJSONArray("temperature_2m_min").getDouble(0),
            )
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun location(): Pair<Double, Double>? {
        if (!Perm.granted(ctx, Manifest.permission.ACCESS_COARSE_LOCATION)) return lastKnownFromCache()
        val lm = ctx.getSystemService(LocationManager::class.java)
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)

        val last = runCatching {
            providers.firstNotNullOfOrNull { lm.getLastKnownLocation(it) }
        }.getOrNull()
        if (last != null) return last.latitude to last.longitude

        val current = withTimeoutOrNull(8_000) {
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                currentLocation(lm, LocationManager.NETWORK_PROVIDER)
            } else null
        }
        return current?.let { it.latitude to it.longitude } ?: lastKnownFromCache()
    }

    private suspend fun currentLocation(lm: LocationManager, provider: String): Location? =
        suspendCancellableCoroutine { cont ->
            val signal = CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            try {
                lm.getCurrentLocation(provider, signal, ContextCompat.getMainExecutor(ctx)) { loc ->
                    if (cont.isActive) cont.resume(loc)
                }
            } catch (_: SecurityException) {
                cont.resume(null)
            }
        }

    // --- Cache em DataStore (JSON) ----------------------------------------------------------
    private suspend fun readCache(): Weather? = runCatching {
        val raw = prefs.weatherCache.first()
        if (raw.isEmpty()) return null
        val o = JSONObject(raw)
        Weather(
            o.getDouble("t"), o.getInt("c"), o.getBoolean("d"), o.getLong("at"),
            o.optDouble("hi", o.getDouble("t")), o.optDouble("lo", o.getDouble("t"))
        )
    }.getOrNull()

    private suspend fun writeCache(w: Weather, lat: Double, lon: Double) {
        val o = JSONObject()
            .put("t", w.tempC).put("c", w.code).put("d", w.isDay).put("at", w.fetchedAt)
            .put("hi", w.highC).put("lo", w.lowC)
            .put("lat", lat).put("lon", lon)
        prefs.setWeatherCache(o.toString())
    }

    private suspend fun lastKnownFromCache(): Pair<Double, Double>? = runCatching {
        val o = JSONObject(prefs.weatherCache.first())
        o.getDouble("lat") to o.getDouble("lon")
    }.getOrNull()

    private companion object {
        const val CACHE_MS = 20 * 60 * 1000L
    }
}
