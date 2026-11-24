import SwiftUI
import HeroSheetShared

struct CharactersView: View {
    @StateObject private var box: ViewModelBox<CharactersViewModel, CharactersUiState> = {
        let vm = SharedFactory.shared.charactersViewModel()
        return ViewModelBox(vm, flow: vm.state)
    }()
    private var viewModel: CharactersViewModel { box.vm }
    @State private var building = false
    @State private var path: [String] = []
    @State private var toDelete: CharacterListItem?

    var body: some View {
        NavigationStack(path: $path) {
            List {
                if box.state.items.isEmpty {
                    Text("No characters yet. Create your first one.")
                }
                ForEach(box.state.items, id: \.id) { item in
                    Button { path.append(item.id) } label: {
                        VStack(alignment: .leading) {
                            Text(item.name).font(.title3)
                            Text(item.summary).font(.subheadline).foregroundColor(.secondary)
                        }
                    }
                    .contextMenu {
                        Button("Duplicate") { viewModel.duplicate(id: item.id) }
                        Button("Delete", role: .destructive) { toDelete = item }
                    }
                    .swipeActions {
                        Button("Delete", role: .destructive) { toDelete = item }
                    }
                }
            }
            .navigationTitle("Characters")
            .toolbar { Button("New") { building = true } }
            .navigationDestination(for: String.self) { id in SheetView(characterId: id) }
            .fullScreenCover(isPresented: $building) {
                BuilderView(onClose: { building = false }, onCreated: { id in
                    building = false
                    path.append(id)
                })
            }
            .alert("Delete character?", isPresented: Binding(get: { toDelete != nil }, set: { if !$0 { toDelete = nil } })) {
                Button("Delete", role: .destructive) {
                    if let item = toDelete { viewModel.delete(id: item.id) }
                    toDelete = nil
                }
                Button("Cancel", role: .cancel) { toDelete = nil }
            } message: {
                Text("\(toDelete?.name ?? "") will be removed. This cannot be undone.")
            }
        }
    }
}
