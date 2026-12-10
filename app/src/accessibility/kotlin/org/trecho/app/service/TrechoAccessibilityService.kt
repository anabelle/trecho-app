package org.trecho.app.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/** Accessibility flavor: window-state events feed the shared [ForegroundGate] instantly. */
class TrechoAccessibilityService : AccessibilityService() {

    private val gate by lazy { ForegroundGate(this) }

    override fun onServiceConnected() {
        super.onServiceConnected()
        gate.start()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        gate.onForegroundPackageChanged(pkg)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        gate.stop()
        super.onDestroy()
    }
}
