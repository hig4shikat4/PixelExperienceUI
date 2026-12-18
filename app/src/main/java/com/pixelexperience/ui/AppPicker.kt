package com.pixelexperience.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.pixelexperience.ui.lockscreen.AppEntry
import com.pixelexperience.ui.lockscreen.Shortcuts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Seletor de app para os atalhos da tela de bloqueio. `onPick("")` = voltar ao padrão. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPickerSheet(title: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val apps by produceState<List<AppEntry>>(emptyList()) { value = Shortcuts.installedApps(ctx) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        LazyColumn(Modifier.navigationBarsPadding()) {
            item(key = "default") {
                ListItem(
                    headlineContent = { Text("Padrão do sistema") },
                    supportingContent = { Text("Discador (esquerda) ou câmera (direita)") },
                    modifier = Modifier.clickable { onPick("") },
                )
            }
            items(apps, key = { it.pkg }) { app ->
                ListItem(
                    leadingContent = { AppIcon(app.pkg) },
                    headlineContent = { Text(app.label) },
                    modifier = Modifier.clickable { onPick(app.pkg) },
                )
            }
        }
    }
}

@Composable
fun AppIcon(pkg: String, size: Dp = 40.dp) {
    val ctx = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, pkg) {
        value = withContext(Dispatchers.IO) {
            runCatching { ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull()
        }
    }
    val bitmap = icon
    if (bitmap != null) Image(bitmap, contentDescription = null, modifier = Modifier.size(size))
    else Spacer(Modifier.size(size))
}
