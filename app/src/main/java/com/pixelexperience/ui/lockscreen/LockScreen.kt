package com.pixelexperience.ui.lockscreen

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixelexperience.ui.R
import com.pixelexperience.ui.common.rememberNow
import com.pixelexperience.ui.data.TempUnit
import com.pixelexperience.ui.statusbar.DeviceStatus
import com.pixelexperience.ui.statusbar.NotificationHub
import com.pixelexperience.ui.statusbar.SignalBars
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

@Composable
fun LockScreen(
    status: DeviceStatus,
    notifications: List<NotificationHub.Item>,
    weather: Weather?,
    unit: TempUnit,
    startShortcut: ShortcutApp?,
    endShortcut: ShortcutApp?,
    onUnlock: () -> Unit,
    onShortcut: (ShortcutApp) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val offsetY = remember { Animatable(0f) }
    Box(Modifier.fillMaxSize()) {
        // Fundo transparente: o FLAG_SHOW_WALLPAPER da Activity deixa o wallpaper real visível.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.22f),
                    0.48f to Color.Black.copy(alpha = 0.04f),
                    1f to Color.Black.copy(alpha = 0.20f),
                )
            )
        )

        Box(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    translationY = offsetY.value * 0.55f
                    alpha = 1f - (abs(offsetY.value) / (size.height * 0.5f)).coerceIn(0f, 1f) * 0.88f
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onVerticalDrag = { change, dy ->
                            change.consume()
                            scope.launch { offsetY.snapTo((offsetY.value + dy).coerceAtMost(0f)) }
                        },
                        onDragEnd = {
                            scope.launch {
                                if (offsetY.value < -size.height * 0.18f) {
                                    offsetY.animateTo(-size.height * 0.45f, spring(stiffness = Spring.StiffnessMedium))
                                    onUnlock()
                                    offsetY.snapTo(0f)
                                } else {
                                    offsetY.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow))
                                }
                            }
                        },
                        onDragCancel = { scope.launch { offsetY.animateTo(0f) } },
                    )
                }
        ) {
            Column(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                    .padding(horizontal = 22.dp),
            ) {
                LockStatusRow(status)
                Spacer(Modifier.height(42.dp))
                ClockAndWeather(weather, unit)
                Spacer(Modifier.height(22.dp))
                WeatherForecast(weather, unit)
                Spacer(Modifier.height(30.dp))
                LockNotifications(notifications)

                Spacer(Modifier.weight(1f))

                Surface(
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                        .size(76.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onUnlock),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.90f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 2.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Lock, contentDescription = "Desbloquear", modifier = Modifier.size(27.dp))
                    }
                }

                Spacer(Modifier.height(74.dp))
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ShortcutButton(startShortcut, false, onShortcut)
                    ShortcutButton(endShortcut, true, onShortcut)
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun LockStatusRow(status: DeviceStatus) {
    val fg = Color.White
    Row(Modifier.fillMaxWidth().height(28.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = status.carrier.ifBlank { " " },
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.weight(1f))
        if (status.wifiConnected) {
            Icon(Icons.Rounded.Wifi, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
            Spacer(Modifier.size(4.dp))
        }
        if (status.networkType.isNotBlank()) {
            Text(status.networkType, color = fg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        if (status.hasSim) {
            Spacer(Modifier.size(4.dp))
            SignalBars(status.cellLevel, fg, Modifier.size(width = 14.dp, height = 12.dp))
        }
        Spacer(Modifier.size(7.dp))
        Icon(Icons.Rounded.BatteryFull, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
        Text(" ${status.batteryPercent}%", color = fg, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ClockAndWeather(weather: Weather?, unit: TempUnit) {
    val now by rememberNow()
    val is24 = DateFormat.is24HourFormat(LocalContext.current)
    val time = now.format(DateTimeFormatter.ofPattern(if (is24) "H:mm" else "h:mm", Locale.getDefault()))
    val date = now.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH))
    val suffix = if (unit == TempUnit.CELSIUS) "°C" else "°F"

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        AnimatedContent(
            targetState = time,
            transitionSpec = {
                (slideInVertically(spring(dampingRatio = 0.72f)) { it / 3 } + fadeIn()) togetherWith
                    (slideOutVertically { -it / 3 } + fadeOut(tween(120)))
            },
            label = "lockClock",
        ) { value ->
            Text(
                value,
                color = Color.White,
                fontSize = 66.sp,
                lineHeight = 72.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = (-2).sp,
            )
        }
        Spacer(Modifier.size(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(date, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (weather != null) {
                    Image(
                        painter = painterResource(weatherIconResource(weather)),
                        contentDescription = weather.label,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Text(
                    weather?.let { " ${it.temperature(unit)}$suffix" } ?: " --",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun weatherIconResource(weather: Weather): Int {
    val dark = isSystemInDarkTheme()
    return when (weather.code) {
        0 -> if (!weather.isDay) {
            if (dark) R.drawable.ic_weather_clear_night_dark else R.drawable.ic_weather_clear_night_light
        } else {
            if (dark) R.drawable.ic_weather_sunny_dark else R.drawable.ic_weather_sunny_light
        }
        1, 2 -> if (dark) R.drawable.ic_weather_partly_cloudy_dark else R.drawable.ic_weather_partly_cloudy_light
        3, 45, 48 -> if (dark) R.drawable.ic_weather_cloudy_dark else R.drawable.ic_weather_cloudy_light
        in 51..67, in 80..82 -> if (dark) R.drawable.ic_weather_heavy_rain_dark else R.drawable.ic_weather_heavy_rain_light
        in 71..77, 85, 86 -> if (dark) R.drawable.ic_weather_heavy_snow_dark else R.drawable.ic_weather_heavy_snow_light
        else -> if (dark) R.drawable.ic_weather_strong_thunderstorms_dark else R.drawable.ic_weather_strong_thunderstorms_light
    }
}
@Composable
private fun WeatherForecast(weather: Weather?, unit: TempUnit) {
    val suffix = if (unit == TempUnit.CELSIUS) "°C" else "°F"
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            weather?.let { "Hoje ${it.high(unit)}$suffix / ${it.low(unit)}$suffix · ${it.label}" }
                ?: "Clima indisponível",
            color = Color.White.copy(alpha = 0.94f),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
        Text("Previsão diária", color = Color.White.copy(alpha = 0.82f), fontSize = 11.sp)
    }
}

@Composable
private fun LockNotifications(items: List<NotificationHub.Item>) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        items.take(3).forEach { item ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(25.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.91f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 1.dp,
            ) {
                Row(
                    Modifier.padding(horizontal = 15.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val icon = item.icon
                    if (icon != null) {
                        Image(
                            bitmap = icon.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                            contentScale = ContentScale.Fit,
                        )
                    } else {
                        Surface(Modifier.size(28.dp), shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {}
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            item.appName,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            item.title.ifBlank { "Notificação" },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (item.text.isNotBlank()) {
                            Text(
                                item.text,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        item.progress?.let { progress ->
                            LinearProgressIndicator(
                                progress = { progress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            )
                        }
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (items.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.82f),
                modifier = Modifier.align(Alignment.Start),
            ) {
                Row(
                    Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items.take(4).forEach { item ->
                        item.icon?.let {
                            Image(it.asImageBitmap(), contentDescription = null, modifier = Modifier.size(15.dp))
                        }
                    }
                    Text("•", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun ShortcutButton(app: ShortcutApp?, wallet: Boolean, onClick: (ShortcutApp) -> Unit) {
    Surface(
        modifier = Modifier.size(52.dp).clip(CircleShape)
            .clickable(enabled = app != null) { app?.let(onClick) },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.90f),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (app?.icon != null) {
                Image(app.icon, contentDescription = app.label, modifier = Modifier.size(25.dp))
            } else {
                Icon(
                    if (wallet) Icons.Rounded.Wallet else Icons.Rounded.ArrowUpward,
                    contentDescription = if (wallet) "Carteira" else "Atalho",
                    modifier = Modifier.size(23.dp),
                )
            }
        }
    }
}
