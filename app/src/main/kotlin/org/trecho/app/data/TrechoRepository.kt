package org.trecho.app.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.trecho.app.domain.ActiveEmergency
import org.trecho.app.domain.ActiveSessionBreak
import org.trecho.app.domain.DailyRecord
import org.trecho.app.domain.EmergencyUnlock
import org.trecho.app.domain.LogicalDayClock
import org.trecho.app.domain.StepDeltaCalculator
import org.trecho.app.domain.StepSensorSnapshot
import org.trecho.app.domain.StreakEvaluator
import org.trecho.app.domain.TrechoState
import org.trecho.app.service.TrechoNotifications
import java.time.LocalDate
import java.time.YearMonth

class TrechoRepository(private val appContext: Context) {

    private val db = TrechoDatabase(appContext)
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()
    private var livePendingSteps: Int = 0
    private var livePendingUpdatedAtMs: Long = 0L

    private val hasStepSensor: Boolean = run {
        val sm = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        sm?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null
    }

    private val _state = MutableStateFlow(TrechoState(hasHardwareStepSensor = hasStepSensor))
    val state: StateFlow<TrechoState> = _state.asStateFlow()

    init {
        refreshState()
    }

    fun refreshState(nowMs: Long = System.currentTimeMillis()): TrechoState = synchronized(lock) {
        val resetHour = prefs.getInt(KEY_RESET_HOUR, TrechoState.DEFAULT_RESET_HOUR).coerceIn(0, 6)
        val today = LogicalDayClock.today(resetHour)
        ensureLogicalDayLocked(today, nowMs)
        emitCurrentStateLocked(today, nowMs)
    }

    fun onRawStepSensorReading(rawCounter: Long, nowMs: Long = System.currentTimeMillis()) = synchronized(lock) {
        val resetHour = prefs.getInt(KEY_RESET_HOUR, TrechoState.DEFAULT_RESET_HOUR).coerceIn(0, 6)
        val today = LogicalDayClock.today(resetHour)
        val goal = prefs.getInt(KEY_DAILY_GOAL, TrechoState.DEFAULT_DAILY_GOAL)
        val prevSnapshot = readSensorSnapshotLocked()

        val wasGoalMetBefore = prevSnapshot != null &&
            prevSnapshot.logicalDate == today &&
            prevSnapshot.accumulatedStepsToday >= goal
        val prevStepsToday = prevSnapshot?.takeIf { it.logicalDate == today }?.accumulatedStepsToday ?: 0

        val update = StepDeltaCalculator.onRawSensorReading(prevSnapshot, today, rawCounter)

        if (update.closedPreviousDay != null) {
            val (prevDate, prevSteps) = update.closedPreviousDay
            val existing = db.getDailyRecord(prevDate)
            db.upsertDailyRecord(
                date = prevDate,
                steps = prevSteps,
                goal = existing?.goal ?: goal,
                goalMetAtMs = existing?.goalMetAtMs,
                isRestDay = existing?.isRestDay == true
            )
            clearActiveEmergencyLocked()
            clearActiveSessionBreakLocked()
            livePendingSteps = 0
            livePendingUpdatedAtMs = 0L
        }

        val next = update.nextSnapshot
        // Reconcile transient step-detector previews with confirmed hardware counter delta (zero backward flicker)
        val confirmedDelta = (next.accumulatedStepsToday - prevStepsToday).coerceAtLeast(0)
        if (confirmedDelta > 0) {
            livePendingSteps = (livePendingSteps - confirmedDelta).coerceAtLeast(0)
            if (livePendingSteps == 0) {
                livePendingUpdatedAtMs = 0L
            }
        }
        writeSensorSnapshotLocked(next)

        val existingToday = db.getDailyRecord(next.logicalDate)
        val metAt = existingToday?.goalMetAtMs ?: if (next.accumulatedStepsToday >= goal) nowMs else null
        db.upsertDailyRecord(
            date = next.logicalDate,
            steps = next.accumulatedStepsToday,
            goal = goal,
            goalMetAtMs = metAt,
            isRestDay = existingToday?.isRestDay == true
        )

        if (!wasGoalMetBefore && next.accumulatedStepsToday >= goal && existingToday?.isRestDay != true) {
            clearActiveEmergencyLocked()
            notifyGoalReachedOnceLocked(next.logicalDate)
        }

        val newState = emitCurrentStateLocked(next.logicalDate, nowMs)
        TrechoNotifications.updateProgressIfPossible(appContext, newState, nowMs)
    }

    /**
     * Immediate transient step preview from [Sensor.TYPE_STEP_DETECTOR] while the user is actively
     * watching the Home or Lock screen. Reconciled and cleared on the next [onRawStepSensorReading].
     */
    fun onLiveStepDetected(nowMs: Long = System.currentTimeMillis()) = synchronized(lock) {
        val resetHour = prefs.getInt(KEY_RESET_HOUR, TrechoState.DEFAULT_RESET_HOUR).coerceIn(0, 6)
        val today = LogicalDayClock.today(resetHour)
        ensureLogicalDayLocked(today, nowMs)

        val persisted = prefs.getInt(KEY_STEPS_TODAY, 0)
        val goal = prefs.getInt(KEY_DAILY_GOAL, TrechoState.DEFAULT_DAILY_GOAL)
        val activeBreak = readActiveSessionBreakLocked(persisted)
        val nextPending = (livePendingSteps + 1).coerceAtMost(15)
        // Wait for confirmed hardware counter to cross the final unlock threshold (avoids flicker)
        val unlockTarget = when {
            persisted < goal -> goal
            activeBreak != null -> activeBreak.startSteps + activeBreak.targetSteps
            else -> null
        }
        livePendingSteps = if (unlockTarget != null && persisted < unlockTarget && persisted + nextPending >= unlockTarget) {
            (unlockTarget - 1 - persisted).coerceAtLeast(0)
        } else {
            nextPending
        }
        livePendingUpdatedAtMs = nowMs
        emitCurrentStateLocked(today, nowMs)
    }

    fun clearLivePendingSteps(nowMs: Long = System.currentTimeMillis()) = synchronized(lock) {
        if (livePendingSteps == 0) return@synchronized
        livePendingSteps = 0
        livePendingUpdatedAtMs = 0L
        val resetHour = prefs.getInt(KEY_RESET_HOUR, TrechoState.DEFAULT_RESET_HOUR).coerceIn(0, 6)
        val today = LogicalDayClock.today(resetHour)
        emitCurrentStateLocked(today, nowMs)
    }

    fun addSimulatedSteps(delta: Int, nowMs: Long = System.currentTimeMillis()) = synchronized(lock) {
        if (delta <= 0) return@synchronized
        livePendingSteps = 0
        livePendingUpdatedAtMs = 0L
        val resetHour = prefs.getInt(KEY_RESET_HOUR, TrechoState.DEFAULT_RESET_HOUR).coerceIn(0, 6)
        val today = LogicalDayClock.today(resetHour)
        ensureLogicalDayLocked(today, nowMs)

        val goal = prefs.getInt(KEY_DAILY_GOAL, TrechoState.DEFAULT_DAILY_GOAL)
        val currentSteps = prefs.getInt(KEY_STEPS_TODAY, 0)
        val wasMet = currentSteps >= goal
        val nextSteps = currentSteps + delta

        prefs.edit().putInt(KEY_STEPS_TODAY, nextSteps).apply()
        val existing = db.getDailyRecord(today)
        val metAt = existing?.goalMetAtMs ?: if (nextSteps >= goal) nowMs else null
        db.upsertDailyRecord(today, nextSteps, goal, metAt, existing?.isRestDay == true)

        if (!wasMet && nextSteps >= goal && existing?.isRestDay != true) {
            clearActiveEmergencyLocked()
            notifyGoalReachedOnceLocked(today)
        }

        val newState = emitCurrentStateLocked(today, nowMs)
        TrechoNotifications.updateProgressIfPossible(appContext, newState, nowMs)
    }

    fun simulateSensorReboot(nowMs: Long = System.currentTimeMillis()) = synchronized(lock) {
        // Pretend the device rebooted: raw counter jumped from a high value to 0 + 50 new steps
        val resetHour = prefs.getInt(KEY_RESET_HOUR, TrechoState.DEFAULT_RESET_HOUR).coerceIn(0, 6)
        val today = LogicalDayClock.today(resetHour)
        ensureLogicalDayLocked(today, nowMs)
        val currentSteps = prefs.getInt(KEY_STEPS_TODAY, 0)
        writeSensorSnapshotLocked(StepSensorSnapshot(today, currentSteps, 10_000L))
        onRawStepSensorReading(50L, nowMs)
    }

    fun simulateNextDay(nowMs: Long = System.currentTimeMillis()) = synchronized(lock) {
        val resetHour = prefs.getInt(KEY_RESET_HOUR, TrechoState.DEFAULT_RESET_HOUR).coerceIn(0, 6)
        val today = LogicalDayClock.today(resetHour)
        val goal = prefs.getInt(KEY_DAILY_GOAL, TrechoState.DEFAULT_DAILY_GOAL)
        val stepsToday = prefs.getInt(KEY_STEPS_TODAY, 0)

        // Archive current today's steps into yesterday so user sees the history update cleanly
        val yesterday = today.minusDays(1)
        val metAt = if (stepsToday >= goal) nowMs - 3_600_000L else null
        db.upsertDailyRecord(yesterday, stepsToday, goal, metAt)

        // Reset today to 0 steps
        prefs.edit()
            .putString(KEY_LOGICAL_DATE, today.toString())
            .putInt(KEY_STEPS_TODAY, 0)
            .remove(KEY_LAST_GOAL_NOTIFIED_DATE)
            .apply()
        db.upsertDailyRecord(today, 0, goal, null)
        clearActiveEmergencyLocked()

        val newState = emitCurrentStateLocked(today, nowMs)
        TrechoNotifications.updateProgressIfPossible(appContext, newState, nowMs)
    }

    fun simulateSevenDayStreak(nowMs: Long = System.currentTimeMillis()) = synchronized(lock) {
        val resetHour = prefs.getInt(KEY_RESET_HOUR, TrechoState.DEFAULT_RESET_HOUR).coerceIn(0, 6)
        val today = LogicalDayClock.today(resetHour)
        val goal = prefs.getInt(KEY_DAILY_GOAL, TrechoState.DEFAULT_DAILY_GOAL)
        for (offset in 1L..7L) {
            val d = today.minusDays(offset)
            db.upsertDailyRecord(d, goal + 250, goal, nowMs - offset * 86_400_000L)
        }
        prefs.edit().remove(KEY_LAST_STREAK_PROMPT_DATE).apply()
        emitCurrentStateLocked(today, nowMs)
    }

    fun setDailyGoal(newGoal: Int, nowMs: Long = System.currentTimeMillis()) = synchronized(lock) {
        val clamped = newGoal.coerceIn(TrechoState.MIN_DAILY_GOAL, TrechoState.MAX_DAILY_GOAL)
        val resetHour = prefs.getInt(KEY_RESET_HOUR, TrechoState.DEFAULT_RESET_HOUR).coerceIn(0, 6)
        val today = LogicalDayClock.today(resetHour)
        ensureLogicalDayLocked(today, nowMs)

        val stepsToday = prefs.getInt(KEY_STEPS_TODAY, 0)
        prefs.edit().putInt(KEY_DAILY_GOAL, clamped).apply()

        val existing = db.getDailyRecord(today)
        val metAt = if (stepsToday >= clamped) existing?.goalMetAtMs ?: nowMs else null
        db.upsertDailyRecord(today, stepsToday, clamped, metAt, existing?.isRestDay == true)
        if (stepsToday >= clamped) {
            clearActiveEmergencyLocked()
        }

        val newState = emitCurrentStateLocked(today, nowMs)
        TrechoNotifications.updateProgressIfPossible(appContext, newState, nowMs)
    }

    fun setResetHour(hour: Int, nowMs: Long = System.currentTimeMillis()) = synchronized(lock) {
        val clamped = hour.coerceIn(0, 6)
        prefs.edit().putInt(KEY_RESET_HOUR, clamped).apply()
        val today = LogicalDayClock.today(clamped)
        ensureLogicalDayLocked(today, nowMs)
        emitCurrentStateLocked(today, nowMs)
    }

    fun setAppBlocked(packageName: String, blocked: Boolean, nowMs: Long = System.currentTimeMillis()) = synchronized(lock) {
        db.setAppBlocked(packageName, blocked, nowMs)
        val resetHour = prefs.getInt(KEY_RESET_HOUR, TrechoState.DEFAULT_RESET_HOUR).coerceIn(0, 6)
        val today = LogicalDayClock.today(resetHour)
        emitCurrentStateLocked(today, nowMs)
    }

    fun completeOnboarding(nowMs: Long = System.currentTimeMillis()) = synchronized(lock) {
        prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETED, true).apply()
        val resetHour = prefs.getInt(KEY_RESET_HOUR, TrechoState.DEFAULT_RESET_HOUR).coerceIn(0, 6)
        val today = LogicalDayClock.today(resetHour)
        emitCurrentStateLocked(today, nowMs)
    }

    fun respondToStreakPrompt(raiseGoal: Boolean, nowMs: Long = System.currentTimeMillis()) = synchronized(lock) {
        val resetHour = prefs.getInt(KEY_RESET_HOUR, TrechoState.DEFAULT_RESET_HOUR).coerceIn(0, 6)
        val today = LogicalDayClock.today(resetHour)
        prefs.edit().putString(KEY_LAST_STREAK_PROMPT_DATE, today.toString()).apply()
        if (raiseGoal) {
            val current = prefs.getInt(KEY_DAILY_GOAL, TrechoState.DEFAULT_DAILY_GOAL)
            setDailyGoal(current + 500, nowMs)
        } else {
            emitCurrentStateLocked(today, nowMs)
        }
    }

    fun grantEmergencyUnlock(
        packageName: String,
        appLabel: String,
        durationMinutes: Int,
        note: String?,
        nowMs: Long = System.currentTimeMillis()
    ) = synchronized(lock) {
        val resetHour = prefs.getInt(KEY_RESET_HOUR, TrechoState.DEFAULT_RESET_HOUR).coerceIn(0, 6)
        val today = LogicalDayClock.today(resetHour)
        ensureLogicalDayLocked(today, nowMs)

        val safeMinutes = if (durationMinutes == 15) 15 else 5
        val expiresAt = nowMs + safeMinutes * 60_000L

        db.insertEmergency(
            EmergencyUnlock(
                logicalDate = today,
                packageName = packageName,
                appLabel = appLabel,
                startedAtMs = nowMs,
                durationMinutes = safeMinutes,
                note = note?.trim()?.takeIf { it.isNotEmpty() }
            )
        )

        prefs.edit()
            .putString(KEY_ACTIVE_EMERGENCY_PKG, packageName)
            .putString(KEY_ACTIVE_EMERGENCY_LABEL, appLabel)
            .putLong(KEY_ACTIVE_EMERGENCY_UNTIL, expiresAt)
            .apply()

        val newState = emitCurrentStateLocked(today, nowMs)
        TrechoNotifications.updateProgressIfPossible(appContext, newState, nowMs)
    }

    /** The person chose «Volver» on the pause. Counted locally for the diary; nothing else changes. */
    fun recordWentBack(nowMs: Long = System.currentTimeMillis()) = synchronized(lock) {
        val resetHour = prefs.getInt(KEY_RESET_HOUR, TrechoState.DEFAULT_RESET_HOUR).coerceIn(0, 6)
        val today = LogicalDayClock.today(resetHour)
        ensureLogicalDayLocked(today, nowMs)
        db.incrementWentBack(today)
        emitCurrentStateLocked(today, nowMs)
    }

    fun cancelActiveEmergency(nowMs: Long = System.currentTimeMillis()) = synchronized(lock) {
        clearActiveEmergencyLocked()
        val resetHour = prefs.getInt(KEY_RESET_HOUR, TrechoState.DEFAULT_RESET_HOUR).coerceIn(0, 6)
        val today = LogicalDayClock.today(resetHour)
        val newState = emitCurrentStateLocked(today, nowMs)
        TrechoNotifications.updateProgressIfPossible(appContext, newState, nowMs)
    }

    fun setUseDynamicColor(enabled: Boolean, nowMs: Long = System.currentTimeMillis()) = synchronized(lock) {
        prefs.edit().putBoolean(KEY_USE_DYNAMIC_COLOR, enabled).apply()
        val resetHour = prefs.getInt(KEY_RESET_HOUR, TrechoState.DEFAULT_RESET_HOUR).coerceIn(0, 6)
        val today = LogicalDayClock.today(resetHour)
        emitCurrentStateLocked(today, nowMs)
    }

    fun setRestDayToday(restDay: Boolean, nowMs: Long = System.currentTimeMillis()) = synchronized(lock) {
        val resetHour = prefs.getInt(KEY_RESET_HOUR, TrechoState.DEFAULT_RESET_HOUR).coerceIn(0, 6)
        val today = LogicalDayClock.today(resetHour)
        ensureLogicalDayLocked(today, nowMs)

        val goal = prefs.getInt(KEY_DAILY_GOAL, TrechoState.DEFAULT_DAILY_GOAL)
        val stepsToday = prefs.getInt(KEY_STEPS_TODAY, 0)
        val existing = db.getDailyRecord(today)
        db.upsertDailyRecord(today, stepsToday, goal, existing?.goalMetAtMs, isRestDay = restDay)
        if (restDay) {
            clearActiveEmergencyLocked()
            clearActiveSessionBreakLocked()
        }

        val newState = emitCurrentStateLocked(today, nowMs)
        TrechoNotifications.updateProgressIfPossible(appContext, newState, nowMs)
    }

    fun setSessionBreakMinutes(minutes: Int, nowMs: Long = System.currentTimeMillis()) = synchronized(lock) {
        val safeMinutes = when {
            minutes <= 0 -> 0
            else -> minutes.coerceIn(10, 120)
        }
        prefs.edit().putInt(KEY_SESSION_BREAK_MINUTES, safeMinutes).apply()
        if (safeMinutes == 0) {
            clearActiveSessionBreakLocked()
        }
        val resetHour = prefs.getInt(KEY_RESET_HOUR, TrechoState.DEFAULT_RESET_HOUR).coerceIn(0, 6)
        val today = LogicalDayClock.today(resetHour)
        emitCurrentStateLocked(today, nowMs)
    }

    fun triggerSessionBreak(nowMs: Long = System.currentTimeMillis()) = synchronized(lock) {
        val resetHour = prefs.getInt(KEY_RESET_HOUR, TrechoState.DEFAULT_RESET_HOUR).coerceIn(0, 6)
        val today = LogicalDayClock.today(resetHour)
        ensureLogicalDayLocked(today, nowMs)
        val currentSteps = prefs.getInt(KEY_STEPS_TODAY, 0)
        prefs.edit()
            .putInt(KEY_SESSION_BREAK_START_STEPS, currentSteps)
            .putLong(KEY_SESSION_BREAK_TRIGGERED_AT, nowMs)
            .putString(KEY_SESSION_BREAK_DATE, today.toString())
            .apply()
        emitCurrentStateLocked(today, nowMs)
    }

    fun clearSessionBreak(nowMs: Long = System.currentTimeMillis()) = synchronized(lock) {
        clearActiveSessionBreakLocked()
        val resetHour = prefs.getInt(KEY_RESET_HOUR, TrechoState.DEFAULT_RESET_HOUR).coerceIn(0, 6)
        val today = LogicalDayClock.today(resetHour)
        emitCurrentStateLocked(today, nowMs)
    }

    fun shouldPausePackage(packageName: String, nowMs: Long = System.currentTimeMillis()): Boolean = synchronized(lock) {
        val current = refreshState(nowMs)
        if (current.isRestDayToday) return@synchronized false
        if (packageName !in current.blockedPackages) return@synchronized false
        if (current.isGoalMet && current.activeSessionBreak == null) return@synchronized false
        val active = current.activeEmergency
        if (active != null && active.packageName == packageName && active.isActive(nowMs)) {
            return@synchronized false
        }
        true
    }

    private fun ensureLogicalDayLocked(today: LocalDate, nowMs: Long) {
        val savedDateStr = prefs.getString(KEY_LOGICAL_DATE, null)
        val goal = prefs.getInt(KEY_DAILY_GOAL, TrechoState.DEFAULT_DAILY_GOAL)
        if (savedDateStr == null) {
            prefs.edit()
                .putString(KEY_LOGICAL_DATE, today.toString())
                .putInt(KEY_STEPS_TODAY, 0)
                .apply()
            db.upsertDailyRecord(today, 0, goal, null)
            return
        }

        val savedDate = runCatching { LocalDate.parse(savedDateStr) }.getOrDefault(today)
        if (today.isAfter(savedDate)) {
            val prevSteps = prefs.getInt(KEY_STEPS_TODAY, 0)
            val prevRec = db.getDailyRecord(savedDate)
            db.upsertDailyRecord(savedDate, prevSteps, prevRec?.goal ?: goal, prevRec?.goalMetAtMs)

            prefs.edit()
                .putString(KEY_LOGICAL_DATE, today.toString())
                .putInt(KEY_STEPS_TODAY, 0)
                .apply()
            db.upsertDailyRecord(today, 0, goal, null)
            clearActiveEmergencyLocked()
            clearActiveSessionBreakLocked()
        } else if (today.isBefore(savedDate)) {
            // Reset hour moved later (e.g. 00:00 -> 04:00): restore the active logical day's steps cleanly
            val restoredSteps = db.getDailyRecord(today)?.steps ?: 0
            val extraAfterMidnight = prefs.getInt(KEY_STEPS_TODAY, 0).coerceAtLeast(0)
            val mergedSteps = restoredSteps + extraAfterMidnight
            prefs.edit()
                .putString(KEY_LOGICAL_DATE, today.toString())
                .putInt(KEY_STEPS_TODAY, mergedSteps)
                .apply()
            val existing = db.getDailyRecord(today)
            val metAt = existing?.goalMetAtMs ?: if (mergedSteps >= goal) nowMs else null
            db.upsertDailyRecord(today, mergedSteps, existing?.goal ?: goal, metAt, existing?.isRestDay == true)
        } else if (db.getDailyRecord(savedDate) == null) {
            db.upsertDailyRecord(savedDate, prefs.getInt(KEY_STEPS_TODAY, 0), goal, null)
        }

        // Expire stale emergency automatically
        val expiresAt = prefs.getLong(KEY_ACTIVE_EMERGENCY_UNTIL, 0L)
        if (expiresAt > 0L && nowMs >= expiresAt) {
            clearActiveEmergencyLocked()
        }
    }

    private fun emitCurrentStateLocked(today: LocalDate, nowMs: Long): TrechoState {
        val goal = prefs.getInt(KEY_DAILY_GOAL, TrechoState.DEFAULT_DAILY_GOAL)
        val resetHour = prefs.getInt(KEY_RESET_HOUR, TrechoState.DEFAULT_RESET_HOUR).coerceIn(0, 6)
        val persistedSteps = prefs.getInt(KEY_STEPS_TODAY, 0)
        if (livePendingSteps > 0 && nowMs - livePendingUpdatedAtMs > 12_000L) {
            livePendingSteps = 0
            livePendingUpdatedAtMs = 0L
        }
        val stepsToday = persistedSteps + livePendingSteps
        val onboardingDone = prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false)
        val blocked = db.getBlockedPackages()
        val history = db.getRecentDailyRecords(30)

        val activeEmergency = readActiveEmergencyLocked(nowMs)
        val activeSessionBreak = readActiveSessionBreakLocked(persistedSteps)
        val sessionBreakMinutes = prefs.getInt(
            KEY_SESSION_BREAK_MINUTES,
            TrechoState.DEFAULT_SESSION_BREAK_MINUTES
        ).coerceIn(0, 120)
        val restDaysThisMonth = db.countRestDaysInMonth(YearMonth.from(today))
        val lastPrompt = prefs.getString(KEY_LAST_STREAK_PROMPT_DATE, null)
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

        val byDate = history.associateBy { it.logicalDate }
        val isRestDayToday = byDate[today]?.isRestDay == true
        val shouldSuggest = !isRestDayToday &&
            StreakEvaluator.shouldSuggestGoalIncrease(byDate, today, lastPrompt)

        val next = TrechoState(
            logicalDate = today,
            stepsToday = stepsToday,
            dailyGoal = goal,
            resetHour = resetHour,
            sessionBreakMinutes = sessionBreakMinutes,
            activeSessionBreak = if (isRestDayToday) null else activeSessionBreak,
            restDaysThisMonth = restDaysThisMonth,
            onboardingCompleted = onboardingDone,
            blockedPackages = blocked,
            history = history,
            activeEmergency = activeEmergency,
            isRestDayToday = isRestDayToday,
            useDynamicColor = prefs.getBoolean(KEY_USE_DYNAMIC_COLOR, false),
            showSevenDayStreakPrompt = shouldSuggest,
            hasHardwareStepSensor = hasStepSensor
        )
        _state.value = next
        return next
    }

    private fun readSensorSnapshotLocked(): StepSensorSnapshot? {
        val dateStr = prefs.getString(KEY_LOGICAL_DATE, null) ?: return null
        val date = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: return null
        val steps = prefs.getInt(KEY_STEPS_TODAY, 0)
        val hasRaw = prefs.contains(KEY_LAST_RAW_COUNTER)
        val raw = if (hasRaw) prefs.getLong(KEY_LAST_RAW_COUNTER, 0L) else null
        return StepSensorSnapshot(date, steps, raw)
    }

    private fun writeSensorSnapshotLocked(snapshot: StepSensorSnapshot) {
        val editor = prefs.edit()
            .putString(KEY_LOGICAL_DATE, snapshot.logicalDate.toString())
            .putInt(KEY_STEPS_TODAY, snapshot.accumulatedStepsToday)
        if (snapshot.lastRawSensorCounter != null) {
            editor.putLong(KEY_LAST_RAW_COUNTER, snapshot.lastRawSensorCounter)
        } else {
            editor.remove(KEY_LAST_RAW_COUNTER)
        }
        editor.apply()
    }

    private fun readActiveEmergencyLocked(nowMs: Long): ActiveEmergency? {
        val pkg = prefs.getString(KEY_ACTIVE_EMERGENCY_PKG, null) ?: return null
        val label = prefs.getString(KEY_ACTIVE_EMERGENCY_LABEL, null) ?: pkg
        val until = prefs.getLong(KEY_ACTIVE_EMERGENCY_UNTIL, 0L)
        if (nowMs >= until) {
            clearActiveEmergencyLocked()
            return null
        }
        return ActiveEmergency(pkg, label, until)
    }

    private fun clearActiveEmergencyLocked() {
        prefs.edit()
            .remove(KEY_ACTIVE_EMERGENCY_PKG)
            .remove(KEY_ACTIVE_EMERGENCY_LABEL)
            .remove(KEY_ACTIVE_EMERGENCY_UNTIL)
            .apply()
    }

    private fun readActiveSessionBreakLocked(persistedSteps: Int): ActiveSessionBreak? {
        val triggeredAt = prefs.getLong(KEY_SESSION_BREAK_TRIGGERED_AT, 0L)
        if (triggeredAt <= 0L) return null
        val startSteps = prefs.getInt(KEY_SESSION_BREAK_START_STEPS, 0)
        val breakDate = prefs.getString(KEY_SESSION_BREAK_DATE, null)
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val today = prefs.getString(KEY_LOGICAL_DATE, null)
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (today == null || ActiveSessionBreak.isStale(breakDate, startSteps, today, persistedSteps)) {
            clearActiveSessionBreakLocked()
            return null
        }
        val brk = ActiveSessionBreak(
            startSteps = startSteps,
            targetSteps = TrechoState.SESSION_BREAK_STEPS,
            triggeredAtMs = triggeredAt
        )
        if (brk.isComplete(persistedSteps)) {
            clearActiveSessionBreakLocked()
            return null
        }
        return brk
    }

    private fun clearActiveSessionBreakLocked() {
        prefs.edit()
            .remove(KEY_SESSION_BREAK_START_STEPS)
            .remove(KEY_SESSION_BREAK_TRIGGERED_AT)
            .remove(KEY_SESSION_BREAK_DATE)
            .apply()
    }

    private fun notifyGoalReachedOnceLocked(today: LocalDate) {
        val lastNotified = prefs.getString(KEY_LAST_GOAL_NOTIFIED_DATE, null)
        if (lastNotified == today.toString()) return
        prefs.edit().putString(KEY_LAST_GOAL_NOTIFIED_DATE, today.toString()).apply()
        TrechoNotifications.notifyGoalReached(appContext)
    }

    companion object {
        private const val PREFS_NAME = "trecho_prefs"
        private const val KEY_DAILY_GOAL = "daily_goal"
        private const val KEY_RESET_HOUR = "reset_hour"
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        private const val KEY_LAST_STREAK_PROMPT_DATE = "last_streak_prompt_date"
        private const val KEY_LOGICAL_DATE = "logical_date"
        private const val KEY_STEPS_TODAY = "steps_today"
        private const val KEY_LAST_RAW_COUNTER = "last_raw_counter"
        private const val KEY_ACTIVE_EMERGENCY_PKG = "active_emergency_pkg"
        private const val KEY_ACTIVE_EMERGENCY_LABEL = "active_emergency_label"
        private const val KEY_ACTIVE_EMERGENCY_UNTIL = "active_emergency_until"
        private const val KEY_LAST_GOAL_NOTIFIED_DATE = "last_goal_notified_date"
        private const val KEY_USE_DYNAMIC_COLOR = "use_dynamic_color"
        private const val KEY_SESSION_BREAK_MINUTES = "session_break_minutes"
        private const val KEY_SESSION_BREAK_START_STEPS = "session_break_start_steps"
        private const val KEY_SESSION_BREAK_TRIGGERED_AT = "session_break_triggered_at"
        private const val KEY_SESSION_BREAK_DATE = "session_break_date"
    }
}
