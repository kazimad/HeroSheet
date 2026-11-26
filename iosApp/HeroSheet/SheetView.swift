import SwiftUI
import HeroSheetShared

struct SheetView: View {
    let characterId: String
    @StateObject private var box: ViewModelBox<SheetViewModel, SheetUiState>
    @State private var tab = 0
    @State private var showChoices = false
    @State private var showLevelUp = false
    @State private var showLongRest = false

    init(characterId: String) {
        self.characterId = characterId
        let vm = SharedFactory.shared.sheetViewModel(id: characterId)
        _box = StateObject(wrappedValue: ViewModelBox(vm, flow: vm.state))
    }

    private var vm: SheetViewModel { box.vm }
    private var s: SheetUiState { box.state }
    private var tabs: [String] { ["Main", "Actions", "Spells", "Features", "Items", "Notes"].map { tr($0) } }

    var body: some View {
        VStack(spacing: 0) {
            if let header = SheetRowsKt.header(s, strings: L10n.strings) {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack {
                        ForEach(0..<tabs.count, id: \.self) { i in
                            Button(tabs[i]) { tab = i }
                                .buttonStyle(.borderedProminent)
                                .tint(tab == i ? .accentColor : .gray)
                        }
                    }
                    .padding(.horizontal)
                }
                ScrollView {
                    VStack(alignment: .leading, spacing: 12) {
                        switch tab {
                        case 0: MainTab(vm: vm, s: s, header: header, levelUp: { showLevelUp = true }, longRest: { showLongRest = true })
                        case 1: ActionsTab(vm: vm, s: s)
                        case 2: SpellsTab(vm: vm, s: s)
                        case 3: FeaturesTab(s: s)
                        case 4: InventoryTab(vm: vm, s: s)
                        default: NotesTab(vm: vm, s: s)
                        }
                    }
                    .padding()
                }
            } else if s.notFound {
                Text(tr("This character no longer exists.")).padding()
            } else {
                ProgressView().padding()
            }
        }
        .navigationTitle(s.character?.name ?? tr("Character"))
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            if let n = s.sheet?.pendingChoices.count, n > 0 {
                Button(tr("Needs decision (%1$@)", "\(n)")) { showChoices = true }.foregroundColor(.red)
            }
        }
        .sheet(isPresented: $showChoices) { choicesSheet }
        .sheet(isPresented: $showLevelUp) { LevelUpSheet(vm: vm, s: s, close: { showLevelUp = false }) }
        .sheet(isPresented: Binding(get: { s.shortRest != nil }, set: { if !$0 { vm.cancelShortRest() } })) {
            ShortRestSheet(vm: vm, s: s)
        }
        .alert(tr("Long Rest"), isPresented: $showLongRest) {
            Button(tr("Take Long Rest")) { vm.takeLongRest() }
            Button(tr("Cancel"), role: .cancel) {}
        } message: {
            Text(tr("Restores all HP, spell slots and resources, and regains up to half your Hit Dice."))
        }
        .alert(tr("Notice"), isPresented: Binding(get: { s.message != nil }, set: { if !$0 { vm.clearMessage() } })) {
            Button(tr("OK")) { vm.clearMessage() }
        } message: {
            Text(s.message?.resolve(strings: L10n.strings) ?? "")
        }
    }

    private var choicesSheet: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading) {
                    let pending = Set((s.sheet?.pendingChoices ?? []).map { $0.key })
                    ForEach((s.sheet?.choices ?? []).filter { pending.contains($0.key) }, id: \.key) { info in
                        ChoicePickerView(info: info) { vm.setChoice(key: info.key, picks: $0) }
                    }
                    if pending.isEmpty { Text(tr("All decisions are made.")) }
                }
                .padding()
            }
            .navigationTitle(tr("Choices"))
            .toolbar { Button(tr("Done")) { showChoices = false } }
        }
    }
}

// MARK: - Main

private struct MainTab: View {
    let vm: SheetViewModel
    let s: SheetUiState
    let header: SheetHeader
    let levelUp: () -> Void
    let longRest: () -> Void
    @State private var amount = ""
    @State private var described: String?

    var body: some View {
        Text(header.classLine).font(.title2)
        Text(header.subtitle).foregroundColor(.secondary)
        // Adaptive grid: cards wrap at large Dynamic Type sizes instead of truncating.
        LazyVGrid(columns: [GridItem(.adaptive(minimum: 84, maximum: 140), spacing: 8)], spacing: 8) {
            stat(tr("AC"), "\(header.armorClass)", spoken: tr("Armor Class %1$@", "\(header.armorClass)"))
            stat(tr("Initiative"), signed(header.initiative), spoken: tr("Initiative %1$@", signed(header.initiative)))
            stat(tr("Speed"), "\(header.speed)", spoken: tr("Speed %1$@ feet", "\(header.speed)"))
            stat(tr("Prof."), signed(header.proficiencyBonus), spoken: tr("Proficiency bonus %1$@", signed(header.proficiencyBonus)))
        }
        // At most 4 columns, so the 4 cards form full rows (4x1 or 2x2) and the grid sits in the middle on wide screens.
        .frame(maxWidth: 4 * 140 + 3 * 8)
        .frame(maxWidth: .infinity)

        GroupBox(tr("Hit Points")) {
            VStack {
                VStack {
                    Text("\(header.hpCurrent) / \(header.hpMax)").font(.title)
                    if header.tempHp > 0 { Text(tr("+%1$@ temp", "\(header.tempHp)")).font(.caption) }
                }
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(tr("Hit points %1$@ of %2$@, temporary %3$@", "\(header.hpCurrent)", "\(header.hpMax)", "\(header.tempHp)"))
                LazyVGrid(columns: [GridItem(.adaptive(minimum: 64), spacing: 8)], spacing: 8) {
                    Button("−5") { vm.damage(amount: 5) }.accessibilityLabel(tr("Take %1$@ damage", "5"))
                    Button("−1") { vm.damage(amount: 1) }.accessibilityLabel(tr("Take %1$@ damage", "1"))
                    Button("+1") { vm.heal(amount: 1) }.accessibilityLabel(tr("Heal %1$@", "1"))
                    Button("+5") { vm.heal(amount: 5) }.accessibilityLabel(tr("Heal %1$@", "5"))
                }
                HStack {
                    Spacer()
                    TextField(tr("Amount"), text: $amount)
                        .keyboardType(.numberPad)
                        .textFieldStyle(.roundedBorder)
                        .frame(width: 96)
                        .onChange(of: amount) { value in
                            let digits = String(value.filter { $0.isNumber }.prefix(3))
                            if digits != value { amount = digits }
                        }
                    Button(tr("Damage")) { if let n = Int32(amount) { vm.damage(amount: n) }; amount = "" }
                    Button(tr("Heal")) { if let n = Int32(amount) { vm.heal(amount: n) }; amount = "" }
                    Spacer()
                }
                HStack {
                    Text(tr("Temp HP %1$@", "\(header.tempHp)"))
                    Spacer()
                    Button("−") { vm.setTempHp(value: max(0, header.tempHp - 1)) }.accessibilityLabel(tr("Decrease temporary hit points"))
                    Button("+") { vm.setTempHp(value: header.tempHp + 1) }.accessibilityLabel(tr("Increase temporary hit points"))
                }
                if header.hpCurrent == 0 {
                    HStack {
                        Text(tr("Death saves"))
                        Spacer()
                        ForEach(0..<3, id: \.self) { i in
                            Image(systemName: i < Int(header.deathSuccesses) ? "checkmark.circle.fill" : "circle")
                                .onTapGesture { vm.setDeathSaves(success: Int32(i < Int(header.deathSuccesses) ? i : i + 1), failure: header.deathFailures) }
                                .accessibilityLabel(tr("Death save success %1$@", "\(i + 1)"))
                                .accessibilityAddTraits(.isButton)
                        }
                        Text("/")
                        ForEach(0..<3, id: \.self) { i in
                            Image(systemName: i < Int(header.deathFailures) ? "xmark.circle.fill" : "circle")
                                .onTapGesture { vm.setDeathSaves(success: header.deathSuccesses, failure: Int32(i < Int(header.deathFailures) ? i : i + 1)) }
                                .accessibilityLabel(tr("Death save failure %1$@", "\(i + 1)"))
                                .accessibilityAddTraits(.isButton)
                        }
                    }
                }
            }
            .buttonStyle(.bordered)
        }

        LazyVGrid(columns: [GridItem(.adaptive(minimum: 110, maximum: 160), spacing: 8)], spacing: 8) {
            Button(tr("Short Rest")) { vm.startShortRest() }
            Button(tr("Long Rest"), action: longRest)
            Button(tr("Level Up"), action: levelUp)
        }
        .buttonStyle(.bordered)
        .frame(maxWidth: 3 * 160 + 2 * 8)
        .frame(maxWidth: .infinity)

        GroupBox(tr("Ability scores")) {
            ForEach(SheetRowsKt.abilityRows(s, strings: L10n.strings), id: \.name) { a in
                HStack {
                    Text(a.name).bold()
                    Spacer()
                    Text("\(a.score)")
                    Text(signed(a.modifier)).bold().frame(minWidth: 40)
                }
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(tr("%1$@ %2$@, modifier %3$@", a.name, "\(a.score)", signed(a.modifier)))
            }
        }
        GroupBox(tr("Saving throws")) {
            ForEach(SheetRowsKt.abilityRows(s, strings: L10n.strings), id: \.name) { a in
                ValueRow(label: "\(a.saveProficient ? "●" : "○") \(a.name)", value: signed(a.save))
            }
        }
        GroupBox(tr("Skills")) {
            ForEach(SheetRowsKt.skillGroups(s, strings: L10n.strings), id: \.ability) { group in
                Text(group.ability).font(.subheadline).bold().frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.top, 6).accessibilityAddTraits(.isHeader)
                ForEach(group.skills, id: \.name) { k in
                    ValueRow(label: "\(k.expertise ? "★" : (k.proficient ? "●" : "○")) \(k.name)", value: signed(k.bonus))
                }
            }
        }
        GroupBox(tr("Conditions")) {
            ScrollView(.horizontal) {
                HStack {
                    let active = SheetRowsKt.conditionNames(s)
                    ForEach(SheetRowsKt.ALL_CONDITIONS, id: \.self) { c in
                        Button(L10n.strings.condition(name: c)) { vm.toggleCondition(name: c) }
                            .buttonStyle(.borderedProminent)
                            .tint(active.contains(c) ? .accentColor : .gray)
                            // Long press shows the SRD description; VoiceOver gets the same as a custom action.
                            .onLongPressGesture { described = c }
                            .accessibilityAction(named: tr("Show description")) { described = c }
                    }
                }
            }
            Button(tr("Heroic Inspiration") + (header.inspiration ? " ✓" : "")) { vm.toggleInspiration() }
                .buttonStyle(.bordered)
        }
        .alert(
            described.map { L10n.strings.condition(name: $0) } ?? "",
            isPresented: Binding(get: { described != nil }, set: { if !$0 { described = nil } })
        ) {
            Button(tr("Close"), role: .cancel) {}
        } message: {
            Text(described.flatMap { SheetRowsKt.conditionDescription(s, name: $0) } ?? tr("No description in the loaded content."))
        }
    }

    private func stat(_ label: String, _ value: String, spoken: String) -> some View {
        VStack { Text(value).font(.title2); Text(label).font(.caption).lineLimit(1) }
            .frame(maxWidth: .infinity)
            .padding(8)
            .background(Color.secondary.opacity(0.15))
            .cornerRadius(8)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(spoken)
    }
}

// MARK: - Actions

private struct ActionsTab: View {
    let vm: SheetViewModel
    let s: SheetUiState

    var body: some View {
        GroupBox(tr("Attacks")) {
            ForEach(s.attacks(strings: L10n.strings), id: \.name) { a in
                HStack {
                    VStack(alignment: .leading) {
                        Text(a.name).bold()
                        Text([a.damage, a.note ?? ""].filter { !$0.isEmpty }.joined(separator: " · ")).font(.caption)
                    }
                    Spacer()
                    Text(signed(a.toHit)).font(.title3)
                }
            }
        }
        GroupBox(tr("Resources")) {
            let rows = SheetRowsKt.resourceRows(s, strings: L10n.strings)
            if rows.isEmpty { Text(tr("This character has no tracked resources.")) }
            ForEach(rows, id: \.id) { r in
                HStack {
                    VStack(alignment: .leading) { Text(r.name).bold(); Text(r.recharge).font(.caption) }
                    Spacer()
                    Button("−") { vm.spend(resourceId: r.id, amount: 1) }.disabled(r.left == 0).accessibilityLabel(tr("Use one %1$@", r.name))
                    Text("\(r.left)/\(r.max)").frame(minWidth: 56)
                    Button("+") { vm.spend(resourceId: r.id, amount: -1) }.disabled(r.left == r.max).accessibilityLabel(tr("Restore one %1$@", r.name))
                }
                .buttonStyle(.bordered)
            }
        }
        GroupBox(tr("Actions")) {
            let actions = s.sheet?.actions ?? []
            if actions.isEmpty { Text(tr("No special actions.")) }
            ForEach(actions, id: \.name) { a in
                VStack(alignment: .leading) {
                    Text("\(a.name) · \(["action", "bonus", "reaction"].contains(a.actionType) ? L10n.strings.castingTime(amount: 1, unit: a.actionType) : a.actionType)").bold()
                    if !a.description_.isEmpty { Text(a.description_).font(.callout) }
                    if let id = a.resourceId {
                        Button(tr("Use")) { vm.spend(resourceId: id, amount: 1) }.buttonStyle(.bordered)
                    }
                }
            }
        }
    }
}

// MARK: - Spells

private struct SpellsTab: View {
    let vm: SheetViewModel
    let s: SheetUiState
    @State private var query = ""
    @State private var managing = false

    var body: some View {
        if (s.sheet?.spellcasting ?? []).isEmpty && SheetRowsKt.knownSpellRows(s, strings: L10n.strings).isEmpty {
            Text(tr("This character has no spells."))
        } else {
            ForEach(s.sheet?.spellcasting ?? [], id: \.classId) { sc in
                Text(tr("%1$@: %2$@ · Spell save DC %3$@ · Spell attack %4$@", s.nameOf(id: sc.classId), L10n.strings.abilityAbbr(a: sc.ability), "\(sc.spellDc)", signed(sc.spellAttack))).bold()
            }
            Text(SheetRowsKt.label(SheetRowsKt.spellCounts(s, selected: Set(s.character?.state.preparedSpells ?? [])), strings: L10n.strings))
            GroupBox(tr("Spell slots")) {
                ForEach(SheetRowsKt.slotRows(s), id: \.level) { row in
                    HStack {
                        Text(tr("Level %1$@", "\(row.level)"))
                        Spacer()
                        ForEach(0..<Int(row.total), id: \.self) { k in
                            Image(systemName: k < Int(row.used) ? "square.fill" : "square")
                                .onTapGesture { vm.setSlotSpent(levelIndex: row.level - 1, spent: k >= Int(row.used)) }
                                .accessibilityLabel(tr(k < Int(row.used) ? "Level %1$@ slot %2$@, spent" : "Level %1$@ slot %2$@, available", "\(row.level)", "\(k + 1)"))
                                .accessibilityAddTraits(.isButton)
                        }
                    }
                }
            }
            Button(tr("Manage spells")) { managing = true }.buttonStyle(.bordered)
            TextField(tr("Filter spells"), text: $query).textFieldStyle(.roundedBorder)
            ForEach(SheetRowsKt.knownSpellRows(s, strings: L10n.strings).filter { query.isEmpty || $0.name.localizedCaseInsensitiveContains(query) }, id: \.id) { sp in
                DisclosureGroup(sp.name + (sp.alwaysPrepared ? " · " + tr("always prepared") : "")) {
                    Text(sp.summary).font(.caption)
                    Text(sp.description_).font(.callout)
                }
            }
        }
        EmptyView().sheet(isPresented: $managing) { manage }
    }

    @State private var picked: Set<String> = []
    private var manage: some View {
        NavigationStack {
            List(SheetRowsKt.availableSpellRows(s, strings: L10n.strings), id: \.id) { sp in
                // Unselected spells are disabled once a class limit is reached.
                let canPick = SheetRowsKt.canPickSpell(s, selected: picked, spellId: sp.id)
                SelectRow(title: sp.name, subtitle: L10n.strings.spellLevel(level: sp.level) + (canPick ? "" : " · " + tr("limit reached")), selected: picked.contains(sp.id)) {
                    if picked.contains(sp.id) { picked.remove(sp.id) } else { picked.insert(sp.id) }
                }
                .disabled(!canPick)
            }
            .navigationTitle(SheetRowsKt.label(SheetRowsKt.spellCounts(s, selected: picked), strings: L10n.strings))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                Button(tr("Save")) { vm.setPrepared(spellIds: Array(picked)); managing = false }
            }
            .onAppear { picked = Set(s.character?.state.preparedSpells ?? []) }
        }
    }
}

// MARK: - Features

private struct FeaturesTab: View {
    let s: SheetUiState
    var body: some View {
        if let sheet = s.sheet {
            GroupBox(tr("Senses & speed")) {
                Text(tr("Speed: %1$@", sheet.speeds.map { "\(tr($0.key)) \(L10n.strings.feet(n: $0.value.int32Value))" }.joined(separator: ", ")))
                if !sheet.senses.isEmpty {
                    Text(tr("Senses: %1$@", sheet.senses.map { "\(tr($0.key)) \(L10n.strings.feet(n: $0.value.int32Value))" }.joined(separator: ", ")))
                }
            }
        }
        ForEach(SheetRowsKt.featureRows(s), id: \.id) { f in
            DisclosureGroup(f.level > 0 ? L10n.strings.featureAtLevel(name: f.name, level: f.level) : f.name) {
                Text(f.source).font(.caption)
                Text(f.description_).font(.callout)
            }
        }
    }
}

// MARK: - Inventory

private struct InventoryTab: View {
    let vm: SheetViewModel
    let s: SheetUiState
    @State private var custom = ""
    @State private var showAllCoins = false
    @State private var showCustom = false

    var body: some View {
        if let sheet = s.sheet {
            Text(tr("Armor Class %1$@", "\(sheet.armorClass)")).font(.title3)
            if !sheet.unresolvedInventory.isEmpty {
                Text(tr("Some equipped items are not in the loaded content, so AC may be inaccurate.")).foregroundColor(.red)
            }
        }
        GroupBox(tr("Coins")) {
            let currency = s.character?.state.currency
            ForEach(showAllCoins ? [CoinUnit.pp, .gp, .ep, .sp, .cp] : [CoinUnit.gp, .sp, .cp], id: \.self) { unit in
                let amount = Int(currency?.amount(unit: unit) ?? 0)
                let name = L10n.strings.coin(unit: unit)
                HStack {
                    Text("\(amount) \(L10n.strings.coinAbbr(slug: unit.name.lowercased()))").font(.headline)
                        .accessibilityLabel(tr("%1$@ %2$@ pieces", "\(amount)", name))
                    Spacer()
                    Button("−10") { vm.adjustCurrency(unit: unit, delta: -10) }.disabled(amount == 0).accessibilityLabel(tr("Remove %1$@ %2$@", "10", name))
                    Button("−1") { vm.adjustCurrency(unit: unit, delta: -1) }.disabled(amount == 0).accessibilityLabel(tr("Remove %1$@ %2$@", "1", name))
                    Button("+1") { vm.adjustCurrency(unit: unit, delta: 1) }.accessibilityLabel(tr("Add %1$@ %2$@", "1", name))
                    Button("+10") { vm.adjustCurrency(unit: unit, delta: 10) }.accessibilityLabel(tr("Add %1$@ %2$@", "10", name))
                }
                .buttonStyle(.bordered)
            }
            Button(tr(showAllCoins ? "Hide electrum and platinum" : "Show electrum and platinum")) { showAllCoins.toggle() }
        }
        ForEach(SheetRowsKt.inventoryRows(s, strings: L10n.strings), id: \.position) { row in
            HStack {
                VStack(alignment: .leading) { Text(row.name).bold(); Text(row.detail).font(.caption) }
                Spacer()
                Button("−") { vm.setQuantity(position: row.position, qty: row.qty - 1) }.disabled(row.qty <= 1).accessibilityLabel(tr("Decrease quantity of %1$@", row.name))
                Text("×\(row.qty)")
                Button("+") { vm.setQuantity(position: row.position, qty: row.qty + 1) }.accessibilityLabel(tr("Increase quantity of %1$@", row.name))
                Toggle(tr("Equipped: %1$@", row.name), isOn: Binding(get: { row.equipped }, set: { _ in vm.toggleEquipped(position: row.position) })).labelsHidden()
                Button("✕") { vm.removeItem(position: row.position) }.accessibilityLabel(tr("Remove %1$@", row.name))
            }
            .buttonStyle(.bordered)
        }
        HStack {
            TextField(tr("Custom item name"), text: $custom).textFieldStyle(.roundedBorder)
            Button(tr("Add")) { vm.addItem(id: nil, name: custom); custom = "" }.disabled(custom.trimmingCharacters(in: .whitespaces).isEmpty)
        }
        Button(tr("Custom item with bonuses…")) { showCustom = true }.buttonStyle(.bordered)
            .sheet(isPresented: $showCustom) {
                CustomItemSheet(initialName: custom) { name, effects in
                    vm.addCustomItem(name: name, effects: effects, equipped: true)
                    custom = ""
                    showCustom = false
                } onCancel: { showCustom = false }
            }
    }
}

/// A custom item: a name and bonuses to stats that apply while it is equipped. UNVERIFIED: written without Xcode.
private struct CustomItemSheet: View {
    let initialName: String
    let onAdd: (String, [String: KotlinInt]) -> Void
    let onCancel: () -> Void
    @State private var name = ""
    @State private var values: [String: Int] = [:]

    var body: some View {
        NavigationStack {
            Form {
                TextField(tr("Name"), text: $name)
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
                }
            }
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
    }
}

// MARK: - Notes

private struct NotesTab: View {
    let vm: SheetViewModel
    let s: SheetUiState
    @State private var notes = ""
    @State private var backstory = ""

    var body: some View {
        Text(tr("Notes")).font(.headline)
        TextEditor(text: $notes).frame(minHeight: 140).border(Color.secondary)
            .onChange(of: notes) { vm.setNotes(text: $0) }
        Text(tr("Backstory")).font(.headline)
        TextEditor(text: $backstory).frame(minHeight: 140).border(Color.secondary)
            .onChange(of: backstory) { vm.setBackstory(text: $0) }
            .onAppear {
                notes = s.character?.profile.notes ?? ""
                backstory = s.character?.profile.backstory ?? ""
            }
    }
}

// MARK: - Level up and rests

private struct LevelUpSheet: View {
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
                        SelectRow(title: c.name, subtitle: tr(current.contains(c.id) ? "Next level" : "New class (multiclass)"), selected: selected?.id == c.id) {
                            selected = c
                            roll = nil
                        }
                    }
                }
                if let cls = selected {
                    Section(tr("Hit Points")) {
                        SelectRow(title: tr("Average (%1$@)", "\(cls.hitDie / 2 + 1)"), selected: !useRoll) { useRoll = false }
                        SelectRow(title: tr("Roll d%1$@", "\(cls.hitDie)") + (roll.map { " — " + tr("rolled %1$@", "\($0)") } ?? ""), selected: useRoll) { useRoll = true }
                        if useRoll { Button(tr("Roll d%1$@", "\(cls.hitDie)")) { roll = vm.rollDie(sides: cls.hitDie) } }
                    }
                    Text(tr("Con modifier is added automatically. New choices appear under \"Needs decision\".")).font(.caption)
                }
            }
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

private struct ShortRestSheet: View {
    let vm: SheetViewModel
    let s: SheetUiState

    var body: some View {
        NavigationStack {
            let rolls = s.shortRest?.rolls ?? []
            let con = s.sheet?.abilityMods[Ability.con]?.int32Value ?? 0
            List {
                Section(tr("Spend Hit Dice")) {
                    ForEach(SheetRowsKt.hitDiceRows(s), id: \.die) { row in
                        HStack {
                            Text(tr("d%1$@ · %2$@ left", "\(row.die)", "\(row.left)"))
                            Spacer()
                            Button(tr("Roll d%1$@", "\(row.die)")) { vm.rollHitDie(die: row.die) }.disabled(row.left == 0)
                        }
                    }
                }
                Section(tr("Rolled")) {
                    ForEach(Array(rolls.enumerated()), id: \.offset) { _, r in
                        Text(tr("d%1$@: %2$@ %3$@ = %4$@ HP", "\(r.die)", "\(r.roll)", signed(con), "\(max(0, r.roll + con))"))
                    }
                }
                Text(tr("Resources that recharge on a Short Rest are restored.")).font(.caption)
            }
            .navigationTitle(tr("Short Rest"))
            .toolbar {
                Button(tr("Cancel")) { vm.cancelShortRest() }
                Button(tr("Finish rest")) { vm.finishShortRest() }
            }
        }
    }
}
