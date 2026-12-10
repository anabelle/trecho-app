import CoreMotion
import SwiftUI

struct OnboardingView: View {
    @ObservedObject var store: TrechoStore
    @Environment(\.colorScheme) private var scheme
    @Environment(\.openURL) private var openURL

    @State private var step = 1

    var body: some View {
        switch step {
        case 1:
            welcomeStep
        case 2:
            goalStep
        case 3:
            appsStep
        default:
            permissionsAndShortcutsStep
        }
    }

    // MARK: - Step 1: Promise over the illustrated trail

    private var welcomeStep: some View {
        let spec = DailySceneEngine.compose(for: store.state.logicalDay)
        return ZStack {
            TrailSceneView(spec: spec, progress: 0.56, showBottomScrim: true, showTopScrim: true)
                .ignoresSafeArea()

            VStack(alignment: .leading, spacing: 14) {
                AbetoChip(background: TrechoColors.paperVellum, borderColor: TrechoColors.abetoInk) {
                    Text("onb_1_seal")
                        .font(TrechoFonts.body(12, weight: .semibold))
                        .foregroundColor(TrechoColors.abetoInk)
                }
                .padding(.top, 16)

                Text("onb_1_title")
                    .font(TrechoFonts.display(34))
                    .foregroundColor(TrechoColors.sumiInk)
                    .fixedSize(horizontal: false, vertical: true)

                Text("onb_1_body")
                    .font(TrechoFonts.body(16))
                    .foregroundColor(TrechoColors.sumiInk.opacity(0.86))
                    .fixedSize(horizontal: false, vertical: true)

                Spacer()

                PrimaryTrechoButton(title: "onb_start", systemImage: "arrow.right") {
                    withAnimation(.easeInOut(duration: 0.25)) { step = 2 }
                }
                .padding(.bottom, 12)
            }
            .padding(.horizontal, 22)
        }
    }

    // MARK: - Step 2: Walk Goal

    private var goalStep: some View {
        VStack(alignment: .leading, spacing: 16) {
            stepHeader(current: 2, total: 4)

            Text("onb_2_title")
                .font(TrechoFonts.display(30))
                .foregroundColor(TrechoColors.ink(scheme))

            Text("onb_2_body")
                .font(TrechoFonts.body(15))
                .foregroundColor(TrechoColors.muted(scheme))

            VStack(spacing: 10) {
                ForEach(WalkPreset.all) { preset in
                    let isSelected = store.state.dailyGoal == preset.steps
                    Button {
                        store.setDailyGoal(preset.steps)
                    } label: {
                        HStack {
                            VStack(alignment: .leading, spacing: 3) {
                                Text(LocalizedStringKey(preset.titleKey))
                                    .font(TrechoFonts.body(16, weight: .semibold))
                                    .foregroundColor(TrechoColors.ink(scheme))
                                Text(String(format: NSLocalizedString("preset_sub_fmt", comment: ""), formatSteps(preset.steps), stepsToWalkMinutes(preset.steps)))
                                    .font(TrechoFonts.body(13))
                                    .foregroundColor(TrechoColors.muted(scheme))
                            }
                            Spacer()
                            Image(systemName: isSelected ? "checkmark.circle.fill" : "circle")
                                .font(.title3)
                                .foregroundColor(isSelected ? TrechoColors.primary(scheme) : TrechoColors.muted(scheme))
                        }
                        .padding(16)
                        .background(
                            RoundedRectangle(cornerRadius: 16, style: .continuous)
                                .fill(isSelected ? TrechoColors.primary(scheme).opacity(0.12) : TrechoColors.vellum(scheme))
                                .overlay(
                                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                                        .stroke(isSelected ? TrechoColors.primary(scheme) : TrechoColors.hairline(scheme), lineWidth: 1.2)
                                )
                        )
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(.top, 6)

            Spacer()

            PrimaryTrechoButton(title: "onb_next") {
                withAnimation { step = 3 }
            }
        }
        .padding(22)
        .background(TrechoColors.canvas(scheme).ignoresSafeArea())
    }

    // MARK: - Step 3: Resting Apps

    private var appsStep: some View {
        VStack(alignment: .leading, spacing: 14) {
            stepHeader(current: 3, total: 4)

            Text("onb_3_title")
                .font(TrechoFonts.display(28))
                .foregroundColor(TrechoColors.ink(scheme))

            Text("onb_3_body")
                .font(TrechoFonts.body(14))
                .foregroundColor(TrechoColors.muted(scheme))

            ScrollView {
                LazyVStack(spacing: 8) {
                    ForEach(PausedAppItem.curated) { item in
                        let selected = store.state.selectedAppIds.contains(item.id)
                        Button {
                            store.toggleSelectedApp(item.id)
                        } label: {
                            HStack(spacing: 12) {
                                Image(systemName: item.sfSymbol)
                                    .frame(width: 34, height: 34)
                                    .background(Circle().fill(TrechoColors.subtle(scheme)))
                                    .foregroundColor(TrechoColors.ink(scheme))
                                Text(item.name)
                                    .font(TrechoFonts.body(15, weight: .medium))
                                    .foregroundColor(TrechoColors.ink(scheme))
                                Spacer()
                                Image(systemName: selected ? "checkmark.circle.fill" : "circle")
                                    .font(.title3)
                                    .foregroundColor(selected ? TrechoColors.primary(scheme) : TrechoColors.muted(scheme))
                            }
                            .padding(.horizontal, 14)
                            .padding(.vertical, 11)
                            .background(
                                RoundedRectangle(cornerRadius: 14, style: .continuous)
                                    .fill(TrechoColors.vellum(scheme))
                                    .overlay(
                                        RoundedRectangle(cornerRadius: 14, style: .continuous)
                                            .stroke(selected ? TrechoColors.primary(scheme) : TrechoColors.hairline(scheme), lineWidth: 1)
                                    )
                            )
                        }
                        .buttonStyle(.plain)
                    }
                }
            }

            PrimaryTrechoButton(title: "onb_next") {
                withAnimation { step = 4 }
            }
        }
        .padding(22)
        .background(TrechoColors.canvas(scheme).ignoresSafeArea())
    }

    // MARK: - Step 4: Motion Permission & Shortcuts Automation

    private var permissionsAndShortcutsStep: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                stepHeader(current: 4, total: 4)

                Text("onb_4_title")
                    .font(TrechoFonts.display(28))
                    .foregroundColor(TrechoColors.ink(scheme))

                Text("onb_4_body")
                    .font(TrechoFonts.body(14))
                    .foregroundColor(TrechoColors.muted(scheme))

                // Motion & Fitness card
                VStack(alignment: .leading, spacing: 10) {
                    HStack {
                        Label("onb_perm_steps_title", systemImage: "figure.walk")
                            .font(TrechoFonts.body(16, weight: .semibold))
                            .foregroundColor(TrechoColors.ink(scheme))
                        Spacer()
                        if store.motionStatus == .authorized {
                            Image(systemName: "checkmark.circle.fill")
                                .foregroundColor(TrechoColors.primary(scheme))
                        }
                    }
                    Text("onb_perm_steps_sub")
                        .font(TrechoFonts.body(13))
                        .foregroundColor(TrechoColors.muted(scheme))

                    if store.motionStatus != .authorized {
                        Button {
                            Task { await store.requestMotionPermission() }
                        } label: {
                            Text("allow_steps_btn")
                                .font(TrechoFonts.body(14, weight: .semibold))
                                .padding(.horizontal, 16)
                                .padding(.vertical, 10)
                                .background(Capsule().fill(TrechoColors.primary(scheme)))
                                .foregroundColor(TrechoColors.onPrimary(scheme))
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(16)
                .background(
                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .fill(TrechoColors.vellum(scheme))
                        .overlay(RoundedRectangle(cornerRadius: 16).stroke(TrechoColors.hairline(scheme), lineWidth: 1))
                )

                // Shortcuts Automation card
                VStack(alignment: .leading, spacing: 10) {
                    Label("shortcuts_card_title", systemImage: "sparkles.rectangle.stack")
                        .font(TrechoFonts.body(16, weight: .semibold))
                        .foregroundColor(TrechoColors.ink(scheme))

                    Text("shortcuts_card_body")
                        .font(TrechoFonts.body(13))
                        .foregroundColor(TrechoColors.muted(scheme))

                    VStack(alignment: .leading, spacing: 6) {
                        Text("shortcuts_step_1")
                        Text("shortcuts_step_2")
                        Text("shortcuts_step_3")
                        Text("shortcuts_step_4")
                    }
                    .font(TrechoFonts.body(13))
                    .foregroundColor(TrechoColors.ink(scheme))

                    HStack(spacing: 10) {
                        Button {
                            if let url = URL(string: "shortcuts://") {
                                openURL(url)
                            }
                        } label: {
                            Text("open_shortcuts_btn")
                                .font(TrechoFonts.body(14, weight: .semibold))
                                .padding(.horizontal, 16)
                                .padding(.vertical, 10)
                                .background(Capsule().fill(TrechoColors.ochre(scheme)))
                                .foregroundColor(.white)
                        }
                        .buttonStyle(.plain)

                        Button {
                            store.markShortcutsConfigured(!store.state.shortcutsConfigured)
                        } label: {
                            HStack(spacing: 5) {
                                Image(systemName: store.state.shortcutsConfigured ? "checkmark.circle.fill" : "circle")
                                Text("shortcuts_done_btn")
                            }
                            .font(TrechoFonts.body(13.5, weight: .medium))
                            .padding(.horizontal, 14)
                            .padding(.vertical, 10)
                            .background(Capsule().fill(TrechoColors.subtle(scheme)))
                            .foregroundColor(store.state.shortcutsConfigured ? TrechoColors.primary(scheme) : TrechoColors.ink(scheme))
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(16)
                .background(
                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .fill(TrechoColors.vellum(scheme))
                        .overlay(RoundedRectangle(cornerRadius: 16).stroke(TrechoColors.hairline(scheme), lineWidth: 1))
                )

                PrimaryTrechoButton(title: "onb_done") {
                    store.completeOnboarding()
                }
                .padding(.top, 6)
            }
            .padding(22)
        }
        .background(TrechoColors.canvas(scheme).ignoresSafeArea())
    }

    private func stepHeader(current: Int, total: Int) -> some View {
        HStack {
            if current > 1 {
                Button {
                    withAnimation { step = max(1, step - 1) }
                } label: {
                    Label("back", systemImage: "chevron.left")
                        .font(TrechoFonts.body(14, weight: .medium))
                        .foregroundColor(TrechoColors.primary(scheme))
                }
            }
            Spacer()
            Text("\(current) / \(total)")
                .font(TrechoFonts.body(13, weight: .medium))
                .foregroundColor(TrechoColors.muted(scheme))
        }
    }
}
