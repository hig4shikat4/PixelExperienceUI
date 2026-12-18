package com.pixelexperience.ui.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

private val Context.store by preferencesDataStore(name = "pixel_experience")

enum class BarStyle { AUTO, DARK, LIGHT }
enum class PanelSide { LEFT, RIGHT }
enum class TempUnit { CELSIUS, FAHRENHEIT }
enum class ClockStyle { STACKED, DIGITAL, ANALOG, BOLD }
enum class LockTheme { DYNAMIC, LIGHT, DARK, AMOLED }

class Prefs private constructor(private val ctx: Context) {
    companion object {
        @Volatile private var instance: Prefs? = null
        fun get(context: Context): Prefs =
            instance ?: synchronized(this) { instance ?: Prefs(context.applicationContext).also { instance = it } }
    }

    private object K {
        val lockEnabled = booleanPreferencesKey("lock_enabled")
        val statusBarEnabled = booleanPreferencesKey("status_bar_enabled")
        val volumeEnabled = booleanPreferencesKey("volume_enabled")
        val shortcutStart = stringPreferencesKey("shortcut_start")
        val shortcutEnd = stringPreferencesKey("shortcut_end")
        val tempUnit = stringPreferencesKey("temp_unit")
        val barStyle = stringPreferencesKey("bar_style")
        val barOpaque = booleanPreferencesKey("bar_opaque")
        val panelSide = stringPreferencesKey("panel_side")
        val weatherCache = stringPreferencesKey("weather_cache")
        val clockStyle = stringPreferencesKey("lock_clock_style")
        val lockTheme = stringPreferencesKey("lock_theme")
        val showDate = booleanPreferencesKey("lock_show_date")
        val showWeather = booleanPreferencesKey("lock_show_weather")
    }

    private fun <T> flow(key: Preferences.Key<T>, default: T): Flow<T> =
        ctx.store.data.map { it[key] ?: default }

    private suspend fun <T> put(key: Preferences.Key<T>, value: T) {
        ctx.store.edit { it[key] = value }
    }

    val lockScreenEnabled = flow(K.lockEnabled, false)
    val statusBarEnabled = flow(K.statusBarEnabled, false)
    val volumePanelEnabled = flow(K.volumeEnabled, true)
    suspend fun setLockScreenEnabled(v: Boolean) = put(K.lockEnabled, v)
    suspend fun setStatusBarEnabled(v: Boolean) = put(K.statusBarEnabled, v)
    suspend fun setVolumePanelEnabled(v: Boolean) = put(K.volumeEnabled, v)

    val shortcutStart = flow(K.shortcutStart, "")
    val shortcutEnd = flow(K.shortcutEnd, "")
    suspend fun setShortcutStart(pkg: String) = put(K.shortcutStart, pkg)
    suspend fun setShortcutEnd(pkg: String) = put(K.shortcutEnd, pkg)

    val tempUnit: Flow<TempUnit> = flow(
        K.tempUnit,
        if (Locale.getDefault().country == "US") TempUnit.FAHRENHEIT.name else TempUnit.CELSIUS.name,
    ).map { runCatching { TempUnit.valueOf(it) }.getOrDefault(TempUnit.CELSIUS) }
    suspend fun setTempUnit(v: TempUnit) = put(K.tempUnit, v.name)

    val clockStyle: Flow<ClockStyle> = flow(K.clockStyle, ClockStyle.STACKED.name)
        .map { runCatching { ClockStyle.valueOf(it) }.getOrDefault(ClockStyle.STACKED) }
    val lockTheme: Flow<LockTheme> = flow(K.lockTheme, LockTheme.DYNAMIC.name)
        .map { runCatching { LockTheme.valueOf(it) }.getOrDefault(LockTheme.DYNAMIC) }
    val showDate = flow(K.showDate, true)
    val showWeather = flow(K.showWeather, true)
    suspend fun setClockStyle(v: ClockStyle) = put(K.clockStyle, v.name)
    suspend fun setLockTheme(v: LockTheme) = put(K.lockTheme, v.name)
    suspend fun setShowDate(v: Boolean) = put(K.showDate, v)
    suspend fun setShowWeather(v: Boolean) = put(K.showWeather, v)

    val weatherCache = flow(K.weatherCache, "")
    suspend fun setWeatherCache(json: String) = put(K.weatherCache, json)

    val barStyle: Flow<BarStyle> = flow(K.barStyle, BarStyle.AUTO.name)
        .map { runCatching { BarStyle.valueOf(it) }.getOrDefault(BarStyle.AUTO) }
    val barOpaque = flow(K.barOpaque, false)
    suspend fun setBarStyle(v: BarStyle) = put(K.barStyle, v.name)
    suspend fun setBarOpaque(v: Boolean) = put(K.barOpaque, v)

    val panelSide: Flow<PanelSide> = flow(K.panelSide, PanelSide.RIGHT.name)
        .map { runCatching { PanelSide.valueOf(it) }.getOrDefault(PanelSide.RIGHT) }
    suspend fun setPanelSide(v: PanelSide) = put(K.panelSide, v.name)
}