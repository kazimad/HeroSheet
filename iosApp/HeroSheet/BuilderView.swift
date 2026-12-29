import HeroSheetShared
import SwiftUI

struct BuilderView: View {
    let onClose: () -> Void
    let onCreated: (String) -> Void

    @StateObject private var box: ViewModelBox<BuilderViewModel, BuilderUiState> = {
        let vm = SharedFactory.shared.builderViewModel()
        return ViewModelBox(vm, flow: vm.state)
    }()

    private var vm: BuilderViewModel { box.vm }
    private var s: BuilderUiState { box.state }
    private var step: Int { Int(s.step.ordinal) }

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                ProgressView(value: Double(step + 1), total: 7)
                ScrollView {
                    VStack(alignment: .leading, spacing: 8) { content }.padding()
                }
                if let message = s.message {
                    Text(message.resolve(strings: L10n.strings)).foregroundColor(Lantern.error).padding(.horizontal)
                }
                HStack {
                    Button(tr(step == 0 ? "Cancel" : "Back")) { if step == 0 { onClose() } else { vm.back() } }
                        .buttonStyle(.lantern)
                    Spacer()
                    if step == 6 {
                        Button(tr("Create")) { vm.finish() }.buttonStyle(.lanternPrimary).disabled(s.saving)
                    } else {
                        Button(tr("Next")) { vm.next() }.buttonStyle(.lanternPrimary)
                    }
                }
                .padding()
            }
            .lanternPage()
            .navigationTitle(tr("New character · %1$@", s.step.title(strings: L10n.strings)))
            .navigationBarTitleDisplayMode(.inline)
            .onChange(of: s.createdId) { id in if let id = id { onCreated(id) } }
        }
    }

    @ViewBuilder private var content: some View {
        switch step {
        case 0: pickOne(s.classes, selected: s.draft.classId) { vm.selectClass(id: $0) }
        case 1: pickOne(s.species, selected: s.draft.speciesId) { vm.selectSpecies(id: $0) }
        case 2:
            pickOne(s.backgrounds, selected: s.draft.backgroundId) { vm.selectBackground(id: $0) }
            ForEach(s.backgroundChoices, id: \.key) { info in
                ChoicePickerView(info: info) { vm.setChoice(key: info.key, picks: $0) }
            }
        case 3: abilities
        case 4:
            if s.otherChoices.isEmpty { Text(tr("Nothing to choose here.")) }
            ForEach(s.otherChoices, id: \.key) { info in
                ChoicePickerView(info: info) { vm.setChoice(key: info.key, picks: $0) }
            }
        case 5:
            if s.equipment.isEmpty { Text(tr("No starting equipment choices.")) }
            ForEach(s.equipment, id: \.key) { choice in
                Text(tr("%1$@ equipment", choice.owner)).font(LanternFont.titleMedium)
                ForEach(Array(choice.options.enumerated()), id: \.offset) { i, label in
                    SelectRow(title: label.resolve(strings: L10n.strings), selected: Int(choice.selected) == i) {
                        vm.setEquipment(key: choice.key, option: Int32(i))
                    }
                }
            }
        default: details
        }
    }

    private func pickOne(_ options: [ChoiceOption], selected: String?, action: @escaping (String) -> Void) -> some View {
        VStack(alignment: .leading) {
            ForEach(options, id: \.id) { o in
                SelectRow(title: o.name, selected: o.id == selected) { action(o.id) }
            }
        }
    }

    /// Values offered for one ability: the standard array, or the six rolled results (distinct, highest first).
    private var assignableValues: [Int] {
        if s.draft.method == .rolled {
            var seen = Set<Int>()
            return s.draft.rolledValues.map { $0.intValue }.filter { seen.insert($0).inserted }
        }
        return [15, 14, 13, 12, 10, 8]
    }

    @ViewBuilder private var abilities: some View {
        FlowLayout(spacing: 8) {
            method(tr("Standard Array"), .standardArray)
            method(tr("Point Buy"), .pointBuy)
            method(tr("Rolled"), .rolled)
        }
        if s.draft.method == .rolled {
            let rolled = s.draft.rolledValues.map { $0.intValue }
            Text(rolled.isEmpty
                 ? tr("Roll 4d6 and drop the lowest die, six times. Then assign the results to your abilities.")
                 : tr("You rolled %1$@. Assign each result to an ability. One roll per character.", rolled.map(String.init).joined(separator: ", ")))
                .font(LanternFont.bodyMedium)
            if rolled.isEmpty {
                Button(tr("Roll 4d6")) { vm.rollScores() }
                    .buttonStyle(.lantern)
            }
        }
        if s.draft.scores.isEmpty {
            if s.draft.method != .rolled { Text(tr("Pick a method to set the scores.")) }
        } else {
            if let left = s.pointBuyRemaining { Text(tr("Points left: %1$@", "\(left)")).font(LanternFont.titleMedium) }
            ForEach(s.scoreRows, id: \.ability) { row in
                HStack {
                    Text(L10n.strings.ability(a: row.ability)).font(LanternFont.titleMedium)
                    Spacer()
                    switch s.draft.method {
                    case .standardArray, .rolled:
                        // Taking a value another ability holds swaps the two.
                        Menu("\(row.score) ▾") {
                            ForEach(assignableValues, id: \.self) { v in
                                Button(v == Int(row.score) ? "\(v) ✓" : "\(v)") {
                                    vm.setScore(ability: row.ability, value: Int32(v))
                                }
                            }
                        }
                    case .pointBuy:
                        Button("−") { vm.adjustPointBuy(ability: row.ability, delta: -1) }
                        Text("\(row.score)").frame(minWidth: 40)
                        Button("+") { vm.adjustPointBuy(ability: row.ability, delta: 1) }
                    default:
                        Text("\(row.score)").frame(minWidth: 40)
                    }
                }
                .buttonStyle(.lantern)
            }
        }
    }

    private func method(_ title: String, _ method: AbilityMethod) -> some View {
        let selected = s.draft.method == method
        return Button(title) { vm.setMethod(method: method) }
            .buttonStyle(.lanternChip(selected: selected))
            .accessibilityAddTraits(selected ? .isSelected : [])
    }

    @ViewBuilder private var details: some View {
        TextField(tr("Name"), text: Binding(get: { s.draft.name }, set: { vm.setName(name: $0) }))
            .lanternField()
        TextField(tr("Alignment"), text: Binding(get: { s.draft.profile.alignment ?? "" }, set: { vm.setAlignment(text: $0) }))
            .lanternField()
        TextField(tr("Personality"), text: Binding(get: { s.draft.profile.personality ?? "" }, set: { vm.setPersonality(text: $0) }))
            .lanternField()
        TextField(tr("Backstory"), text: Binding(get: { s.draft.profile.backstory ?? "" }, set: { vm.setBackstory(text: $0) }), axis: .vertical)
            .lanternField()
    }
}
