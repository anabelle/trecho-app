import SwiftUI
import UIKit

private enum MomentSheetStage {
    case choose
    case breathe
    case confirm
}

/// Trecho's calm pause screen, tuned to PNAS 2023 (one sec) findings:
/// - The primary, largest action is always "Go back" (offering the easy exit was the strongest lever).
/// - Choosing to enter opens a deliberate breathing pause (10s default, configurable 5s/10s) with no guilt.
struct PauseOverlayView: View {
    let app: PausedAppItem
    @ObservedObject var store: TrechoStore

    @Environment(\.colorScheme) private var scheme
    @Environment(\.openURL) private var openURL

    @State private var showMomentSheet = false
    @State private var sheetStage: MomentSheetStage = .choose
    @State private var selectedMinutes = 5
    @State private var noteText = ""
    @State private var breathProgress: Double = 0
    @State private var breathRemaining: Int = 10
    @State private var handoffMessage: String? = nil

    private var sceneSpec: DailySceneSpec {
        DailySceneEngine.compose(for: store.state.logicalDay, override: store.sceneDebug)
    }

    var body: some View {
        ZStack {
            TrailSceneView(
                spec: sceneSpec,
                progress: store.state.progressFraction,
                showBottomScrim: true,
                showTopScrim: true
            )
            .ignoresSafeArea()

            VStack(spacing: 18) {
                // Top chip: app name + remaining walk
                HStack {
                    AbetoChip(background: TrechoColors.paperVellum, borderColor: TrechoColors.abetoInk) {
                        HStack(spacing: 6) {
                            Image(systemName: app.sfSymbol)
                                .font(.caption.bold())
                            Text(app.name)
                                .font(TrechoFonts.body(13, weight: .semibold))
                        }
                        .foregroundColor(TrechoColors.abetoInk)
                    }
                    Spacer()
                }
                .padding(.top, 12)

                VStack(alignment: .leading, spacing: 8) {
                    Text("pause_title")
                        .font(TrechoFonts.display(32))
                        .foregroundColor(TrechoColors.sumiInk)
                    Text(String(format: NSLocalizedString("pause_subtitle_fmt", comment: ""), formatSteps(store.state.remainingSteps), store.state.remainingWalkMinutes))
                        .font(TrechoFonts.body(16, weight: .medium))
                        .foregroundColor(TrechoColors.sumiInk.opacity(0.85))
                }
                .frame(maxWidth: .infinity, alignment: .leading)

                Spacer()

                if let msg = handoffMessage {
                    Text(msg)
                        .font(TrechoFonts.body(14, weight: .semibold))
                        .foregroundColor(.white)
                        .padding(14)
                        .frame(maxWidth: .infinity)
                        .background(RoundedRectangle(cornerRadius: 14).fill(TrechoColors.pinePrimary))
                }

                // PRIMARY ACTION: Easy, generous "Go back" button (PNAS 2023 #1 lever)
                Button {
                    let generator = UINotificationFeedbackGenerator()
                    generator.notificationOccurred(.success)
                    store.recordReturnedFromPause()
                } label: {
                    HStack(spacing: 8) {
                        Image(systemName: "arrow.uturn.backward")
                            .font(.system(size: 17, weight: .bold))
                        Text("pause_go_back")
                            .font(TrechoFonts.body(18, weight: .bold))
                    }
                    .foregroundColor(TrechoColors.paperVellum)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 18)
                    .background(
                        RoundedRectangle(cornerRadius: 18, style: .continuous)
                            .fill(TrechoColors.pinePrimary)
                            .overlay(RoundedRectangle(cornerRadius: 18).stroke(TrechoColors.abetoInk, lineWidth: 2))
                    )
                }
                .buttonStyle(.plain)

                // SECONDARY ACTION: Smaller, deliberate moment pass
                Button {
                    breathRemaining = store.state.pauseBreathSeconds
                    breathProgress = 0
                    sheetStage = .choose
                    showMomentSheet = true
                } label: {
                    Text("pause_need_moment")
                        .font(TrechoFonts.body(14, weight: .medium))
                        .foregroundColor(.white.opacity(0.92))
                        .padding(.vertical, 8)
                }
                .buttonStyle(.plain)
                .padding(.bottom, 12)
            }
            .padding(.horizontal, 22)
        }
        .sheet(isPresented: $showMomentSheet) {
            momentSheet
                .presentationDetents([.medium])
                .presentationDragIndicator(.visible)
        }
    }

    private var momentSheet: some View {
        VStack(spacing: 20) {
            switch sheetStage {
            case .choose:
                Text("moment_choose_title")
                    .font(TrechoFonts.display(24))
                    .foregroundColor(TrechoColors.ink(scheme))
                    .frame(maxWidth: .infinity, alignment: .leading)

                HStack(spacing: 10) {
                    ForEach([5, 10, 15], id: \.self) { mins in
                        let selected = selectedMinutes == mins
                        Button {
                            selectedMinutes = mins
                        } label: {
                            Text("\(mins) min")
                                .font(TrechoFonts.body(15, weight: .semibold))
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 12)
                                .background(
                                    RoundedRectangle(cornerRadius: 12)
                                        .fill(selected ? TrechoColors.primary(scheme) : TrechoColors.subtle(scheme))
                                )
                                .foregroundColor(selected ? TrechoColors.onPrimary(scheme) : TrechoColors.ink(scheme))
                        }
                        .buttonStyle(.plain)
                    }
                }

                TextField("moment_note_placeholder", text: $noteText)
                    .font(TrechoFonts.body(15))
                    .padding(12)
                    .background(
                        RoundedRectangle(cornerRadius: 12)
                            .fill(TrechoColors.vellum(scheme))
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(TrechoColors.hairline(scheme), lineWidth: 1))
                    )

                Spacer()

                PrimaryTrechoButton(title: "moment_start_breath") {
                    startBreathingCountdown()
                }

            case .breathe:
                Spacer()
                ZStack {
                    Circle()
                        .stroke(TrechoColors.hairline(scheme), lineWidth: 8)
                        .frame(width: 132, height: 132)
                    Circle()
                        .trim(from: 0, to: breathProgress)
                        .stroke(TrechoColors.primary(scheme), style: StrokeStyle(lineWidth: 8, lineCap: .round))
                        .rotationEffect(.degrees(-90))
                        .frame(width: 132, height: 132)
                    VStack(spacing: 2) {
                        Text("\(breathRemaining)")
                            .font(TrechoFonts.display(36))
                            .foregroundColor(TrechoColors.ink(scheme))
                        Text("moment_breathe_label")
                            .font(TrechoFonts.body(12))
                            .foregroundColor(TrechoColors.muted(scheme))
                    }
                }
                Text("moment_breathe_hint")
                    .font(TrechoFonts.body(14))
                    .foregroundColor(TrechoColors.muted(scheme))
                Spacer()
                Button("pause_go_back") {
                    showMomentSheet = false
                    store.recordReturnedFromPause()
                }
                .font(TrechoFonts.body(15, weight: .semibold))
                .foregroundColor(TrechoColors.primary(scheme))

            case .confirm:
                Spacer()
                Text(String(format: NSLocalizedString("moment_ready_title_fmt", comment: ""), app.name, selectedMinutes))
                    .font(TrechoFonts.display(22))
                    .foregroundColor(TrechoColors.ink(scheme))
                    .multilineTextAlignment(.center)
                Spacer()
                PrimaryTrechoButton(title: "moment_enter_btn") {
                    showMomentSheet = false
                    store.grantEmergencyUnlock(app: app, durationMinutes: selectedMinutes, note: noteText)
                    if let url = app.launchURL {
                        openURL(url)
                    } else {
                        handoffMessage = String(format: NSLocalizedString("moment_switch_manual_fmt", comment: ""), app.name, selectedMinutes)
                    }
                }
                Button("pause_go_back") {
                    showMomentSheet = false
                    store.recordReturnedFromPause()
                }
                .font(TrechoFonts.body(14, weight: .medium))
                .foregroundColor(TrechoColors.muted(scheme))
            }
        }
        .padding(22)
        .background(TrechoColors.canvas(scheme).ignoresSafeArea())
    }

    private func startBreathingCountdown() {
        let total = max(5, store.state.pauseBreathSeconds)
        breathRemaining = total
        breathProgress = 0
        sheetStage = .breathe

        Task {
            for elapsed in 1...total {
                try? await Task.sleep(nanoseconds: 1_000_000_000)
                await MainActor.run {
                    withAnimation(.linear(duration: 0.95)) {
                        breathProgress = Double(elapsed) / Double(total)
                    }
                    breathRemaining = max(0, total - elapsed)
                }
            }
            await MainActor.run {
                if sheetStage == .breathe {
                    sheetStage = .confirm
                }
            }
        }
    }
}
