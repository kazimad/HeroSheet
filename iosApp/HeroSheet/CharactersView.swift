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
    /// Resolved start screen (last character / builder / list), applied once; the sheet back button returns to the list.
    let start: StartupState
    let onOpened: (String) -> Void
    @State private var startHandled = false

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
            .onChange(of: start) { state in applyStart(state.destination) }
            .onAppear { applyStart(start.destination) }
            .onChange(of: path) { newPath in if let id = newPath.last { onOpened(id) } }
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

    private func applyStart(_ destination: StartDestination?) {
        guard !startHandled, let destination = destination else { return }
        startHandled = true
        if let open = destination as? StartDestinationOpenCharacter {
            path = [open.id]
        } else if destination is StartDestinationNewCharacter {
            building = true
        }
    }
}
