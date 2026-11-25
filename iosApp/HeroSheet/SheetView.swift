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
    private let tabs = ["Main", "Actions", "Spells", "Features", "Items", "Notes"]

    var body: some View {
        VStack(spacing: 0) {
            if let header = SheetRowsKt.header(s) {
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
                Text("This character no longer exists.").padding()
            } else {
                ProgressView().padding()
            }
        }
        .navigationTitle(SheetRowsKt.header(s)?.name ?? "Character")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            if let n = SheetRowsKt.header(s)?.pendingChoices, n > 0 {
                Button("Needs decision (\(n))") { showChoices = true }.foregroundColor(.red)
            }
        }
        .sheet(isPresented: $showChoices) { choicesSheet }
        .sheet(isPresented: $showLevelUp) { LevelUpSheet(vm: vm, s: s, close: { showLevelUp = false }) }
        .sheet(isPresented: Binding(get: { s.shortRest != nil }, set: { if !$0 { vm.cancelShortRest() } })) {
            ShortRestSheet(vm: vm, s: s)
        }
        .alert("Long Rest", isPresented: $showLongRest) {
            Button("Take Long Rest") { vm.takeLongRest() }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("Restores all HP, spell slots and resources, and regains up to half your Hit Dice.")
        }
        .alert("Notice", isPresented: Binding(get: { s.message != nil }, set: { if !$0 { vm.clearMessage() } })) {
            Button("OK") { vm.clearMessage() }
        } message: {
            Text(s.message ?? "")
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
                    if pending.isEmpty { Text("All decisions are made.") }
                }
                .padding()
            }
            .navigationTitle("Choices")
            .toolbar { Button("Done") { showChoices = false } }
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
            stat("AC", "\(header.armorClass)", spoken: "Armor Class \(header.armorClass)")
            stat("Initiative", signed(header.initiative), spoken: "Initiative \(signed(header.initiative))")
            stat("Speed", "\(header.speed)", spoken: "Speed \(header.speed) feet")
            stat("Prof.", signed(header.proficiencyBonus), spoken: "Proficiency bonus \(signed(header.proficiencyBonus))")
        }
        // At most 4 columns, so the 4 cards form full rows (4x1 or 2x2) and the grid sits in the middle on wide screens.
        .frame(maxWidth: 4 * 140 + 3 * 8)
        .frame(maxWidth: .infinity)

        GroupBox("Hit Points") {
            VStack {
                VStack {
                    Text("\(header.hpCurrent) / \(header.hpMax)").font(.title)
                    if header.tempHp > 0 { Text("+\(header.tempHp) temp").font(.caption) }
                }
                .accessibilityElement(children: .ignore)
                .accessibilityLabel("Hit points \(header.hpCurrent) of \(header.hpMax), temporary \(header.tempHp)")
                LazyVGrid(columns: [GridItem(.adaptive(minimum: 64), spacing: 8)], spacing: 8) {
                    Button("−5") { vm.damage(amount: 5) }.accessibilityLabel("Take 5 damage")
                    Button("−1") { vm.damage(amount: 1) }.accessibilityLabel("Take 1 damage")
                    Button("+1") { vm.heal(amount: 1) }.accessibilityLabel("Heal 1")
                    Button("+5") { vm.heal(amount: 5) }.accessibilityLabel("Heal 5")
                }
                HStack {
                    Spacer()
                    TextField("Amount", text: $amount)
                        .keyboardType(.numberPad)
                        .textFieldStyle(.roundedBorder)
                        .frame(width: 96)
                        .onChange(of: amount) { value in
                            let digits = String(value.filter { $0.isNumber }.prefix(3))
                            if digits != value { amount = digits }
                        }
                    Button("Damage") { if let n = Int32(amount) { vm.damage(amount: n) }; amount = "" }
                    Button("Heal") { if let n = Int32(amount) { vm.heal(amount: n) }; amount = "" }
                    Spacer()
                }
                HStack {
                    Text("Temp HP \(header.tempHp)")
                    Spacer()
                    Button("−") { vm.setTempHp(value: max(0, header.tempHp - 1)) }.accessibilityLabel("Decrease temporary hit points")
                    Button("+") { vm.setTempHp(value: header.tempHp + 1) }.accessibilityLabel("Increase temporary hit points")
                }
                if header.hpCurrent == 0 {
                    HStack {
                        Text("Death saves")
                        Spacer()
                        ForEach(0..<3, id: \.self) { i in
                            Image(systemName: i < Int(header.deathSuccesses) ? "checkmark.circle.fill" : "circle")
                                .onTapGesture { vm.setDeathSaves(success: Int32(i < Int(header.deathSuccesses) ? i : i + 1), failure: header.deathFailures) }
                                .accessibilityLabel("Death save success \(i + 1)")
                                .accessibilityAddTraits(.isButton)
                        }
                        Text("/")
                        ForEach(0..<3, id: \.self) { i in
                            Image(systemName: i < Int(header.deathFailures) ? "xmark.circle.fill" : "circle")
                                .onTapGesture { vm.setDeathSaves(success: header.deathSuccesses, failure: Int32(i < Int(header.deathFailures) ? i : i + 1)) }
                                .accessibilityLabel("Death save failure \(i + 1)")
                                .accessibilityAddTraits(.isButton)
                        }
                    }
                }
            }
            .buttonStyle(.bordered)
        }

        LazyVGrid(columns: [GridItem(.adaptive(minimum: 110, maximum: 160), spacing: 8)], spacing: 8) {
            Button("Short Rest") { vm.startShortRest() }
            Button("Long Rest", action: longRest)
            Button("Level Up", action: levelUp)
        }
        .buttonStyle(.bordered)
        .frame(maxWidth: 3 * 160 + 2 * 8)
        .frame(maxWidth: .infinity)

        GroupBox("Ability scores") {
            ForEach(SheetRowsKt.abilityRows(s), id: \.name) { a in
                HStack {
                    Text(a.name).bold()
                    Spacer()
                    Text("\(a.score)")
                    Text(signed(a.modifier)).bold().frame(minWidth: 40)
                }
                .accessibilityElement(children: .ignore)
                .accessibilityLabel("\(a.name) \(a.score), modifier \(signed(a.modifier))")
            }
        }
        GroupBox("Saving throws") {
            ForEach(SheetRowsKt.abilityRows(s), id: \.name) { a in
                ValueRow(label: "\(a.saveProficient ? "●" : "○") \(a.name)", value: signed(a.save))
            }
        }
        GroupBox("Skills") {
            ForEach(SheetRowsKt.skillGroups(s), id: \.ability) { group in
                Text(group.ability).font(.subheadline).bold().frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.top, 6).accessibilityAddTraits(.isHeader)
                ForEach(group.skills, id: \.name) { k in
                    ValueRow(label: "\(k.expertise ? "★" : (k.proficient ? "●" : "○")) \(k.name)", value: signed(k.bonus))
                }
            }
        }
        GroupBox("Conditions") {
            ScrollView(.horizontal) {
                HStack {
                    let active = SheetRowsKt.conditionNames(s)
                    ForEach(SheetRowsKt.ALL_CONDITIONS, id: \.self) { c in
                        Button(c) { vm.toggleCondition(name: c) }
                            .buttonStyle(.borderedProminent)
                            .tint(active.contains(c) ? .accentColor : .gray)
                            // Long press shows the SRD description; VoiceOver gets the same as a custom action.
                            .onLongPressGesture { described = c }
                            .accessibilityAction(named: "Show description") { described = c }
                    }
                }
            }
            Button(header.inspiration ? "Heroic Inspiration ✓" : "Heroic Inspiration") { vm.toggleInspiration() }
                .buttonStyle(.bordered)
        }
        .alert(
            described ?? "",
            isPresented: Binding(get: { described != nil }, set: { if !$0 { described = nil } })
        ) {
            Button("Close", role: .cancel) {}
        } message: {
            Text(described.flatMap { SheetRowsKt.conditionDescription(s, name: $0) } ?? "No description in the loaded content.")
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
        GroupBox("Attacks") {
            ForEach(s.attacks(), id: \.name) { a in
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
        GroupBox("Resources") {
            let rows = SheetRowsKt.resourceRows(s)
            if rows.isEmpty { Text("This character has no tracked resources.") }
            ForEach(rows, id: \.id) { r in
                HStack {
                    VStack(alignment: .leading) { Text(r.name).bold(); Text(r.recharge).font(.caption) }
                    Spacer()
                    Button("−") { vm.spend(resourceId: r.id, amount: 1) }.disabled(r.left == 0).accessibilityLabel("Use one \(r.name)")
                    Text("\(r.left)/\(r.max)").frame(minWidth: 56)
                    Button("+") { vm.spend(resourceId: r.id, amount: -1) }.disabled(r.left == r.max).accessibilityLabel("Restore one \(r.name)")
                }
                .buttonStyle(.bordered)
            }
        }
        GroupBox("Actions") {
            let actions = s.sheet?.actions ?? []
            if actions.isEmpty { Text("No special actions.") }
            ForEach(actions, id: \.name) { a in
                VStack(alignment: .leading) {
                    Text("\(a.name) · \(a.actionType)").bold()
                    if !a.description_.isEmpty { Text(a.description_).font(.callout) }
                    if let id = a.resourceId {
                        Button("Use") { vm.spend(resourceId: id, amount: 1) }.buttonStyle(.bordered)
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
        if (s.sheet?.spellcasting ?? []).isEmpty && SheetRowsKt.knownSpellRows(s).isEmpty {
            Text("This character has no spells.")
        } else {
            ForEach(s.sheet?.spellcasting ?? [], id: \.classId) { sc in
                Text("\(s.nameOf(id: sc.classId)): \(sc.ability.name) · Spell save DC \(sc.spellDc) · Spell attack \(signed(sc.spellAttack))").bold()
            }
            Text(SheetRowsKt.label(SheetRowsKt.spellCounts(s, selected: Set(s.character?.state.preparedSpells ?? []))))
            GroupBox("Spell slots") {
                ForEach(SheetRowsKt.slotRows(s), id: \.level) { row in
                    HStack {
                        Text("Level \(row.level)")
                        Spacer()
                        ForEach(0..<Int(row.total), id: \.self) { k in
                            Image(systemName: k < Int(row.used) ? "square.fill" : "square")
                                .onTapGesture { vm.setSlotSpent(levelIndex: row.level - 1, spent: k >= Int(row.used)) }
                                .accessibilityLabel("Level \(row.level) slot \(k + 1), \(k < Int(row.used) ? "spent" : "available")")
                                .accessibilityAddTraits(.isButton)
                        }
                    }
                }
            }
            Button("Manage spells") { managing = true }.buttonStyle(.bordered)
            TextField("Filter spells", text: $query).textFieldStyle(.roundedBorder)
            ForEach(SheetRowsKt.knownSpellRows(s).filter { query.isEmpty || $0.name.localizedCaseInsensitiveContains(query) }, id: \.id) { sp in
                DisclosureGroup("\(sp.name)\(sp.alwaysPrepared ? " · always" : "")") {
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
            List(SheetRowsKt.availableSpellRows(s), id: \.id) { sp in
                // Unselected spells are disabled once a class limit is reached.
                let canPick = SheetRowsKt.canPickSpell(s, selected: picked, spellId: sp.id)
                SelectRow(title: sp.name, subtitle: (sp.level == 0 ? "Cantrip" : "Level \(sp.level)") + (canPick ? "" : " · limit reached"), selected: picked.contains(sp.id)) {
                    if picked.contains(sp.id) { picked.remove(sp.id) } else { picked.insert(sp.id) }
                }
                .disabled(!canPick)
            }
            .navigationTitle(SheetRowsKt.label(SheetRowsKt.spellCounts(s, selected: picked)))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                Button("Save") { vm.setPrepared(spellIds: Array(picked)); managing = false }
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
            GroupBox("Senses & speed") {
                Text("Speed: " + sheet.speeds.map { "\($0.key) \($0.value) ft" }.joined(separator: ", "))
                if !sheet.senses.isEmpty { Text("Senses: " + sheet.senses.map { "\($0.key) \($0.value) ft" }.joined(separator: ", ")) }
            }
        }
        ForEach(SheetRowsKt.featureRows(s), id: \.id) { f in
            DisclosureGroup("\(f.name)\(f.level > 0 ? " · level \(f.level)" : "")") {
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
            Text("Armor Class \(sheet.armorClass)").font(.title3)
            if !sheet.unresolvedInventory.isEmpty {
                Text("Some equipped items are not in the loaded content, so AC may be inaccurate.").foregroundColor(.red)
            }
        }
        GroupBox("Coins") {
            let currency = s.character?.state.currency
            ForEach(showAllCoins ? [CoinUnit.pp, .gp, .ep, .sp, .cp] : [CoinUnit.gp, .sp, .cp], id: \.self) { unit in
                let amount = Int(currency?.amount(unit: unit) ?? 0)
                let name = unit.label.lowercased()
                HStack {
                    Text("\(amount) \(unit.name.lowercased())").font(.headline)
                        .accessibilityLabel("\(amount) \(name) pieces")
                    Spacer()
                    Button("−10") { vm.adjustCurrency(unit: unit, delta: -10) }.disabled(amount == 0).accessibilityLabel("Remove 10 \(name)")
                    Button("−1") { vm.adjustCurrency(unit: unit, delta: -1) }.disabled(amount == 0).accessibilityLabel("Remove 1 \(name)")
                    Button("+1") { vm.adjustCurrency(unit: unit, delta: 1) }.accessibilityLabel("Add 1 \(name)")
                    Button("+10") { vm.adjustCurrency(unit: unit, delta: 10) }.accessibilityLabel("Add 10 \(name)")
                }
                .buttonStyle(.bordered)
            }
            Button(showAllCoins ? "Hide electrum and platinum" : "Show electrum and platinum") { showAllCoins.toggle() }
        }
        ForEach(SheetRowsKt.inventoryRows(s), id: \.position) { row in
            HStack {
                VStack(alignment: .leading) { Text(row.name).bold(); Text(row.detail).font(.caption) }
                Spacer()
                Button("−") { vm.setQuantity(position: row.position, qty: row.qty - 1) }.disabled(row.qty <= 1).accessibilityLabel("Decrease quantity of \(row.name)")
                Text("×\(row.qty)")
                Button("+") { vm.setQuantity(position: row.position, qty: row.qty + 1) }.accessibilityLabel("Increase quantity of \(row.name)")
                Toggle("Equipped \(row.name)", isOn: Binding(get: { row.equipped }, set: { _ in vm.toggleEquipped(position: row.position) })).labelsHidden()
                Button("✕") { vm.removeItem(position: row.position) }.accessibilityLabel("Remove \(row.name)")
            }
            .buttonStyle(.bordered)
        }
        HStack {
            TextField("Custom item name", text: $custom).textFieldStyle(.roundedBorder)
            Button("Add") { vm.addItem(id: nil, name: custom); custom = "" }.disabled(custom.trimmingCharacters(in: .whitespaces).isEmpty)
        }
        Button("Custom item with bonuses…") { showCustom = true }.buttonStyle(.bordered)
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
                TextField("Name", text: $name)
                ForEach([CustomEffectGroup.stat, .abilityScore, .skill], id: \.self) { group in
                  Section(group.title) {
                    ForEach(CustomEffect.entries.filter { $0.group == group }, id: \.key) { effect in
                        Stepper(
                            "\(effect.label): \((values[effect.key] ?? 0) > 0 ? "+" : "")\(values[effect.key] ?? 0)",
                            value: Binding(get: { values[effect.key] ?? 0 }, set: { values[effect.key] = $0 }),
                            in: Int(CustomEffect.companion.MIN)...Int(CustomEffect.companion.MAX)
                        )
                    }
                  }
                }
            }
            .navigationTitle("Custom item")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel", action: onCancel) }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Add") {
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
        Text("Notes").font(.headline)
        TextEditor(text: $notes).frame(minHeight: 140).border(Color.secondary)
            .onChange(of: notes) { vm.setNotes(text: $0) }
        Text("Backstory").font(.headline)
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
                Section("Class") {
                    ForEach(vm.levelUpClasses(), id: \.id) { c in
                        SelectRow(title: c.name, subtitle: current.contains(c.id) ? "Next level" : "New class (multiclass)", selected: selected?.id == c.id) {
                            selected = c
                            roll = nil
                        }
                    }
                }
                if let cls = selected {
                    Section("Hit Points") {
                        SelectRow(title: "Average (\(cls.hitDie / 2 + 1))", selected: !useRoll) { useRoll = false }
                        SelectRow(title: "Roll d\(cls.hitDie)" + (roll.map { " — rolled \($0)" } ?? ""), selected: useRoll) { useRoll = true }
                        if useRoll { Button("Roll d\(cls.hitDie)") { roll = vm.rollDie(sides: cls.hitDie) } }
                    }
                    Text("Con modifier is added automatically. New choices appear under \"Needs decision\".").font(.caption)
                }
            }
            .navigationTitle("Level Up")
            .toolbar {
                Button("Cancel", action: close)
                Button("Level Up") {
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
                Section("Spend Hit Dice") {
                    ForEach(SheetRowsKt.hitDiceRows(s), id: \.die) { row in
                        HStack {
                            Text("d\(row.die) · \(row.left) left")
                            Spacer()
                            Button("Roll d\(row.die)") { vm.rollHitDie(die: row.die) }.disabled(row.left == 0)
                        }
                    }
                }
                Section("Rolled") {
                    ForEach(Array(rolls.enumerated()), id: \.offset) { _, r in
                        Text("d\(r.die): \(r.roll) \(signed(con)) = \(max(0, r.roll + con)) HP")
                    }
                }
                Text("Resources that recharge on a Short Rest are restored.").font(.caption)
            }
            .navigationTitle("Short Rest")
            .toolbar {
                Button("Cancel") { vm.cancelShortRest() }
                Button("Finish rest") { vm.finishShortRest() }
            }
        }
    }
}
