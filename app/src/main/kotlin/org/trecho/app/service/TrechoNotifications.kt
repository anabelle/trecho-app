package org.trecho.app.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import org.trecho.app.MainActivity
import org.trecho.app.R
import org.trecho.app.domain.TrechoState
import java.text.NumberFormat
import java.util.Locale

object TrechoNotifications {
    const val CHANNEL_PROGRESS = "tracking_progress"
    const val CHANNEL_GOAL = "goal_reached"
    // Same ongoing notification, once there is nothing left to ask of you today (goal met or rest
    // day): MIN keeps the step service alive but drops the status-bar icon and folds it away.
    const val CHANNEL_DONE = "tracking_done"
    const val NOTIFICATION_ID_PROGRESS = 1001
    const val NOTIFICATION_ID_GOAL = 1002

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val progressChannel = NotificationChannel(
            CHANNEL_PROGRESS,
            context.getString(R.string.notif_channel_progress_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notif_channel_progress_desc)
            setShowBadge(false)
        }

        val goalChannel = NotificationChannel(
            CHANNEL_GOAL,
            context.getString(R.string.notif_channel_goal_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notif_channel_goal_desc)
        }

        val doneChannel = NotificationChannel(
            CHANNEL_DONE,
            context.getString(R.string.notif_channel_done_name),
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = context.getString(R.string.notif_channel_done_desc)
            setShowBadge(false)
        }

        manager.createNotificationChannel(progressChannel)
        manager.createNotificationChannel(goalChannel)
        manager.createNotificationChannel(doneChannel)
    }

    fun buildProgressNotification(
        context: Context,
        state: TrechoState,
        nowMs: Long = System.currentTimeMillis()
    ): Notification {
        ensureChannels(context)
        val nf = NumberFormat.getIntegerInstance(Locale.getDefault())

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val active = state.activeEmergency?.takeIf { it.isActive(nowMs) }
        val text = when {
            state.isRestDayToday -> {
                context.getString(R.string.notif_progress_rest_day)
            }
            active != null -> {
                val secs = active.remainingSeconds(nowMs)
                val mmss = String.format(Locale.getDefault(), "%d:%02d", secs / 60, secs % 60)
                context.getString(R.string.notif_progress_moment, active.appLabel, mmss)
            }
            state.isGoalMet -> {
                context.resources.getQuantityString(
                    R.plurals.notif_progress_done,
                    state.stepsToday,
                    nf.format(state.stepsToday)
                )
            }
            else -> {
                context.resources.getQuantityString(
                    R.plurals.notif_progress_locked,
                    state.remainingWalkMinutes,
                    state.remainingWalkMinutes,
                    nf.format(state.stepsToday),
                    nf.format(state.dailyGoal)
                )
            }
        }

        val channel = if (isDoneForToday(state, nowMs)) {
            CHANNEL_DONE
        } else {
            CHANNEL_PROGRESS
        }

        return NotificationCompat.Builder(context, channel)
            .setSmallIcon(android.R.drawable.ic_menu_directions)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setPriority(
                if (channel == CHANNEL_DONE) NotificationCompat.PRIORITY_MIN
                else NotificationCompat.PRIORITY_LOW
            )
            .setContentIntent(pendingIntent)
            .build()
    }

    fun updateProgressIfPossible(
        context: Context,
        state: TrechoState,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (!canPostNotifications(context)) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val done = isDoneForToday(state, nowMs)
        // Android 14+ lets people swipe the service notification away. Once today's walk is done,
        // a swipe means "leave me be": every later step would otherwise post it right back. So when
        // done, only refresh it if it is still showing; it returns by itself once there is
        // something to say again (new day, a moment) or the service restarts.
        if (done && manager.activeNotifications.none { it.id == NOTIFICATION_ID_PROGRESS }) return
        manager.notify(NOTIFICATION_ID_PROGRESS, buildProgressNotification(context, state, nowMs))
    }

    private fun isDoneForToday(state: TrechoState, nowMs: Long): Boolean =
        state.activeEmergency?.takeIf { it.isActive(nowMs) } == null &&
            (state.isGoalMet || state.isRestDayToday)

    fun notifyGoalReached(context: Context) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context,
            1,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_GOAL)
            .setSmallIcon(android.R.drawable.ic_menu_directions)
            .setContentTitle(context.getString(R.string.notif_goal_title))
            .setContentText(context.getString(R.string.notif_goal_body))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        manager.notify(NOTIFICATION_ID_GOAL, notification)
    }

    fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }
}
