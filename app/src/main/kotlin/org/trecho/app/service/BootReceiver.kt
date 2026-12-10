package org.trecho.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        // After an update Android kills the running service and doesn't restart it: without
        // MY_PACKAGE_REPLACED, steps and pauses stop until the user happens to open Trecho.
        // Both broadcasts are exempt from the background foreground-service start limits.
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED ||
            intent?.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            TrechoStepService.startIfPermitted(context)
        }
    }
}
