import HeroSheetShared
import SwiftUI

/// One character in the list: monogram, name, class line, HP bar and a menu.
struct CharacterCard: View {
    let item: CharacterListItem
    /// The character opened last, shown under "Last played".
    let highlighted: Bool
    let onOpen: () -> Void
    let onDuplicate: () -> Void
    let onDelete: () -> Void
    @Environment(\.dynamicTypeSize) private var typeSize
    @ScaledMetric(relativeTo: .title2) private var monogramSize: CGFloat = 52

    var body: some View {
        HStack(spacing: 0) {
            Button(action: onOpen) {
                HStack(spacing: 14) {
                    // Only decoration; at the largest sizes the name needs its room.
                    if !typeSize.isAccessibilitySize { monogram }
                    VStack(alignment: .leading, spacing: 3) {
                        Text(item.name).font(LanternFont.titleMedium).foregroundColor(Lantern.onSurface)
                        Text(item.summary).font(LanternFont.bodyMedium).foregroundColor(Lantern.onSurfaceVariant)
                        if let max = item.hpMax?.int32Value { hitPoints(max: max) }
                    }
                    .multilineTextAlignment(.leading)
                }
                .padding(.vertical, 12)
                .padding(.leading, 14)
                .frame(maxWidth: .infinity, alignment: .leading)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityElement(children: .combine)
            Menu {
                actions
            } label: {
                Image(systemName: "ellipsis")
                    .foregroundColor(Lantern.onSurfaceVariant)
                    .frame(width: touchTarget + 4)
                    .frame(minHeight: touchTarget, maxHeight: .infinity)
                    .contentShape(Rectangle())
            }
            .accessibilityLabel(tr("More options for %1$@", item.name))
        }
        .lanternCard(
            LanternShape.large,
            fill: highlighted ? Lantern.surfaceContainerHigh : Lantern.surfaceContainer,
            border: highlighted ? Lantern.primary.opacity(0.5) : Lantern.outlineVariant
        )
        .contentShape(.contextMenuPreview, LanternShape.rounded(LanternShape.large))
        .contextMenu { actions }
    }

    @ViewBuilder private var actions: some View {
        Button(action: onDuplicate) { Label(tr("Duplicate"), systemImage: "plus.square.on.square") }
        Button(role: .destructive, action: onDelete) { Label(tr("Delete"), systemImage: "trash") }
    }

    private var monogram: some View {
        let initial = item.name.trimmingCharacters(in: .whitespaces).prefix(1).uppercased()
        return Text(initial.isEmpty ? "?" : initial)
            .font(LanternFont.headlineSmall)
            .foregroundColor(highlighted ? Lantern.onPrimaryContainer : Lantern.onSurface)
            .frame(width: min(monogramSize, 76), height: min(monogramSize, 76))
            .background(LanternShape.rounded(LanternShape.medium).fill(highlighted ? Lantern.primaryContainer : Lantern.surfaceContainerHighest))
            .minimumScaleFactor(0.5)
            .accessibilityHidden(true)
    }

    private func hitPoints(max: Int32) -> some View {
        HStack(spacing: 8) {
            HpBar(current: item.hpCurrent, max: max)
            Text("\(item.hpCurrent)/\(max)").font(LanternFont.labelLarge).foregroundColor(Lantern.onSurfaceVariant)
                .accessibilityLabel(tr("Hit points %1$@ of %2$@", "\(item.hpCurrent)", "\(max)"))
        }
        .padding(.top, 4)
    }
}
