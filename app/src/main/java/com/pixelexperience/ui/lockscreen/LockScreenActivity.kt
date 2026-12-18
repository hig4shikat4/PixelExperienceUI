package com.pixelexperience.ui.lockscreen

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.pixelexperience.ui.statusbar.NotificationHub
import com.pixelexperience.ui.ui.theme.PixelTheme

/**
 * Tela de bloqueio "visual" exibida SOBRE o keyguard real (setShowWhenLocked + turnScreenOn).
 *
 * Importante (limite do Android): apps de terceiros não podem substituir a tela de bloqueio do
 * sistema. O keyguard real continua por baixo e é quem autentica: ao deslizar para cima chamamos
 * [KeyguardManager.requestDismissKeyguard], que mostra o PIN / padrão / biometria do sistema.
 */
class LockScreenActivity : ComponentActivity() {

    private val viewModel: LockScreenViewModel by viewModels()

    private val closeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            finishAndRemoveTask()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)

        // Pede ao Android para compor o wallpaper real atrás desta janela.
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.decorView.setBackgroundColor(Color.TRANSPARENT)

        enableEdgeToEdge()

        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.statusBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        // Fecha quando o usuário desbloqueou (por qualquer meio) ou a tela apagou.
        ContextCompat.registerReceiver(
            this, closeReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(Intent.ACTION_SCREEN_OFF)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = Unit // não deixa "voltar" sair da tela de bloqueio
        })

        setContent {
            PixelTheme {
                val status by viewModel.monitor.status.collectAsState()
                val notifications by NotificationHub.items.collectAsState()
                val weather by viewModel.weather.collectAsState()
                val unit by viewModel.tempUnit.collectAsState()
                val clockStyle by viewModel.clockStyle.collectAsState()
                val lockTheme by viewModel.lockTheme.collectAsState()
                val showDate by viewModel.showDate.collectAsState()
                val showWeather by viewModel.showWeather.collectAsState()
                val shortcuts by viewModel.shortcuts.collectAsState()

                LockScreen(
                    status = status,
                    notifications = notifications,
                    weather = weather,
                    unit = unit,
                    clockStyle = clockStyle,
                    lockTheme = lockTheme,
                    showDate = showDate,
                    showWeather = showWeather,
                    startShortcut = shortcuts.first,
                    endShortcut = shortcuts.second,
                    onUnlock = { unlock(null) },
                    onShortcut = { app ->
                        unlock(Shortcuts.launchIntent(this, app.pkg))
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshWeather()
    }

    /** Pede ao sistema para dispensar o keyguard (autenticação real) e então abre o destino. */
    private fun unlock(thenLaunch: Intent?) {
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (!keyguard.isKeyguardLocked) {
            thenLaunch?.let { startActivity(it) }
            finishAndRemoveTask()
            return
        }
        keyguard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() {
                thenLaunch?.let { startActivity(it) }
                finishAndRemoveTask()
            }

            override fun onDismissError() {
                finishAndRemoveTask()
            }
            // onDismissCancelled: usuário desistiu do PIN -> continua na nossa tela.
        })
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(closeReceiver) }
        super.onDestroy()
    }
}
