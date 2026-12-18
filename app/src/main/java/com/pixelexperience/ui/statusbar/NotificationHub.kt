package com.pixelexperience.ui.statusbar

import android.graphics.Bitmap
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.flow.MutableStateFlow

/** Ponte entre o NotificationListenerService e as UIs (barra de status / tela de bloqueio). */
object NotificationHub {
    data class Item(val pkg: String, val icon: Bitmap?)

    val items = MutableStateFlow<List<Item>>(emptyList())
}

/**
 * Lê apenas o ÍCONE PEQUENO das notificações ativas (o mesmo que a barra de status do sistema
 * mostra). Título, texto e conteúdo nunca são acessados nem armazenados.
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
            .filter { !it.isOngoing }
            .distinctBy { it.packageName }
            .take(6)
            .map { sbn ->
                val bitmap = runCatching {
                    sbn.notification.smallIcon?.loadDrawable(this)?.toBitmap(48, 48)
                }.getOrNull()
                NotificationHub.Item(sbn.packageName, bitmap)
            }
    }
}
