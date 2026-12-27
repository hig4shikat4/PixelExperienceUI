package com.pixelexperience.ui.volume

import android.media.AudioManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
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

private val spatial = spring<Float>(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
private val spatialOffset = spring<IntOffset>(
    dampingRatio = 0.82f,
    stiffness = Spring.StiffnessMediumLow,
    visibilityThreshold = IntOffset(1, 1),
)

/** Volume flutuante com pílula lateral e gaveta inferior estilo Pixel. */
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

    PixelTheme {
        AnimatedVisibility(
            visible = state.visible,
            enter = fadeIn(spatial),
            exit = fadeOut(),
        ) {
            AnimatedContent(
                targetState = state.expanded,
                transitionSpec = {
                    if (targetState) {
                        (fadeIn(spatial) + slideInVertically(spatialOffset) { it / 2 }) togetherWith
                            (fadeOut() + slideOutVertically { it / 3 })
                    } else {
                        (fadeIn(spatial) + slideInVertically { it / 3 }) togetherWith
                            (fadeOut() + slideOutVertically(spatialOffset) { it / 2 })
                    }
                },
                label = "volumePanelMode",
            ) { expanded ->
                if (expanded) {
                    ExpandedPanel(
                        levels, ringer, controller, onInteraction, onDone, onOpenSettings,
                    )
                } else {
                    CollapsedPill(
                        state.active, levels, ringer, controller, onInteraction, onExpand,
                    )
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
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.82f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 3.dp,
        shadowElevation = 8.dp,
    ) {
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
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val panelHeight = maxHeight * 0.68f
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(max = panelHeight)
                .animateContentSize(spring(dampingRatio = 0.82f, stiffness = 420f)),
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.84f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 4.dp,
            shadowElevation = 16.dp,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    modifier = Modifier.align(Alignment.CenterHorizontally).width(36.dp).height(4.dp),
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f),
                ) {}

                Text("Som e vibração", style = MaterialTheme.typography.headlineSmall)

                VolumeStream.entries.forEach { stream ->
                    val level = levels[stream] ?: return@forEach
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(
                            stream.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        VolumeSlider(
                            fraction = level.fraction,
                            steps = level.steps,
                            icon = streamIcon(stream, level, ringer),
                            vertical = false,
                            onFractionChange = { controller.setFraction(stream, it) },
                            onInteraction = onInteraction,
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    OutlinedButton(onClick = onOpenSettings) { Text("Configurações") }
                    FilledTonalButton(onClick = onDone) { Text("Concluído") }
                }
            }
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
