import HeroSheetShared
import SwiftUI

/// Spells tab (docs/design/lantern.md): casting numbers on top, slots as pips you tap to spend, spell cards that show
/// casting time, range and effect without opening them. Spell slots use the "magic" colour role (secondary).
struct SpellsTab: View {
    let vm: SheetViewModel
    let s: SheetUiState
    @State private var query = ""
    @State private var managing = false

    var body: some View {
        let casters = s.sheet?.spellcasting ?? []
        if casters.isEmpty && s.knownSpellGroups(strings: L10n.strings, query: "").isEmpty {
            Text(tr("This character has no spells."))
        } else {
            ForEach(casters, id: \.classId) { sc in
                if casters.count > 1 { Text(s.nameOf(id: sc.classId)).font(LanternFont.titleSmall).accessibilityAddTraits(.isHeader) }
                castingNumbers(sc)
            }
            slots
            Text(s.spellCounts(selected: Set(s.character?.state.preparedSpells ?? [])).label(strings: L10n.strings))
                .font(LanternFont.bodyMedium)
                .foregroundColor(Lantern.onSurfaceVariant)
            AdaptiveRow {
                LanternTextField(title: tr("Filter spells"), text: $query).autocorrectionDisabled()
            } controls: {
                Button(tr("Manage")) { managing = true }.buttonStyle(.lantern)
            }
            .sheet(isPresented: $managing) { ManageSpellsSheet(vm: vm, s: s) { managing = false } }
            spells
        }
    }

    private func castingNumbers(_ sc: ClassSpellcasting) -> some View {
        HStack(spacing: 8) {
            CastTile(label: tr("Save DC"), value: "\(sc.spellDc)", spoken: tr("Spell save DC %1$@", "\(sc.spellDc)"))
            CastTile(label: tr("Attack"), value: signed(sc.spellAttack), spoken: tr("Spell attack %1$@", signed(sc.spellAttack)))
            CastTile(
                label: tr("Ability"),
                value: L10n.strings.abilityAbbr(a: sc.ability),
                spoken: tr("Spellcasting ability %1$@", L10n.strings.ability(a: sc.ability))
            )
        }
    }

    @ViewBuilder private var slots: some View {
        let rows = s.slotRows()
        let pact = s.sheet?.pactSlots
        if !rows.isEmpty || pact != nil {
            VStack(alignment: .leading, spacing: 0) {
                HStack(alignment: .firstTextBaseline, spacing: 8) {
                    LanternHeading(tr("Spell slots"))
                    Spacer(minLength: 0)
                    if !rows.isEmpty { Text(tr("Tap to spend")).lanternSupporting().multilineTextAlignment(.trailing) }
                }
                ForEach(rows, id: \.level) { row in
                    SlotLine(row: row) { spent in vm.setSlotSpent(levelIndex: row.level - 1, spent: spent) }
                }
                if let pact = pact {
                    Text(tr("Pact slots: %1$@ × level %2$@ (tracked on your table)", "\(pact.count)", "\(pact.slotLevel)"))
                        .font(LanternFont.bodyMedium)
                        .padding(.top, 6)
                }
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 10)
            .frame(maxWidth: .infinity, alignment: .leading)
            .lanternCard()
        }
    }

    @ViewBuilder private var spells: some View {
        let groups = s.knownSpellGroups(strings: L10n.strings, query: query)
        ForEach(groups, id: \.level) { group in
            VStack(alignment: .leading, spacing: 6) {
                LanternHeading(group.heading).padding(.leading, 4).padding(.top, 4)
                ForEach(group.spells, id: \.id) { SpellCard(spell: $0) }
            }
        }
        if groups.isEmpty {
            Text(query.isEmpty ? tr("No spells selected. Tap Manage to choose.") : tr("No spell matches \"%1$@\".", query))
        }
    }
}

private struct CastTile: View {
    let label: String
    let value: String
    let spoken: String

    var body: some View {
        VStack(spacing: 0) {
            Text(label.uppercased()).font(LanternFont.labelSmall).foregroundColor(Lantern.onSurfaceVariant)
            Text(value).font(LanternFont.titleLarge)
        }
        .lineLimit(1)
        .minimumScaleFactor(0.6)
        .padding(.horizontal, 4)
        .padding(.vertical, 10)
        .frame(maxWidth: .infinity)
        .lanternCard(LanternShape.small)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(spoken)
    }
}

/// Available slots first (filled), spent ones after (hollow). A tap on a filled pip spends one, on a hollow pip restores one.
private struct SlotLine: View {
    let row: SlotRow
    /// True to spend one, false to restore one.
    let onTap: (Bool) -> Void
    @Environment(\.dynamicTypeSize) private var typeSize

    private var left: Int { Int(row.total) - Int(row.used) }

    var body: some View {
        if typeSize.isAccessibilitySize {
            VStack(alignment: .leading, spacing: 0) {
                HStack { level.frame(maxWidth: .infinity, alignment: .leading); count }
                pips
            }
        } else {
            HStack(spacing: 8) { level.frame(minWidth: 64, alignment: .leading); pips; count }
        }
    }

    private var level: some View { Text(tr("Level %1$@", "\(row.level)")).font(LanternFont.bodyMedium) }

    private var count: some View { Text("\(left)/\(row.total)").font(LanternFont.titleSmall) }

    private var pips: some View {
        FlowLayout(spacing: 0) {
            ForEach(0..<Int(row.total), id: \.self) { k in
                let available = k < left
                Button { onTap(available) } label: { pip(filled: available) }
                    .buttonStyle(.plain)
                    .accessibilityLabel(tr(
                        available ? "Level %1$@ slot %2$@, available" : "Level %1$@ slot %2$@, spent", "\(row.level)", "\(k + 1)"
                    ))
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func pip(filled: Bool) -> some View {
        LanternShape.rounded(LanternShape.small)
            .fill(filled ? Lantern.secondary : .clear)
            .overlay(LanternShape.rounded(LanternShape.small).strokeBorder(filled ? Lantern.secondary : Lantern.outline, lineWidth: 2))
            .frame(width: 24, height: 24)
            .frame(width: touchTarget, height: touchTarget)
            .contentShape(Rectangle())
    }
}

/// Name, casting time and range tags, effect on the right; a tap opens the full text.
private struct SpellCard: View {
    let spell: SpellRow
    @State private var open = false
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        Button { open.toggle() } label: {
            VStack(alignment: .leading, spacing: 4) {
                if typeSize.isAccessibilitySize {
                    title
                    effect
                } else {
                    HStack(spacing: 12) {
                        title.frame(maxWidth: .infinity, alignment: .leading)
                        WidthLimit(max: 140) { effect }.layoutPriority(1)
                    }
                }
                if open { fullText }
            }
            .multilineTextAlignment(.leading)
            .padding(.horizontal, 14)
            .padding(.vertical, 10)
            .frame(maxWidth: .infinity, minHeight: touchTarget, alignment: .leading)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .lanternCard()
        .accessibilityHint(tr(open ? "Collapse" : "Show description"))
    }

    private var title: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(spell.name).font(LanternFont.titleMedium)
            FlowLayout(spacing: 6, lineSpacing: 4) {
                ForEach(spell.tags, id: \.self) { SpellTag(text: $0) }
                if spell.concentration { SpellTag(text: L10n.strings.concentration, magic: true) }
                if spell.ritual { SpellTag(text: L10n.strings.ritual) }
                if spell.alwaysPrepared { SpellTag(text: tr("Always prepared")) }
            }
        }
    }

    @ViewBuilder private var effect: some View {
        if let effect = spell.effect {
            Text(effect).font(LanternFont.titleSmall).foregroundColor(Lantern.onSurfaceVariant)
        }
    }

    @ViewBuilder private var fullText: some View {
        Text(spell.details).font(LanternFont.labelMedium).foregroundColor(Lantern.onSurfaceVariant).padding(.top, 4)
        Text(spell.description_).font(LanternFont.bodyMedium)
        if let higher = spell.higherLevels { Text(higher).font(LanternFont.bodySmall) }
    }
}

/// As wide as its content up to `max`, where text wraps (`Modifier.widthIn(max)`); a `frame(maxWidth:)` would always take it all.
private struct WidthLimit: Layout {
    let max: CGFloat

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout Void) -> CGSize {
        subviews.first?.sizeThatFits(limited(proposal)) ?? .zero
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout Void) {
        subviews.first?.place(at: bounds.origin, proposal: limited(proposal))
    }

    private func limited(_ proposal: ProposedViewSize) -> ProposedViewSize {
        ProposedViewSize(width: min(proposal.width ?? max, max), height: proposal.height)
    }
}

private struct SpellTag: View {
    let text: String
    var magic = false

    var body: some View {
        Text(text)
            .font(LanternFont.labelMedium)
            .padding(.horizontal, 6)
            .padding(.vertical, 2)
            .foregroundColor(magic ? Lantern.onSecondaryContainer : Lantern.onSurface)
            .background(
                LanternShape.rounded(LanternShape.extraSmall).fill(magic ? Lantern.secondaryContainer : Lantern.surfaceContainerHighest)
            )
    }
}

/// Picks cantrips and prepared spells within the class limits.
private struct ManageSpellsSheet: View {
    let vm: SheetViewModel
    let s: SheetUiState
    let onClose: () -> Void
    @State private var picked: Set<String> = []

    var body: some View {
        NavigationStack {
            List(s.availableSpellRows(strings: L10n.strings), id: \.id) { sp in
                // Unselected spells are disabled once a class limit is reached.
                let canPick = s.canPickSpell(selected: picked, spellId: sp.id)
                let subtitle = L10n.strings.spellLevel(level: sp.level) + (canPick ? "" : " · " + tr("limit reached"))
                SelectRow(title: sp.name, subtitle: subtitle, selected: picked.contains(sp.id)) {
                    if picked.contains(sp.id) { picked.remove(sp.id) } else { picked.insert(sp.id) }
                }
                .disabled(!canPick)
                .listRowBackground(Lantern.surfaceContainer)
            }
            .lanternPage()
            .navigationTitle(s.spellCounts(selected: picked).label(strings: L10n.strings))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                Button(tr("Save")) {
                    vm.setPrepared(spellIds: Array(picked))
                    onClose()
                }
            }
            .onAppear { picked = Set(s.character?.state.preparedSpells ?? []) }
        }
        .lanternSheet()
    }
}
