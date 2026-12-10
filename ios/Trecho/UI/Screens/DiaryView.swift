import SwiftUI

struct DiaryView: View {
    @ObservedObject var store: TrechoStore
    @Environment(\.colorScheme) private var scheme
    @State private var expandedDayId: String? = nil

    private var metCount: Int {
        store.state.history.filter(\.isMet).count
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text(String(format: NSLocalizedString("diary_summary_fmt", comment: ""), metCount, max(1, store.state.history.count)))
                    .font(TrechoFonts.body(14))
                    .foregroundColor(TrechoColors.muted(scheme))

                ForEach(store.state.history) { record in
                    let spec = DailySceneEngine.compose(for: record.logicalDay)
                    let isExpanded = expandedDayId == record.id && !record.emergencies.isEmpty

                    VStack(alignment: .leading, spacing: 10) {
                        HStack(spacing: 12) {
                            // Daily landscape thumbnail
                            if let thumb = TrechoArtwork.uiImage(named: spec.biome.worldAssetName(isWide: false)) {
                                Image(uiImage: thumb)
                                    .resizable()
                                    .scaledToFill()
                                    .frame(width: 52, height: 52)
                                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                            }

                            VStack(alignment: .leading, spacing: 3) {
                                Text(dayTitle(for: record.logicalDay))
                                    .font(TrechoFonts.body(15, weight: .semibold))
                                    .foregroundColor(TrechoColors.ink(scheme))
                                Text("\(formatSteps(record.steps)) / \(formatSteps(record.goal))")
                                    .font(TrechoFonts.body(13))
                                    .foregroundColor(TrechoColors.muted(scheme))
                                if record.returnedCount > 0 {
                                    Text(String(format: NSLocalizedString("diary_returned_fmt", comment: ""), record.returnedCount))
                                        .font(TrechoFonts.body(12, weight: .medium))
                                        .foregroundColor(TrechoColors.primary(scheme))
                                }
                            }

                            Spacer()

                            if record.isMet {
                                Image(systemName: "checkmark.circle.fill")
                                    .foregroundColor(TrechoColors.primary(scheme))
                                    .font(.title3)
                            } else if record.isRestDay {
                                Label("diary_rest_day", systemImage: "moon.fill")
                                    .font(TrechoFonts.body(12, weight: .semibold))
                                    .foregroundColor(TrechoColors.ochre(scheme))
                            }
                        }
                        .contentShape(Rectangle())
                        .onTapGesture {
                            if !record.emergencies.isEmpty {
                                withAnimation {
                                    expandedDayId = isExpanded ? nil : record.id
                                }
                            }
                        }

                        if !record.emergencies.isEmpty {
                            HStack {
                                Text(String(format: NSLocalizedString("diary_moments_count_fmt", comment: ""), record.emergencies.count))
                                    .font(TrechoFonts.body(12, weight: .medium))
                                    .foregroundColor(TrechoColors.ochre(scheme))
                                Spacer()
                                Image(systemName: isExpanded ? "chevron.up" : "chevron.down")
                                    .font(.caption)
                                    .foregroundColor(TrechoColors.muted(scheme))
                            }
                            .onTapGesture {
                                withAnimation {
                                    expandedDayId = isExpanded ? nil : record.id
                                }
                            }
                        }

                        if isExpanded {
                            Divider()
                            VStack(alignment: .leading, spacing: 6) {
                                ForEach(record.emergencies) { item in
                                    HStack(alignment: .top) {
                                        Text(timeString(item.startedAt))
                                            .font(TrechoFonts.body(12, weight: .medium))
                                            .foregroundColor(TrechoColors.muted(scheme))
                                            .frame(width: 44, alignment: .leading)
                                        VStack(alignment: .leading, spacing: 2) {
                                            Text("\(item.appLabel) · \(item.durationMinutes) min")
                                                .font(TrechoFonts.body(13, weight: .medium))
                                                .foregroundColor(TrechoColors.ink(scheme))
                                            if let note = item.note {
                                                Text(note)
                                                    .font(TrechoFonts.editorial(13, italic: true))
                                                    .foregroundColor(TrechoColors.muted(scheme))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    .padding(14)
                    .background(
                        RoundedRectangle(cornerRadius: 16, style: .continuous)
                            .fill(TrechoColors.vellum(scheme))
                            .overlay(RoundedRectangle(cornerRadius: 16).stroke(TrechoColors.hairline(scheme), lineWidth: 1))
                    )
                }
            }
            .padding(18)
        }
        .background(TrechoColors.canvas(scheme).ignoresSafeArea())
        .navigationTitle("diary_title")
    }

    private func dayTitle(for day: LocalDay) -> String {
        if day == store.state.logicalDay {
            return NSLocalizedString("diary_today", comment: "")
        }
        if day == store.state.logicalDay.addingDays(-1) {
            return NSLocalizedString("diary_yesterday", comment: "")
        }
        let formatter = DateFormatter()
        formatter.dateFormat = "EEEE d MMM"
        return formatter.string(from: day.toDate(hour: 12)).capitalized
    }

    private func timeString(_ date: Date) -> String {
        let formatter = DateFormatter()
        formatter.dateFormat = "HH:mm"
        return formatter.string(from: date)
    }
}
