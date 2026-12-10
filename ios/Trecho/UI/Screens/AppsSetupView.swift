import SwiftUI

struct AppsSetupView: View {
    @ObservedObject var store: TrechoStore
    @Environment(\.colorScheme) private var scheme
    @Environment(\.openURL) private var openURL

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                Text("apps_intro")
                    .font(TrechoFonts.body(14.5))
                    .foregroundColor(TrechoColors.muted(scheme))

                // Shortcuts Automation guided card
                VStack(alignment: .leading, spacing: 12) {
                    HStack {
                        Label("shortcuts_card_title", systemImage: "sparkles.rectangle.stack")
                            .font(TrechoFonts.body(16, weight: .semibold))
                            .foregroundColor(TrechoColors.ink(scheme))
                        Spacer()
                        if store.state.shortcutsConfigured {
                            Image(systemName: "checkmark.circle.fill")
                                .foregroundColor(TrechoColors.primary(scheme))
                        }
                    }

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
                                .font(TrechoFonts.body(13.5, weight: .semibold))
                                .padding(.horizontal, 14)
                                .padding(.vertical, 9)
                                .background(Capsule().fill(TrechoColors.primary(scheme)))
                                .foregroundColor(TrechoColors.onPrimary(scheme))
                        }
                        .buttonStyle(.plain)

                        Button {
                            store.markShortcutsConfigured(!store.state.shortcutsConfigured)
                        } label: {
                            HStack(spacing: 5) {
                                Image(systemName: store.state.shortcutsConfigured ? "checkmark.circle.fill" : "circle")
                                Text("shortcuts_done_btn")
                            }
                            .font(TrechoFonts.body(13, weight: .medium))
                            .padding(.horizontal, 12)
                            .padding(.vertical, 9)
                            .background(Capsule().fill(TrechoColors.subtle(scheme)))
                            .foregroundColor(store.state.shortcutsConfigured ? TrechoColors.primary(scheme) : TrechoColors.ink(scheme))
                        }
                        .buttonStyle(.plain)

                        Button {
                            store.debugPreviewPause()
                        } label: {
                            Text("preview_pause_btn")
                                .font(TrechoFonts.body(13, weight: .medium))
                                .padding(.horizontal, 12)
                                .padding(.vertical, 9)
                                .background(Capsule().fill(TrechoColors.subtle(scheme)))
                                .foregroundColor(TrechoColors.ink(scheme))
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(16)
                .background(
                    RoundedRectangle(cornerRadius: 18, style: .continuous)
                        .fill(TrechoColors.vellum(scheme))
                        .overlay(RoundedRectangle(cornerRadius: 18).stroke(TrechoColors.hairline(scheme), lineWidth: 1))
                )

                Text("apps_curated_header")
                    .font(TrechoFonts.body(14, weight: .semibold))
                    .foregroundColor(TrechoColors.muted(scheme))
                    .padding(.top, 4)

                VStack(spacing: 8) {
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
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(item.name)
                                        .font(TrechoFonts.body(15, weight: .medium))
                                        .foregroundColor(TrechoColors.ink(scheme))
                                    Text(selected ? "apps_status_locked" : "apps_status_open")
                                        .font(TrechoFonts.body(12))
                                        .foregroundColor(selected ? TrechoColors.primary(scheme) : TrechoColors.muted(scheme))
                                }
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
            .padding(18)
        }
        .background(TrechoColors.canvas(scheme).ignoresSafeArea())
        .navigationTitle("apps_title")
    }
}
