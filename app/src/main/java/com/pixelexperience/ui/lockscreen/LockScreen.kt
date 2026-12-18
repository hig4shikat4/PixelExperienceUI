package com.pixelexperience.ui.lockscreen

import android.app.WallpaperManager
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.pixelexperience.ui.common.rememberNow
import com.pixelexperience.ui.data.BarStyle
import com.pixelexperience.ui.data.ClockStyle
import com.pixelexperience.ui.data.LockTheme
import com.pixelexperience.ui.data.TempUnit
import com.pixelexperience.ui.statusbar.DeviceStatus
import com.pixelexperience.ui.statusbar.NotificationHub
import com.pixelexperience.ui.statusbar.PixelStatusBar
import com.pixelexperience.ui.ui.theme.GoogleSansFamily
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/**
 * Lock screen inspirada no Pixel: relógio e At a Glance responsivos,
 * player de mídia contextual, notificações e atalhos Material You.
 */
@Composable
fun LockScreen(
    status: DeviceStatus,
    notifications: List<NotificationHub.Item>,
    weather: Weather?,
    unit: TempUnit,
    clockStyle: ClockStyle,
    lockTheme: LockTheme,
    showDate: Boolean,
    showWeather: Boolean,
    startShortcut: ShortcutApp?,
    endShortcut: ShortcutApp?,
    onUnlock: () -> Unit,
    onShortcut: (ShortcutApp) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val media by NotificationHub.media.collectAsState()
    val wallpaperBitmap = remember(context) {
        runCatching {
            WallpaperManager.getInstance(context).drawable?.toBitmap()?.asImageBitmap()
        }.getOrNull()
    }
    val offsetY = remember { Animatable(0f) }
    val hasNotifications = notifications.isNotEmpty()

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val heightPx = constraints.maxHeight.toFloat()
        val progress = (abs(offsetY.value) / (heightPx * 0.5f)).coerceIn(0f, 1f)

        WallpaperBackground(wallpaperBitmap, Modifier.fillMaxSize(), lockTheme)

        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = offsetY.value * 0.55f
                    alpha = 1f - progress * 0.9f
                    val scale = 1f - progress * 0.04f
                    scaleX = scale
                    scaleY = scale
                }
                .pointerInput(heightPx) {
                    detectVerticalDragGestures(
                        onVerticalDrag = { change, dy ->
                            change.consume()
                            scope.launch {
                                offsetY.snapTo((offsetY.value + dy).coerceAtMost(0f))
                            }
                        },
                        onDragEnd = {
                            scope.launch {
                                if (offsetY.value < -heightPx * 0.22f) {
                                    offsetY.animateTo(
                                        -heightPx * 0.5f,
                                        spring(stiffness = Spring.StiffnessMedium),
                                    )
                                    onUnlock()
                                    offsetY.snapTo(0f)
                                } else {
                                    offsetY.animateTo(
                                        0f,
                                        spring(
                                            dampingRatio = 0.6f,
                                            stiffness = Spring.StiffnessMediumLow,
                                        ),
                                    )
                                }
                            }
                        },
                        onDragCancel = {
                            scope.launch { offsetY.animateTo(0f) }
                        },
                    )
                }
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Box(Modifier.fillMaxWidth().height(28.dp)) {
                    PixelStatusBar(
                        status = status,
                        notifications = emptyList(),
                        style = BarStyle.AUTO,
                        opaque = false,
                        is24h = DateFormat.is24HourFormat(context),
                    )
                }

                if (hasNotifications || media != null) {
                    // Com notificações: relógio compacto no alto e alinhado à esquerda.
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 28.dp, end = 28.dp, top = 26.dp),
                        horizontalAlignment = Alignment.Start,
                    ) {
                        PixelClock(clockStyle, large = false)
                        if (showDate || showWeather) {
                            Spacer(Modifier.height(5.dp))
                            AtAGlance(weather, unit, showDate, showWeather)
                        }

                        // O player só existe enquanto há uma sessão de mídia ativa.
                        if (media != null) {
                            Spacer(Modifier.height(18.dp))
                            MediaPlayerCard(media!!)
                        }

                        if (notifications.isNotEmpty()) {
                            Spacer(Modifier.height(18.dp))
                            NotificationIcons(
                                notifications,
                                Modifier.fillMaxWidth(),
                                Alignment.Start,
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                } else {
                    // Sem notificações: relógio grande no centro vertical da tela.
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            Modifier.wrapContentWidth(Alignment.Start),
                            horizontalAlignment = Alignment.Start,
                        ) {
                            PixelClock(clockStyle, large = true)
                            if (showDate || showWeather) {
                                Spacer(Modifier.height(8.dp))
                                AtAGlance(weather, unit, showDate, showWeather)
                            }
                        }
                    }
                }

                // Dois atalhos circulares e dica de deslizar, no padrão visual Pixel.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 30.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    ShortcutButton(startShortcut, onShortcut)
                    SwipeHint(onUnlock)
                    ShortcutButton(endShortcut, onShortcut)
                }
                Spacer(Modifier.height(18.dp))
            }
        }
    }
}

@Composable
private fun WallpaperBackground(
    wallpaper: androidx.compose.ui.graphics.ImageBitmap?,
    modifier: Modifier = Modifier,
    theme: LockTheme,
) {
    val colors = MaterialTheme.colorScheme
    val fallback = when (theme) {
        LockTheme.LIGHT -> colors.surface
        LockTheme.DYNAMIC -> colors.surface
        LockTheme.DARK -> colors.surface
        LockTheme.AMOLED -> Color.Black
    }
    Box(modifier.background(fallback)) {
        if (wallpaper != null) {
            Image(
                bitmap = wallpaper,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.16f),
                        0.52f to Color.Black.copy(alpha = 0.08f),
                        1f to Color.Black.copy(alpha = 0.34f),
                    )
                )
        )
    }
}

@Composable
private fun PixelClock(style: ClockStyle, large: Boolean) {
    val now by rememberNow()
    val is24 = DateFormat.is24HourFormat(LocalContext.current)
    val hours = now.format(
        DateTimeFormatter.ofPattern(if (is24) "HH" else "hh", Locale.getDefault())
    )
    val minutes = now.format(DateTimeFormatter.ofPattern("mm", Locale.getDefault()))
    val color = Color.White

    when (style) {
        ClockStyle.STACKED -> Column(horizontalAlignment = Alignment.Start) {
            ClockDigits(hours, if (large) 132.sp else 100.sp, if (large) 120.sp else 94.sp, FontWeight.Normal, color)
            ClockDigits(minutes, if (large) 132.sp else 100.sp, if (large) 120.sp else 94.sp, FontWeight.Normal, color)
        }
        ClockStyle.DIGITAL -> Text(
            "$hours:$minutes",
            color = color,
            fontSize = if (large) 82.sp else 66.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = (-3).sp,
            fontFamily = GoogleSansFamily,
        )
        ClockStyle.BOLD -> Column(horizontalAlignment = Alignment.Start) {
            ClockDigits(hours, if (large) 124.sp else 94.sp, if (large) 112.sp else 88.sp, FontWeight.Bold, color)
            ClockDigits(minutes, if (large) 124.sp else 94.sp, if (large) 112.sp else 88.sp, FontWeight.Bold, color)
        }
        ClockStyle.ANALOG -> AnalogClock(color, large)
    }
}

@Composable
private fun ClockDigits(
    value: String,
    size: TextUnit,
    lineHeight: TextUnit,
    weight: FontWeight,
    color: Color,
) {
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            (slideInVertically(spring(dampingRatio = 0.7f, stiffness = 300f)) { it / 2 } + fadeIn()) togetherWith
                (slideOutVertically { -it / 2 } + fadeOut())
        },
        label = "pixelLockClock",
    ) { digits ->
        Text(
            text = digits,
            color = color,
            fontSize = size,
            lineHeight = lineHeight,
            fontWeight = weight,
            fontFamily = GoogleSansFamily,
            letterSpacing = (-5).sp,
            textAlign = TextAlign.Start,
        )
    }
}

@Composable
private fun AnalogClock(color: Color, large: Boolean) {
    val now by rememberNow()
    val hour = now.hour % 12
    val minute = now.minute
    val diameter = if (large) 220.dp else 168.dp
    androidx.compose.foundation.Canvas(Modifier.size(diameter)) {
        val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.46f
        drawCircle(color.copy(alpha = 0.10f), radius, center)
        drawCircle(
            color.copy(alpha = 0.78f),
            radius,
            center,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()),
        )
        for (i in 0 until 12) {
            val angle = Math.toRadians(i * 30.0 - 90.0)
            val inner = radius * 0.84f
            val outer = radius * 0.94f
            drawLine(
                color.copy(alpha = 0.78f),
                androidx.compose.ui.geometry.Offset(
                    center.x + kotlin.math.cos(angle).toFloat() * inner,
                    center.y + kotlin.math.sin(angle).toFloat() * inner,
                ),
                androidx.compose.ui.geometry.Offset(
                    center.x + kotlin.math.cos(angle).toFloat() * outer,
                    center.y + kotlin.math.sin(angle).toFloat() * outer,
                ),
                strokeWidth = if (i % 3 == 0) 3.dp.toPx() else 1.5.dp.toPx(),
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
            )
        }
        val hourAngle = Math.toRadians((hour * 30.0 + minute * 0.5) - 90.0)
        val minuteAngle = Math.toRadians(minute * 6.0 - 90.0)
        drawLine(
            color, center,
            androidx.compose.ui.geometry.Offset(
                center.x + kotlin.math.cos(hourAngle).toFloat() * radius * 0.48f,
                center.y + kotlin.math.sin(hourAngle).toFloat() * radius * 0.48f,
            ),
            strokeWidth = 7.dp.toPx(),
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
        drawLine(
            color, center,
            androidx.compose.ui.geometry.Offset(
                center.x + kotlin.math.cos(minuteAngle).toFloat() * radius * 0.72f,
                center.y + kotlin.math.sin(minuteAngle).toFloat() * radius * 0.72f,
            ),
            strokeWidth = 4.dp.toPx(),
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
        drawCircle(color, 5.dp.toPx(), center)
    }
}

@Composable
private fun AtAGlance(
    weather: Weather?,
    unit: TempUnit,
    showDate: Boolean,
    showWeather: Boolean,
) {
    val now by rememberNow()
    val colors = MaterialTheme.colorScheme
    val date = now.format(
        DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", Locale("pt", "BR"))
    ).replaceFirstChar { it.titlecase(Locale("pt", "BR")) }
    val suffix = if (unit == TempUnit.CELSIUS) "°C" else "°F"

    Row(verticalAlignment = Alignment.CenterVertically) {
        if (showDate) {
            Text(
                date,
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                fontFamily = GoogleSansFamily,
            )
        }
        if (showDate && showWeather && weather != null) {
            Text("  ·  ", color = Color.White.copy(alpha = 0.8f))
        }
        if (showWeather && weather != null) {
            Text(weather.glyph, fontSize = 17.sp)
            Text(
                " ${weather.temperature(unit)}$suffix",
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                fontFamily = GoogleSansFamily,
            )
        }
    }
}

@Composable
private fun MediaPlayerCard(media: NotificationHub.MediaInfo) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
        color = colors.primaryContainer.copy(alpha = 0.82f),
        contentColor = colors.onPrimaryContainer,
        shadowElevation = 2.dp,
    ) {
        Box(Modifier.fillMaxWidth().height(158.dp)) {
            media.artwork?.let { artwork ->
                Image(
                    bitmap = artwork.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize().blur(26.dp),
                )
            }
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                colors.primaryContainer.copy(alpha = 0.54f),
                                colors.primaryContainer.copy(alpha = 0.88f),
                            )
                        )
                    )
            )
            Column(
                Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (media.artwork != null) {
                        Image(
                            bitmap = media.artwork.asImageBitmap(),
                            contentDescription = "Capa do álbum",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(54.dp).clip(RoundedCornerShape(13.dp)),
                        )
                    } else {
                        Surface(
                            modifier = Modifier.size(54.dp),
                            shape = RoundedCornerShape(13.dp),
                            color = colors.secondaryContainer,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = colors.onSecondaryContainer,
                                )
                            }
                        }
                    }
                    Column(
                        Modifier.weight(1f).padding(start = 13.dp),
                    ) {
                        Text(
                            media.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = GoogleSansFamily,
                            maxLines = 1,
                        )
                        if (media.artist.isNotBlank()) {
                            Text(
                                media.artist,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onPrimaryContainer.copy(alpha = 0.78f),
                                fontFamily = GoogleSansFamily,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = NotificationHub::skipPrevious) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Faixa anterior")
                    }
                    FilledIconButton(
                        onClick = NotificationHub::playPause,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (media.isPlaying) "Pausar" else "Reproduzir",
                        )
                    }
                    IconButton(onClick = NotificationHub::skipNext) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Próxima faixa")
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationIcons(
    items: List<NotificationHub.Item>,
    modifier: Modifier = Modifier,
    alignment: Alignment.Horizontal = Alignment.CenterHorizontally,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp, alignment),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { item ->
            Surface(
                shape = CircleShape,
                color = colors.primaryContainer.copy(alpha = 0.78f),
            ) {
                val bitmap = item.icon
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(colors.onPrimaryContainer),
                        modifier = Modifier.padding(7.dp).size(18.dp),
                    )
                } else {
                    Spacer(Modifier.size(32.dp))
                }
            }
        }
    }
}

@Composable
private fun ShortcutButton(app: ShortcutApp?, onClick: (ShortcutApp) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = colors.surfaceContainerHigh.copy(alpha = 0.78f),
        modifier = Modifier
            .size(58.dp)
            .clip(CircleShape)
            .clickable(
                enabled = app != null,
                role = Role.Button,
                onClickLabel = app?.label,
            ) { app?.let(onClick) },
    ) {
        Box(contentAlignment = Alignment.Center) {
            app?.icon?.let {
                Image(it, contentDescription = app.label, modifier = Modifier.size(32.dp))
            }
        }
    }
}

@Composable
private fun SwipeHint(onUnlock: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(MaterialTheme.shapes.large)
            .clickable(onClickLabel = "Desbloquear", onClick = onUnlock)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Icon(
            Icons.Rounded.KeyboardArrowUp,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.92f),
        )
        Text(
            "Deslize para cima",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.92f),
            fontFamily = GoogleSansFamily,
        )
    }
}
