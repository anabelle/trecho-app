import AppIntents
import Foundation

/// Curated app choices shown directly inside Apple's Shortcuts Automation editor.
enum ShortcutAppChoice: String, AppEnum {
    case instagram
    case tiktok
    case x
    case youtube
    case reddit
    case threads
    case facebook
    case snapchat
    case pinterest
    case linkedin
    case twitch
    case discord
    case bluesky
    case other

    static var typeDisplayRepresentation: TypeDisplayRepresentation = "App"

    static var caseDisplayRepresentations: [ShortcutAppChoice: DisplayRepresentation] = [
        .instagram: "Instagram",
        .tiktok: "TikTok",
        .x: "X / Twitter",
        .youtube: "YouTube",
        .reddit: "Reddit",
        .threads: "Threads",
        .facebook: "Facebook",
        .snapchat: "Snapchat",
        .pinterest: "Pinterest",
        .linkedin: "LinkedIn",
        .twitch: "Twitch",
        .discord: "Discord",
        .bluesky: "Bluesky",
        .other: "Other app"
    ]
}

/// Core iOS Shortcuts Automation action (the "one sec" pattern, zero FamilyControls entitlement needed).
///
/// Setup in Apple Shortcuts:
///   Automation -> App -> [Instagram, TikTok, ...] -> Is Opened -> Run Immediately
///   Action: "Check Trecho Pause"
///
/// How it avoids any flash or infinite loop:
///   1. Starts silently in the background (`openAppWhenRun = false`).
///   2. Queries live hardware steps via `CMPedometer` since today's logical reset hour.
///   3. If daily goal is reached, today is a rest day, or an active moment pass exists -> returns immediately
///      in the background! The user stays in the target app with zero flash and zero loop.
///   4. Only if the user still needs to walk -> saves `pendingPause` and requests foreground continuation
///      so Trecho opens directly onto the illustrated Pause Screen.
struct CheckTrechoPauseIntent: ForegroundContinuableIntent {
    static var title: LocalizedStringResource = "Check Trecho Pause"
    static var description = IntentDescription(
        "Checks if today's walk is done. If not, gently opens Trecho's pause screen; otherwise does nothing."
    )
    static var openAppWhenRun: Bool = false

    @Parameter(title: "App", default: .instagram)
    var app: ShortcutAppChoice

    static var parameterSummary: some ParameterSummary {
        Summary("Check Trecho pause for \(\.$app)")
    }

    func perform() async throws -> some IntentResult {
        let now = Date()
        let snapshot = TrechoStore.loadSnapshot()
        let logicalDay = LogicalDayClock.today(resetHour: snapshot.resetHour, now: now)

        // 1. Rest day -> always free
        if snapshot.logicalDay == logicalDay && snapshot.isRestDayToday {
            return .result()
        }

        // 2. Active emergency/grace pass -> break the loop and allow the app immediately
        if let active = snapshot.activeEmergency, active.isActive(now: now) {
            if active.appId == app.rawValue || app == .other {
                return .result()
            }
        }

        // 3. Query live hardware steps from CMPedometer since logical day start
        let dayStart = LogicalDayClock.startOfLogicalDay(for: logicalDay, resetHour: snapshot.resetHour)
        let hardwareSteps = await StepCounterService.querySteps(from: dayStart, to: now)
        let bonus = (snapshot.logicalDay == logicalDay) ? snapshot.debugBonusSteps : 0
        let totalSteps = (hardwareSteps ?? (snapshot.logicalDay == logicalDay ? snapshot.stepsToday : 0)) + bonus

        if totalSteps >= snapshot.dailyGoal {
            return .result()
        }

        // 4. Walk not finished -> record target app and bring Trecho to the foreground
        TrechoStore.setPendingPause(appId: app.rawValue)
        try await requestToContinueInForeground()
        return .result()
    }
}

/// Exposes Trecho's actions automatically in the Apple Shortcuts gallery.
struct TrechoAppShortcuts: AppShortcutsProvider {
    static var appShortcuts: [AppShortcut] {
        AppShortcut(
            intent: CheckTrechoPauseIntent(),
            phrases: [
                "Check pause in \(.applicationName)",
                "Pause with \(.applicationName)"
            ],
            shortTitle: "Check Trecho Pause",
            systemImageName: "figure.walk"
        )
    }
}
