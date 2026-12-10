package org.trecho.app.domain

import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlin.math.PI
import kotlin.math.cos

/**
 * 100% offline solar & lunar calculator (zero internet, zero GPS).
 * Estimates natural daylight window, time-of-day lighting phase, and synodic moon phase
 * purely from the device's local date and clock.
 */
object CelestialCalculator {

    // Known astronomical new moon reference: 2024-01-11
    private val REFERENCE_NEW_MOON = LocalDate.of(2024, 1, 11)
    private const val SYNODIC_MONTH_DAYS = 29.530588

    /**
     * Lunar illumination fraction in [0.0, 1.0]:
     * 0.0 = new moon, 0.5 = quarter moon, 1.0 = full moon.
     */
    fun moonPhaseFraction(date: LocalDate): Float {
        val daysSince = ChronoUnit.DAYS.between(REFERENCE_NEW_MOON, date).toDouble()
        val cycle = ((daysSince % SYNODIC_MONTH_DAYS) + SYNODIC_MONTH_DAYS) % SYNODIC_MONTH_DAYS
        val angle = (cycle / SYNODIC_MONTH_DAYS) * 2.0 * PI
        // Convert cycle angle to illuminated fraction (0 at new, 1 at full)
        return ((1.0 - cos(angle)) * 0.5).toFloat().coerceIn(0f, 1f)
    }

    /**
     * True if the moon is waxing (first half of lunar cycle), used to orient the crescent curve.
     */
    fun isMoonWaxing(date: LocalDate): Boolean {
        val daysSince = ChronoUnit.DAYS.between(REFERENCE_NEW_MOON, date).toDouble()
        val cycle = ((daysSince % SYNODIC_MONTH_DAYS) + SYNODIC_MONTH_DAYS) % SYNODIC_MONTH_DAYS
        return cycle < (SYNODIC_MONTH_DAYS * 0.5)
    }

    /**
     * Smooth real-sky time-of-day bucket from local wall clock.
     */
    fun timeOfDayFor(time: LocalTime): SceneTimeOfDay {
        val minutes = time.hour * 60 + time.minute
        return when {
            minutes in (5 * 60 + 15) until (7 * 60 + 15) -> SceneTimeOfDay.DAWN
            minutes in (7 * 60 + 15) until (11 * 60 + 30) -> SceneTimeOfDay.MORNING
            minutes in (11 * 60 + 30) until (16 * 60 + 15) -> SceneTimeOfDay.MIDDAY
            minutes in (16 * 60 + 15) until (18 * 60 + 45) -> SceneTimeOfDay.GOLDEN_HOUR
            else -> SceneTimeOfDay.TWILIGHT_NIGHT
        }
    }
}
