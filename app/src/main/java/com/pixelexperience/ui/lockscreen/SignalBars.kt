package com.pixelexperience.ui.lockscreen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Pequeno indicador de sinal usado exclusivamente na linha de status da tela de bloqueio. */
@androidx.compose.runtime.Composable
fun SignalBars(level: Int, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(width = 15.dp, height = 12.dp)) {
        val barWidth = size.width / 7f
        val gap = barWidth * 0.75f
        for (i in 0 until 4) {
            val barHeight = size.height * (i + 1) / 4f
            drawRoundRect(
                color = color.copy(alpha = if (i < level) 1f else 0.28f),
                topLeft = Offset(i * (barWidth + gap), size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
    }
}