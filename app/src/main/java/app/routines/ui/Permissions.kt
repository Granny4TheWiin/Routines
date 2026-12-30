package app.routines.ui

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import app.routines.Action
import app.routines.Ringer

/** Special permissions that only a Settings screen can grant. */
enum class SpecialPermission(val title: String, val reason: String) {
    WRITE_SETTINGS(
        "Modify system settings",
        "Routines needs to modify system settings to change brightness, sounds and screen timeout.",
    ),
    DND_ACCESS(
        "Do Not Disturb access",
        "Routines needs Do Not Disturb access to turn on Do Not Disturb or mute the phone.",
    ),
    SECURE_SETTINGS(
        "Secure settings access",
        "Night Light and Extra dim need a permission that can only be granted once from a computer with adb:\n\nadb shell pm grant app.routines android.permission.WRITE_SECURE_SETTINGS",
    );

    fun granted(context: Context): Boolean = when (this) {
        WRITE_SETTINGS -> Settings.System.canWrite(context)
        DND_ACCESS -> context.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted
        SECURE_SETTINGS -> context.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    /** Settings screen that grants it, or null if only adb can. */
    fun intent(context: Context): Intent? = when (this) {
        WRITE_SETTINGS -> Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))
        DND_ACCESS -> Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        SECURE_SETTINGS -> null
    }
}

fun Action.neededPermissions(): List<SpecialPermission> = when (this) {
    is Action.ClockAlarm -> emptyList()
    is Action.Brightness, is Action.Sound, is Action.ScreenTimeout -> listOf(SpecialPermission.WRITE_SETTINGS)
    is Action.DoNotDisturb -> listOf(SpecialPermission.DND_ACCESS)
    is Action.Volume -> emptyList()
    is Action.RingerMode -> if (mode == Ringer.MUTE) listOf(SpecialPermission.DND_ACCESS) else emptyList()
    is Action.NightLight, is Action.ExtraDim -> listOf(SpecialPermission.SECURE_SETTINGS)
}
