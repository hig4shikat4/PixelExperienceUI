package com.pixelexperience.ui.lockscreen

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixelexperience.ui.common.rememberNow
import com.pixelexperience.ui.data.BarStyle
import com.pixelexperience.ui.data.ClockStyle
import com.pixelexperience.ui.data.LockTheme
import com.pixelexperience.ui.data.TempUnit
import com.pixelexperience.ui.statusbar.DeviceStatus
import com.pixelexperience.ui.statusbar.NotificationHub
import com.pixelexperience.ui.statusbar.PixelStatusBar
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/**
 * Tela de bloqueio no estilo Android 16 / Pixel:
 *  - relógio empilhado grande com troca animada de dígitos;
 *  - data + clima;
 *  - ícones das notificações (sem conteúdo);
 *  - atalhos inferiores personalizáveis;
 *  - arrastar para cima desbloqueia (o sistema pede PIN/biometria de verdade).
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
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val offsetY = remember { Animatable(0f) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val heightPx = constraints.maxHeight.toFloat()
        val progress = (abs(offsetY.value) / (heightPx * 0.5f)).coerceIn(0f, 1f)

        AuroraBackground(Modifier.fillMaxSize(), lockTheme)

        // Conteúdo acompanha o dedo e desaparece suavemente.
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = offsetY.value * 0.55f
                    alpha = 1f - progress * 0.9f
                    val s = 1f - progress * 0.04f
                    scaleX = s; scaleY = s
                }
                .pointerInput(heightPx) {
                    detectVerticalDragGestures(
                        onVerticalDrag = { change, dy ->
                            change.consume()
                            scope.launch { offsetY.snapTo((offsetY.value + dy).coerceAtMost(0f)) }
                        },
                        onDragEnd = {
                            scope.launch {
                                if (offsetY.value < -heightPx * 0.22f) {
                                    offsetY.animateTo(-heightPx * 0.5f, spring(stiffness = Spring.StiffnessMedium))
                                    onUnlock()
                                    offsetY.snapTo(0f)
                                } else {
                                    offsetY.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow))
                                }
                            }
                        },
                        onDragCancel = { scope.launch { offsetY.animateTo(0f) } },
                    )
                }
        ) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                // Barra de status transparente (a mesma da Pixel Status Bar)
                Box(Modifier.fillMaxWidth().height(28.dp)) {
                    PixelStatusBar(
                        status = status,
                        notifications = emptyList(),
                        style = BarStyle.AUTO,
                        opaque = false,
                        is24h = DateFormat.is24HourFormat(context),
                    )
                }

                Spacer(Modifier.height(36.dp))
                PixelClock(clockStyle, Modifier.fillMaxWidth())
                if (showDate || showWeather) {
                    Spacer(Modifier.height(8.dp))
                    DateAndWeather(weather, unit, showDate, showWeather, Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(20.dp))
                NotificationIcons(notifications, Modifier.fillMaxWidth())

                Spacer(Modifier.weight(1f))

                // Atalhos + dica de deslizar
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    ShortcutButton(startShortcut, onShortcut)
                    SwipeHint(onUnlock)
                    ShortcutButton(endShortcut, onShortcut)
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

/** Fundo com "blobs" de cor dinâmica (Material You) que derivam lentamente. */
@Composable
private fun AuroraBackground(modifier: Modifier = Modifier, theme: LockTheme) {
    val base = MaterialTheme.colorScheme
    val c = when (theme) {
        LockTheme.DYNAMIC -> base
        LockTheme.LIGHT -> base.copy(surface = Color(0xFFF4F0F8), surfaceContainerLow = Color(0xFFF4F0F8),
            primaryContainer = Color(0xFFD8E4FF), tertiaryContainer = Color(0xFFEADCF8))
        LockTheme.DARK -> base.copy(surface = Color(0xFF171923), surfaceContainerLow = Color(0xFF171923),
            primaryContainer = Color(0xFF34445F), tertiaryContainer = Color(0xFF493B58))
        LockTheme.AMOLED -> base.copy(surface = Color.Black, surfaceContainerLow = Color.Black,
            primaryContainer = Color(0xFF15233A), tertiaryContainer = Color(0xFF30213B))
    }
    val t = rememberInfiniteTransition(label = "aurora")
    val a by t.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(14_000, easing = LinearEasing), RepeatMode.Reverse), label = "a",
    )
    val b by t.animateFloat(
        1f, 0f,
        infiniteRepeatable(tween(19_000, easing = LinearEasing), RepeatMode.Reverse), label = "b",
    )
    Box(
        modifier
            .background(Brush.verticalGradient(listOf(c.surfaceContainerLow, c.surface)))
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        listOf(c.primaryContainer.copy(alpha = 0.85f), Color.Transparent),
                        center = Offset(size.width * (0.2f + 0.5f * a), size.height * (0.15f + 0.2f * b)),
                        radius = size.width * 0.95f,
                    )
                )
                drawRect(
                    Brush.radialGradient(
                        listOf(c.tertiaryContainer.copy(alpha = 0.75f), Color.Transparent),
                        center = Offset(size.width * (0.9f - 0.5f * b), size.height * (0.75f - 0.2f * a)),
                        radius = size.width * 1.05f,
                    )
                )
            }
    )
}

@Composable
private fun PixelClock(style: ClockStyle, modifier: Modifier = Modifier) {
    val now by rememberNow()
    val is24 = DateFormat.is24HourFormat(LocalContext.current)
    val hours = now.format(DateTimeFormatter.ofPattern(if (is24) "HH" else "hh", Locale.getDefault()))
    val minutes = now.format(DateTimeFormatter.ofPattern("mm", Locale.getDefault()))
    val textColor = when (style) {
        ClockStyle.BOLD -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.primary
    }

    when (style) {
        ClockStyle.STACKED -> Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            ClockDigits(hours, 116.sp, 104.sp, FontWeight.Medium, textColor)
            ClockDigits(minutes, 116.sp, 104.sp, FontWeight.Medium, textColor)
        }
        ClockStyle.DIGITAL -> Box(modifier, contentAlignment = Alignment.Center) {
            Text("$hours:$minutes", color = textColor, fontSize = 76.sp,
                fontWeight = FontWeight.Light, letterSpacing = (-3).sp, textAlign = TextAlign.Center)
        }
        ClockStyle.BOLD -> Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            ClockDigits(hours, 108.sp, 94.sp, FontWeight.ExtraBold, textColor)
            ClockDigits(minutes, 108.sp, 94.sp, FontWeight.ExtraBold, textColor)
        }
        ClockStyle.ANALOG -> Box(modifier, contentAlignment = Alignment.Center) {
            AnalogClock(textColor)
        }
    }
}

@Composable
private fun ClockDigits(value: String, size: androidx.compose.ui.unit.TextUnit,
                        lineHeight: androidx.compose.ui.unit.TextUnit, weight: FontWeight, color: Color) {
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            (slideInVertically(spring(dampingRatio = 0.7f, stiffness = 300f)) { it / 2 } + fadeIn()) togetherWith
                (slideOutVertically { -it / 2 } + fadeOut(tween(150)))
        },
        label = "clockDigits",
    ) { text ->
        Text(text = text, color = color, fontSize = size, lineHeight = lineHeight,
            fontWeight = weight, textAlign = TextAlign.Center)
    }
}

@Composable
private fun AnalogClock(color: Color) {
    val now by rememberNow()
    val hour = now.hour % 12
    val minute = now.minute
    Canvas(Modifier.size(224.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.46f
        drawCircle(color.copy(alpha = 0.10f), radius, center)
        drawCircle(color.copy(alpha = 0.72f), radius, center, style = Stroke(width = 2.dp.toPx()))
        for (i in 0 until 12) {
            val angle = Math.toRadians(i * 30.0 - 90.0)
            val inner = radius * 0.84f
            val outer = radius * 0.94f
            drawLine(color.copy(alpha = 0.7f),
                Offset(center.x + kotlin.math.cos(angle).toFloat() * inner, center.y + kotlin.math.sin(angle).toFloat() * inner),
                Offset(center.x + kotlin.math.cos(angle).toFloat() * outer, center.y + kotlin.math.sin(angle).toFloat() * outer),
                strokeWidth = if (i % 3 == 0) 3.dp.toPx() else 1.5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
        }
        val hourAngle = Math.toRadians((hour * 30.0 + minute * 0.5) - 90.0)
        val minuteAngle = Math.toRadians(minute * 6.0 - 90.0)
        drawLine(color, center,
            Offset(center.x + kotlin.math.cos(hourAngle).toFloat() * radius * 0.48f,
                center.y + kotlin.math.sin(hourAngle).toFloat() * radius * 0.48f),
            strokeWidth = 7.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawLine(color, center,
            Offset(center.x + kotlin.math.cos(minuteAngle).toFloat() * radius * 0.72f,
                center.y + kotlin.math.sin(minuteAngle).toFloat() * radius * 0.72f),
            strokeWidth = 4.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawCircle(color, 5.dp.toPx(), center)
    }
}

@Composable
private fun DateAndWeather(weather: Weather?, unit: TempUnit, showDate: Boolean, showWeather: Boolean, modifier: Modifier = Modifier) {
    val now by rememberNow()
    val date = now.format(DateTimeFormatter.ofPattern("EEE, d 'de' MMM", Locale.getDefault()))
        .replaceFirstChar { it.titlecase(Locale.getDefault()) }
    val suffix = if (unit == TempUnit.CELSIUS) "°C" else "°F"

    Row(
        modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showDate) Text(date, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        if (showDate && showWeather && weather != null) {
            Text("  ·  ", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(weather.glyph, fontSize = 18.sp)
            Text(
                " ${weather.temperature(unit)}$suffix",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        } else if (showWeather && weather != null) {
            Text(weather.glyph, fontSize = 18.sp)
            Text(" ${weather.temperature(unit)}$suffix", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun NotificationIcons(items: List<NotificationHub.Item>, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
        items.forEach { item ->
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                val bmp = item.icon
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSecondaryContainer),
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
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier
            .size(60.dp)
            .clip(CircleShape)
            .clickable(enabled = app != null, role = Role.Button, onClickLabel = app?.label) { app?.let(onClick) },
    ) {
        Box(contentAlignment = Alignment.Center) {
            app?.icon?.let {
                Image(it, contentDescription = app?.label, modifier = Modifier.size(34.dp))
            }
        }
    }
}

@Composable
private fun SwipeHint(onUnlock: () -> Unit) {
    val t = rememberInfiniteTransition(label = "hint")
    val bounce by t.animateFloat(
        0f, -6f,
        infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "bounce",
    )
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
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.graphicsLayer { translationY = bounce },
        )
        Text(
            "Deslize para cima",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
