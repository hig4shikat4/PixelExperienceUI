package com.pixelexperience.ui.volume

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.math.roundToInt

/**
 * Slider "gordo" do Material 3 Expressive: trilho arredondado, preenchimento animado com spring,
 * ícone dentro do preenchimento e feedback tátil a cada passo.
 *
 * @param fraction valor atual 0..1 (vindo do AudioManager)
 * @param steps número de passos discretos (max - min do stream)
 */
@Composable
fun VolumeSlider(
    fraction: Float,
    steps: Int,
    icon: ImageVector,
    vertical: Boolean,
    onFractionChange: (Float) -> Unit,
    onInteraction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(fraction) }
    var lastStep by remember { mutableFloatStateOf(-1f) }

    val target = if (dragging) dragFraction else fraction
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "volumeFill",
    )

    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(if (vertical) 32.dp else 26.dp)
    val iconOnFill = animated > 0.14f

    Box(
        modifier = modifier
            .clip(shape)
            .background(colors.surfaceContainerHighest)
            .pointerInput(vertical, steps) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    dragging = true
                    onInteraction()

                    fun update(position: Offset) {
                        val raw = if (vertical) 1f - position.y / size.height else position.x / size.width
                        val quantized = (raw.coerceIn(0f, 1f) * steps).roundToInt() / steps.toFloat()
                        dragFraction = quantized
                        if (quantized != lastStep) {
                            lastStep = quantized
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                            onFractionChange(quantized)
                        }
                    }

                    update(down.position)
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull() ?: break
                        if (change.pressed) {
                            update(change.position)
                            change.consume()
                            onInteraction()
                        }
                    } while (event.changes.any { it.pressed })

                    dragging = false
                    lastStep = -1f
                }
            },
    ) {
        // Preenchimento
        if (vertical) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(animated.coerceIn(0f, 1f))
                    .background(colors.primary)
            )
        } else {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .fillMaxWidth(animated.coerceIn(0f, 1f))
                    .background(colors.primary)
            )
        }

        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (iconOnFill) colors.onPrimary else colors.onSurfaceVariant,
            modifier = Modifier
                .align(if (vertical) Alignment.BottomCenter else Alignment.CenterStart)
                .padding(if (vertical) 14.dp else 16.dp)
                .size(24.dp),
        )
    }
}
