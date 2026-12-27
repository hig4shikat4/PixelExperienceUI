package com.pixelexperience.ui.statusbar

import android.app.Notification
import android.graphics.Bitmap
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.flow.MutableStateFlow

/** Dados mínimos necessários para desenhar os cartões da tela de bloqueio. */
object NotificationHub {
    data class Item(
        val pkg: String,
        val icon: Bitmap?,
        val appName: String,
        val title: String,
        val text: String,
        val progress: Float? = null,
    )

    val items = MutableStateFlow<List<Item>>(emptyList())
}

/**
 * Lê notificações ativas para exibição local. Notificações SECRET são omitidas;
 * notificações PRIVATE só mostram o conteúdo público, se o app tiver fornecido um.
 */
class PixelNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() = rebuild()
    override fun onNotificationPosted(sbn: StatusBarNotification?) = rebuild()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = rebuild()

    override fun onListenerDisconnected() {
        NotificationHub.items.value = emptyList()
    }

    private fun rebuild() {
        val active = try { activeNotifications } catch (_: Exception) { null } ?: return
        NotificationHub.items.value = active
            .filter { !it.isOngoing && it.notification.visibility != Notification.VISIBILITY_SECRET }
            .distinctBy { it.packageName }
            .take(3)
            .mapNotNull { sbn ->
                runCatching {
                    val notification = sbn.notification
                    val isPublic = notification.visibility == Notification.VISIBILITY_PUBLIC
                    val shown = if (isPublic) notification else notification.publicVersion
                    val extras = shown?.extras
                    val appName = runCatching {
                        packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString()
                    }.getOrDefault(sbn.packageName)
                    val icon = runCatching {
                        notification.smallIcon?.loadDrawable(this)?.toBitmap(64, 64)
                    }.getOrNull()
                    val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
                    val text = (extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)
                        ?: extras?.getCharSequence(Notification.EXTRA_TEXT)
                        ?: extras?.getCharSequence(Notification.EXTRA_SUB_TEXT))?.toString().orEmpty()
                    val progressMax = extras?.getInt(Notification.EXTRA_PROGRESS_MAX, 0) ?: 0
                    val progressValue = extras?.getInt(Notification.EXTRA_PROGRESS, 0) ?: 0
                    NotificationHub.Item(
                        pkg = sbn.packageName,
                        icon = icon,
                        appName = appName,
                        title = if (shown != null) title else appName,
                        text = if (shown != null) text else "Conteúdo oculto",
                        progress = if (shown != null && progressMax > 0) progressValue.toFloat() / progressMax else null,
                    )
                }.getOrNull()
            }
    }
}
