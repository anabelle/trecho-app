import Foundation

/// 100% offline solar & lunar calculator (zero internet, zero GPS).
/// Matches Android's CelestialCalculator so iOS and Android show the exact same sky & moon.
enum CelestialCalculator {
    private static let referenceNewMoon = LocalDay(year: 2024, month: 1, day: 11)
    private static let synodicMonthDays = 29.530588

    /// Lunar illumination fraction in [0.0, 1.0]: 0 = new moon, 0.5 = quarter, 1.0 = full.
    static func moonPhaseFraction(for day: LocalDay) -> Double {
        let daysSince = Double(day.epochDay() - referenceNewMoon.epochDay())
        let mod = daysSince.truncatingRemainder(dividingBy: synodicMonthDays)
        let cycle = (mod + synodicMonthDays).truncatingRemainder(dividingBy: synodicMonthDays)
        let angle = (cycle / synodicMonthDays) * 2.0 * Double.pi
        return min(1.0, max(0.0, (1.0 - cos(angle)) * 0.5))
    }

    static func isMoonWaxing(for day: LocalDay) -> Bool {
        let daysSince = Double(day.epochDay() - referenceNewMoon.epochDay())
        let mod = daysSince.truncatingRemainder(dividingBy: synodicMonthDays)
        let cycle = (mod + synodicMonthDays).truncatingRemainder(dividingBy: synodicMonthDays)
        return cycle < (synodicMonthDays * 0.5)
    }

    static func timeOfDay(for date: Date, calendar: Calendar = .current) -> SceneTimeOfDay {
        let comps = calendar.dateComponents([.hour, .minute], from: date)
        let minutes = (comps.hour ?? 10) * 60 + (comps.minute ?? 0)
        switch minutes {
        case (5 * 60 + 15)..<(7 * 60 + 15):
            return .dawn
        case (7 * 60 + 15)..<(11 * 60 + 30):
            return .morning
        case (11 * 60 + 30)..<(16 * 60 + 15):
            return .midday
        case (16 * 60 + 15)..<(18 * 60 + 45):
            return .goldenHour
        default:
            return .twilightNight
        }
    }
}
