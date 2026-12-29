import HeroSheetShared
import SwiftUI

/// Combat strip pinned above the sheet tabs (docs/design/lantern.md): what a player needs mid-fight, on every tab.
/// Expanded: HP with Hit / Heal, AC, initiative, speed, proficiency, conditions and inspiration.
/// Collapsed: one line (HP, HP bar, AC, a dot when conditions are active); a tap calls `onExpand`.
/// A swipe up on the expanded strip calls `onCollapse`: with large text the strip covers most of the screen.
struct CombatStrip: View {
    let vm: SheetViewModel
    let s: SheetUiState
    let header: SheetHeader
    let expanded: Bool
    let onExpand: () -> Void
    let onCollapse: () -> Void
    @State private var keypad: HpKeypadRequest?
    @State private var showConditions = false
    @State private var described: String?

    private var hasConditions: Bool { !s.conditionNames().isEmpty || header.exhaustion > 0 }

    var body: some View {
        Group {
            if expanded { full.contentShape(Rectangle()).highPriorityGesture(swipeUp) } else { oneLine }
        }
        // Numbers this big stay readable, and a larger strip would leave no room for the tab under it.
        .dynamicTypeSize(...DynamicTypeSize.accessibility2)
        // The scroll view below would otherwise squeeze it, and the text that may shrink would shrink.
        .fixedSize(horizontal: false, vertical: true)
        .lanternCard(LanternShape.large)
        .padding(.horizontal, 12)
        .padding(.vertical, 4)
        .sheet(item: $keypad) { request in
            if let hp = s.character?.state.hp {
                HpKeypadSheet(vm: vm, hp: hp, hpMax: header.hpMax, onClose: { keypad = nil }, mode: request.mode)
            }
        }
        .sheet(isPresented: $showConditions) { ConditionsSheet(vm: vm, s: s, exhaustion: header.exhaustion) { showConditions = false } }
        .conditionDescription($described, in: s)
    }

    private var swipeUp: some Gesture {
        DragGesture(minimumDistance: 24).onEnded { drag in
            if drag.translation.height < -abs(drag.translation.width) { onCollapse() }
        }
    }

    // MARK: Collapsed

    private var oneLine: some View {
        let spoken = tr("Hit points %1$@ of %2$@, Armor Class %3$@", "\(header.hpCurrent)", "\(header.hpMax)", "\(header.armorClass)")
        return Button(action: onExpand) {
            HStack(spacing: 12) {
                Text("\(header.hpCurrent)/\(header.hpMax)").font(LanternFont.titleMedium)
                HpBar(current: header.hpCurrent, max: header.hpMax)
                Text(L10n.strings.armorClassShort(ac: header.armorClass)).font(LanternFont.titleSmall)
                if hasConditions { Circle().fill(Lantern.primary).frame(width: 8, height: 8) }
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 8)
            .frame(maxWidth: .infinity, minHeight: touchTarget)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(hasConditions ? spoken + tr(", conditions active") : spoken)
        .accessibilityHint(tr("Show combat details"))
    }

    // MARK: Expanded

    private var full: some View {
        VStack(alignment: .leading, spacing: 12) {
            // The buttons go under the numbers when the text is too large for one row.
            ViewThatFits(in: .horizontal) {
                HStack(spacing: 8) { hitPoints; hitAndHeal(fullWidth: false).fixedSize() }
                VStack(spacing: 12) { hitPoints; HStack(spacing: 8) { hitAndHeal(fullWidth: true) } }
            }
            HStack(spacing: 8) {
                stat(tr("AC"), "\(header.armorClass)", spoken: tr("Armor Class %1$@", "\(header.armorClass)"))
                stat(tr("Init"), signed(header.initiative), spoken: tr("Initiative %1$@", signed(header.initiative)))
                stat(tr("Speed"), "\(header.speed)", spoken: tr("Speed %1$@ feet", "\(header.speed)"))
                stat(tr("Prof."), signed(header.proficiencyBonus), spoken: tr("Proficiency bonus %1$@", signed(header.proficiencyBonus)))
            }
            chips
        }
        .padding(.horizontal, 14)
        .padding(.top, 14)
        .padding(.bottom, 8)
    }

    private var hitPoints: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(tr("Hit Points").uppercased()).font(LanternFont.labelSmall).tracking(0.6).foregroundColor(Lantern.onSurfaceVariant)
            HStack(alignment: .firstTextBaseline, spacing: 6) {
                Text("\(header.hpCurrent)").font(LanternFont.headlineMedium)
                Text("/ \(header.hpMax)").foregroundColor(Lantern.onSurfaceVariant)
                if header.tempHp > 0 {
                    Text(tr("+%1$@ temp", "\(header.tempHp)"))
                        .font(LanternFont.labelMedium)
                        .padding(.horizontal, 6)
                        .padding(.vertical, 2)
                        .foregroundColor(Lantern.onSecondaryContainer)
                        .background(LanternShape.rounded(LanternShape.extraSmall).fill(Lantern.secondaryContainer))
                }
            }
            .lineLimit(1)
            HpBar(current: header.hpCurrent, max: header.hpMax).padding(.top, 6)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(
            header.tempHp > 0
                ? tr("Hit points %1$@ of %2$@, temporary %3$@", "\(header.hpCurrent)", "\(header.hpMax)", "\(header.tempHp)")
                : tr("Hit points %1$@ of %2$@", "\(header.hpCurrent)", "\(header.hpMax)")
        )
    }

    @ViewBuilder private func hitAndHeal(fullWidth: Bool) -> some View {
        Button(tr("Hit")) { keypad = HpKeypadRequest(mode: .damage) }
            .buttonStyle(stripButton(Lantern.errorContainer, Lantern.onErrorContainer, fullWidth))
            .accessibilityLabel(tr("Take damage"))
        Button(tr("Heal")) { keypad = HpKeypadRequest(mode: .heal) }
            .buttonStyle(stripButton(Lantern.tertiaryContainer, Lantern.onTertiaryContainer, fullWidth))
            .accessibilityLabel(tr("Heal or add temporary hit points"))
    }

    private func stripButton(_ container: Color, _ content: Color, _ fullWidth: Bool) -> LanternButtonStyle {
        LanternButtonStyle(container: container, content: content, radius: LanternShape.medium, minHeight: 56, fullWidth: fullWidth)
    }

    private func stat(_ label: String, _ value: String, spoken: String) -> some View {
        VStack(spacing: 0) {
            Text(label.uppercased()).font(LanternFont.labelSmall).foregroundColor(Lantern.onSurfaceVariant)
            Text(value).font(LanternFont.titleLarge)
        }
        .lineLimit(1)
        .minimumScaleFactor(0.6)
        .padding(.horizontal, 4)
        .padding(.vertical, 8)
        .frame(maxWidth: .infinity)
        .background(LanternShape.rounded(LanternShape.small).fill(Lantern.surfaceContainerHighest))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(spoken)
    }

    private var chips: some View {
        FlowLayout(spacing: 8) {
            ForEach(s.conditionNames(), id: \.self) { name in
                ConditionChip(
                    title: L10n.strings.condition(name: name),
                    active: true,
                    onTap: { vm.toggleCondition(name: name) },
                    onDescribe: { described = name }
                )
            }
            if header.exhaustion > 0 {
                ConditionChip(
                    title: tr("Exhaustion %1$@", "\(header.exhaustion)"),
                    active: true,
                    onTap: { showConditions = true },
                    onDescribe: { described = exhaustionName }
                )
            }
            Button(tr(hasConditions ? "Conditions" : "+ Condition")) { showConditions = true }
                .buttonStyle(.lanternChip(selected: false))
            Button(tr("Heroic Inspiration")) { vm.toggleInspiration() }
                .buttonStyle(.lanternChip(selected: header.inspiration))
                .accessibilityAddTraits(header.inspiration ? .isSelected : [])
        }
    }
}
