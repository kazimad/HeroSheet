import HeroSheetShared
import SwiftUI

/// Main tab of the sheet: class line, death saves at 0 HP, rests, ability tiles and skills. HP, AC, initiative, speed,
/// proficiency, conditions and inspiration live in the pinned `CombatStrip`.
struct MainTab: View {
    let vm: SheetViewModel
    let s: SheetUiState
    let header: SheetHeader
    let levelUp: () -> Void
    let longRest: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(header.classLine).font(LanternFont.titleLarge)
            Text(header.subtitle).font(LanternFont.bodyMedium).foregroundColor(Lantern.onSurfaceVariant)
        }
        if header.hpCurrent == 0 { DeathSaves(vm: vm, header: header) }
        // Three equal buttons, or wrapped ones when the labels need more room.
        ViewThatFits(in: .horizontal) {
            HStack(spacing: 8) { rests(fullWidth: true) }
            FlowLayout(spacing: 8, lineSpacing: 8) { rests(fullWidth: false) }
        }
        AbilityGrid(rows: s.abilityRows(strings: L10n.strings)).padding(.top, 8)
        SkillColumns(groups: s.skillGroups(strings: L10n.strings)).padding(.top, 8)
    }

    @ViewBuilder private func rests(fullWidth: Bool) -> some View {
        Group {
            Button(tr("Short Rest")) { vm.startShortRest() }
            Button(tr("Long Rest"), action: longRest)
            Button(tr("Level Up"), action: levelUp)
        }
        .buttonStyle(LanternButtonStyle(fullWidth: fullWidth))
    }
}

/// Six tiles, three per row (two at accessibility text sizes): modifier big, score small, saving throw underneath.
private struct AbilityGrid: View {
    let rows: [AbilityRow]
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            LanternHeading(tr("Abilities · Saves")).padding(.leading, 4)
            let columns = Array(repeating: GridItem(.flexible(), spacing: 8), count: typeSize.isAccessibilitySize ? 2 : 3)
            LazyVGrid(columns: columns, spacing: 8) {
                ForEach(rows, id: \.name) { AbilityTile(row: $0) }
            }
        }
    }
}

/// The saving throw is amber with a filled dot when proficient.
private struct AbilityTile: View {
    let row: AbilityRow

    var body: some View {
        VStack(spacing: 0) {
            Text(row.name).font(LanternFont.labelMedium).tracking(0.6).foregroundColor(Lantern.onSurfaceVariant)
            Text(signed(row.modifier)).font(LanternFont.headlineMedium)
            Text(tr("score %1$@", "\(row.score)")).lanternSupporting()
            HStack(spacing: 5) {
                ProficiencyDot(proficient: row.saveProficient)
                Text(tr("Save %1$@", signed(row.save)))
                    .font(LanternFont.labelLarge)
                    .foregroundColor(row.saveProficient ? Lantern.primary : Lantern.onSurfaceVariant)
            }
            .padding(.top, 4)
        }
        .lineLimit(1)
        .minimumScaleFactor(0.6)
        .padding(.vertical, 10)
        .padding(.horizontal, 4)
        .frame(maxWidth: .infinity)
        .lanternCard()
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(
            tr("%1$@ %2$@, modifier %3$@, saving throw %4$@", row.fullName, "\(row.score)", signed(row.modifier), signed(row.save))
                + (row.saveProficient ? ", " + tr("proficient") : "")
        )
    }
}

/// Hollow: not proficient. Filled: proficient. Filled with a ring inside: expertise.
private struct ProficiencyDot: View {
    let proficient: Bool
    var expertise = false
    @ScaledMetric(relativeTo: .subheadline) private var size: CGFloat = 9

    var body: some View {
        let on = proficient || expertise
        Circle()
            .fill(on ? Lantern.primary : .clear)
            .overlay(Circle().strokeBorder(on ? Lantern.primary : Lantern.outline, lineWidth: 1.5))
            .overlay { if expertise { Circle().strokeBorder(Lantern.onPrimary, lineWidth: 1.2).padding(1.8) } }
            .frame(width: size, height: size)
    }
}

/// Skills grouped by ability (STR..CHA, B-006), the groups split over two columns with about the same number of rows each.
/// One column when the screen is narrow or the text is large.
private struct SkillColumns: View {
    let groups: [SkillGroup]
    @Environment(\.dynamicTypeSize) private var typeSize

    private static let twoColumnMin: CGFloat = 320

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(alignment: .firstTextBaseline, spacing: 8) {
                LanternHeading(tr("Skills"))
                Spacer(minLength: 0)
                Text(tr("● proficient  ◉ expertise")).lanternSupporting().multilineTextAlignment(.trailing).accessibilityHidden(true)
            }
            .padding(.horizontal, 4)
            if typeSize.isAccessibilitySize {
                column(groups)
            } else {
                ViewThatFits(in: .horizontal) {
                    twoColumns.frame(minWidth: Self.twoColumnMin, idealWidth: Self.twoColumnMin, maxWidth: .infinity)
                    column(groups)
                }
            }
        }
    }

    private var twoColumns: some View {
        let split = self.split
        return HStack(alignment: .top, spacing: 20) {
            column(groups.prefix(split))
            column(groups.dropFirst(split))
        }
    }

    /// Greedy: fill the left column until it holds about half of the rows (headings count as rows).
    private var split: Int {
        let rows = groups.map { $0.skills.count + 1 }
        let half = (rows.reduce(0, +) + 1) / 2
        var split = 0
        var filled = 0
        while split < rows.count && (split == 0 || filled + rows[split] <= half) {
            filled += rows[split]
            split += 1
        }
        return split
    }

    private func column<Groups: RandomAccessCollection>(_ groups: Groups) -> some View where Groups.Element == SkillGroup {
        VStack(alignment: .leading, spacing: 0) {
            ForEach(Array(groups), id: \.ability) { group in
                LanternHeading(group.ability, color: Lantern.primary).padding(.leading, 4).padding(.top, 10).padding(.bottom, 2)
                ForEach(group.skills, id: \.name) { SkillLine(skill: $0) }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

private struct SkillLine: View {
    let skill: SkillRow

    var body: some View {
        HStack(spacing: 8) {
            ProficiencyDot(proficient: skill.proficient, expertise: skill.expertise)
            Text(skill.name).font(LanternFont.bodyMedium).frame(maxWidth: .infinity, alignment: .leading)
            Text(signed(skill.bonus)).font(LanternFont.titleSmall)
        }
        .padding(.horizontal, 4)
        .padding(.vertical, 3)
        .frame(minHeight: 36)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(
            "\(skill.name) \(signed(skill.bonus)), " + tr(skill.expertise ? "expertise" : (skill.proficient ? "proficient" : "not proficient"))
        )
    }
}
