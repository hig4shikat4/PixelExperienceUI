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

        AuroraBackground(Modifier.fillMaxSize())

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
                StackedClock(Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                DateAndWeather(weather, unit, Modifier.fillMaxWidth())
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
private fun AuroraBackground(modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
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
private fun StackedClock(modifier: Modifier = Modifier) {
    val now by rememberNow()
    val is24 = DateFormat.is24HourFormat(LocalContext.current)
    val hours = now.format(DateTimeFormatter.ofPattern(if (is24) "HH" else "hh", Locale.getDefault()))
    val minutes = now.format(DateTimeFormatter.ofPattern("mm", Locale.getDefault()))

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        ClockDigits(hours)
        ClockDigits(minutes)
    }
}

@Composable
private fun ClockDigits(value: String) {
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            (slideInVertically(spring(dampingRatio = 0.7f, stiffness = 300f)) { it / 2 } + fadeIn()) togetherWith
                (slideOutVertically { -it / 2 } + fadeOut(tween(150)))
        },
        label = "clockDigits",
    ) { text ->
        Text(
            text = text,
            color = MaterialTheme.colorScheme.primary,
            fontSize = 132.sp,
            lineHeight = 112.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun DateAndWeather(weather: Weather?, unit: TempUnit, modifier: Modifier = Modifier) {
    val now by rememberNow()
    val date = now.format(DateTimeFormatter.ofPattern("EEE, d 'de' MMM", Locale.getDefault()))
        .replaceFirstChar { it.titlecase(Locale.getDefault()) }
    val suffix = if (unit == TempUnit.CELSIUS) "°C" else "°F"

    Row(
        modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(date, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        if (weather != null) {
            Text("  ·  ", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(weather.glyph, fontSize = 18.sp)
            Text(
                " ${weather.temperature(unit)}$suffix",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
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
