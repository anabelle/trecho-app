package org.trecho.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.trecho.app.TrechoApplication

/**
 * Debug-only: inject steps from adb for screen recordings, e.g.
 * adb shell am broadcast -a org.trecho.app.DEBUG_STEPS --ei n 40 -n org.trecho.app/.debug.DebugStepReceiver
 * Optional extras for emulator tests: --es block <package> (rest that app), --ez onboarded true.
 */
class DebugStepReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val repo = (context.applicationContext as TrechoApplication).repository
        val n = intent.getIntExtra("n", 0)
        if (n != 0) repo.addSimulatedSteps(n)
        intent.getStringExtra("block")?.let { repo.setAppBlocked(it, true) }
        if (intent.getBooleanExtra("onboarded", false)) repo.completeOnboarding()
    }
}
