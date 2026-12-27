package com.pixelexperience.ui.statusbar

import android.app.AlarmManager
import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.PowerManager
import android.provider.Settings
import android.telephony.SignalStrength
import android.telephony.TelephonyCallback
import android.telephony.TelephonyDisplayInfo
import android.telephony.TelephonyManager
import android.Manifest
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.pixelexperience.ui.common.Perm
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Tudo que a barra de status e a tela de bloqueio exibem sobre o aparelho. */
data class DeviceStatus(
    val batteryPercent: Int = 0,
    val charging: Boolean = false,
    val batterySaver: Boolean = false,
    val wifiConnected: Boolean = false,
    val wifiLevel: Int = 0,          // 0..4
    val vpn: Boolean = false,
    val cellLevel: Int = 0,          // 0..4
    val networkType: String = "",    // "5G", "4G", "3G", "2G" ou ""
    val hasSim: Boolean = false,
    val carrier: String = "",
    val airplane: Boolean = false,
    val bluetoothOn: Boolean = false,
    val bluetoothConnected: Boolean = false,
    val dnd: Boolean = false,
    val ringerMode: Int = AudioManager.RINGER_MODE_NORMAL,
    val hasAlarm: Boolean = false,
)

/**
 * Observa o estado do aparelho usando somente APIs públicas e permitidas a apps de terceiros:
 * broadcasts do sistema, ConnectivityManager.NetworkCallback e TelephonyCallback.
 */
class DeviceStatusMonitor(context: Context) {

    private val ctx = context.applicationContext
    private val cm = ctx.getSystemService(ConnectivityManager::class.java)
    private val tm = ctx.getSystemService(TelephonyManager::class.java)
    private val wm = ctx.getSystemService(WifiManager::class.java)
    private val am = ctx.getSystemService(AudioManager::class.java)
    private val nm = ctx.getSystemService(NotificationManager::class.java)
    private val alarms = ctx.getSystemService(AlarmManager::class.java)
    private val power = ctx.getSystemService(PowerManager::class.java)
    private val bt = ctx.getSystemService(BluetoothManager::class.java)

    private val _status = MutableStateFlow(DeviceStatus())
    val status: StateFlow<DeviceStatus> = _status.asStateFlow()

    private val btConnected = mutableSetOf<String>()
    private var started = false
    private var telephonyRegistered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val device = IntentCompat.getParcelableExtra(
                intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java
            )
            val key = try { device?.address } catch (_: SecurityException) { null }
            when (intent.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> key?.let { btConnected += it }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> key?.let { btConnected -= it }
                BluetoothAdapter.ACTION_STATE_CHANGED ->
                    if (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1) == BluetoothAdapter.STATE_OFF) {
                        btConnected.clear()
                    }
            }
            refresh()
        }
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback(
        ConnectivityManager.NetworkCallback.FLAG_INCLUDE_LOCATION_INFO
    ) {
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            val wifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
            val level = if (wifi) {
                val rssi = (caps.transportInfo as? WifiInfo)?.rssi
                if (rssi != null) wm.calculateSignalLevel(rssi) else 3
            } else 0
            _status.update {
                it.copy(
                    wifiConnected = wifi,
                    wifiLevel = level.coerceIn(0, 4),
                    vpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN),
                )
            }
        }

        override fun onLost(network: Network) {
            _status.update { it.copy(wifiConnected = false, wifiLevel = 0, vpn = false) }
        }
    }

    private val telephonyCallback = object : TelephonyCallback(),
        TelephonyCallback.SignalStrengthsListener,
        TelephonyCallback.DisplayInfoListener {

        override fun onSignalStrengthsChanged(signalStrength: SignalStrength) {
            _status.update { it.copy(cellLevel = signalStrength.level.coerceIn(0, 4)) }
        }

        override fun onDisplayInfoChanged(telephonyDisplayInfo: TelephonyDisplayInfo) {
            _status.update { it.copy(networkType = networkLabel(telephonyDisplayInfo)) }
        }
    }

    fun start() {
        if (started) return
        started = true

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
            addAction("android.telephony.action.SIM_CARD_STATE_CHANGED")
        }
        ContextCompat.registerReceiver(ctx, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        runCatching { cm.registerDefaultNetworkCallback(networkCallback) }

        // O sinal celular exige READ_PHONE_STATE; se a permissão for concedida depois,
        // refresh() tenta registrar o callback sem exigir que o serviço seja reiniciado.
        updateTelephonyRegistration()
        refresh()
    }

    fun stop() {
        if (!started) return
        started = false
        runCatching { ctx.unregisterReceiver(receiver) }
        runCatching { cm.unregisterNetworkCallback(networkCallback) }
        if (telephonyRegistered) {
            runCatching { tm.unregisterTelephonyCallback(telephonyCallback) }
            telephonyRegistered = false
        }
    }

    /** Relê os dados "baratos" (bateria, modos, Bluetooth...). Rede e sinal vêm dos callbacks. */
    private fun updateTelephonyRegistration() {
        val hasPermission = Perm.granted(ctx, Manifest.permission.READ_PHONE_STATE)
        if (hasPermission && !telephonyRegistered) {
            telephonyRegistered = runCatching {
                tm.registerTelephonyCallback(ContextCompat.getMainExecutor(ctx), telephonyCallback)
                true
            }.getOrDefault(false)
        } else if (!hasPermission && telephonyRegistered) {
            runCatching { tm.unregisterTelephonyCallback(telephonyCallback) }
            telephonyRegistered = false
        }
    }

    fun refresh() {
        updateTelephonyRegistration()
        val battery = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val plugged = battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0

        val btOn = try { bt?.adapter?.isEnabled == true } catch (_: SecurityException) { false }
        val filter = runCatching { nm.currentInterruptionFilter }
            .getOrDefault(NotificationManager.INTERRUPTION_FILTER_UNKNOWN)
        val phoneInfo = if (Perm.granted(ctx, Manifest.permission.READ_PHONE_STATE)) {
            runCatching { (tm.simState == TelephonyManager.SIM_STATE_READY) to tm.networkOperatorName.orEmpty() }
                .getOrNull()
        } else null

        _status.update {
            it.copy(
                batteryPercent = if (level >= 0 && scale > 0) level * 100 / scale else it.batteryPercent,
                charging = plugged != 0,
                batterySaver = power.isPowerSaveMode,
                airplane = Settings.Global.getInt(ctx.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1,
                bluetoothOn = btOn,
                bluetoothConnected = btOn && btConnected.isNotEmpty(),
                dnd = filter != NotificationManager.INTERRUPTION_FILTER_ALL &&
                    filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN,
                ringerMode = am.ringerMode,
                hasAlarm = runCatching { alarms.nextAlarmClock != null }.getOrDefault(false),
                hasSim = phoneInfo?.first ?: false,
                carrier = phoneInfo?.second.orEmpty(),
            )
        }
    }

    private fun networkLabel(info: TelephonyDisplayInfo): String {
        val override = info.overrideNetworkType
        if (override == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA ||
            override == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED
        ) return "5G"
        return when (info.networkType) {
            TelephonyManager.NETWORK_TYPE_NR -> "5G"
            TelephonyManager.NETWORK_TYPE_LTE -> "4G"
            TelephonyManager.NETWORK_TYPE_HSPAP,
            TelephonyManager.NETWORK_TYPE_HSPA,
            TelephonyManager.NETWORK_TYPE_HSDPA,
            TelephonyManager.NETWORK_TYPE_HSUPA,
            TelephonyManager.NETWORK_TYPE_UMTS -> "3G"
            TelephonyManager.NETWORK_TYPE_EDGE,
            TelephonyManager.NETWORK_TYPE_GPRS -> "2G"
            else -> ""
        }
    }
}
