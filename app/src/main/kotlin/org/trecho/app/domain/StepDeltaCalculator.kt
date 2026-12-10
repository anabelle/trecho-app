package org.trecho.app.domain

import java.time.LocalDate

data class StepSensorSnapshot(
    val logicalDate: LocalDate,
    val accumulatedStepsToday: Int,
    val lastRawSensorCounter: Long?
)

data class StepUpdateResult(
    val nextSnapshot: StepSensorSnapshot,
    val closedPreviousDay: Pair<LocalDate, Int>? = null
)

/**
 * Pure step-delta engine for Android's TYPE_STEP_COUNTER (cumulative since boot).
 * Handles first-run baseline, device reboots mid-day, logical day rollovers,
 * and backward timezone shifts without ever losing progress or going negative.
 */
object StepDeltaCalculator {
    fun onRawSensorReading(
        previous: StepSensorSnapshot?,
        currentLogicalDate: LocalDate,
        rawCounter: Long
    ): StepUpdateResult {
        val safeRaw = rawCounter.coerceAtLeast(0L)

        // First ever reading: establish baseline at 0 steps today
        if (previous == null) {
            return StepUpdateResult(
                nextSnapshot = StepSensorSnapshot(
                    logicalDate = currentLogicalDate,
                    accumulatedStepsToday = 0,
                    lastRawSensorCounter = safeRaw
                )
            )
        }

        // Day moved forward (logical day rollover)
        if (currentLogicalDate.isAfter(previous.logicalDate)) {
            return StepUpdateResult(
                nextSnapshot = StepSensorSnapshot(
                    logicalDate = currentLogicalDate,
                    accumulatedStepsToday = 0,
                    lastRawSensorCounter = safeRaw
                ),
                closedPreviousDay = previous.logicalDate to previous.accumulatedStepsToday
            )
        }

        // Backward timezone shift: keep logical day & accumulated steps intact, just advance baseline
        if (currentLogicalDate.isBefore(previous.logicalDate)) {
            return StepUpdateResult(
                nextSnapshot = previous.copy(lastRawSensorCounter = safeRaw)
            )
        }

        val lastRaw = previous.lastRawSensorCounter
        if (lastRaw == null) {
            return StepUpdateResult(
                nextSnapshot = previous.copy(lastRawSensorCounter = safeRaw)
            )
        }

        val delta = if (safeRaw < lastRaw) {
            // Device rebooted since last reading: raw counter reset to 0 on boot
            safeRaw
        } else {
            safeRaw - lastRaw
        }

        val nextSteps = (previous.accumulatedStepsToday.toLong() + delta)
            .coerceAtMost(Int.MAX_VALUE.toLong())
            .toInt()

        return StepUpdateResult(
            nextSnapshot = previous.copy(
                accumulatedStepsToday = nextSteps,
                lastRawSensorCounter = safeRaw
            )
        )
    }
}
