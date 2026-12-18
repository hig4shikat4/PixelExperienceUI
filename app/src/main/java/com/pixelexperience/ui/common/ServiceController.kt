package com.pixelexperience.ui.common

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.pixelexperience.ui.MainActivity
import com.pixelexperience.ui.R
import com.pixelexperience.ui.data.Prefs
import com.pixelexperience.ui.lockscreen.LockScreenService
import com.pixelexperience.ui.statusbar.StatusBarService
import kotlinx.coroutines.flow.first

/** Liga/desliga os serviços em primeiro plano e restaura o estado salvo. */
object ServiceController {

    private const val CHANNEL = "pixel_services"

    fun setLockScreen(ctx: Context, on: Boolean) = toggle(ctx, LockScreenService::class.java, on)
    fun setStatusBar(ctx: Context, on: Boolean) = toggle(ctx, StatusBarService::class.java, on)

    private fun toggle(ctx: Context, cls: Class<*>, on: Boolean) {
        val intent = Intent(ctx, cls)
        if (on) ContextCompat.startForegroundService(ctx, intent) else ctx.stopService(intent)
    }

    /** Reinicia o que o usuário deixou ligado (boot, atualização do app, abertura do app). */
    suspend fun restore(ctx: Context) {
        val prefs = Prefs.get(ctx)
        val overlay = Settings.canDrawOverlays(ctx)
        if (overlay && prefs.lockScreenEnabled.first()) setLockScreen(ctx, true)
        if (overlay && prefs.statusBarEnabled.first()) setStatusBar(ctx, true)
    }

    fun foregroundNotification(ctx: Context, title: Int): Notification {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL, ctx.getString(R.string.channel_services), NotificationManager.IMPORTANCE_MIN
            )
        )
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_pixel)
            .setContentTitle(ctx.getString(title))
            .setContentText(ctx.getString(R.string.fgs_text))
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }
}
