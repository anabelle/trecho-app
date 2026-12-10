import Foundation

/// A calendar day without time-of-day (e.g. "2026-12-09"), matching java.time.LocalDate.
struct LocalDay: Codable, Hashable, Comparable, Identifiable, Sendable {
    let year: Int
    let month: Int
    let day: Int

    var id: String { isoString }

    var isoString: String {
        String(format: "%04d-%02d-%02d", year, month, day)
    }

    init(year: Int, month: Int, day: Int) {
        self.year = year
        self.month = month
        self.day = day
    }

    init(date: Date, calendar: Calendar = .current) {
        let comps = calendar.dateComponents([.year, .month, .day], from: date)
        self.year = comps.year ?? 2026
        self.month = comps.month ?? 1
        self.day = comps.day ?? 1
    }

    func toDate(hour: Int = 0, minute: Int = 0, calendar: Calendar = .current) -> Date {
        var comps = DateComponents()
        comps.year = year
        comps.month = month
        comps.day = day
        comps.hour = hour
        comps.minute = minute
        comps.second = 0
        return calendar.date(from: comps) ?? Date()
    }

    func addingDays(_ delta: Int, calendar: Calendar = .current) -> LocalDay {
        let base = toDate(hour: 12, calendar: calendar)
        let shifted = calendar.date(byAdding: .day, value: delta, to: base) ?? base
        return LocalDay(date: shifted, calendar: calendar)
    }

    /// Days since 1970-01-01 (matches java.time.LocalDate.toEpochDay()).
    func epochDay() -> Int64 {
        var utc = Calendar(identifier: .gregorian)
        utc.timeZone = TimeZone(secondsFromGMT: 0)!
        var comps = DateComponents()
        comps.year = year
        comps.month = month
        comps.day = day
        comps.hour = 0
        comps.minute = 0
        comps.second = 0
        guard let date = utc.date(from: comps) else { return 0 }
        return Int64(floor(date.timeIntervalSince1970 / 86_400.0))
    }

    static func < (lhs: LocalDay, rhs: LocalDay) -> Bool {
        if lhs.year != rhs.year { return lhs.year < rhs.year }
        if lhs.month != rhs.month { return lhs.month < rhs.month }
        return lhs.day < rhs.day
    }
}

struct EmergencyUnlock: Codable, Hashable, Identifiable, Sendable {
    let id: UUID
    let logicalDay: LocalDay
    let appId: String
    let appLabel: String
    let startedAt: Date
    let durationMinutes: Int
    let note: String?

    init(
        id: UUID = UUID(),
        logicalDay: LocalDay,
        appId: String,
        appLabel: String,
        startedAt: Date = Date(),
        durationMinutes: Int,
        note: String? = nil
    ) {
        self.id = id
        self.logicalDay = logicalDay
        self.appId = appId
        self.appLabel = appLabel
        self.startedAt = startedAt
        self.durationMinutes = durationMinutes
        self.note = note
    }
}

struct DailyRecord: Codable, Hashable, Identifiable, Sendable {
    let logicalDay: LocalDay
    var steps: Int
    var goal: Int
    var goalMetAt: Date?
    var isRestDay: Bool
    var returnedCount: Int
    var emergencies: [EmergencyUnlock]

    var id: String { logicalDay.isoString }
    var isMet: Bool { steps >= goal }

    init(
        logicalDay: LocalDay,
        steps: Int = 0,
        goal: Int = TrechoState.defaultDailyGoal,
        goalMetAt: Date? = nil,
        isRestDay: Bool = false,
        returnedCount: Int = 0,
        emergencies: [EmergencyUnlock] = []
    ) {
        self.logicalDay = logicalDay
        self.steps = steps
        self.goal = goal
        self.goalMetAt = goalMetAt
        self.isRestDay = isRestDay
        self.returnedCount = returnedCount
        self.emergencies = emergencies
    }
}

struct ActiveEmergency: Codable, Hashable, Sendable {
    let appId: String
    let appLabel: String
    let expiresAt: Date

    func remainingSeconds(now: Date = Date()) -> Int {
        max(0, Int(expiresAt.timeIntervalSince(now).rounded(.up)))
    }

    func isActive(now: Date = Date()) -> Bool {
        now < expiresAt
    }
}

struct PausedAppItem: Codable, Hashable, Identifiable, Sendable {
    let id: String
    let name: String
    let urlScheme: String
    let sfSymbol: String

    var launchURL: URL? {
        guard !urlScheme.isEmpty else { return nil }
        return URL(string: urlScheme)
    }

    static let curated: [PausedAppItem] = [
        PausedAppItem(id: "instagram", name: "Instagram", urlScheme: "instagram://", sfSymbol: "camera"),
        PausedAppItem(id: "tiktok", name: "TikTok", urlScheme: "snssdk1233://", sfSymbol: "music.note"),
        PausedAppItem(id: "x", name: "X / Twitter", urlScheme: "twitter://", sfSymbol: "bubble.left"),
        PausedAppItem(id: "youtube", name: "YouTube", urlScheme: "youtube://", sfSymbol: "play.rectangle"),
        PausedAppItem(id: "reddit", name: "Reddit", urlScheme: "reddit://", sfSymbol: "text.bubble"),
        PausedAppItem(id: "threads", name: "Threads", urlScheme: "barcelona://", sfSymbol: "at"),
        PausedAppItem(id: "facebook", name: "Facebook", urlScheme: "fb://", sfSymbol: "person.2"),
        PausedAppItem(id: "snapchat", name: "Snapchat", urlScheme: "snapchat://", sfSymbol: "bolt"),
        PausedAppItem(id: "pinterest", name: "Pinterest", urlScheme: "pinterest://", sfSymbol: "pin"),
        PausedAppItem(id: "linkedin", name: "LinkedIn", urlScheme: "linkedin://", sfSymbol: "briefcase"),
        PausedAppItem(id: "twitch", name: "Twitch", urlScheme: "twitch://", sfSymbol: "tv"),
        PausedAppItem(id: "discord", name: "Discord", urlScheme: "discord://", sfSymbol: "headphones"),
        PausedAppItem(id: "bluesky", name: "Bluesky", urlScheme: "bluesky://", sfSymbol: "cloud")
    ]

    static func find(idOrName: String) -> PausedAppItem {
        let key = idOrName.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if let match = curated.first(where: { $0.id == key || $0.name.lowercased() == key }) {
            return match
        }
        let cleanName = idOrName.trimmingCharacters(in: .whitespacesAndNewlines)
        return PausedAppItem(
            id: key.isEmpty ? "app" : key,
            name: cleanName.isEmpty ? "App" : cleanName,
            urlScheme: "",
            sfSymbol: "app"
        )
    }
}

struct TrechoState: Codable, Hashable, Sendable {
    var logicalDay: LocalDay = LogicalDayClock.today(resetHour: TrechoState.defaultResetHour)
    var stepsToday: Int = 0
    var debugBonusSteps: Int = 0
    var dailyGoal: Int = TrechoState.defaultDailyGoal
    var resetHour: Int = TrechoState.defaultResetHour
    var pauseBreathSeconds: Int = TrechoState.defaultPauseBreathSeconds
    var onboardingCompleted: Bool = false
    var selectedAppIds: [String] = ["instagram", "tiktok", "x", "youtube"]
    var shortcutsConfigured: Bool = false
    var history: [DailyRecord] = []
    var activeEmergency: ActiveEmergency? = nil
    var isRestDayToday: Bool = false
    var lastStreakPromptDay: LocalDay? = nil
    var showSevenDayStreakPrompt: Bool = false

    var effectiveStepsToday: Int { max(0, stepsToday + debugBonusSteps) }
    var isGoalMet: Bool { effectiveStepsToday >= dailyGoal }
    var isFreeToday: Bool { isGoalMet || isRestDayToday }
    var remainingSteps: Int { max(0, dailyGoal - effectiveStepsToday) }
    var remainingWalkMinutes: Int { stepsToWalkMinutes(remainingSteps) }
    var progressFraction: Double {
        guard dailyGoal > 0 else { return 1.0 }
        return min(1.0, max(0.0, Double(effectiveStepsToday) / Double(dailyGoal)))
    }

    var selectedApps: [PausedAppItem] {
        selectedAppIds.map { PausedAppItem.find(idOrName: $0) }
    }

    static let defaultDailyGoal = 2000
    static let minDailyGoal = 500
    static let maxDailyGoal = 50_000
    static let defaultResetHour = 4
    static let defaultPauseBreathSeconds = 10
}

/// Rough everyday walking pace (~110 steps/min) to turn abstract step counts
/// into friendly walk-time estimates ("~10 min walk").
func stepsToWalkMinutes(_ steps: Int) -> Int {
    guard steps > 0 else { return 0 }
    return max(1, Int((Double(steps) / 110.0).rounded()))
}
