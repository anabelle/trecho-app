package org.trecho.app.service

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import org.trecho.app.LockActivity
import org.trecho.app.TrechoApplication
import org.trecho.app.domain.ForegroundAppMonitor
import org.trecho.app.domain.ProtectedApps
import org.trecho.app.domain.StillnessClock

/**
 * Decides what to do when a package comes to the foreground: shows the pause screen for resting
 * apps and tracks continuous sessions for the stretch break. Detector-agnostic: fed by the
 * AccessibilityService (accessibility flavor) or by UsageStats polling (usage flavor).
 */
class ForegroundGate(private val context: Context) : ForegroundAppMonitor {

    private val application get() = context.applicationContext
    private val packageName: String = context.packageName
    private val packageManager get() = context.packageManager

    private val handler = Handler(Looper.getMainLooper())
    private var lastForegroundPackage: String? = null
    private var lastPausedPackage: String? = null
    private var lastPauseLaunchMs: Long = 0L
    private var protectedPackages: Set<String> = emptySet()

    // Continuous-session anti-dissociation tracker (no extra permissions needed!)
    private var blockedSessionStartMs: Long = 0L
    private var leftBlockedAtMs: Long = 0L
    private var lastCheckSteps: Int = 0

    private val expiryCheckRunnable = object : Runnable {
        override fun run() {
            val pkg = lastForegroundPackage
            if (pkg != null && pkg != packageName) {
                evaluatePackage(pkg)
            }
            val active = (application as? TrechoApplication)?.repository?.state?.value?.activeEmergency
            if (active != null) {
                handler.postDelayed(this, 2_000L)
            }
        }
    }

    private val sessionBreakCheckRunnable = object : Runnable {
        override fun run() {
            val repo = (application as? TrechoApplication)?.repository ?: return
            val pkg = lastForegroundPackage ?: return
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (powerManager?.isInteractive == false) {
                resetBlockedSession()
                return
            }

            val now = System.currentTimeMillis()
            val state = repo.refreshState(now)
            if (state.isRestDayToday || !state.isGoalMet || state.sessionBreakMinutes <= 0) {
                resetBlockedSession()
                return
            }
            if (pkg !in state.blockedPackages) {
                return
            }
            if (state.activeSessionBreak != null) {
                evaluatePackage(pkg)
                return
            }
            val activeEmergency = state.activeEmergency
            if (activeEmergency != null && activeEmergency.packageName == pkg && activeEmergency.isActive(now)) {
                handler.postDelayed(this, 10_000L)
                return
            }

            if (blockedSessionStartMs <= 0L) {
                blockedSessionStartMs = now
                lastCheckSteps = state.stepsToday
            }
            // Walking while watching is fine: only time spent still counts toward the break
            blockedSessionStartMs = StillnessClock.stillSince(blockedSessionStartMs, lastCheckSteps, state.stepsToday, now)
            lastCheckSteps = state.stepsToday
            val limitMs = state.sessionBreakMinutes * 60_000L
            val elapsedMs = now - blockedSessionStartMs
            if (elapsedMs >= limitMs) {
                resetBlockedSession()
                repo.triggerSessionBreak(now)
                evaluatePackage(pkg)
            } else {
                val nextDelay = (limitMs - elapsedMs).coerceIn(5_000L, 30_000L)
                handler.postDelayed(this, nextDelay)
            }
        }
    }

    fun start() {
        protectedPackages = ProtectedApps.resolveProtectedPackages(context)
    }

    override fun isMonitorEnabled(): Boolean = true

    override fun onForegroundPackageChanged(packageName: String) {
        if (packageName.isBlank() || packageName == this.packageName) return
        val now = System.currentTimeMillis()
        if (packageName in protectedPackages) {
            lastForegroundPackage = packageName
            markLeftBlocked(now)
            return
        }

        lastForegroundPackage = packageName
        evaluatePackage(packageName)

        val repo = (application as? TrechoApplication)?.repository ?: return
        val state = repo.state.value

        // If an emergency pass is active for this app, schedule lightweight expiry checks
        val active = state.activeEmergency
        if (active != null && active.packageName == packageName) {
            handler.removeCallbacks(expiryCheckRunnable)
            handler.postDelayed(expiryCheckRunnable, 2_000L)
        }

        // Track continuous scrolling sessions after daily goal is met (for stretch & eye break)
        if (packageName in state.blockedPackages &&
            state.isGoalMet &&
            !state.isRestDayToday &&
            state.sessionBreakMinutes > 0 &&
            state.activeSessionBreak == null
        ) {
            // Reset timer only if user stepped away from blocked apps for >= 90s
            if (leftBlockedAtMs > 0L && now - leftBlockedAtMs >= SESSION_RESET_GRACE_MS) {
                blockedSessionStartMs = now
                lastCheckSteps = state.stepsToday
            } else if (blockedSessionStartMs <= 0L) {
                blockedSessionStartMs = now
                lastCheckSteps = state.stepsToday
            }
            leftBlockedAtMs = 0L
            handler.removeCallbacks(sessionBreakCheckRunnable)
            val limitMs = state.sessionBreakMinutes * 60_000L
            val remainingMs = (limitMs - (now - blockedSessionStartMs)).coerceIn(2_000L, 30_000L)
            handler.postDelayed(sessionBreakCheckRunnable, remainingMs)
        } else if (packageName !in state.blockedPackages) {
            markLeftBlocked(now)
        }
    }

    private fun markLeftBlocked(now: Long) {
        if (blockedSessionStartMs > 0L && leftBlockedAtMs == 0L) {
            leftBlockedAtMs = now
        }
        handler.removeCallbacks(sessionBreakCheckRunnable)
    }

    private fun resetBlockedSession() {
        blockedSessionStartMs = 0L
        leftBlockedAtMs = 0L
        handler.removeCallbacks(sessionBreakCheckRunnable)
    }

    private fun evaluatePackage(targetPackage: String) {
        val repo = (application as? TrechoApplication)?.repository ?: return
        val now = System.currentTimeMillis()
        if (!repo.shouldPausePackage(targetPackage, now)) return

        // Debounce only repeated launches for the exact same package; switching to a different
        // blocked app should immediately show the updated pause screen.
        if (targetPackage == lastPausedPackage && now - lastPauseLaunchMs < 500L) return
        lastPausedPackage = targetPackage
        lastPauseLaunchMs = now

        val label = runCatching {
            val appInfo = packageManager.getApplicationInfo(targetPackage, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        }.getOrDefault(targetPackage)

        val lockIntent = Intent(context, LockActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
            putExtra(LockActivity.EXTRA_PACKAGE_NAME, targetPackage)
            putExtra(LockActivity.EXTRA_APP_LABEL, label)
        }
        context.startActivity(lockIntent)
    }

    fun stop() {
        handler.removeCallbacks(expiryCheckRunnable)
        handler.removeCallbacks(sessionBreakCheckRunnable)
    }

    companion object {
        private const val SESSION_RESET_GRACE_MS = 90_000L
    }
}
