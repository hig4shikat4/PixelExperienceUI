package com.pixelexperience.ui.common

import android.Manifest
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.pixelexperience.ui.volume.VolumeAccessibilityService

/** Estado de todas as permissões especiais de que o app depende. */
data class PermState(
    val overlay: Boolean = false,
    val accessibility: Boolean = false,
    val notificationListener: Boolean = false,
    val notificationPolicy: Boolean = false,
    val location: Boolean = false,
    val phoneState: Boolean = false,
    val bluetoothConnect: Boolean = false,
    val postNotifications: Boolean = false,
)

object Perm {

    fun read(ctx: Context) = PermState(
        overlay = Settings.canDrawOverlays(ctx),
        accessibility = isAccessibilityEnabled(ctx),
        notificationListener = NotificationManagerCompat.getEnabledListenerPackages(ctx)
            .contains(ctx.packageName),
        notificationPolicy = ctx.getSystemService(NotificationManager::class.java)
            .isNotificationPolicyAccessGranted,
        location = granted(ctx, Manifest.permission.ACCESS_COARSE_LOCATION),
        phoneState = granted(ctx, Manifest.permission.READ_PHONE_STATE),
        bluetoothConnect = granted(ctx, Manifest.permission.BLUETOOTH_CONNECT),
        postNotifications = granted(ctx, Manifest.permission.POST_NOTIFICATIONS),
    )

    fun granted(ctx: Context, permission: String) =
        ContextCompat.checkSelfPermission(ctx, permission) == PackageManager.PERMISSION_GRANTED

    private fun isAccessibilityEnabled(ctx: Context): Boolean {
        val me = ComponentName(ctx, VolumeAccessibilityService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(
            ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.split(':').any { it.equals(me, ignoreCase = true) }
    }

    // --- Intents das telas de configuração -------------------------------------------------
    fun overlayIntent(ctx: Context) = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")
    ).newTask()

    fun accessibilityIntent() = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).newTask()
    fun notificationListenerIntent() = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).newTask()
    fun notificationPolicyIntent() = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).newTask()

    private fun Intent.newTask() = apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
}
