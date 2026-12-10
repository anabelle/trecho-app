import CoreMotion
import Foundation

/// Reads today's steps directly from the iPhone's hardware motion coprocessor (CMPedometer).
/// Works 100% offline with zero HealthKit entitlement and survives app termination automatically
/// because iOS retains up to 7 days of step counts in the M-series coprocessor.
final class StepCounterService {
    private let pedometer = CMPedometer()
    private var isUpdating = false

    static var isAvailable: Bool {
        CMPedometer.isStepCountingAvailable()
    }

    static var authorizationStatus: CMAuthorizationStatus {
        CMPedometer.authorizationStatus()
    }

    static var isAuthorized: Bool {
        CMPedometer.authorizationStatus() == .authorized
    }

    static var isDeniedOrRestricted: Bool {
        let status = CMPedometer.authorizationStatus()
        return status == .denied || status == .restricted
    }

    /// One-shot historical query from `start` to `end` (used on launch, resume, and inside AppIntents).
    static func querySteps(from start: Date, to end: Date = Date()) async -> Int? {
        guard CMPedometer.isStepCountingAvailable() else { return nil }
        guard start <= end else { return 0 }
        let pedometer = CMPedometer()
        return await withCheckedContinuation { continuation in
            pedometer.queryPedometerData(from: start, to: end) { data, error in
                if let error {
                    #if DEBUG
                    print("[Trecho] CMPedometer query error: \(error.localizedDescription)")
                    #endif
                    continuation.resume(returning: nil)
                    return
                }
                continuation.resume(returning: data?.numberOfSteps.intValue ?? 0)
            }
        }
    }

    /// Triggers the iOS Motion & Fitness permission prompt (if `.notDetermined`) by running a tiny query.
    static func requestPermissionIfNeeded() async -> CMAuthorizationStatus {
        guard CMPedometer.isStepCountingAvailable() else { return .restricted }
        let now = Date()
        _ = await querySteps(from: now.addingTimeInterval(-60), to: now)
        return CMPedometer.authorizationStatus()
    }

    /// Starts streaming live step increments from `startOfLogicalDay` while Trecho is in the foreground.
    func startLiveUpdates(from startOfLogicalDay: Date, onSteps: @escaping @Sendable (Int) -> Void) {
        guard CMPedometer.isStepCountingAvailable() else { return }
        stopLiveUpdates()
        isUpdating = true
        pedometer.startUpdates(from: startOfLogicalDay) { data, error in
            guard error == nil, let steps = data?.numberOfSteps.intValue else { return }
            onSteps(steps)
        }
    }

    func stopLiveUpdates() {
        guard isUpdating else { return }
        pedometer.stopUpdates()
        isUpdating = false
    }

    deinit {
        stopLiveUpdates()
    }
}
