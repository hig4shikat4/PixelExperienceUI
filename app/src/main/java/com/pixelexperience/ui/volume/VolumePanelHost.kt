package com.pixelexperience.ui.volume

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.pixelexperience.ui.common.ComposeOverlay
import com.pixelexperience.ui.data.PanelSide
import com.pixelexperience.ui.data.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Gerencia a janela do painel. Usa TYPE_ACCESSIBILITY_OVERLAY, que só um AccessibilityService
 * pode criar, então nem é preciso a permissão "Exibir sobre outros apps" para este módulo.
 */
class VolumePanelHost(
    private val service: AccessibilityService,
    private val controller: VolumeController,
) {
    private val windowManager = service.getSystemService(WindowManager::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _ui = MutableStateFlow(PanelUi())
    private val side = MutableStateFlow(PanelSide.RIGHT)

    private var overlay: ComposeOverlay? = null
    private var view: View? = null
    private var hideJob: Job? = null

    init {
        scope.launch { Prefs.get(service).panelSide.collect { s -> side.value = s; updateGravity() } }
    }

    fun show(stream: VolumeStream, expanded: Boolean = _ui.value.expanded) {
        attach()
        _ui.update { it.copy(visible = true, active = stream, expanded = expanded) }
        scheduleHide()
    }

    private fun attach() {
        if (view != null) return
        val host = ComposeOverlay(service) {
            val sideState by side.collectAsState()
            VolumePanelRoot(
                ui = _ui.asStateFlow(),
                controller = controller,
                side = sideState,
                onInteraction = ::scheduleHide,
                onExpand = { _ui.update { it.copy(expanded = true) }; scheduleHide() },
                onDone = ::hide,
                onOpenSettings = {
                    service.startActivity(
                        Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                    hide()
                },
            )
        }
        val root = host.createView()
        // Toque fora do painel fecha (FLAG_WATCH_OUTSIDE_TOUCH).
        root.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_OUTSIDE) hide()
            false
        }
        overlay = host
        view = root

        val density = service.resources.displayMetrics.density
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = gravityFor(side.value)
            x = (8 * density).toInt()
            title = "PixelVolumePanel"
        }
        runCatching { windowManager.addView(root, params) }
            .onFailure {
                host.destroy()
                overlay = null
                view = null
            }
    }

    private fun gravityFor(s: PanelSide) =
        Gravity.CENTER_VERTICAL or if (s == PanelSide.RIGHT) Gravity.END else Gravity.START

    private fun updateGravity() {
        val v = view ?: return
        val params = v.layoutParams as? WindowManager.LayoutParams ?: return
        params.gravity = gravityFor(side.value)
        runCatching { windowManager.updateViewLayout(v, params) }
    }

    private fun scheduleHide() {
        hideJob?.cancel()
        hideJob = scope.launch {
            delay(if (_ui.value.expanded) 6_000 else 3_000)
            hide()
        }
    }

    fun hide() {
        hideJob?.cancel()
        _ui.update { it.copy(visible = false, expanded = false) }
        // Espera a animação de saída antes de remover a janela.
        hideJob = scope.launch {
            delay(450)
            if (!_ui.value.visible) detach()
        }
    }

    private fun detach() {
        view?.let { runCatching { windowManager.removeViewImmediate(it) } }
        overlay?.destroy()
        view = null
        overlay = null
    }

    fun destroy() {
        scope.cancel()
        detach()
    }
}
