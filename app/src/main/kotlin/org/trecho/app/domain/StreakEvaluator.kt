package org.trecho.app.domain

import java.time.LocalDate

object StreakEvaluator {
    const val STREAK_DAYS_REQUIRED = 7

    /**
     * Returns true when there are 7 consecutive met logical days ending today (or yesterday),
     * and we haven't already shown/dismissed a prompt within the last 7 days.
     */
    fun shouldSuggestGoalIncrease(
        recordsByDate: Map<LocalDate, DailyRecord>,
        today: LocalDate,
        lastPromptDate: LocalDate?
    ): Boolean {
        val anchorDate = when {
            recordsByDate[today]?.isMet == true -> today
            recordsByDate[today.minusDays(1)]?.isMet == true -> today.minusDays(1)
            else -> return false
        }

        if (lastPromptDate != null && !anchorDate.isAfter(lastPromptDate.plusDays((STREAK_DAYS_REQUIRED - 1).toLong()))) {
            return false
        }

        for (offset in 0 until STREAK_DAYS_REQUIRED) {
            val day = anchorDate.minusDays(offset.toLong())
            val record = recordsByDate[day] ?: return false
            if (!record.isMet) return false
        }
        return true
    }
}
