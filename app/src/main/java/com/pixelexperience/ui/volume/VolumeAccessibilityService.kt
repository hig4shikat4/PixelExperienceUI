package com.pixelexperience.ui.volume

import android.accessibilityservice.AccessibilityService
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.pixelexperience.ui.data.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * ÚNICA razão de existir deste AccessibilityService: receber as teclas físicas de volume
 * (`flagRequestFilterKeyEvents`) para abrir o painel Pixel. Não há outra API pública para isso.
 *
 *  - NÃO lê conteúdo de janelas (canRetrieveWindowContent = false, sem eventTypes).
 *  - Os volumes em si são alterados pela API oficial [android.media.AudioManager]
 *    (via [VolumeController]); o painel é uma janela TYPE_ACCESSIBILITY_OVERLAY.
 */
class VolumeAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: VolumeAccessibilityService? = null
            private set
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var controller: VolumeController
    private lateinit var panel: VolumePanelHost

    @Volatile
    private var interceptKeys = true

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        controller = VolumeController(this).also { it.start() }
        panel = VolumePanelHost(this, controller)
        scope.launch { Prefs.get(this@VolumeAccessibilityService).volumePanelEnabled.collect { interceptKeys = it } }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (!interceptKeys || !::controller.isInitialized) return false
        if (event.keyCode != KeyEvent.KEYCODE_VOLUME_UP && event.keyCode != KeyEvent.KEYCODE_VOLUME_DOWN) {
            return false
        }
        // Consumimos DOWN (e repetições) e UP, para o sistema não mostrar o painel dele.
        if (event.action == KeyEvent.ACTION_DOWN) {
            val stream = controller.preferredStream()
            controller.adjust(stream, raise = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP)
            panel.show(stream)
        }
        return true
    }

    /** Abre o painel já expandido (botão "Testar" no app). */
    fun showPanel(expanded: Boolean = true) {
        if (!::panel.isInitialized) return
        controller.refresh()
        panel.show(controller.preferredStream(), expanded)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        cleanup()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }

    private fun cleanup() {
        instance = null
        scope.cancel()
        if (::panel.isInitialized) panel.destroy()
        if (::controller.isInitialized) controller.stop()
    }
}
