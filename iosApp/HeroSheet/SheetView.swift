import HeroSheetShared
import SwiftUI

struct SheetView: View {
    let characterId: String
    @StateObject private var box: ViewModelBox<SheetViewModel, SheetUiState>
    @State private var tab = 0
    @State private var showChoices = false
    @State private var showLevelUp = false
    @State private var showLongRest = false
    @State private var strip = StripCollapse()
    @Environment(\.dynamicTypeSize) private var typeSize
    /// Not observed: the position changes on every frame, and only the strip state has to redraw the screen.
    @State private var scroll = ScrollPosition()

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
            if let header = s.header(strings: L10n.strings) {
                ScrollViewReader { proxy in
                    CombatStrip(vm: vm, s: s, header: header, expanded: strip.expanded) {
                        withAnimation {
                            if tab == 0 { proxy.scrollTo(topAnchor, anchor: .top) }
                            strip.opened(at: scroll.metrics)
                        }
                    } onCollapse: {
                        withAnimation { strip.closed() }
                    }
                    SheetTabBar(titles: tabs, selection: $tab)
                    MeasuredScrollView(onScroll: scrolled) {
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
                        .id(topAnchor)
                    }
                    // Each tab starts at the top.
                    .id(tab)
                }
                .onAppear { strip.reset(opensAtTop: tab == 0 && !typeSize.isAccessibilitySize) }
                .onChange(of: tab) { tab in withAnimation { strip.reset(opensAtTop: tab == 0 && !typeSize.isAccessibilitySize) } }
                .onChange(of: typeSize) { size in strip.reset(opensAtTop: tab == 0 && !size.isAccessibilitySize) }
            } else if s.notFound {
                Text(tr("This character no longer exists.")).padding()
            } else {
                ProgressView().padding()
            }
        }
        .lanternPage()
        .navigationTitle(s.character?.name ?? tr("Character"))
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            if let n = s.sheet?.pendingChoices.count, n > 0 {
                Button(tr("Needs decision (%1$@)", "\(n)")) { showChoices = true }.foregroundColor(Lantern.error)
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

    private let topAnchor = "top"

    private func scrolled(_ metrics: ScrollMetrics) {
        scroll.metrics = metrics
        var next = strip
        next.scrolled(metrics)
        if next != strip { withAnimation(.easeInOut(duration: 0.2)) { strip = next } }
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
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .lanternPage()
            .navigationTitle(tr("Choices"))
            .toolbar { Button(tr("Done")) { showChoices = false } }
        }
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
                        Text(a.name).font(LanternFont.titleMedium)
                        Text([a.damage, a.note ?? ""].filter { !$0.isEmpty }.joined(separator: " · ")).lanternSupporting()
                    }
                    Spacer()
                    Text(signed(a.toHit)).font(LanternFont.titleLarge)
                }
            }
        }
        GroupBox(tr("Resources")) {
            let rows = s.resourceRows(strings: L10n.strings)
            if rows.isEmpty { Text(tr("This character has no tracked resources.")) }
            ForEach(rows, id: \.id) { r in
                AdaptiveRow {
                    VStack(alignment: .leading) { Text(r.name).font(LanternFont.titleMedium); Text(r.recharge).lanternSupporting() }
                } controls: {
                    Button("−") { vm.spend(resourceId: r.id, amount: 1) }.disabled(r.left == 0).accessibilityLabel(tr("Use one %1$@", r.name))
                    Text("\(r.left)/\(r.max)").frame(minWidth: 56)
                    Button("+") { vm.spend(resourceId: r.id, amount: -1) }.disabled(r.left == r.max).accessibilityLabel(tr("Restore one %1$@", r.name))
                }
                .buttonStyle(.lantern)
            }
        }
        GroupBox(tr("Actions")) {
            let actions = s.sheet?.actions ?? []
            if actions.isEmpty { Text(tr("No special actions.")) }
            ForEach(actions, id: \.name) { a in
                VStack(alignment: .leading) {
                    Text("\(a.name) · \(typeLabel(a.actionType))").font(LanternFont.titleMedium)
                    if !a.description_.isEmpty { Text(a.description_).font(LanternFont.bodyMedium) }
                    if let id = a.resourceId {
                        Button(tr("Use")) { vm.spend(resourceId: id, amount: 1) }.buttonStyle(.lantern)
                    }
                }
            }
        }
    }
}

/// "Bonus action" and the like for the known action types; any other type is shown as it is.
private func typeLabel(_ type: String) -> String {
    ["action", "bonus", "reaction"].contains(type) ? L10n.strings.castingTime(amount: 1, unit: type) : type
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
        VStack(spacing: 0) {
            ForEach(s.featureRows(), id: \.id) { f in
                DisclosureGroup {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(f.source).lanternSupporting()
                        Text(f.description_).font(LanternFont.bodyMedium)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.bottom, 8)
                } label: {
                    Text(f.level > 0 ? L10n.strings.featureAtLevel(name: f.name, level: f.level) : f.name)
                        .multilineTextAlignment(.leading)
                        .frame(minHeight: touchTarget)
                }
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
            Text(tr("Armor Class %1$@", "\(sheet.armorClass)")).font(LanternFont.titleLarge)
            if !sheet.unresolvedInventory.isEmpty {
                Text(tr("Some equipped items are not in the loaded content, so AC may be inaccurate.")).foregroundColor(Lantern.error)
            }
        }
        GroupBox(tr("Coins")) {
            let currency = s.character?.state.currency
            ForEach(showAllCoins ? [CoinUnit.pp, .gp, .ep, .sp, .cp] : [CoinUnit.gp, .sp, .cp], id: \.self) { unit in
                let amount = Int(currency?.amount(unit: unit) ?? 0)
                let name = L10n.strings.coin(unit: unit)
                AdaptiveRow {
                    Text("\(amount) \(L10n.strings.coinAbbr(slug: unit.name.lowercased()))").font(LanternFont.titleMedium)
                        .accessibilityLabel(tr("%1$@ %2$@ pieces", "\(amount)", name))
                } controls: {
                    Button("−10") { vm.adjustCurrency(unit: unit, delta: -10) }.disabled(amount == 0).accessibilityLabel(tr("Remove %1$@ %2$@", "10", name))
                    Button("−1") { vm.adjustCurrency(unit: unit, delta: -1) }.disabled(amount == 0).accessibilityLabel(tr("Remove %1$@ %2$@", "1", name))
                    Button("+1") { vm.adjustCurrency(unit: unit, delta: 1) }.accessibilityLabel(tr("Add %1$@ %2$@", "1", name))
                    Button("+10") { vm.adjustCurrency(unit: unit, delta: 10) }.accessibilityLabel(tr("Add %1$@ %2$@", "10", name))
                }
                .buttonStyle(.lantern)
                .lineLimit(1)
                .minimumScaleFactor(0.6)
            }
            Button(tr(showAllCoins ? "Hide electrum and platinum" : "Show electrum and platinum")) { showAllCoins.toggle() }
                .buttonStyle(.lanternText)
        }
        ForEach(s.inventoryRows(strings: L10n.strings), id: \.position) { row in
            AdaptiveRow {
                VStack(alignment: .leading) { Text(row.name).font(LanternFont.titleMedium); Text(row.detail).lanternSupporting() }
            } controls: {
                Button("−") { vm.setQuantity(position: row.position, qty: row.qty - 1) }
                    .disabled(row.qty <= 1)
                    .accessibilityLabel(tr("Decrease quantity of %1$@", row.name))
                Text("×\(row.qty)")
                Button("+") { vm.setQuantity(position: row.position, qty: row.qty + 1) }.accessibilityLabel(tr("Increase quantity of %1$@", row.name))
                Toggle(
                    tr("Equipped: %1$@", row.name),
                    isOn: Binding(get: { row.equipped }, set: { _ in vm.toggleEquipped(position: row.position) })
                ).labelsHidden()
                Button("✕") { vm.removeItem(position: row.position) }.accessibilityLabel(tr("Remove %1$@", row.name))
            }
            .buttonStyle(.lantern)
        }
        AdaptiveRow {
            LanternTextField(title: tr("Custom item name"), text: $custom)
        } controls: {
            Button(tr("Add")) { vm.addItem(id: nil, name: custom); custom = "" }
                .buttonStyle(.lantern)
                .disabled(custom.trimmingCharacters(in: .whitespaces).isEmpty)
        }
        Button(tr("Custom item with bonuses…")) { showCustom = true }.buttonStyle(.lantern)
            .sheet(isPresented: $showCustom) {
                CustomItemSheet(initialName: custom) { name, effects in
                    vm.addCustomItem(name: name, effects: effects, equipped: true)
                    custom = ""
                    showCustom = false
                } onCancel: { showCustom = false }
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
        Text(tr("Notes")).font(LanternFont.titleMedium).foregroundColor(Lantern.primary)
        TextEditor(text: $notes).scrollContentBackground(.hidden).frame(minHeight: 140).lanternField()
            .onChange(of: notes) { vm.setNotes(text: $0) }
        Text(tr("Backstory")).font(LanternFont.titleMedium).foregroundColor(Lantern.primary)
        TextEditor(text: $backstory).scrollContentBackground(.hidden).frame(minHeight: 140).lanternField()
            .onChange(of: backstory) { vm.setBackstory(text: $0) }
            .onAppear {
                notes = s.character?.profile.notes ?? ""
                backstory = s.character?.profile.backstory ?? ""
            }
    }
}
