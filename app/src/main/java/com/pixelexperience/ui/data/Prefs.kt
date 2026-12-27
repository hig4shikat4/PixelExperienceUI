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

enum class PanelSide { LEFT, RIGHT }
enum class TempUnit { CELSIUS, FAHRENHEIT }

/** Preferências persistidas (DataStore). Singleton leve, usado por app, serviços e overlays. */
class Prefs private constructor(private val ctx: Context) {

    companion object {
        @Volatile
        private var instance: Prefs? = null

        fun get(context: Context): Prefs =
            instance ?: synchronized(this) {
                instance ?: Prefs(context.applicationContext).also { instance = it }
            }
    }

    private object K {
        val lockEnabled = booleanPreferencesKey("lock_enabled")
        val volumeEnabled = booleanPreferencesKey("volume_enabled")
        val shortcutStart = stringPreferencesKey("shortcut_start")
        val shortcutEnd = stringPreferencesKey("shortcut_end")
        val tempUnit = stringPreferencesKey("temp_unit")
        val panelSide = stringPreferencesKey("panel_side")
        val weatherCache = stringPreferencesKey("weather_cache")
    }

    private fun <T> flow(key: Preferences.Key<T>, default: T): Flow<T> =
        ctx.store.data.map { it[key] ?: default }

    private suspend fun <T> put(key: Preferences.Key<T>, value: T) {
        ctx.store.edit { it[key] = value }
    }

    // --- Módulos ligados/desligados ---------------------------------------------------------
    val lockScreenEnabled = flow(K.lockEnabled, false)
    val volumePanelEnabled = flow(K.volumeEnabled, true)

    suspend fun setLockScreenEnabled(v: Boolean) = put(K.lockEnabled, v)
    suspend fun setVolumePanelEnabled(v: Boolean) = put(K.volumeEnabled, v)

    // --- Tela de bloqueio -------------------------------------------------------------------
    /** Pacote do atalho esquerdo; vazio = padrão (discador). */
    val shortcutStart = flow(K.shortcutStart, "")

    /** Pacote do atalho direito; vazio = padrão (câmera). */
    val shortcutEnd = flow(K.shortcutEnd, "")

    suspend fun setShortcutStart(pkg: String) = put(K.shortcutStart, pkg)
    suspend fun setShortcutEnd(pkg: String) = put(K.shortcutEnd, pkg)

    val tempUnit: Flow<TempUnit> = flow(
        K.tempUnit,
        if (Locale.getDefault().country == "US") TempUnit.FAHRENHEIT.name else TempUnit.CELSIUS.name,
    ).map { runCatching { TempUnit.valueOf(it) }.getOrDefault(TempUnit.CELSIUS) }

    suspend fun setTempUnit(v: TempUnit) = put(K.tempUnit, v.name)

    val weatherCache = flow(K.weatherCache, "")
    suspend fun setWeatherCache(json: String) = put(K.weatherCache, json)

    // --- Painel de volume -------------------------------------------------------------------
    val panelSide: Flow<PanelSide> = flow(K.panelSide, PanelSide.RIGHT.name)
        .map { runCatching { PanelSide.valueOf(it) }.getOrDefault(PanelSide.RIGHT) }

    suspend fun setPanelSide(v: PanelSide) = put(K.panelSide, v.name)
}
