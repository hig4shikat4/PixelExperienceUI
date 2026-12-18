package com.pixelexperience.ui.statusbar

import android.content.ComponentName
import android.graphics.Bitmap
import android.media.session.MediaController
import android.media.session.MediaMetadata
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.flow.MutableStateFlow

/** Estado compartilhado entre o listener do Android e as interfaces do app. */
object NotificationHub {
    data class Item(val pkg: String, val icon: Bitmap?)
    data class MediaInfo(
        val packageName: String,
        val title: String,
        val artist: String,
        val artwork: Bitmap?,
        val isPlaying: Boolean,
    )

    val items = MutableStateFlow<List<Item>>(emptyList())
    val media = MutableStateFlow<MediaInfo?>(null)

    @Volatile private var activeController: MediaController? = null

    fun playPause() {
        val controller = activeController ?: return
        if (controller.playbackState?.state == PlaybackState.STATE_PLAYING) {
            controller.transportControls.pause()
        } else {
            controller.transportControls.play()
        }
    }

    fun skipNext() {
        activeController?.transportControls?.skipToNext()
    }

    fun skipPrevious() {
        activeController?.transportControls?.skipToPrevious()
    }

    internal fun setMedia(controller: MediaController?) {
        activeController = controller
        media.value = controller?.toMediaInfo()
    }

    internal fun updateMedia(controller: MediaController) {
        if (activeController?.sessionToken == controller.sessionToken) {
            media.value = controller.toMediaInfo()
        }
    }

    private fun MediaController.toMediaInfo(): MediaInfo? {
        val state = playbackState?.state
        // A tela só reserva espaço para o player quando há reprodução ativa.
        if (state != PlaybackState.STATE_PLAYING &&
            state != PlaybackState.STATE_BUFFERING &&
            state != PlaybackState.STATE_CONNECTING
        ) return null

        val metadata = metadata ?: return null
        val title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: return null
        val artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        val artwork = metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)

        return MediaInfo(
            packageName = packageName,
            title = title,
            artist = artist,
            artwork = artwork,
            isPlaying = state == PlaybackState.STATE_PLAYING,
        )
    }
}

/**
 * Lê ícones de notificações e sessões de mídia somente depois que o usuário concede
 * acesso às notificações nas configurações do Android.
 */
class PixelNotificationListener : NotificationListenerService() {

    private val mediaCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            activeSessions.firstOrNull { it.sessionToken == controllerToken() }
                ?.let(NotificationHub::updateMedia)
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            activeSessions.firstOrNull { it.sessionToken == controllerToken() }
                ?.let(NotificationHub::updateMedia)
        }

        private fun controllerToken() = registeredController?.sessionToken
    }

    private var registeredController: MediaController? = null
    private var sessionsListener: MediaSessionManager.OnActiveSessionsChangedListener? = null

    override fun onListenerConnected() {
        rebuild()
        observeMediaSessions()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        rebuild()
        refreshMediaSessions()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        rebuild()
        refreshMediaSessions()
    }

    override fun onListenerDisconnected() {
        NotificationHub.items.value = emptyList()
        registeredController?.unregisterCallback(mediaCallback)
        registeredController = null
        NotificationHub.setMedia(null)
        sessionsListener?.let { listener ->
            runCatching {
                getSystemService(MediaSessionManager::class.java)
                    ?.removeOnActiveSessionsChangedListener(listener)
            }
        }
        sessionsListener = null
    }

    private fun observeMediaSessions() {
        val manager = getSystemService(MediaSessionManager::class.java) ?: return
        val component = ComponentName(this, PixelNotificationListener::class.java)
        val listener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            selectMediaController(controllers.orEmpty())
        }
        sessionsListener = listener
        runCatching { manager.addOnActiveSessionsChangedListener(listener, component) }
        refreshMediaSessions()
    }

    private fun refreshMediaSessions() {
        val component = ComponentName(this, PixelNotificationListener::class.java)
        val controllers = runCatching {
            getSystemService(MediaSessionManager::class.java)?.getActiveSessions(component).orEmpty()
        }.getOrDefault(emptyList())
        selectMediaController(controllers)
    }

    private fun selectMediaController(controllers: List<MediaController>) {
        val selected = controllers.firstOrNull { controller ->
            val state = controller.playbackState?.state
            state == PlaybackState.STATE_PLAYING ||
                state == PlaybackState.STATE_BUFFERING ||
                state == PlaybackState.STATE_CONNECTING
        }
        if (registeredController?.sessionToken != selected?.sessionToken) {
            registeredController?.unregisterCallback(mediaCallback)
            registeredController = selected
            selected?.registerCallback(mediaCallback)
        }
        NotificationHub.setMedia(selected)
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
