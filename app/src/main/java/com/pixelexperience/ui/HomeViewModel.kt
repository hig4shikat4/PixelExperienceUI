package com.pixelexperience.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pixelexperience.ui.common.Perm
import com.pixelexperience.ui.common.PermState
import com.pixelexperience.ui.common.ServiceController
import com.pixelexperience.ui.data.BarStyle
import com.pixelexperience.ui.data.ClockStyle
import com.pixelexperience.ui.data.LockTheme
import com.pixelexperience.ui.data.PanelSide
import com.pixelexperience.ui.data.Prefs
import com.pixelexperience.ui.data.TempUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = Prefs.get(app)

    private val _perms = MutableStateFlow(Perm.read(app))
    val perms: StateFlow<PermState> = _perms.asStateFlow()

    fun refreshPerms() {
        _perms.value = Perm.read(getApplication())
    }

    private fun <T> Flow<T>.state(initial: T) = stateIn(viewModelScope, SharingStarted.Eagerly, initial)

    val lockEnabled = prefs.lockScreenEnabled.state(false)
    val statusBarEnabled = prefs.statusBarEnabled.state(false)
    val volumeEnabled = prefs.volumePanelEnabled.state(true)
    val shortcutStart = prefs.shortcutStart.state("")
    val shortcutEnd = prefs.shortcutEnd.state("")
    val tempUnit = prefs.tempUnit.state(TempUnit.CELSIUS)
    val clockStyle = prefs.clockStyle.state(ClockStyle.STACKED)
    val lockTheme = prefs.lockTheme.state(LockTheme.DYNAMIC)
    val showDate = prefs.showDate.state(true)
    val showWeather = prefs.showWeather.state(true)
    val barStyle = prefs.barStyle.state(BarStyle.AUTO)
    val barOpaque = prefs.barOpaque.state(true)
    val panelSide = prefs.panelSide.state(PanelSide.RIGHT)

    fun setLockEnabled(on: Boolean) = viewModelScope.launch {
        prefs.setLockScreenEnabled(on)
        ServiceController.setLockScreen(getApplication(), on)
    }

    fun setStatusBarEnabled(on: Boolean) = viewModelScope.launch {
        prefs.setStatusBarEnabled(on)
        ServiceController.setStatusBar(getApplication(), on)
    }

    fun setVolumeEnabled(on: Boolean) = viewModelScope.launch { prefs.setVolumePanelEnabled(on) }
    fun setShortcutStart(pkg: String) = viewModelScope.launch { prefs.setShortcutStart(pkg) }
    fun setShortcutEnd(pkg: String) = viewModelScope.launch { prefs.setShortcutEnd(pkg) }
    fun setTempUnit(v: TempUnit) = viewModelScope.launch { prefs.setTempUnit(v) }
    fun setClockStyle(v: ClockStyle) = viewModelScope.launch { prefs.setClockStyle(v) }
    fun setLockTheme(v: LockTheme) = viewModelScope.launch { prefs.setLockTheme(v) }
    fun setShowDate(v: Boolean) = viewModelScope.launch { prefs.setShowDate(v) }
    fun setShowWeather(v: Boolean) = viewModelScope.launch { prefs.setShowWeather(v) }
    fun setBarStyle(v: BarStyle) = viewModelScope.launch { prefs.setBarStyle(v) }
    fun setBarOpaque(v: Boolean) = viewModelScope.launch { prefs.setBarOpaque(v) }
    fun setPanelSide(v: PanelSide) = viewModelScope.launch { prefs.setPanelSide(v) }
}
