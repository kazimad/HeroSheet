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

    @ViewBuilder private var abilities: some View {
        HStack {
            Button("Standard Array") { vm.setMethod(method: .standardArray) }
            Button("Point Buy") { vm.setMethod(method: .pointBuy) }
            Button("Manual") { vm.setMethod(method: .manual) }
        }
        .buttonStyle(.bordered)
        if s.draft.scores.isEmpty {
            Text("Pick a method to set the scores.")
        } else {
            if let left = s.pointBuyRemaining { Text("Points left: \(left)").font(.headline) }
            ForEach(s.scoreRows, id: \.ability) { row in
                HStack {
                    Text(row.ability.name).font(.headline)
                    Spacer()
                    if s.draft.method == .standardArray {
                        Menu("\(row.score) ▾") {
                            ForEach([15, 14, 13, 12, 10, 8], id: \.self) { v in
                                Button("\(v)") { vm.setScore(ability: row.ability, value: Int32(v)) }
                            }
                        }
                    } else {
                        Button("−") { adjust(row, -1) }
                        Text("\(row.score)").frame(minWidth: 40)
                        Button("+") { adjust(row, 1) }
                    }
                }
                .buttonStyle(.bordered)
            }
        }
    }

    private func adjust(_ row: ScoreRow, _ delta: Int32) {
        if s.draft.method == .pointBuy {
            vm.adjustPointBuy(ability: row.ability, delta: delta)
        } else {
            vm.setScore(ability: row.ability, value: min(30, max(1, row.score + delta)))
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
