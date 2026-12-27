package com.pixelexperience.ui.volume

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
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
 * Gerencia a janela do painel. O modo expandido vira uma gaveta inferior de largura total;
 * o modo compacto continua como pílula vertical na lateral.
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
        scope.launch {
            Prefs.get(service).panelSide.collect { s ->
                side.value = s
                updateWindowMode()
            }
        }
        scope.launch {
            _ui.collect { updateWindowMode() }
        }
    }

    fun show(stream: VolumeStream, expanded: Boolean = _ui.value.expanded) {
        _ui.update { it.copy(visible = true, active = stream, expanded = expanded) }
        attach()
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
                onExpand = {
                    _ui.update { it.copy(expanded = true) }
                    scheduleHide()
                },
                onDone = ::hide,
                onOpenSettings = {
                    service.startActivity(
                        Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                    hide()
                },
            )
        }
        val root = host.createView().apply {
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_OUTSIDE) hide()
                false
            }
        }
        overlay = host
        view = root

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_BLUR_BEHIND,
            PixelFormat.TRANSLUCENT,
        ).apply {
            title = "PixelVolumePanel"
            setBlurBehindRadiusCompat(48)
        }
        runCatching { windowManager.addView(root, params) }
            .onFailure {
                host.destroy()
                overlay = null
                view = null
            }
        updateWindowMode()
    }

    private fun WindowManager.LayoutParams.setBlurBehindRadiusCompat(radius: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { blurBehindRadius = radius }
        }
    }

    private fun updateWindowMode() {
        val v = view ?: return
        val params = v.layoutParams as? WindowManager.LayoutParams ?: return
        val expanded = _ui.value.expanded
        if (expanded) {
            params.width = WindowManager.LayoutParams.MATCH_PARENT
            params.height = WindowManager.LayoutParams.WRAP_CONTENT
            params.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            params.x = 0
            params.y = 0
        } else {
            params.width = WindowManager.LayoutParams.WRAP_CONTENT
            params.height = WindowManager.LayoutParams.WRAP_CONTENT
            params.gravity = Gravity.CENTER_VERTICAL or
                if (side.value == PanelSide.RIGHT) Gravity.END else Gravity.START
            params.x = (8 * service.resources.displayMetrics.density).toInt()
            params.y = 0
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.setBlurBehindRadiusCompat(if (expanded) 64 else 42)
        }
        runCatching { windowManager.updateViewLayout(v, params) }
    }

    private fun scheduleHide() {
        hideJob?.cancel()
        hideJob = scope.launch {
            delay(if (_ui.value.expanded) 8_000 else 3_500)
            hide()
        }
    }

    fun hide() {
        hideJob?.cancel()
        _ui.update { it.copy(visible = false, expanded = false) }
        hideJob = scope.launch {
            delay(420)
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
