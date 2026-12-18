package com.pixelexperience.ui.statusbar

import android.media.AudioManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Wifi1Bar
import androidx.compose.material.icons.rounded.Wifi2Bar
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixelexperience.ui.common.rememberNow
import com.pixelexperience.ui.data.BarStyle
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ChargingGreen = Color(0xFF34A853)
private val SaverYellow = Color(0xFFFBBC04)
private val LowRed = Color(0xFFEA4335)

/**
 * Barra de status no estilo Pixel (Android 16): relógio e ícones de notificação à esquerda;
 * rede, sinal, Wi-Fi, modos e bateria "em pílula" à direita.
 */
@Composable
fun PixelStatusBar(
    status: DeviceStatus,
    notifications: List<NotificationHub.Item>,
    style: BarStyle,
    opaque: Boolean,
    is24h: Boolean,
    modifier: Modifier = Modifier,
) {
    val dark = when (style) {
        BarStyle.AUTO -> isSystemInDarkTheme()
        BarStyle.DARK -> true
        BarStyle.LIGHT -> false
    }
    val fg = if (dark) Color.White else Color(0xFF1B1B1F)
    val bg = if (!opaque) Color.Transparent else if (dark) Color.Black else Color(0xFFFDFBFF)

    Row(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // ----- Esquerda: relógio + ícones de notificação -----
        val now by rememberNow()
        val pattern = if (is24h) "HH:mm" else "h:mm"
        Text(
            text = now.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault())),
            color = fg,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.width(8.dp))
        notifications.take(4).forEach { item ->
            val bmp = item.icon
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(fg),
                    modifier = Modifier.size(15.dp),
                )
            } else {
                Box(Modifier.size(6.dp).clip(RoundedCornerShape(50)).background(fg))
            }
            Spacer(Modifier.width(5.dp))
        }
        if (notifications.size > 4) {
            Text("+", color = fg, fontSize = 12.sp)
        }

        Spacer(Modifier.weight(1f))

        // ----- Direita: ícones de estado -----
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (status.vpn) StatusIcon(Icons.Rounded.VpnKey, fg)
            if (status.hasAlarm) StatusIcon(Icons.Rounded.Alarm, fg)
            if (status.dnd) StatusIcon(Icons.Rounded.DoNotDisturbOn, fg)
            when (status.ringerMode) {
                AudioManager.RINGER_MODE_VIBRATE -> StatusIcon(Icons.Rounded.Vibration, fg)
                AudioManager.RINGER_MODE_SILENT -> StatusIcon(Icons.Rounded.VolumeOff, fg)
            }
            if (status.bluetoothOn && status.bluetoothConnected) {
                StatusIcon(Icons.Rounded.BluetoothConnected, fg)
            } else if (status.bluetoothOn) {
                StatusIcon(Icons.Rounded.Bluetooth, fg)
            }

            if (status.airplane) {
                StatusIcon(Icons.Rounded.AirplanemodeActive, fg)
            } else if (status.hasSim) {
                if (status.networkType.isNotEmpty()) {
                    Text(status.networkType, color = fg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                SignalBars(level = status.cellLevel, color = fg)
            }

            if (status.wifiConnected) {
                val icon = when {
                    status.wifiLevel >= 3 -> Icons.Rounded.Wifi
                    status.wifiLevel == 2 -> Icons.Rounded.Wifi2Bar
                    else -> Icons.Rounded.Wifi1Bar
                }
                StatusIcon(icon, fg)
            }

            if (status.charging) StatusIcon(Icons.Rounded.Bolt, ChargingGreen, size = 14)
            BatteryPill(status, fg)
        }
    }
}

@Composable
private fun StatusIcon(icon: ImageVector, tint: Color, size: Int = 16) {
    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size.dp))
}

@Composable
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

/** Bateria do Android 16: pílula preenchida com o percentual dentro. */
@Composable
fun BatteryPill(status: DeviceStatus, fg: Color, modifier: Modifier = Modifier) {
    val pct = status.batteryPercent.coerceIn(0, 100)
    val fill = when {
        status.charging -> ChargingGreen
        status.batterySaver -> SaverYellow
        pct <= 15 -> LowRed
        else -> fg
    }
    val textColor = if (fill.luminance() > 0.45f) Color.Black else Color.White

    Box(
        modifier = modifier
            .width(26.dp)
            .height(14.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(fg.copy(alpha = 0.28f)),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(pct / 100f)
                .background(fill)
                .align(Alignment.CenterStart)
        )
        Text(
            text = "$pct",
            color = textColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}
