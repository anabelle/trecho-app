package org.trecho.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class DomainLogicTest {

    @Test
    fun logicalDayClock_handlesNightOwlResetHour() {
        val zone = ZoneId.of("America/Bogota")
        val tuesday0230 = ZonedDateTime.of(2026, 12, 8, 2, 30, 0, 0, zone)
        val tuesday0400 = ZonedDateTime.of(2026, 12, 8, 4, 0, 0, 0, zone)

        assertEquals(LocalDate.of(2026, 12, 8), LogicalDayClock.logicalDateFor(tuesday0230, resetHour = 0))
        assertEquals(LocalDate.of(2026, 12, 7), LogicalDayClock.logicalDateFor(tuesday0230, resetHour = 4))
        assertEquals(LocalDate.of(2026, 12, 8), LogicalDayClock.logicalDateFor(tuesday0400, resetHour = 4))
    }

    @Test
    fun stepDeltaCalculator_handlesBaselineIncrementsAndReboot() {
        val day1 = LocalDate.of(2026, 12, 8)

        // Baseline
        val r1 = StepDeltaCalculator.onRawSensorReading(null, day1, 5000L)
        assertEquals(0, r1.nextSnapshot.accumulatedStepsToday)
        assertEquals(5000L, r1.nextSnapshot.lastRawSensorCounter)
        assertNull(r1.closedPreviousDay)

        // Normal walk (+650)
        val r2 = StepDeltaCalculator.onRawSensorReading(r1.nextSnapshot, day1, 5650L)
        assertEquals(650, r2.nextSnapshot.accumulatedStepsToday)
        assertEquals(5650L, r2.nextSnapshot.lastRawSensorCounter)

        // Mid-day reboot: raw sensor resets to 120
        val r3 = StepDeltaCalculator.onRawSensorReading(r2.nextSnapshot, day1, 120L)
        assertEquals(770, r3.nextSnapshot.accumulatedStepsToday)
        assertEquals(120L, r3.nextSnapshot.lastRawSensorCounter)

        // Day rollover to day 2
        val day2 = LocalDate.of(2026, 12, 9)
        val r4 = StepDeltaCalculator.onRawSensorReading(r3.nextSnapshot, day2, 200L)
        assertEquals(0, r4.nextSnapshot.accumulatedStepsToday)
        assertEquals(day1 to 770, r4.closedPreviousDay)
    }

    @Test
    fun stepDeltaCalculator_neverGoesNegativeOnBackwardTimezoneShift() {
        val day2 = LocalDate.of(2026, 12, 9)
        val day1 = LocalDate.of(2026, 12, 8)
        val prev = StepSensorSnapshot(day2, 900, 1000L)

        val result = StepDeltaCalculator.onRawSensorReading(prev, day1, 1050L)
        assertEquals(900, result.nextSnapshot.accumulatedStepsToday)
        assertEquals(day2, result.nextSnapshot.logicalDate)
    }

    @Test
    fun streakEvaluator_triggersOnlyAfterSevenConsecutiveDaysAndRespectsCooldown() {
        val today = LocalDate.of(2026, 12, 8)
        val sixDays = (0L..5L).associate { offset ->
            val d = today.minusDays(offset)
            d to DailyRecord(d, steps = 2100, goal = 2000)
        }
        assertFalse(StreakEvaluator.shouldSuggestGoalIncrease(sixDays, today, null))

        val sevenDays = (0L..6L).associate { offset ->
            val d = today.minusDays(offset)
            d to DailyRecord(d, steps = 2100, goal = 2000)
        }
        assertTrue(StreakEvaluator.shouldSuggestGoalIncrease(sevenDays, today, null))
        assertFalse(StreakEvaluator.shouldSuggestGoalIncrease(sevenDays, today, today.minusDays(3)))
        assertTrue(StreakEvaluator.shouldSuggestGoalIncrease(sevenDays, today, today.minusDays(7)))
    }

    @Test
    fun stepsToWalkMinutes_returnsFriendlyValues() {
        assertEquals(0, stepsToWalkMinutes(0))
        assertEquals(1, stepsToWalkMinutes(50))
        assertEquals(18, stepsToWalkMinutes(2000))
    }

    @Test
    fun protectedApps_prioritizesDistractionsAndDemotesUtilities() {
        val (igSuggested, igBucket) = ProtectedApps.classifyAppPriority("com.instagram.android", -1)
        assertTrue(igSuggested)
        assertEquals(0, igBucket)

        val (gameSuggested, gameBucket) = ProtectedApps.classifyAppPriority("com.some.indie.game", 0) // CATEGORY_GAME = 0
        assertTrue(gameSuggested)
        assertEquals(0, gameBucket)

        val (calcSuggested, calcBucket) = ProtectedApps.classifyAppPriority("com.google.android.calculator", -1)
        assertFalse(calcSuggested)
        assertEquals(2, calcBucket)

        val (waSuggested, waBucket) = ProtectedApps.classifyAppPriority("com.whatsapp", 4) // CATEGORY_SOCIAL = 4
        assertFalse(waSuggested)
        assertEquals(1, waBucket)
    }

    @Test
    fun trechoState_restDayMarksTodayFreeWithoutNeedingSteps() {
        val restState = TrechoState(stepsToday = 0, dailyGoal = 2000, isRestDayToday = true)
        assertFalse(restState.isGoalMet)
        assertTrue(restState.isFreeToday)
        assertFalse(restState.isPauseRequiredNow)
    }

    @Test
    fun dailySceneEngine_isDeterministicAndRespectsCompatibilityGrammar() {
        val date = LocalDate.of(2026, 12, 9)
        val a = DailySceneEngine.composeForDate(date, java.time.LocalTime.of(9, 30))
        val b = DailySceneEngine.composeForDate(date, java.time.LocalTime.of(9, 30))
        assertEquals(a, b)

        // Check 365 consecutive days across day & night: zero forbidden combinations
        val seenBiomes = mutableSetOf<SceneBiome>()
        val seenOutfits = mutableSetOf<WalkerOutfit>()
        for (i in 0L until 365L) {
            val d = LocalDate.of(2026, 1, 1).plusDays(i)
            val dayScene = DailySceneEngine.composeForDate(d, java.time.LocalTime.of(10, 0))
            seenBiomes.add(dayScene.biome)
            seenOutfits.add(dayScene.outfit)
            assertFalse(dayScene.atmosphere == SceneAtmosphere.FIREFLIES)

            val nightScene = DailySceneEngine.composeForDate(d, java.time.LocalTime.of(22, 0))
            assertFalse(ScenicDetail.DISTANT_KITE in nightScene.details)
            assertFalse(ScenicDetail.WARM_SUNBEAMS in nightScene.details)
            assertTrue(nightScene.moonPhaseFraction in 0f..1f)
        }
        assertEquals(SceneBiome.entries.size, seenBiomes.size)
        assertEquals(WalkerOutfit.entries.size, seenOutfits.size)
    }

    @Test
    fun activeSessionBreak_completesAfter250AdditionalSteps() {
        val brk = ActiveSessionBreak(startSteps = 2000, targetSteps = 250, triggeredAtMs = 1000L)
        assertFalse(brk.isComplete(2100))
        assertEquals(150, brk.remainingSteps(2100))
        assertTrue(brk.isComplete(2250))
        assertEquals(1f, brk.progressFraction(2300))
    }

    @Test
    fun activeSessionBreak_fromAnotherDayIsStale() {
        val today = LocalDate.of(2026, 12, 10)
        // Triggered today, counted from today's steps: live
        assertFalse(ActiveSessionBreak.isStale(today, startSteps = 1200, today = today, persistedStepsToday = 1388))
        // Carried over the day reset: yesterday's 3,000 would pin today's progress at 0 forever
        assertTrue(ActiveSessionBreak.isStale(today.minusDays(1), startSteps = 3000, today = today, persistedStepsToday = 1388))
        // Saved by a build that didn't record the day
        assertTrue(ActiveSessionBreak.isStale(null, startSteps = 500, today = today, persistedStepsToday = 1388))
        // Start ahead of today's count can never complete
        assertTrue(ActiveSessionBreak.isStale(today, startSteps = 3000, today = today, persistedStepsToday = 1388))
    }

    @Test
    fun stillnessClock_onlyStillTimeCountsTowardTheBreak() {
        val start = 1_000L
        // Watching on a walk: steps every check keep restarting the clock
        assertEquals(31_000L, StillnessClock.stillSince(start, previousSteps = 100, stepsNow = 140, nowMs = 31_000L))
        // Sitting (a few shuffles don't count): the clock keeps running from the start
        assertEquals(start, StillnessClock.stillSince(start, previousSteps = 140, stepsNow = 146, nowMs = 61_000L))
    }
}
