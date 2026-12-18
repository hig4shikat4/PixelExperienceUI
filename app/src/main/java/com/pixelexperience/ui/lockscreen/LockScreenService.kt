package com.pixelexperience.ui.lockscreen

import android.app.KeyguardManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import androidx.core.content.ContextCompat
import com.pixelexperience.ui.R
import com.pixelexperience.ui.common.ServiceController

/**
 * Observa ACTION_SCREEN_ON (só dá para registrar em runtime, por isso um serviço em primeiro plano)
 * e abre [LockScreenActivity] por cima do keyguard.
 *
 * Desde o Android 10 apps em segundo plano não podem abrir Activities. A exceção usada aqui é a
 * permissão "Exibir sobre outros apps": a partir do Android 15 ela só vale se o app tiver uma
 * janela de overlay visível, então mantemos uma janela de 1x1 px totalmente transparente.
 */
class LockScreenService : Service() {

    private lateinit var windowManager: WindowManager
    private var anchor: View? = null

    private val screenOn = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val keyguard = context.getSystemService(KeyguardManager::class.java)
            if (keyguard.isKeyguardLocked) showLockScreen()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val notification = ServiceController.foregroundNotification(this, R.string.fgs_lock_title)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                1001,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(1001, notification)
        }
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        windowManager = getSystemService(WindowManager::class.java)
        addAnchorWindow()
        ContextCompat.registerReceiver(
            this, screenOn, IntentFilter(Intent.ACTION_SCREEN_ON), ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    private fun addAnchorWindow() {
        val view = View(this)
        val params = WindowManager.LayoutParams(
            1, 1,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSPARENT,
        )
        runCatching { windowManager.addView(view, params) }
            .onSuccess { anchor = view }
            .onFailure { stopSelf() }
    }

    private fun showLockScreen() {
        startActivity(
            Intent(this, LockScreenActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY

    override fun onDestroy() {
        runCatching { unregisterReceiver(screenOn) }
        anchor?.let { runCatching { windowManager.removeViewImmediate(it) } }
        super.onDestroy()
    }
}
