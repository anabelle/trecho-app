package org.trecho.app.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

object PermissionHelper {
    /** True in the usage flavor (Usage access + Display over other apps), false in accessibility. */
    val needsTwoStepPauseGrant: Boolean get() = PauseDetector.NEEDS_TWO_STEP_GRANT

    /** Whether the pause-screen detector of this build flavor is fully granted. */
    fun isAccessibilityEnabled(context: Context): Boolean = PauseDetector.isEnabled(context)

    fun hasUsageAccess(context: Context): Boolean = PauseDetector.hasUsageAccess(context)

    fun hasOverlayPermission(context: Context): Boolean = PauseDetector.hasOverlay(context)

    /** Opens the system screen for the next missing pause-screen grant of this build flavor. */
    fun openAccessibilitySettings(context: Context) = PauseDetector.openSettings(context)

    fun openUsageAccessSettings(context: Context) = PauseDetector.openUsageAccessSettings(context)

    fun openOverlaySettings(context: Context) = PauseDetector.openOverlaySettings(context)

    fun openBatterySettings(context: Context) {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    /** App info screen, where Physical activity can be granted when the runtime dialog is blocked. */
    fun openAppDetailsSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
