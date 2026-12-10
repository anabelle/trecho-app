import Foundation

enum StreakEvaluator {
    static let streakDaysRequired = 7

    /// Returns true when there are 7 consecutive met logical days ending today (or yesterday),
    /// and we haven't already shown/dismissed a prompt within the last 7 days.
    static func shouldSuggestGoalIncrease(
        recordsByDay: [LocalDay: DailyRecord],
        today: LocalDay,
        lastPromptDay: LocalDay?
    ) -> Bool {
        let anchor: LocalDay
        if recordsByDay[today]?.isMet == true {
            anchor = today
        } else if recordsByDay[today.addingDays(-1)]?.isMet == true {
            anchor = today.addingDays(-1)
        } else {
            return false
        }

        if let lastPrompt = lastPromptDay {
            let cooldownEnd = lastPrompt.addingDays(streakDaysRequired - 1)
            if anchor <= cooldownEnd {
                return false
            }
        }

        for offset in 0..<streakDaysRequired {
            let day = anchor.addingDays(-offset)
            guard recordsByDay[day]?.isMet == true else { return false }
        }
        return true
    }
}
