import XCTest
@testable import Trecho

final class DomainLogicTests: XCTestCase {
    func testLogicalDayClockRespectsResetHour() {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone(secondsFromGMT: 0)!

        let day = LocalDay(year: 2026, month: 12, day: 9)
        let twoThirtyAM = day.toDate(hour: 2, minute: 30, calendar: cal)
        let fiveAM = day.toDate(hour: 5, minute: 0, calendar: cal)

        XCTAssertEqual(
            LogicalDayClock.logicalDay(for: twoThirtyAM, resetHour: 4, calendar: cal),
            LocalDay(year: 2026, month: 12, day: 8)
        )
        XCTAssertEqual(
            LogicalDayClock.logicalDay(for: fiveAM, resetHour: 4, calendar: cal),
            day
        )
    }

    func testDailySceneEngineIsDeterministic() {
        let day = LocalDay(year: 2026, month: 12, day: 9)
        let fixedTime = day.toDate(hour: 10, minute: 0)
        let specA = DailySceneEngine.compose(for: day, now: fixedTime)
        let specB = DailySceneEngine.compose(for: day, now: fixedTime)

        XCTAssertEqual(specA, specB)
        XCTAssertFalse(specA.details.isEmpty)
    }

    func testCelestialCalculatorMoonPhaseRange() {
        let newMoon = LocalDay(year: 2024, month: 1, day: 11)
        let fullMoonApprox = LocalDay(year: 2024, month: 1, day: 26)

        XCTAssertLessThan(CelestialCalculator.moonPhaseFraction(for: newMoon), 0.05)
        XCTAssertGreaterThan(CelestialCalculator.moonPhaseFraction(for: fullMoonApprox), 0.90)
    }

    func testStreakEvaluatorRequiresSevenConsecutiveDays() {
        let today = LocalDay(year: 2026, month: 12, day: 9)
        var records: [LocalDay: DailyRecord] = [:]
        for offset in 0..<7 {
            let d = today.addingDays(-offset)
            records[d] = DailyRecord(logicalDay: d, steps: 2200, goal: 2000)
        }

        XCTAssertTrue(
            StreakEvaluator.shouldSuggestGoalIncrease(
                recordsByDay: records,
                today: today,
                lastPromptDay: nil
            )
        )

        // Cooldown suppresses re-prompting within 7 days
        XCTAssertFalse(
            StreakEvaluator.shouldSuggestGoalIncrease(
                recordsByDay: records,
                today: today,
                lastPromptDay: today.addingDays(-3)
            )
        )
    }

    func testStepsToWalkMinutes() {
        XCTAssertEqual(stepsToWalkMinutes(0), 0)
        XCTAssertEqual(stepsToWalkMinutes(50), 1)
        XCTAssertEqual(stepsToWalkMinutes(2000), 18)
    }
}
