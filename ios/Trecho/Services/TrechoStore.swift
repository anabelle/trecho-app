import CoreMotion
import Foundation
import SwiftUI

/// Single source of truth for Trecho's local state (100% offline, UserDefaults JSON persistence).
@MainActor
final class TrechoStore: ObservableObject {
    static let shared = TrechoStore()

    private static let stateStorageKey = "trecho.state.v1"
    private static let pendingPauseAppIdKey = "trecho.pendingPause.appId"
    private static let pendingPauseTimestampKey = "trecho.pendingPause.timestamp"

    @Published private(set) var state: TrechoState
    @Published var pendingPauseApp: PausedAppItem? = nil
    @Published var motionStatus: CMAuthorizationStatus = StepCounterService.authorizationStatus
    @Published var sceneDebug: SceneDebugOverride = SceneDebugOverride()

    private let defaults: UserDefaults
    private let stepService = StepCounterService()

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
        if let data = defaults.data(forKey: Self.stateStorageKey),
           let decoded = try? JSONDecoder().decode(TrechoState.self, from: data) {
            self.state = decoded
        } else {
            self.state = TrechoState()
        }
        reconcileLogicalDay()
        consumePendingPauseIfFresh()
    }

    // MARK: - Persistence

    private func persist() {
        if let encoded = try? JSONEncoder().encode(state) {
            defaults.set(encoded, forKey: Self.stateStorageKey)
        }
    }

    /// Non-isolated snapshot reader for background AppIntents.
    nonisolated static func loadSnapshot(defaults: UserDefaults = .standard) -> TrechoState {
        if let data = defaults.data(forKey: stateStorageKey),
           let decoded = try? JSONDecoder().decode(TrechoState.self, from: data) {
            return decoded
        }
        return TrechoState()
    }

    nonisolated static func setPendingPause(appId: String, defaults: UserDefaults = .standard) {
        defaults.set(appId, forKey: pendingPauseAppIdKey)
        defaults.set(Date().timeIntervalSince1970, forKey: pendingPauseTimestampKey)
    }

    // MARK: - Lifecycle & Live Step Sync

    func onAppBecameActive() {
        motionStatus = StepCounterService.authorizationStatus
        reconcileLogicalDay()
        clearExpiredEmergency()
        consumePendingPauseIfFresh()
        Task {
            await refreshStepsFromHardware()
            startLivePedometer()
        }
    }

    func onAppMovedToBackground() {
        stepService.stopLiveUpdates()
    }

    func requestMotionPermission() async {
        motionStatus = await StepCounterService.requestPermissionIfNeeded()
        if motionStatus == .authorized {
            await refreshStepsFromHardware()
            startLivePedometer()
        }
    }

    func refreshStepsFromHardware() async {
        reconcileLogicalDay()
        let start = LogicalDayClock.startOfLogicalDay(for: state.logicalDay, resetHour: state.resetHour)
        if let steps = await StepCounterService.querySteps(from: start, to: Date()) {
            applyHardwareSteps(steps)
        }
        motionStatus = StepCounterService.authorizationStatus
    }

    private func startLivePedometer() {
        guard StepCounterService.isAuthorized else { return }
        let start = LogicalDayClock.startOfLogicalDay(for: state.logicalDay, resetHour: state.resetHour)
        stepService.startLiveUpdates(from: start) { [weak self] steps in
            Task { @MainActor in
                self?.applyHardwareSteps(steps)
            }
        }
    }

    private func applyHardwareSteps(_ steps: Int) {
        let clamped = max(0, steps)
        guard clamped != state.stepsToday || ensureTodayRecordExists() else { return }
        state.stepsToday = clamped
        syncTodayRecord()
        evaluateStreak()
        persist()
    }

    // MARK: - Logical Day Rollover

    @discardableResult
    private func ensureTodayRecordExists() -> Bool {
        if state.history.first?.logicalDay != state.logicalDay {
            syncTodayRecord()
            return true
        }
        return false
    }

    func reconcileLogicalDay(now: Date = Date()) {
        let today = LogicalDayClock.today(resetHour: state.resetHour, now: now)
        if today != state.logicalDay {
            syncTodayRecord()
            state.logicalDay = today
            state.stepsToday = 0
            state.debugBonusSteps = 0
            state.isRestDayToday = false
            state.activeEmergency = nil
            syncTodayRecord()
            evaluateStreak()
            persist()
        } else {
            ensureTodayRecordExists()
        }
    }

    private func syncTodayRecord() {
        var history = state.history
        if let idx = history.firstIndex(where: { $0.logicalDay == state.logicalDay }) {
            var rec = history[idx]
            rec.steps = state.effectiveStepsToday
            rec.goal = state.dailyGoal
            rec.isRestDay = state.isRestDayToday
            if rec.isMet && rec.goalMetAt == nil {
                rec.goalMetAt = Date()
            }
            history[idx] = rec
        } else {
            let rec = DailyRecord(
                logicalDay: state.logicalDay,
                steps: state.effectiveStepsToday,
                goal: state.dailyGoal,
                goalMetAt: state.isGoalMet ? Date() : nil,
                isRestDay: state.isRestDayToday
            )
            history.insert(rec, at: 0)
        }
        history.sort { $0.logicalDay > $1.logicalDay }
        if history.count > 60 {
            history = Array(history.prefix(60))
        }
        state.history = history
    }

    private func evaluateStreak() {
        let map = Dictionary(uniqueKeysWithValues: state.history.map { ($0.logicalDay, $0) })
        state.showSevenDayStreakPrompt = StreakEvaluator.shouldSuggestGoalIncrease(
            recordsByDay: map,
            today: state.logicalDay,
            lastPromptDay: state.lastStreakPromptDay
        )
    }

    // MARK: - Pending Pause & Deep Links

    func handleIncomingURL(_ url: URL) {
        guard url.scheme?.lowercased() == "trecho" else { return }
        let host = url.host?.lowercased() ?? ""
        if host == "pause" {
            let comps = URLComponents(url: url, resolvingAgainstBaseURL: false)
            let appQuery = comps?.queryItems?.first(where: { $0.name == "app" })?.value ?? "instagram"
            triggerPauseIfNeeded(for: PausedAppItem.find(idOrName: appQuery))
        }
    }

    func consumePendingPauseIfFresh() {
        guard let appId = defaults.string(forKey: Self.pendingPauseAppIdKey), !appId.isEmpty else {
            return
        }
        let ts = defaults.double(forKey: Self.pendingPauseTimestampKey)
        defaults.removeObject(forKey: Self.pendingPauseAppIdKey)
        defaults.removeObject(forKey: Self.pendingPauseTimestampKey)

        // Only open the pause screen if the intent triggered within the last 20 seconds
        let age = Date().timeIntervalSince1970 - ts
        guard age >= 0 && age <= 20 else { return }
        triggerPauseIfNeeded(for: PausedAppItem.find(idOrName: appId))
    }

    func triggerPauseIfNeeded(for app: PausedAppItem, forcePreview: Bool = false) {
        clearExpiredEmergency()
        if forcePreview {
            pendingPauseApp = app
            return
        }
        if state.isFreeToday { return }
        if let active = state.activeEmergency, active.isActive(), active.appId == app.id {
            return
        }
        pendingPauseApp = app
    }

    func recordReturnedFromPause() {
        syncTodayRecord()
        if let idx = state.history.firstIndex(where: { $0.logicalDay == state.logicalDay }) {
            state.history[idx].returnedCount += 1
        }
        pendingPauseApp = nil
        persist()
    }

    func grantEmergencyUnlock(app: PausedAppItem, durationMinutes: Int, note: String?) {
        let now = Date()
        let expires = now.addingTimeInterval(TimeInterval(durationMinutes * 60))
        let trimmedNote = note?.trimmingCharacters(in: .whitespacesAndNewlines)
        let unlock = EmergencyUnlock(
            logicalDay: state.logicalDay,
            appId: app.id,
            appLabel: app.name,
            startedAt: now,
            durationMinutes: durationMinutes,
            note: (trimmedNote?.isEmpty == false) ? trimmedNote : nil
        )
        syncTodayRecord()
        if let idx = state.history.firstIndex(where: { $0.logicalDay == state.logicalDay }) {
            state.history[idx].emergencies.insert(unlock, at: 0)
        }
        state.activeEmergency = ActiveEmergency(appId: app.id, appLabel: app.name, expiresAt: expires)
        pendingPauseApp = nil
        persist()
    }

    func cancelActiveEmergency() {
        state.activeEmergency = nil
        persist()
    }

    func clearExpiredEmergency(now: Date = Date()) {
        if let active = state.activeEmergency, !active.isActive(now: now) {
            state.activeEmergency = nil
            persist()
        }
    }

    // MARK: - User Settings & Actions

    func completeOnboarding() {
        state.onboardingCompleted = true
        persist()
    }

    func setDailyGoal(_ steps: Int) {
        let clamped = min(TrechoState.maxDailyGoal, max(TrechoState.minDailyGoal, steps))
        state.dailyGoal = clamped
        syncTodayRecord()
        evaluateStreak()
        persist()
    }

    func setResetHour(_ hour: Int) {
        state.resetHour = min(6, max(0, hour))
        reconcileLogicalDay()
        persist()
        Task { await refreshStepsFromHardware() }
    }

    func setPauseBreathSeconds(_ seconds: Int) {
        state.pauseBreathSeconds = max(5, min(15, seconds))
        persist()
    }

    func setRestDayToday(_ enabled: Bool) {
        state.isRestDayToday = enabled
        if enabled {
            pendingPauseApp = nil
        }
        syncTodayRecord()
        persist()
    }

    func toggleSelectedApp(_ appId: String) {
        if let idx = state.selectedAppIds.firstIndex(of: appId) {
            state.selectedAppIds.remove(at: idx)
        } else {
            state.selectedAppIds.append(appId)
        }
        persist()
    }

    func markShortcutsConfigured(_ configured: Bool) {
        state.shortcutsConfigured = configured
        persist()
    }

    func respondToStreakPrompt(increaseGoal: Bool) {
        state.lastStreakPromptDay = state.logicalDay
        state.showSevenDayStreakPrompt = false
        if increaseGoal {
            setDailyGoal(state.dailyGoal + 500)
        } else {
            persist()
        }
    }

    // MARK: - TestFlight / Debug Helpers

    func debugAddSteps(_ delta: Int) {
        state.debugBonusSteps = max(0, state.debugBonusSteps + delta)
        syncTodayRecord()
        evaluateStreak()
        persist()
    }

    func debugResetTodaySteps() {
        state.debugBonusSteps = 0
        syncTodayRecord()
        persist()
    }

    func debugPreviewPause() {
        let app = state.selectedApps.first ?? PausedAppItem.curated[0]
        triggerPauseIfNeeded(for: app, forcePreview: true)
    }
}
