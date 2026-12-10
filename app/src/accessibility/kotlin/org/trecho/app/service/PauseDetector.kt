package org.trecho.app.service

import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings

/** Accessibility flavor: the pause screen is driven by [TrechoAccessibilityService]. */
object PauseDetector {
    const val NEEDS_TWO_STEP_GRANT = false

    fun hasUsageAccess(context: Context): Boolean = isEnabled(context)

    fun hasOverlay(context: Context): Boolean = isEnabled(context)

    fun isEnabled(context: Context): Boolean {
        val expected = ComponentName(context, TrechoAccessibilityService::class.java)
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        // Entries may be stored in full or short form ("pkg/.service.X"); compare parsed components.
        return enabled.split(':').any { ComponentName.unflattenFromString(it.trim()) == expected }
    }

    fun openUsageAccessSettings(context: Context) = openSettings(context)

    fun openOverlaySettings(context: Context) = openSettings(context)

    fun openSettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    /** The accessibility service runs on its own; the step service is not needed for pausing. */
    fun needsService(context: Context): Boolean = false

    fun onStepServiceStarted(service: Service) = Unit

    fun onStepServiceStopped() = Unit
}
