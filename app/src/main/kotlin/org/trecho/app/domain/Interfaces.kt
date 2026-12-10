package org.trecho.app.domain

/**
 * Decoupled interface for detecting the current foreground app.
 * v0 uses AccessibilityService; v1 can add UsageStatsManager if needed for Google Play.
 */
interface ForegroundAppMonitor {
    fun isMonitorEnabled(): Boolean
    fun onForegroundPackageChanged(packageName: String)
}

/**
 * Decoupled interface for step sources.
 * v0 uses hardware TYPE_STEP_COUNTER (+ debug simulator); v1 adds local Android Health Connect.
 */
interface StepSource {
    val isAvailable: Boolean
    fun start(onRawCounter: (Long) -> Unit)
    fun stop()
}
