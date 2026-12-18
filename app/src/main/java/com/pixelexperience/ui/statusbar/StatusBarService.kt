package com.pixelexperience.ui.statusbar

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.text.format.DateFormat
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.pixelexperience.ui.R
import com.pixelexperience.ui.common.ComposeOverlay
import com.pixelexperience.ui.common.ServiceController
import com.pixelexperience.ui.data.BarStyle
import com.pixelexperience.ui.data.Prefs
import com.pixelexperience.ui.ui.theme.PixelTheme
import kotlin.math.max

/**
 * Desenha a barra de status Pixel como uma janela TYPE_APPLICATION_OVERLAY no topo da tela.
 *
 * Limitação das APIs do Android: um app de terceiros NÃO pode alterar a barra de status real.
 * O que fazemos é sobrepor uma janela (permissão "Exibir sobre outros apps"). Com a opção
 * "opaca" ligada, ela cobre a barra do sistema; desligada, ela fica transparente sobre o app.
 */
class StatusBarService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var monitor: DeviceStatusMonitor
    private var overlay: ComposeOverlay? = null
    private var barView: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val notification = ServiceController.foregroundNotification(this, R.string.fgs_status_title)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                1002,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(1002, notification)
        }
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        windowManager = getSystemService(WindowManager::class.java)
        monitor = DeviceStatusMonitor(this).also { it.start() }
        attachBar()
    }

    private fun attachBar() {
        val prefs = Prefs.get(this)
        val host = ComposeOverlay(this) {
            val status by monitor.status.collectAsState()
            val notifications by NotificationHub.items.collectAsState()
            val style by prefs.barStyle.collectAsState(initial = BarStyle.AUTO)
            val opaque by prefs.barOpaque.collectAsState(initial = false)
            PixelTheme {
                PixelStatusBar(
                    status = status,
                    notifications = notifications,
                    style = style,
                    opaque = opaque,
                    is24h = DateFormat.is24HourFormat(this@StatusBarService),
                )
            }
        }
        val view = host.createView()
        overlay = host
        barView = view

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            statusBarHeightPx(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            title = "PixelStatusBar"
        }
        runCatching { windowManager.addView(view, params) }
            .onFailure {
                overlay?.destroy()
                overlay = null
                barView = null
                stopSelf()
            }
    }

    private fun statusBarHeightPx(): Int {
        val insets = windowManager.currentWindowMetrics.windowInsets
        val bars = insets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top
        val cutout = insets.displayCutout?.safeInsetTop ?: 0
        val fallback = (24 * resources.displayMetrics.density).toInt()
        return max(bars, cutout).takeIf { it > 0 } ?: fallback
    }

    /** Rotação/dobra de tela muda a altura da barra do sistema. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val view = barView ?: return
        val params = view.layoutParams as? WindowManager.LayoutParams ?: return
        params.height = statusBarHeightPx()
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY

    override fun onDestroy() {
        barView?.let { runCatching { windowManager.removeViewImmediate(it) } }
        overlay?.destroy()
        if (::monitor.isInitialized) monitor.stop()
        super.onDestroy()
    }
}
