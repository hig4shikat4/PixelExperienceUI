package com.pixelexperience.ui.volume

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

enum class VolumeStream(val id: Int, val label: String) {
    MEDIA(AudioManager.STREAM_MUSIC, "Volume de mídia"),
    CALL(AudioManager.STREAM_VOICE_CALL, "Volume de chamada"),
    RING(AudioManager.STREAM_RING, "Volume do toque e notificações"),
    ALARM(AudioManager.STREAM_ALARM, "Volume do alarme"),
}

data class Level(val current: Int, val min: Int, val max: Int) {
    val steps: Int get() = (max - min).coerceAtLeast(1)
    val fraction: Float get() = ((current - min).toFloat() / steps).coerceIn(0f, 1f)
    val muted: Boolean get() = current <= min && min == 0
}

/**
 * Lê e altera volumes usando exclusivamente a API pública [AudioManager].
 * Mudanças feitas por outros meios (botões, apps) chegam via ContentObserver em Settings.System.
 */
class VolumeController(context: Context) {

    private val ctx = context.applicationContext
    private val audio = ctx.getSystemService(AudioManager::class.java)
    private val handler = Handler(Looper.getMainLooper())

    private val _levels = MutableStateFlow(readAll())
    val levels: StateFlow<Map<VolumeStream, Level>> = _levels.asStateFlow()

    private val _ringerMode = MutableStateFlow(audio.ringerMode)
    val ringerMode: StateFlow<Int> = _ringerMode.asStateFlow()

    private val observer = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) = refresh()
    }

    private val ringerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) = refresh()
    }

    fun start() {
        ctx.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer)
        ContextCompat.registerReceiver(
            ctx, ringerReceiver, IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        refresh()
    }

    fun stop() {
        ctx.contentResolver.unregisterContentObserver(observer)
        runCatching { ctx.unregisterReceiver(ringerReceiver) }
    }

    fun refresh() {
        _levels.value = readAll()
        _ringerMode.value = audio.ringerMode
    }

    private fun readAll(): Map<VolumeStream, Level> =
        VolumeStream.entries.associateWith { s ->
            Level(
                current = audio.getStreamVolume(s.id),
                min = audio.getStreamMinVolume(s.id),
                max = audio.getStreamMaxVolume(s.id),
            )
        }

    /** Que stream as teclas físicas controlam agora (mesma regra prática do sistema). */
    fun preferredStream(): VolumeStream = when {
        audio.mode == AudioManager.MODE_IN_CALL ||
            audio.mode == AudioManager.MODE_IN_COMMUNICATION -> VolumeStream.CALL
        audio.isMusicActive -> VolumeStream.MEDIA
        else -> VolumeStream.RING
    }

    /** Um passo para cima/baixo, sem exibir a UI do sistema (FLAG_SHOW_UI não é passado). */
    fun adjust(stream: VolumeStream, raise: Boolean) {
        val direction = if (raise) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
        // Permite que o toque vá de volume mínimo -> vibrar -> silencioso, como no Pixel.
        val flags = if (stream == VolumeStream.RING) AudioManager.FLAG_ALLOW_RINGER_MODES else 0
        try {
            audio.adjustStreamVolume(stream.id, direction, flags)
        } catch (_: SecurityException) {
            notifyPolicyNeeded()
        }
        refresh()
    }

    /** Define o volume a partir de uma fração 0..1 (sliders). */
    fun setFraction(stream: VolumeStream, fraction: Float) {
        val level = _levels.value[stream] ?: return
        val target = level.min + (fraction.coerceIn(0f, 1f) * level.steps).roundToInt()
        if (target == level.current) return
        try {
            audio.setStreamVolume(stream.id, target, 0)
        } catch (_: SecurityException) {
            notifyPolicyNeeded()
        }
        refresh()
    }

    /** Alterna normal -> vibrar -> silencioso. */
    fun cycleRinger() {
        val next = when (audio.ringerMode) {
            AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
            AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
            else -> AudioManager.RINGER_MODE_NORMAL
        }
        try {
            audio.ringerMode = next
        } catch (_: SecurityException) {
            notifyPolicyNeeded()
        }
        refresh()
    }

    private fun notifyPolicyNeeded() {
        Toast.makeText(
            ctx,
            "Conceda o acesso a \"Não perturbe\" ao Pixel Experience para alterar o modo silencioso.",
            Toast.LENGTH_LONG,
        ).show()
    }
}
