import SwiftUI

struct WalkPreset: Identifiable {
    let id: Int
    let steps: Int
    let titleKey: String

    static let all: [WalkPreset] = [
        WalkPreset(id: 500, steps: 500, titleKey: "preset_get_up"),
        WalkPreset(id: 1000, steps: 1000, titleKey: "preset_short"),
        WalkPreset(id: 2000, steps: 2000, titleKey: "preset_gentle"),
        WalkPreset(id: 3500, steps: 3500, titleKey: "preset_nice"),
        WalkPreset(id: 5000, steps: 5000, titleKey: "preset_long"),
        WalkPreset(id: 10000, steps: 10000, titleKey: "preset_marathon")
    ]
}

/// Crisp ligne-claire hard-shadow pill matching Trecho's Abeto visual identity.
struct AbetoChip<Content: View>: View {
    var background: Color = TrechoColors.paperVellum
    var borderColor: Color = TrechoColors.abetoInk
    @ViewBuilder var content: () -> Content

    var body: some View {
        content()
            .padding(.horizontal, 14)
            .padding(.vertical, 8)
            .background(
                Capsule()
                    .fill(background)
                    .overlay(Capsule().stroke(borderColor, lineWidth: 1.75))
                    .background(
                        Capsule()
                            .fill(borderColor)
                            .offset(x: 2.5, y: 2.5)
                    )
            )
    }
}

struct PrimaryTrechoButton: View {
    let title: LocalizedStringKey
    var systemImage: String? = nil
    let action: () -> Void
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                if let systemImage {
                    Image(systemName: systemImage)
                        .font(.system(size: 16, weight: .semibold))
                }
                Text(title)
                    .font(TrechoFonts.body(16, weight: .semibold))
            }
            .foregroundColor(TrechoColors.onPrimary(scheme))
            .frame(maxWidth: .infinity)
            .padding(.vertical, 16)
            .background(
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .fill(TrechoColors.primary(scheme))
            )
        }
        .buttonStyle(.plain)
    }
}

struct WalkGoalPickerSheet: View {
    let currentGoal: Int
    let onSave: (Int) -> Void

    @Environment(\.dismiss) private var dismiss
    @Environment(\.colorScheme) private var scheme
    @State private var selectedSteps: Int

    init(currentGoal: Int, onSave: @escaping (Int) -> Void) {
        self.currentGoal = currentGoal
        self.onSave = onSave
        _selectedSteps = State(initialValue: currentGoal)
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 20) {
                Text("goal_picker_title")
                    .font(TrechoFonts.display(26))
                    .foregroundColor(TrechoColors.ink(scheme))
                    .frame(maxWidth: .infinity, alignment: .leading)

                VStack(spacing: 10) {
                    ForEach(WalkPreset.all) { preset in
                        let selected = selectedSteps == preset.steps
                        Button {
                            selectedSteps = preset.steps
                        } label: {
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(LocalizedStringKey(preset.titleKey))
                                        .font(TrechoFonts.body(16, weight: .semibold))
                                        .foregroundColor(TrechoColors.ink(scheme))
                                    Text(String(format: NSLocalizedString("preset_sub_fmt", comment: ""), formatSteps(preset.steps), stepsToWalkMinutes(preset.steps)))
                                        .font(TrechoFonts.body(13))
                                        .foregroundColor(TrechoColors.muted(scheme))
                                }
                                Spacer()
                                Image(systemName: selected ? "checkmark.circle.fill" : "circle")
                                    .foregroundColor(selected ? TrechoColors.primary(scheme) : TrechoColors.muted(scheme))
                                    .font(.title3)
                            }
                            .padding(14)
                            .background(
                                RoundedRectangle(cornerRadius: 14, style: .continuous)
                                    .fill(selected ? TrechoColors.primary(scheme).opacity(0.12) : TrechoColors.vellum(scheme))
                                    .overlay(
                                        RoundedRectangle(cornerRadius: 14, style: .continuous)
                                            .stroke(selected ? TrechoColors.primary(scheme) : TrechoColors.hairline(scheme), lineWidth: 1.2)
                                    )
                            )
                        }
                        .buttonStyle(.plain)
                    }
                }

                // Fine-tune stepper
                HStack {
                    Text("goal_custom")
                        .font(TrechoFonts.body(14, weight: .medium))
                        .foregroundColor(TrechoColors.muted(scheme))
                    Spacer()
                    Stepper(
                        "\(formatSteps(selectedSteps))",
                        value: $selectedSteps,
                        in: TrechoState.minDailyGoal...TrechoState.maxDailyGoal,
                        step: 250
                    )
                    .fixedSize()
                }
                .padding(.top, 4)

                Spacer()

                PrimaryTrechoButton(title: "save") {
                    onSave(selectedSteps)
                    dismiss()
                }
            }
            .padding(20)
            .background(TrechoColors.canvas(scheme).ignoresSafeArea())
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("cancel") { dismiss() }
                }
            }
        }
    }
}
