import SwiftUI

struct SettingsView: View {
    @ObservedObject var store: TrechoStore
    @Environment(\.colorScheme) private var scheme

    @State private var showGoalSheet = false

    var body: some View {
        List {
            Section("settings_section_walk") {
                Button {
                    showGoalSheet = true
                } label: {
                    HStack {
                        Text("settings_daily_goal")
                            .foregroundColor(TrechoColors.ink(scheme))
                        Spacer()
                        Text(String(format: NSLocalizedString("preset_sub_fmt", comment: ""), formatSteps(store.state.dailyGoal), stepsToWalkMinutes(store.state.dailyGoal)))
                            .foregroundColor(TrechoColors.muted(scheme))
                    }
                }

                Picker("settings_reset_hour", selection: Binding(
                    get: { store.state.resetHour },
                    set: { store.setResetHour($0) }
                )) {
                    ForEach(0...6, id: \.self) { hour in
                        Text(formattedResetHour(hour)).tag(hour)
                    }
                }

                Picker("settings_breath_duration", selection: Binding(
                    get: { store.state.pauseBreathSeconds },
                    set: { store.setPauseBreathSeconds($0) }
                )) {
                    Text("breath_5s").tag(5)
                    Text("breath_10s_rec").tag(10)
                    Text("breath_15s").tag(15)
                }

                Toggle("settings_rest_day_title", isOn: Binding(
                    get: { store.state.isRestDayToday },
                    set: { store.setRestDayToday($0) }
                ))
            }

            Section("settings_section_apps") {
                NavigationLink("apps_title") {
                    AppsSetupView(store: store)
                }
            }

            Section("settings_section_beta") {
                Button("beta_add_500_steps") {
                    store.debugAddSteps(500)
                }
                Button("beta_preview_pause") {
                    store.debugPreviewPause()
                }
                Button("beta_cycle_biome") {
                    let all = SceneBiome.allCases
                    if let current = store.sceneDebug.biome, let idx = all.firstIndex(of: current) {
                        store.sceneDebug.biome = all[(idx + 1) % all.count]
                    } else {
                        store.sceneDebug.biome = all.first
                    }
                }
                if store.sceneDebug.isActive || store.state.debugBonusSteps > 0 {
                    Button("beta_reset_preview", role: .destructive) {
                        store.sceneDebug = SceneDebugOverride()
                        store.debugResetTodaySteps()
                    }
                }
            }

            Section("settings_section_privacy") {
                VStack(alignment: .leading, spacing: 6) {
                    Text("onb_1_seal")
                        .font(TrechoFonts.body(14, weight: .semibold))
                        .foregroundColor(TrechoColors.primary(scheme))
                    Text("settings_privacy_body")
                        .font(TrechoFonts.body(13))
                        .foregroundColor(TrechoColors.muted(scheme))
                }
                .padding(.vertical, 4)
            }
        }
        .scrollContentBackground(.hidden)
        .background(TrechoColors.canvas(scheme).ignoresSafeArea())
        .navigationTitle("settings_title")
        .sheet(isPresented: $showGoalSheet) {
            WalkGoalPickerSheet(currentGoal: store.state.dailyGoal) { newGoal in
                store.setDailyGoal(newGoal)
            }
        }
    }

    private func formattedResetHour(_ hour: Int) -> String {
        var comps = DateComponents()
        comps.hour = hour
        comps.minute = 0
        let date = Calendar.current.date(from: comps) ?? Date()
        let fmt = DateFormatter()
        fmt.timeStyle = .short
        fmt.dateStyle = .none
        return fmt.string(from: date)
    }
}
