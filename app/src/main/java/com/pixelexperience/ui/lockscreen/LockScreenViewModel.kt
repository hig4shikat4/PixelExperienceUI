package com.pixelexperience.ui.lockscreen

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pixelexperience.ui.data.Prefs
import com.pixelexperience.ui.data.TempUnit
import com.pixelexperience.ui.statusbar.DeviceStatusMonitor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LockScreenViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = Prefs.get(app)
    private val weatherRepo = WeatherRepository(app)

    val monitor = DeviceStatusMonitor(app).also { it.start() }

    private val _weather = MutableStateFlow<Weather?>(null)
    val weather: StateFlow<Weather?> = _weather

    val tempUnit: StateFlow<TempUnit> = prefs.tempUnit
        .stateIn(viewModelScope, SharingStarted.Eagerly, TempUnit.CELSIUS)

    /** Par (esquerdo, direito) com ícones já carregados. */
    val shortcuts: StateFlow<Pair<ShortcutApp?, ShortcutApp?>> =
        combine(prefs.shortcutStart, prefs.shortcutEnd) { start, end ->
            Shortcuts.resolve(app, start, Slot.START) to Shortcuts.resolve(app, end, Slot.END)
        }
            .flowOn(Dispatchers.IO)
            .stateIn(viewModelScope, SharingStarted.Eagerly, null to null)

    init {
        refreshWeather()
    }

    fun refreshWeather() {
        viewModelScope.launch { _weather.value = weatherRepo.get() }
    }

    override fun onCleared() {
        monitor.stop()
    }
}
