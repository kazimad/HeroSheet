import HeroSheetShared
import SwiftUI

// Sheets opened from the tabs of `SheetView`.

// MARK: - Custom item

/// A custom item: a name and bonuses to stats that apply while it is equipped.
struct CustomItemSheet: View {
    let initialName: String
    let onAdd: (String, [String: KotlinInt]) -> Void
    let onCancel: () -> Void
    @State private var name = ""
    @State private var values: [String: Int] = [:]

    var body: some View {
        NavigationStack {
            Form {
                TextField(tr("Name"), text: $name, prompt: Text(tr("Name")).foregroundColor(Lantern.onSurfaceVariant))
                    .listRowBackground(Lantern.surfaceContainer)
                ForEach([CustomEffectGroup.stat, .abilityScore, .skill], id: \.self) { group in
                  Section(L10n.strings.customEffectGroup(g: group)) {
                    ForEach(CustomEffect.entries.filter { $0.group == group }, id: \.key) { effect in
                        Stepper(
                            "\(effect.label(strings: L10n.strings)): \((values[effect.key] ?? 0) > 0 ? "+" : "")\(values[effect.key] ?? 0)",
                            value: Binding(get: { values[effect.key] ?? 0 }, set: { values[effect.key] = $0 }),
                            in: Int(CustomEffect.companion.MIN)...Int(CustomEffect.companion.MAX)
                        )
                    }
                  }
                  .listRowBackground(Lantern.surfaceContainer)
                }
            }
            .lanternPage()
            .navigationTitle(tr("Custom item"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button(tr("Cancel"), action: onCancel) }
                ToolbarItem(placement: .confirmationAction) {
                    Button(tr("Add")) {
                        onAdd(name.trimmingCharacters(in: .whitespaces), values.mapValues { KotlinInt(int: Int32($0)) })
                    }.disabled(name.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            }
            .onAppear { name = initialName }
        }
        .lanternSheet()
    }
}

// MARK: - Level up and rests

struct LevelUpSheet: View {
    let vm: SheetViewModel
    let s: SheetUiState
    let close: () -> Void
    @State private var selected: ClassDef?
    @State private var useRoll = false
    @State private var roll: Int32?

    var body: some View {
        NavigationStack {
            let current = Set((s.character?.build.classes ?? []).map { $0.classId })
            List {
                Section(tr("Class")) {
                    ForEach(vm.levelUpClasses(), id: \.id) { c in
                        let subtitle = tr(current.contains(c.id) ? "Next level" : "New class (multiclass)")
                        SelectRow(title: c.name, subtitle: subtitle, selected: selected?.id == c.id) {
                            selected = c
                            roll = nil
                        }
                    }
                }
                .listRowBackground(Lantern.surfaceContainer)
                if let cls = selected {
                    Section(tr("Hit Points")) {
                        SelectRow(title: tr("Average (%1$@)", "\(cls.hitDie / 2 + 1)"), selected: !useRoll) { useRoll = false }
                        let rolled = roll.map { " — " + tr("rolled %1$@", "\($0)") } ?? ""
                        SelectRow(title: tr("Roll d%1$@", "\(cls.hitDie)") + rolled, selected: useRoll) { useRoll = true }
                        if useRoll { Button(tr("Roll d%1$@", "\(cls.hitDie)")) { roll = vm.rollDie(sides: cls.hitDie) }.buttonStyle(.lantern) }
                    }
                    .listRowBackground(Lantern.surfaceContainer)
                    Text(tr("Con modifier is added automatically. New choices appear under \"Needs decision\".")).font(LanternFont.bodySmall)
                        .listRowBackground(Color.clear)
                }
            }
            .lanternPage()
            .navigationTitle(tr("Level Up"))
            .toolbar {
                Button(tr("Cancel"), action: close)
                Button(tr("Level Up")) {
                    if let cls = selected {
                        vm.levelUp(classId: cls.id, hpRoll: useRoll ? roll.map { KotlinInt(int: $0) } : nil)
                        close()
                    }
                }
                .disabled(selected == nil || (useRoll && roll == nil))
            }
            .onAppear { selected = vm.levelUpClasses().first { c in (s.character?.build.classes ?? []).contains { $0.classId == c.id } } }
        }
    }
}

struct ShortRestSheet: View {
    let vm: SheetViewModel
    let s: SheetUiState

    var body: some View {
        NavigationStack {
            let rolls = s.shortRest?.rolls ?? []
            let con = s.sheet?.abilityMods[Ability.con]?.int32Value ?? 0
            List {
                Section(tr("Spend Hit Dice")) {
                    ForEach(s.hitDiceRows(), id: \.die) { row in
                        AdaptiveRow {
                            Text(tr("d%1$@ · %2$@ left", "\(row.die)", "\(row.left)"))
                        } controls: {
                            Button(tr("Roll d%1$@", "\(row.die)")) { vm.rollHitDie(die: row.die) }
                                .buttonStyle(.lantern)
                                .disabled(row.left == 0)
                        }
                    }
                }
                .listRowBackground(Lantern.surfaceContainer)
                Section(tr("Rolled")) {
                    ForEach(Array(rolls.enumerated()), id: \.offset) { _, r in
                        Text(tr("d%1$@: %2$@ %3$@ = %4$@ HP", "\(r.die)", "\(r.roll)", signed(con), "\(max(0, r.roll + con))"))
                    }
                }
                .listRowBackground(Lantern.surfaceContainer)
                Text(tr("Resources that recharge on a Short Rest are restored.")).font(LanternFont.bodySmall)
                    .listRowBackground(Color.clear)
            }
            .lanternPage()
            .navigationTitle(tr("Short Rest"))
            .toolbar {
                Button(tr("Cancel")) { vm.cancelShortRest() }
                Button(tr("Finish rest")) { vm.finishShortRest() }
            }
        }
    }
}
