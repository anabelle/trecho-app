package org.trecho.app.domain

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

object LogicalDayClock {
    /**
     * Computes the logical calendar date for a given moment and configurable reset hour (0..6).
     * For example, with resetHour = 4, Tuesday at 02:30 still belongs to Monday.
     */
    fun logicalDateFor(dateTime: ZonedDateTime, resetHour: Int): LocalDate {
        val safeResetHour = resetHour.coerceIn(0, 6)
        return if (dateTime.hour < safeResetHour) {
            dateTime.toLocalDate().minusDays(1)
        } else {
            dateTime.toLocalDate()
        }
    }

    fun today(resetHour: Int, zoneId: ZoneId = ZoneId.systemDefault()): LocalDate {
        return logicalDateFor(ZonedDateTime.now(zoneId), resetHour)
    }
}
