import CoreMotion
import SwiftUI
import UIKit

struct HomeView: View {
    @ObservedObject var store: TrechoStore
    @Environment(\.colorScheme) private var scheme
    @Environment(\.openURL) private var openURL

    @State private var showSettings = false
    @State private var showApps = false
    @State private var showDiary = false
    @State private var showRestDayAlert = false
    @State private var now = Date()

    private let timer = Timer.publish(every: 5, on: .main, in: .common).autoconnect()

    private var sceneSpec: DailySceneSpec {
        DailySceneEngine.compose(for: store.state.logicalDay, now: now, override: store.sceneDebug)
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    heroTrailCard
                    bannersSection
                    activeMomentBanner
                    streakBanner
                    restingAppsCard
                    weekStripCard
                    restDayFooter
                }
                .padding(.horizontal, 18)
                .padding(.top, 8)
                .padding(.bottom, 28)
            }
            .background(TrechoColors.canvas(scheme).ignoresSafeArea())
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    HStack(spacing: 5) {
                        Text("Trecho")
                            .font(TrechoFonts.display(22))
                            .foregroundColor(TrechoColors.ink(scheme))
                        Circle()
                            .fill(TrechoColors.terracotta)
                            .frame(width: 7, height: 7)
                            .offset(y: 4)
                    }
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        showSettings = true
                    } label: {
                        Image(systemName: "gearshape")
                            .font(.system(size: 17, weight: .semibold))
                            .foregroundColor(TrechoColors.ink(scheme))
                    }
                    .accessibilityLabel("settings_title")
                }
            }
            .navigationDestination(isPresented: $showSettings) {
                SettingsView(store: store)
            }
            .navigationDestination(isPresented: $showApps) {
                AppsSetupView(store: store)
            }
            .navigationDestination(isPresented: $showDiary) {
                DiaryView(store: store)
            }
            .alert("rest_day_confirm_title", isPresented: $showRestDayAlert) {
                Button("rest_day_confirm_yes") {
                    store.setRestDayToday(true)
                }
                Button("rest_day_confirm_no", role: .cancel) {}
            } message: {
                Text("rest_day_confirm_body")
            }
            .onReceive(timer) { tick in
                now = tick
                store.clearExpiredEmergency(now: tick)
            }
        }
    }

    // MARK: - Hero Trail Card

    private var heroTrailCard: some View {
        ZStack(alignment: .bottomLeading) {
            TrailSceneView(
                spec: sceneSpec,
                progress: store.state.isRestDayToday ? 1.0 : store.state.progressFraction,
                showBottomScrim: true
            )
            .frame(height: 330)
            .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 24, style: .continuous)
                    .stroke(TrechoColors.abetoInk.opacity(0.18), lineWidth: 1.5)
            )

            // Top status chip
            VStack {
                HStack {
                    AbetoChip(
                        background: store.state.isFreeToday ? TrechoColors.pineWash : TrechoColors.paperVellum,
                        borderColor: TrechoColors.abetoInk
                    ) {
                        HStack(spacing: 6) {
                            Image(systemName: store.state.isFreeToday ? "checkmark.circle.fill" : "figure.walk")
                                .font(.caption.bold())
                                .foregroundColor(TrechoColors.pinePrimary)
                            Text(statusPillText)
                                .font(TrechoFonts.body(12.5, weight: .semibold))
                                .foregroundColor(TrechoColors.abetoInk)
                        }
                    }
                    Spacer()
                }
                .padding(14)
                Spacer()
            }

            // Bottom step readout
            VStack(alignment: .leading, spacing: 6) {
                Text(formatSteps(store.state.effectiveStepsToday))
                    .font(TrechoFonts.display(44))
                    .foregroundColor(.white)
                    .shadow(color: .black.opacity(0.35), radius: 4, y: 2)

                HStack {
                    Text(String(format: NSLocalizedString("home_steps_of_fmt", comment: ""), formatSteps(store.state.effectiveStepsToday), formatSteps(store.state.dailyGoal)))
                        .font(TrechoFonts.body(14, weight: .medium))
                        .foregroundColor(.white.opacity(0.92))
                    Spacer()
                }

                // Slim progress bar
                GeometryReader { bar in
                    ZStack(alignment: .leading) {
                        Capsule().fill(Color.white.opacity(0.28))
                        Capsule()
                            .fill(store.state.isFreeToday ? Color(hex: 0x9AC9B0) : TrechoColors.paperVellum)
                            .frame(width: bar.size.width * store.state.progressFraction)
                    }
                }
                .frame(height: 7)

                if store.state.effectiveStepsToday == 0 && !store.state.isRestDayToday && store.motionStatus == .authorized {
                    Text("home_walk_tip")
                        .font(TrechoFonts.body(12))
                        .foregroundColor(.white.opacity(0.88))
                }
            }
            .padding(18)
        }
    }

    private var statusPillText: String {
        if store.state.isRestDayToday {
            return NSLocalizedString("home_greeting_rest_day", comment: "")
        }
        if store.state.isGoalMet {
            return NSLocalizedString("home_greeting_done", comment: "")
        }
        return String(format: NSLocalizedString("home_greeting_locked_fmt", comment: ""), store.state.remainingWalkMinutes)
    }

    // MARK: - Permission & Setup Banners

    @ViewBuilder
    private var bannersSection: some View {
        if store.motionStatus != .authorized {
            VStack(alignment: .leading, spacing: 8) {
                Text("home_steps_perm_banner_title")
                    .font(TrechoFonts.body(15, weight: .semibold))
                    .foregroundColor(TrechoColors.ink(scheme))
                Text("home_steps_perm_banner_body")
                    .font(TrechoFonts.body(13))
                    .foregroundColor(TrechoColors.muted(scheme))
                Button {
                    if store.motionStatus == .notDetermined {
                        Task { await store.requestMotionPermission() }
                    } else if let url = URL(string: UIApplication.openSettingsURLString) {
                        openURL(url)
                    }
                } label: {
                    Text("allow_steps_btn")
                        .font(TrechoFonts.body(13, weight: .semibold))
                        .padding(.horizontal, 14)
                        .padding(.vertical, 8)
                        .background(Capsule().fill(TrechoColors.primary(scheme)))
                        .foregroundColor(TrechoColors.onPrimary(scheme))
                }
                .buttonStyle(.plain)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(15)
            .background(
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .fill(TrechoColors.ochreWash.opacity(scheme == .dark ? 0.16 : 0.7))
            )
        }

        if !store.state.shortcutsConfigured {
            Button {
                showApps = true
            } label: {
                HStack(spacing: 12) {
                    Image(systemName: "sparkles.rectangle.stack")
                        .font(.title3)
                        .foregroundColor(TrechoColors.ochre(scheme))
                    VStack(alignment: .leading, spacing: 2) {
                        Text("home_shortcuts_banner_title")
                            .font(TrechoFonts.body(14, weight: .semibold))
                            .foregroundColor(TrechoColors.ink(scheme))
                        Text("home_shortcuts_banner_body")
                            .font(TrechoFonts.body(12.5))
                            .foregroundColor(TrechoColors.muted(scheme))
                    }
                    Spacer()
                    Image(systemName: "chevron.right")
                        .foregroundColor(TrechoColors.muted(scheme))
                }
                .padding(14)
                .background(
                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .fill(TrechoColors.vellum(scheme))
                        .overlay(RoundedRectangle(cornerRadius: 16).stroke(TrechoColors.hairline(scheme), lineWidth: 1))
                )
            }
            .buttonStyle(.plain)
        }
    }

    @ViewBuilder
    private var activeMomentBanner: some View {
        if let active = store.state.activeEmergency, active.isActive(now: now) {
            let mins = max(1, (active.remainingSeconds(now: now) + 59) / 60)
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(String(format: NSLocalizedString("home_moment_active_fmt", comment: ""), active.appLabel, mins))
                        .font(TrechoFonts.body(14, weight: .semibold))
                        .foregroundColor(TrechoColors.ink(scheme))
                    Text("home_moment_active_sub")
                        .font(TrechoFonts.body(12))
                        .foregroundColor(TrechoColors.muted(scheme))
                }
                Spacer()
                Button("home_moment_end") {
                    store.cancelActiveEmergency()
                }
                .font(TrechoFonts.body(13, weight: .semibold))
                .foregroundColor(TrechoColors.ochre(scheme))
            }
            .padding(14)
            .background(
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .fill(TrechoColors.vellum(scheme))
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(TrechoColors.ochre(scheme).opacity(0.5), lineWidth: 1))
            )
        }
    }

    @ViewBuilder
    private var streakBanner: some View {
        if store.state.showSevenDayStreakPrompt {
            let nextGoal = store.state.dailyGoal + 500
            VStack(alignment: .leading, spacing: 10) {
                Text("home_streak_title")
                    .font(TrechoFonts.body(15, weight: .semibold))
                    .foregroundColor(TrechoColors.ink(scheme))
                Text(String(format: NSLocalizedString("home_streak_body_fmt", comment: ""), formatSteps(nextGoal), stepsToWalkMinutes(nextGoal)))
                    .font(TrechoFonts.body(13))
                    .foregroundColor(TrechoColors.muted(scheme))
                HStack(spacing: 10) {
                    Button("home_streak_yes") {
                        store.respondToStreakPrompt(increaseGoal: true)
                    }
                    .font(TrechoFonts.body(13, weight: .semibold))
                    .padding(.horizontal, 14)
                    .padding(.vertical, 8)
                    .background(Capsule().fill(TrechoColors.primary(scheme)))
                    .foregroundColor(TrechoColors.onPrimary(scheme))

                    Button("home_streak_no") {
                        store.respondToStreakPrompt(increaseGoal: false)
                    }
                    .font(TrechoFonts.body(13, weight: .medium))
                    .foregroundColor(TrechoColors.muted(scheme))
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(15)
            .background(
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .fill(TrechoColors.vellum(scheme))
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(TrechoColors.primary(scheme).opacity(0.4), lineWidth: 1))
            )
        }
    }

    // MARK: - Resting Apps Card

    private var restingAppsCard: some View {
        Button {
            showApps = true
        } label: {
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    Text(store.state.isFreeToday ? "home_resting_done_title" : "home_resting_title")
                        .font(TrechoFonts.body(16, weight: .semibold))
                        .foregroundColor(TrechoColors.ink(scheme))
                    Spacer()
                    Text("home_change")
                        .font(TrechoFonts.body(13, weight: .semibold))
                        .foregroundColor(TrechoColors.primary(scheme))
                }

                if store.state.selectedApps.isEmpty {
                    Text("home_resting_empty")
                        .font(TrechoFonts.body(13))
                        .foregroundColor(TrechoColors.muted(scheme))
                } else {
                    HStack(spacing: 8) {
                        ForEach(store.state.selectedApps.prefix(5)) { app in
                            HStack(spacing: 5) {
                                Image(systemName: app.sfSymbol)
                                    .font(.caption)
                                Text(app.name)
                                    .font(TrechoFonts.body(12, weight: .medium))
                            }
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                            .background(Capsule().fill(TrechoColors.subtle(scheme)))
                            .foregroundColor(TrechoColors.ink(scheme))
                        }
                    }
                    .lineLimit(1)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(16)
            .background(
                RoundedRectangle(cornerRadius: 18, style: .continuous)
                    .fill(TrechoColors.vellum(scheme))
                    .overlay(RoundedRectangle(cornerRadius: 18).stroke(TrechoColors.hairline(scheme), lineWidth: 1))
            )
        }
        .buttonStyle(.plain)
    }

    // MARK: - Week Strip Card

    private var weekStripCard: some View {
        let recordsMap = Dictionary(uniqueKeysWithValues: store.state.history.map { ($0.logicalDay, $0) })
        let days = (0..<7).reversed().map { store.state.logicalDay.addingDays(-$0) }

        return Button {
            showDiary = true
        } label: {
            VStack(alignment: .leading, spacing: 12) {
                HStack {
                    Text("home_week_title")
                        .font(TrechoFonts.body(16, weight: .semibold))
                        .foregroundColor(TrechoColors.ink(scheme))
                    Spacer()
                    HStack(spacing: 4) {
                        Text("home_see_diary")
                            .font(TrechoFonts.body(13, weight: .semibold))
                            .foregroundColor(TrechoColors.primary(scheme))
                        Image(systemName: "chevron.right")
                            .font(.caption.bold())
                            .foregroundColor(TrechoColors.primary(scheme))
                    }
                }

                HStack(spacing: 0) {
                    ForEach(days) { day in
                        let rec = recordsMap[day]
                        let isToday = day == store.state.logicalDay
                        VStack(spacing: 6) {
                            Text(shortWeekdayLabel(for: day))
                                .font(TrechoFonts.body(11, weight: isToday ? .bold : .medium))
                                .foregroundColor(isToday ? TrechoColors.ink(scheme) : TrechoColors.muted(scheme))

                            ZStack {
                                Circle()
                                    .fill(circleFill(for: rec, isToday: isToday))
                                    .frame(width: 30, height: 30)
                                if rec?.isMet == true {
                                    Image(systemName: "checkmark")
                                        .font(.system(size: 12, weight: .bold))
                                        .foregroundColor(TrechoColors.onPrimary(scheme))
                                } else if rec?.isRestDay == true {
                                    Image(systemName: "moon.fill")
                                        .font(.system(size: 11))
                                        .foregroundColor(TrechoColors.ochre(scheme))
                                }
                            }

                            Circle()
                                .fill((rec?.emergencies.isEmpty == false) ? TrechoColors.ochre(scheme) : .clear)
                                .frame(width: 5, height: 5)
                        }
                        .frame(maxWidth: .infinity)
                    }
                }
            }
            .padding(16)
            .background(
                RoundedRectangle(cornerRadius: 18, style: .continuous)
                    .fill(TrechoColors.vellum(scheme))
                    .overlay(RoundedRectangle(cornerRadius: 18).stroke(TrechoColors.hairline(scheme), lineWidth: 1))
            )
        }
        .buttonStyle(.plain)
    }

    private func circleFill(for record: DailyRecord?, isToday: Bool) -> Color {
        if record?.isMet == true { return TrechoColors.primary(scheme) }
        if record?.isRestDay == true { return TrechoColors.ochreWash }
        return isToday ? TrechoColors.subtle(scheme) : TrechoColors.subtle(scheme).opacity(0.55)
    }

    private func shortWeekdayLabel(for day: LocalDay) -> String {
        let formatter = DateFormatter()
        formatter.dateFormat = "EEEEE"
        return formatter.string(from: day.toDate(hour: 12))
    }

    // MARK: - Rest Day Footer

    private var restDayFooter: some View {
        HStack {
            if store.state.isRestDayToday {
                Button("home_rest_day_resume") {
                    store.setRestDayToday(false)
                }
                .font(TrechoFonts.body(14, weight: .semibold))
                .foregroundColor(TrechoColors.primary(scheme))
            } else {
                Button("home_rest_day_link") {
                    showRestDayAlert = true
                }
                .font(TrechoFonts.body(13.5, weight: .medium))
                .foregroundColor(TrechoColors.muted(scheme))
            }
        }
        .padding(.top, 4)
    }
}
