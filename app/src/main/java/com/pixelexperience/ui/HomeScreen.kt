package com.pixelexperience.ui

import android.Manifest
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.clickable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.pixelexperience.ui.common.Perm
import com.pixelexperience.ui.data.BarStyle
import com.pixelexperience.ui.data.ClockStyle
import com.pixelexperience.ui.data.LockTheme
import com.pixelexperience.ui.data.PanelSide
import com.pixelexperience.ui.data.TempUnit
import com.pixelexperience.ui.lockscreen.LockScreenActivity
import com.pixelexperience.ui.lockscreen.ShortcutApp
import com.pixelexperience.ui.lockscreen.Shortcuts
import com.pixelexperience.ui.lockscreen.Slot
import com.pixelexperience.ui.volume.VolumeAccessibilityService

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: HomeViewModel) {
    val ctx = LocalContext.current
    val perms by vm.perms.collectAsState()
    val lockEnabled by vm.lockEnabled.collectAsState()
    val statusEnabled by vm.statusBarEnabled.collectAsState()
    val volumeEnabled by vm.volumeEnabled.collectAsState()
    val startPkg by vm.shortcutStart.collectAsState()
    val endPkg by vm.shortcutEnd.collectAsState()
    val unit by vm.tempUnit.collectAsState()
    val clockStyle by vm.clockStyle.collectAsState()
    val lockTheme by vm.lockTheme.collectAsState()
    val showDate by vm.showDate.collectAsState()
    val showWeather by vm.showWeather.collectAsState()
    val barStyle by vm.barStyle.collectAsState()
    val barOpaque by vm.barOpaque.collectAsState()
    val side by vm.panelSide.collectAsState()

    var picking by remember { mutableStateOf<Slot?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshPerms() }

    val runtimePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.refreshPerms()
    }

    val startApp by produceState<ShortcutApp?>(null, startPkg) { value = Shortcuts.resolve(ctx, startPkg, Slot.START) }
    val endApp by produceState<ShortcutApp?>(null, endPkg) { value = Shortcuts.resolve(ctx, endPkg, Slot.END) }

    fun needOverlay() {
        Toast.makeText(ctx, "Conceda \"Exibir sobre outros apps\" e ligue novamente.", Toast.LENGTH_LONG).show()
        ctx.startActivity(Perm.overlayIntent(ctx))
    }

    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text("Pixel Experience") },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // ---------------------------------------------------------------- Permissões
            item {
                SectionCard(title = "Permissões", subtitle = "Cada módulo só pede o que realmente usa.") {
                    PermRow(
                        "Exibir sobre outros apps",
                        "Barra de status e abertura automática da tela de bloqueio",
                        perms.overlay,
                    ) { ctx.startActivity(Perm.overlayIntent(ctx)) }
                    PermRow(
                        "Serviço de acessibilidade",
                        "Somente para interceptar as teclas de volume",
                        perms.accessibility,
                    ) { ctx.startActivity(Perm.accessibilityIntent()) }
                    PermRow(
                        "Acesso às notificações",
                        "Só os ícones pequenos — nunca o conteúdo",
                        perms.notificationListener,
                    ) { ctx.startActivity(Perm.notificationListenerIntent()) }
                    PermRow(
                        "Localização aproximada",
                        "Clima na tela de bloqueio",
                        perms.location,
                    ) { runtimePermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }
                    PermRow(
                        "Estado do telefone",
                        "Intensidade do sinal e tipo de rede (5G/4G)",
                        perms.phoneState,
                    ) { runtimePermission.launch(Manifest.permission.READ_PHONE_STATE) }
                    PermRow(
                        "Dispositivos próximos (Bluetooth)",
                        "Permite detectar se o Bluetooth está ligado",
                        perms.bluetoothConnect,
                    ) { runtimePermission.launch(Manifest.permission.BLUETOOTH_CONNECT) }
                    PermRow(
                        "Acesso a Não perturbar",
                        "Permite alternar para o modo silencioso no painel de volume",
                        perms.notificationPolicy,
                    ) { ctx.startActivity(Perm.notificationPolicyIntent()) }
                    PermRow(
                        "Avisos do app",
                        "Notificação discreta dos serviços em execução",
                        perms.postNotifications,
                    ) { runtimePermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
                }
            }

            // ---------------------------------------------------------------- Lock Screen
            item {
                ModuleCard(
                    icon = Icons.Rounded.Lock,
                    title = "Pixel Lock Screen",
                    subtitle = "Relógio empilhado, data, clima e atalhos",
                    checked = lockEnabled,
                    onCheckedChange = { on -> if (on && !perms.overlay) needOverlay() else vm.setLockEnabled(on) },
                ) {
                    ShortcutRow("Atalho esquerdo", startApp) { picking = Slot.START }
                    ShortcutRow("Atalho direito", endApp) { picking = Slot.END }

                    Text("Personalizar relógio", style = MaterialTheme.typography.titleMedium)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Box(
                            Modifier.fillMaxWidth().height(132.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                when (clockStyle) {
                                    ClockStyle.STACKED -> {
                                        Text("09", style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.primary)
                                        Text("30", style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.primary)
                                    }
                                    ClockStyle.DIGITAL -> Text("09:30", style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.primary)
                                    ClockStyle.ANALOG -> {
                                        Text("◷", style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.primary)
                                        Text("Analógico", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    ClockStyle.BOLD -> {
                                        Text("09", style = MaterialTheme.typography.displayLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold), color = MaterialTheme.colorScheme.primary)
                                        Text("30", style = MaterialTheme.typography.displayLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold), color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                    Text("Estilo", style = MaterialTheme.typography.labelLarge)
                    Choice(
                        options = listOf(
                            ClockStyle.STACKED to "Empilhado",
                            ClockStyle.DIGITAL to "Digital",
                            ClockStyle.ANALOG to "Analógico",
                            ClockStyle.BOLD to "Bold",
                        ),
                        selected = clockStyle,
                        onSelect = vm::setClockStyle,
                    )
                    Text("Tema da tela", style = MaterialTheme.typography.labelLarge)
                    Choice(
                        options = listOf(
                            LockTheme.DYNAMIC to "Dinâmico",
                            LockTheme.LIGHT to "Claro",
                            LockTheme.DARK to "Escuro",
                            LockTheme.AMOLED to "AMOLED",
                        ),
                        selected = lockTheme,
                        onSelect = vm::setLockTheme,
                    )
                    ListItem(
                        headlineContent = { Text("Mostrar data") },
                        trailingContent = { Switch(checked = showDate, onCheckedChange = vm::setShowDate) },
                        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                    )
                    ListItem(
                        headlineContent = { Text("Mostrar clima") },
                        trailingContent = { Switch(checked = showWeather, onCheckedChange = vm::setShowWeather) },
                        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                    )
                    Text("Unidade de temperatura", style = MaterialTheme.typography.labelLarge)
                    Choice(
                        options = listOf(TempUnit.CELSIUS to "°C", TempUnit.FAHRENHEIT to "°F"),
                        selected = unit,
                        onSelect = vm::setTempUnit,
                    )
                    FilledTonalButton(
                        onClick = { ctx.startActivity(Intent(ctx, LockScreenActivity::class.java)) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Visualizar tela de bloqueio") }
                }
            }

            // ---------------------------------------------------------------- Status Bar
            item {
                ModuleCard(
                    icon = Icons.Rounded.SignalCellularAlt,
                    title = "Pixel Status Bar",
                    subtitle = "Rede, sinal, Wi-Fi, modos e bateria em pílula",
                    checked = statusEnabled,
                    onCheckedChange = { on -> if (on && !perms.overlay) needOverlay() else vm.setStatusBarEnabled(on) },
                ) {
                    Text("Aparência", style = MaterialTheme.typography.labelLarge)
                    Choice(
                        options = listOf(BarStyle.AUTO to "Automático", BarStyle.DARK to "Escura", BarStyle.LIGHT to "Clara"),
                        selected = barStyle,
                        onSelect = vm::setBarStyle,
                    )
                    ListItem(
                        headlineContent = { Text("Cobrir a barra do sistema") },
                        supportingContent = { Text("Fundo opaco por cima da barra original") },
                        trailingContent = { Switch(checked = barOpaque, onCheckedChange = vm::setBarOpaque) },
                        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                    )
                }
            }

            // ---------------------------------------------------------------- Volume Panel
            item {
                ModuleCard(
                    icon = Icons.Rounded.VolumeUp,
                    title = "Pixel Volume Panel",
                    subtitle = "Sliders de mídia, chamada, toque e alarme",
                    checked = volumeEnabled,
                    onCheckedChange = vm::setVolumeEnabled,
                ) {
                    Text("Lado da tela", style = MaterialTheme.typography.labelLarge)
                    Choice(
                        options = listOf(PanelSide.LEFT to "Esquerda", PanelSide.RIGHT to "Direita"),
                        selected = side,
                        onSelect = vm::setPanelSide,
                    )
                    if (!perms.accessibility) {
                        Text(
                            "Para o painel responder às teclas físicas, ative \"Pixel Experience — Painel de volume\" em Acessibilidade.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = { ctx.startActivity(Perm.accessibilityIntent()) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Abrir configurações de acessibilidade") }
                    } else {
                        OutlinedButton(
                            onClick = { VolumeAccessibilityService.instance?.showPanel(expanded = true) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Testar painel de volume") }
                    }
                }
            }

            // ---------------------------------------------------------------- Limitações
            item { LimitsCard() }
        }
    }

    picking?.let { slot ->
        AppPickerSheet(
            title = if (slot == Slot.START) "Atalho esquerdo" else "Atalho direito",
            onPick = { pkg ->
                if (slot == Slot.START) vm.setShortcutStart(pkg) else vm.setShortcutEnd(pkg)
                picking = null
            },
            onDismiss = { picking = null },
        )
    }
}

// ============================================================================================
// Componentes
// ============================================================================================

@Composable
private fun SectionCard(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(vertical = 20.dp, horizontal = 8.dp)) {
            Column(Modifier.padding(horizontal = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            content()
        }
    }
}

@Composable
private fun PermRow(title: String, why: String, granted: Boolean, onGrant: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(why) },
        leadingContent = {
            Icon(
                if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                contentDescription = if (granted) "Concedida" else "Pendente",
                tint = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
        },
        trailingContent = { if (!granted) TextButton(onClick = onGrant) { Text("Conceder") } },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
    )
}

@Composable
private fun ModuleCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleLarge)
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = checked, onCheckedChange = onCheckedChange)
            }
            content()
        }
    }
}

@Composable
private fun ShortcutRow(label: String, app: ShortcutApp?, onClick: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable(onClick = onClick),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (app != null) AppIcon(app.pkg, 36.dp) else Box(Modifier.size(36.dp))
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(app?.label ?: "Nenhum app disponível", style = MaterialTheme.typography.bodyLarge)
            }
            Text("Alterar", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun <T> Choice(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = value == selected,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                label = { Text(label) },
            )
        }
    }
}

@Composable
private fun LimitsCard() {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                Text("Limites do Android (por design)", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
            }
            val c = MaterialTheme.colorScheme.onTertiaryContainer
            Text("• Tela de bloqueio: o keyguard do sistema não pode ser substituído. A tela Pixel aparece por cima e, ao deslizar, o sistema pede PIN/biometria de verdade.", color = c, style = MaterialTheme.typography.bodyMedium)
            Text("• Barra de status: apps não podem alterar a barra real; este módulo desenha uma janela sobreposta no topo.", color = c, style = MaterialTheme.typography.bodyMedium)
            Text("• Volume: as teclas só são interceptadas com um serviço de acessibilidade. Apps que usam o volume como botão (câmera, jogos) também terão a tecla capturada enquanto o módulo estiver ligado.", color = c, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
