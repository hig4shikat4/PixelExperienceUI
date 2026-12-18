package com.pixelexperience.ui.volume

import android.media.AudioManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.pixelexperience.ui.data.PanelSide
import com.pixelexperience.ui.ui.theme.PixelTheme
import kotlinx.coroutines.flow.StateFlow

data class PanelUi(
    val visible: Boolean = false,
    val expanded: Boolean = false,
    val active: VolumeStream = VolumeStream.MEDIA,
)

private val spatial = spring<Float>(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
private val spatialOffset = spring<IntOffset>(
    dampingRatio = 0.78f,
    stiffness = Spring.StiffnessMediumLow,
    visibilityThreshold = IntOffset(1, 1),
)

/** Painel flutuante de volume no estilo Pixel / Android 16. */
@Composable
fun VolumePanelRoot(
    ui: StateFlow<PanelUi>,
    controller: VolumeController,
    side: PanelSide,
    onInteraction: () -> Unit,
    onExpand: () -> Unit,
    onDone: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by ui.collectAsState()
    val levels by controller.levels.collectAsState()
    val ringer by controller.ringerMode.collectAsState()
    val fromRight = side == PanelSide.RIGHT

    PixelTheme {
        AnimatedVisibility(
            visible = state.visible,
            enter = fadeIn(spatial) + scaleIn(spatial, initialScale = 0.85f) +
                slideInHorizontally(spatialOffset) { if (fromRight) it / 2 else -it / 2 },
            exit = fadeOut() + scaleOut(targetScale = 0.9f) +
                slideOutHorizontally { if (fromRight) it / 2 else -it / 2 },
        ) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 6.dp,
                shadowElevation = 12.dp,
                modifier = Modifier.animateContentSize(spring(dampingRatio = 0.8f, stiffness = 400f)),
            ) {
                AnimatedContent(
                    targetState = state.expanded,
                    transitionSpec = { (fadeIn(spatial) + scaleIn(spatial, initialScale = 0.92f)) togetherWith fadeOut() },
                    label = "panelMode",
                ) { expanded ->
                    if (expanded) {
                        ExpandedPanel(levels, ringer, controller, onInteraction, onDone, onOpenSettings)
                    } else {
                        CollapsedPill(state.active, levels, ringer, controller, onInteraction, onExpand)
                    }
                }
            }
        }
    }
}

@Composable
private fun CollapsedPill(
    active: VolumeStream,
    levels: Map<VolumeStream, Level>,
    ringer: Int,
    controller: VolumeController,
    onInteraction: () -> Unit,
    onExpand: () -> Unit,
) {
    val level = levels[active] ?: return
    Column(
        modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp).width(64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FilledIconButton(
            onClick = { controller.cycleRinger(); onInteraction() },
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
            modifier = Modifier.size(48.dp),
        ) {
            Icon(ringerIcon(ringer), contentDescription = "Modo do toque")
        }

        VolumeSlider(
            fraction = level.fraction,
            steps = level.steps,
            icon = streamIcon(active, level, ringer),
            vertical = true,
            onFractionChange = { controller.setFraction(active, it) },
            onInteraction = onInteraction,
            modifier = Modifier.width(56.dp).height(190.dp),
        )

        FilledIconButton(
            onClick = onExpand,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            modifier = Modifier.size(48.dp),
        ) {
            Icon(Icons.Rounded.MoreHoriz, contentDescription = "Mais controles de volume")
        }
    }
}

@Composable
private fun ExpandedPanel(
    levels: Map<VolumeStream, Level>,
    ringer: Int,
    controller: VolumeController,
    onInteraction: () -> Unit,
    onDone: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        modifier = Modifier.padding(20.dp).width(300.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Som e vibração", style = MaterialTheme.typography.titleMedium)

        VolumeStream.entries.forEach { stream ->
            val level = levels[stream] ?: return@forEach
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    stream.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                VolumeSlider(
                    fraction = level.fraction,
                    steps = level.steps,
                    icon = streamIcon(stream, level, ringer),
                    vertical = false,
                    onFractionChange = { controller.setFraction(stream, it) },
                    onInteraction = onInteraction,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            OutlinedButton(onClick = onOpenSettings) { Text("Configurações") }
            FilledTonalButton(onClick = onDone) { Text("Concluído") }
        }
    }
}

private fun ringerIcon(mode: Int): ImageVector = when (mode) {
    AudioManager.RINGER_MODE_VIBRATE -> Icons.Rounded.Vibration
    AudioManager.RINGER_MODE_SILENT -> Icons.Rounded.VolumeOff
    else -> Icons.Rounded.VolumeUp
}

private fun streamIcon(stream: VolumeStream, level: Level, ringer: Int): ImageVector = when (stream) {
    VolumeStream.MEDIA -> if (level.muted) Icons.Rounded.MusicOff else Icons.Rounded.MusicNote
    VolumeStream.CALL -> Icons.Rounded.Call
    VolumeStream.RING -> when {
        ringer == AudioManager.RINGER_MODE_VIBRATE -> Icons.Rounded.Vibration
        ringer == AudioManager.RINGER_MODE_SILENT || level.muted -> Icons.Rounded.NotificationsOff
        else -> Icons.Rounded.Notifications
    }
    VolumeStream.ALARM -> Icons.Rounded.Alarm
}
