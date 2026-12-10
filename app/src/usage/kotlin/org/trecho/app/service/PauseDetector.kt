package org.trecho.app.service

import android.app.AppOpsManager
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.content.ContextCompat
import org.trecho.app.TrechoApplication

/**
 * Usage flavor: no AccessibilityService. While the screen is on, the always-running step service
 * polls UsageStatsManager for the newest resumed activity and feeds the shared [ForegroundGate].
 * Needs two special grants: Usage access (to see which app is in front) and Display over other
 * apps (Android only lets a background app open the pause screen with it).
 */
object PauseDetector {
    const val NEEDS_TWO_STEP_GRANT = true
    private const val POLL_MS = 400L
    private const val LOOKBACK_MS = 10_000L

    private var watcher: Watcher? = null

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        @Suppress("DEPRECATION")
        val mode = appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasOverlay(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun isEnabled(context: Context): Boolean = hasUsageAccess(context) && hasOverlay(context)

    fun openUsageAccessSettings(context: Context) {
        val pkgUri = Uri.parse("package:${context.packageName}")
        val intents = listOf(
            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, pkgUri),
            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        )
        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(intent) }.isSuccess) return
        }
    }

    fun openOverlaySettings(context: Context) {
        val pkgUri = Uri.parse("package:${context.packageName}")
        val intents = listOf(
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkgUri),
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
        )
        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(intent) }.isSuccess) return
        }
    }

    fun openSettings(context: Context) {
        if (!hasUsageAccess(context)) {
            openUsageAccessSettings(context)
        } else {
            openOverlaySettings(context)
        }
    }

    /** Polling lives in the step service, so it must run whenever pausing is possible. */
    fun needsService(context: Context): Boolean = hasUsageAccess(context)

    fun onStepServiceStarted(service: Service) {
        if (watcher != null) return
        watcher = Watcher(service).also { it.start() }
    }

    fun onStepServiceStopped() {
        watcher?.stop()
        watcher = null
    }

    private class Watcher(private val context: Context) {
        private val handler = Handler(Looper.getMainLooper())
        private val gate = ForegroundGate(context)
        private val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        private val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        private var lastPackage: String? = null
        private var lastEventMs = 0L
        private var polling = false

        private val screenReceiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                when (intent.action) {
                    Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> resume()
                    Intent.ACTION_SCREEN_OFF -> pause()
                }
            }
        }

        private val tick = object : Runnable {
            override fun run() {
                if (!polling) return
                poll()
                handler.postDelayed(this, POLL_MS)
            }
        }

        fun start() {
            gate.start()
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            ContextCompat.registerReceiver(context, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            if (power.isInteractive) resume()
        }

        fun stop() {
            pause()
            runCatching { context.unregisterReceiver(screenReceiver) }
            gate.stop()
        }

        private fun resume() {
            if (polling) return
            polling = true
            handler.post(tick)
        }

        private fun pause() {
            polling = false
            handler.removeCallbacks(tick)
        }

        private fun hasWork(): Boolean {
            val state = (context.applicationContext as? TrechoApplication)?.repository?.state?.value
                ?: return false
            return state.blockedPackages.isNotEmpty()
        }

        private fun poll() {
            if (!hasWork() || !hasUsageAccess(context)) return
            val now = System.currentTimeMillis()
            val from = if (lastEventMs > 0L) lastEventMs else now - LOOKBACK_MS
            val events = runCatching { usm.queryEvents(from, now + 1) }.getOrNull() ?: return
            var newest: String? = null
            var newestMs = lastEventMs
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED && event.timeStamp >= newestMs) {
                    newest = event.packageName
                    newestMs = event.timeStamp
                }
            }
            if (newest == null) return
            lastEventMs = newestMs
            if (newest == lastPackage) return
            lastPackage = newest
            gate.onForegroundPackageChanged(newest)
        }
    }
}
