package org.trecho.app.domain

import java.time.LocalDate
import kotlin.math.max
import kotlin.math.roundToInt

data class EmergencyUnlock(
    val id: Long = 0L,
    val logicalDate: LocalDate,
    val packageName: String,
    val appLabel: String,
    val startedAtMs: Long,
    val durationMinutes: Int,
    val note: String?
)

data class DailyRecord(
    val logicalDate: LocalDate,
    val steps: Int,
    val goal: Int,
    val goalMetAtMs: Long? = null,
    val isRestDay: Boolean = false,
    val emergencies: List<EmergencyUnlock> = emptyList(),
    val wentBackCount: Int = 0
) {
    val isMet: Boolean get() = steps >= goal
}

data class ActiveEmergency(
    val packageName: String,
    val appLabel: String,
    val expiresAtMs: Long
) {
    fun remainingSeconds(nowMs: Long): Long = max(0L, (expiresAtMs - nowMs) / 1000L)
    fun isActive(nowMs: Long): Boolean = nowMs < expiresAtMs
}

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val isChatApp: Boolean,
    val isSuggested: Boolean = false,
    val priorityBucket: Int = 1 // 0 = suggested distractions, 1 = normal, 2 = system utilities
)

data class ActiveSessionBreak(
    val startSteps: Int,
    val targetSteps: Int = TrechoState.SESSION_BREAK_STEPS,
    val triggeredAtMs: Long
) {
    fun stepsDone(currentStepsToday: Int): Int = (currentStepsToday - startSteps).coerceAtLeast(0)
    fun remainingSteps(currentStepsToday: Int): Int = (targetSteps - stepsDone(currentStepsToday)).coerceAtLeast(0)
    fun progressFraction(currentStepsToday: Int): Float =
        if (targetSteps <= 0) 1f else (stepsDone(currentStepsToday).toFloat() / targetSteps).coerceIn(0f, 1f)
    fun isComplete(currentStepsToday: Int): Boolean = stepsDone(currentStepsToday) >= targetSteps

    companion object {
        /**
         * A break belongs to the logical day it was triggered on. One carried past the day reset
         * (or saved before breaks remembered their day, or counted from more steps than today
         * has) would compare yesterday's start against today's count and sit at 0 forever.
         */
        fun isStale(breakDate: LocalDate?, startSteps: Int, today: LocalDate, persistedStepsToday: Int): Boolean =
            breakDate != today || startSteps > persistedStepsToday
    }
}

data class TrechoState(
    val logicalDate: LocalDate = LocalDate.now(),
    val stepsToday: Int = 0,
    val dailyGoal: Int = DEFAULT_DAILY_GOAL,
    val resetHour: Int = DEFAULT_RESET_HOUR,
    val sessionBreakMinutes: Int = DEFAULT_SESSION_BREAK_MINUTES,
    val activeSessionBreak: ActiveSessionBreak? = null,
    val restDaysThisMonth: Int = 0,
    val onboardingCompleted: Boolean = false,
    val blockedPackages: Set<String> = emptySet(),
    val history: List<DailyRecord> = emptyList(),
    val activeEmergency: ActiveEmergency? = null,
    val isRestDayToday: Boolean = false,
    val useDynamicColor: Boolean = false,
    val showSevenDayStreakPrompt: Boolean = false,
    val hasHardwareStepSensor: Boolean = true
) {
    val isGoalMet: Boolean get() = stepsToday >= dailyGoal
    val isFreeToday: Boolean get() = isGoalMet || isRestDayToday
    val isPauseRequiredNow: Boolean get() = !isRestDayToday && (!isGoalMet || activeSessionBreak != null)
    val remainingSteps: Int get() = max(0, dailyGoal - stepsToday)
    val remainingWalkMinutes: Int get() = stepsToWalkMinutes(remainingSteps)
    val progressFraction: Float get() = if (dailyGoal <= 0) 1f else (stepsToday.toFloat() / dailyGoal).coerceIn(0f, 1f)

    companion object {
        const val DEFAULT_DAILY_GOAL = 2000
        const val MIN_DAILY_GOAL = 500
        const val MAX_DAILY_GOAL = 50000
        const val DEFAULT_RESET_HOUR = 4
        const val DEFAULT_SESSION_BREAK_MINUTES = 0
        const val SESSION_BREAK_STEPS = 250
    }
}

/**
 * Rough everyday walking pace (~110 steps/min) to turn abstract step counts
 * into friendly walk-time estimates ("~10 min walk").
 */
fun stepsToWalkMinutes(steps: Int): Int {
    if (steps <= 0) return 0
    return max(1, (steps / 110.0).roundToInt())
}

/**
 * The prolonged-use break is for sitting still with an app, not for using one while walking:
 * any check interval with real walking restarts the clock, so only stillness adds up.
 */
object StillnessClock {
    /** Steps within one check interval (≤ 30 s) that count as walking, not shuffling around. */
    const val WALKING_STEPS_PER_CHECK = 15

    fun stillSince(previousStillSinceMs: Long, previousSteps: Int, stepsNow: Int, nowMs: Long): Long =
        if (stepsNow - previousSteps >= WALKING_STEPS_PER_CHECK) nowMs else previousStillSinceMs
}
