package org.trecho.app.service

import android.Manifest
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import org.trecho.app.TrechoApplication

class TrechoStepService : Service() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(org.trecho.app.AppLocale.wrap(newBase))
    }

    private lateinit var stepSource: HardwareStepCounterSource
    private var inForeground = false

    override fun onCreate() {
        super.onCreate()
        stepSource = HardwareStepCounterSource(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val repo = (application as TrechoApplication).repository
        val state = repo.refreshState()

        if (inForeground) {
            // Already running (e.g. the app was just opened): refresh the notification through the
            // normal path so one swiped away after the walk stays away.
            TrechoNotifications.updateProgressIfPossible(this, state)
        }
        val notification = TrechoNotifications.buildProgressNotification(this, state)

        val startedForeground = inForeground || runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                // The health type requires ACTIVITY_RECOGNITION. Without it the service still runs
                // as specialUse when this build's pause detector needs it (usage flavor), so resting
                // apps stay paused even if step counting was never granted.
                val type = if (hasActivityRecognition(this)) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                }
                startForeground(TrechoNotifications.NOTIFICATION_ID_PROGRESS, notification, type)
            } else {
                startForeground(TrechoNotifications.NOTIFICATION_ID_PROGRESS, notification)
            }
        }.isSuccess

        if (!startedForeground) {
            stopSelf()
            return START_NOT_STICKY
        }
        inForeground = true

        if (hasActivityRecognition(this) && stepSource.isAvailable) {
            stepSource.start { rawCounter ->
                repo.onRawStepSensorReading(rawCounter)
            }
        }
        PauseDetector.onStepServiceStarted(this)

        return START_STICKY
    }

    override fun onDestroy() {
        PauseDetector.onStepServiceStopped()
        stepSource.stop()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        fun hasActivityRecognition(context: Context): Boolean {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACTIVITY_RECOGNITION
            ) == PackageManager.PERMISSION_GRANTED
        }

        fun startIfPermitted(context: Context) {
            if (!hasActivityRecognition(context) && !PauseDetector.needsService(context)) return
            val intent = Intent(context, TrechoStepService::class.java)
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }
    }
}
