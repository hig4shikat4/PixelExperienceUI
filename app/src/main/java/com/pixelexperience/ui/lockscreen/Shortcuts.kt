package com.pixelexperience.ui.lockscreen

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppEntry(val pkg: String, val label: String)

/** Atalho resolvido, com ícone pronto para desenhar. */
data class ShortcutApp(val pkg: String, val label: String, val icon: ImageBitmap?)

enum class Slot { START, END }

object Shortcuts {

    /** Todos os apps com ícone de launcher (por isso o `<queries>` no manifesto). */
    suspend fun installedApps(ctx: Context): List<AppEntry> = withContext(Dispatchers.IO) {
        val pm = ctx.packageManager
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val infos = if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(query, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION") pm.queryIntentActivities(query, 0)
        }
        infos.map { AppEntry(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .filter { it.pkg != ctx.packageName }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
    }

    /** Pacote escolhido pelo usuário, ou o padrão do slot (discador / câmera). */
    suspend fun resolve(ctx: Context, stored: String, slot: Slot): ShortcutApp? =
        withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            val pkg = stored.ifEmpty { defaultPackage(ctx, slot) } ?: return@withContext null
            runCatching {
                val label = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                val icon = if (stored.isEmpty()) null else pm.getApplicationIcon(pkg).toBitmap(120, 120).asImageBitmap()
                ShortcutApp(pkg, label, icon)
            }.getOrNull()
        }

    private fun defaultPackage(ctx: Context, slot: Slot): String? {
        return when (slot) {
            Slot.START -> {
                val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                ctx.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
                    ?.activityInfo?.packageName
            }
            Slot.END -> runCatching {
                ctx.packageManager.getApplicationInfo("com.google.android.apps.walletnfcrel", 0).packageName
            }.getOrNull()
        }
    }

    fun launchIntent(ctx: Context, pkg: String): Intent? =
        ctx.packageManager.getLaunchIntentForPackage(pkg)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
