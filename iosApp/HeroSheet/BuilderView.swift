import SwiftUI
import HeroSheetShared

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
                    Text(message).foregroundColor(.red).padding(.horizontal)
                }
                HStack {
                    Button(step == 0 ? "Cancel" : "Back") { if step == 0 { onClose() } else { vm.back() } }
                        .buttonStyle(.bordered)
                    Spacer()
                    if step == 6 {
                        Button("Create") { vm.finish() }.buttonStyle(.borderedProminent).disabled(s.saving)
                    } else {
                        Button("Next") { vm.next() }.buttonStyle(.borderedProminent)
                    }
                }
                .padding()
            }
            .navigationTitle("New character · \(s.step.title)")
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
            if s.otherChoices.isEmpty { Text("Nothing to choose here.") }
            ForEach(s.otherChoices, id: \.key) { info in
                ChoicePickerView(info: info) { vm.setChoice(key: info.key, picks: $0) }
            }
        case 5:
            if s.equipment.isEmpty { Text("No starting equipment choices.") }
            ForEach(s.equipment, id: \.key) { choice in
                Text("\(choice.owner) equipment").font(.headline)
                ForEach(Array(choice.options.enumerated()), id: \.offset) { i, label in
                    SelectRow(title: label, selected: Int(choice.selected) == i) {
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
        HStack {
            Button("Standard Array") { vm.setMethod(method: .standardArray) }
            Button("Point Buy") { vm.setMethod(method: .pointBuy) }
            Button("Rolled") { vm.setMethod(method: .rolled) }
        }
        .buttonStyle(.bordered)
        if s.draft.method == .rolled {
            let rolled = s.draft.rolledValues.map { $0.intValue }
            Text(rolled.isEmpty
                 ? "Roll 4d6 and drop the lowest die, six times. Then assign the results to your abilities."
                 : "You rolled \(rolled.map(String.init).joined(separator: ", ")). Assign each result to an ability. One roll per character.")
                .font(.callout)
            if rolled.isEmpty {
                Button("Roll 4d6") { vm.rollScores() }
                    .buttonStyle(.bordered)
            }
        }
        if s.draft.scores.isEmpty {
            if s.draft.method != .rolled { Text("Pick a method to set the scores.") }
        } else {
            if let left = s.pointBuyRemaining { Text("Points left: \(left)").font(.headline) }
            ForEach(s.scoreRows, id: \.ability) { row in
                HStack {
                    Text(row.ability.name).font(.headline)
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
                .buttonStyle(.bordered)
            }
        }
    }

    @ViewBuilder private var details: some View {
        TextField("Name", text: Binding(get: { s.draft.name }, set: { vm.setName(name: $0) }))
            .textFieldStyle(.roundedBorder)
        TextField("Alignment", text: Binding(get: { s.draft.profile.alignment ?? "" }, set: { vm.setAlignment(text: $0) }))
            .textFieldStyle(.roundedBorder)
        TextField("Personality", text: Binding(get: { s.draft.profile.personality ?? "" }, set: { vm.setPersonality(text: $0) }))
            .textFieldStyle(.roundedBorder)
        TextField("Backstory", text: Binding(get: { s.draft.profile.backstory ?? "" }, set: { vm.setBackstory(text: $0) }), axis: .vertical)
            .textFieldStyle(.roundedBorder)
    }
}
