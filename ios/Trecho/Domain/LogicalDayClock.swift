import Foundation

enum LogicalDayClock {
    /// Computes the logical calendar date for a given moment and configurable reset hour (0..6).
    /// For example, with resetHour = 4, Tuesday at 02:30 still belongs to Monday.
    static func logicalDay(for date: Date, resetHour: Int, calendar: Calendar = .current) -> LocalDay {
        let safeReset = min(6, max(0, resetHour))
        let hour = calendar.component(.hour, from: date)
        let base = LocalDay(date: date, calendar: calendar)
        if hour < safeReset {
            return base.addingDays(-1, calendar: calendar)
        }
        return base
    }

    static func today(resetHour: Int, now: Date = Date(), calendar: Calendar = .current) -> LocalDay {
        logicalDay(for: now, resetHour: resetHour, calendar: calendar)
    }

    /// The exact start `Date` of the current logical day (e.g. today at 04:00 local time).
    static func startOfLogicalDay(for day: LocalDay, resetHour: Int, calendar: Calendar = .current) -> Date {
        let safeReset = min(6, max(0, resetHour))
        return day.toDate(hour: safeReset, minute: 0, calendar: calendar)
    }
}
