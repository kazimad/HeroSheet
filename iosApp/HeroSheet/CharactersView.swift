import HeroSheetShared
import SwiftUI

struct CharactersView: View {
    @StateObject private var box: ViewModelBox<CharactersViewModel, CharactersUiState> = {
        let vm = SharedFactory.shared.charactersViewModel()
        return ViewModelBox(vm, flow: vm.state)
    }()
    private var viewModel: CharactersViewModel { box.vm }
    @State private var building = false
    @State private var path: [String] = []
    @State private var toDelete: CharacterListItem?
    /// Resolved start screen (a character's sheet, or the list when there are none), applied once; the sheet back button returns to the list.
    let start: StartupState
    let onOpened: (String) -> Void
    @State private var startHandled = false

    var body: some View {
        NavigationStack(path: $path) {
            // A list, not a scroll view, so rows keep the swipe to delete.
            List {
                Group {
                    if box.state.loading {
                        Text(tr("Loading…"))
                    } else if box.state.items.isEmpty {
                        Text(tr("No characters yet. Create your first one."))
                    } else {
                        cards
                    }
                }
                .listRowBackground(Color.clear)
                .listRowSeparator(.hidden)
                .listRowInsets(EdgeInsets(top: 5, leading: 16, bottom: 5, trailing: 16))
            }
            .listStyle(.plain)
            .environment(\.defaultMinListRowHeight, 0)
            .lanternPage()
            .navigationTitle(tr("Characters"))
            .onChange(of: start) { state in applyStart(state.destination) }
            .onAppear { applyStart(start.destination) }
            .onChange(of: path) { newPath in if let id = newPath.last { onOpened(id) } }
            .toolbar { Button(tr("New")) { building = true } }
            .navigationDestination(for: String.self) { id in SheetView(characterId: id) }
            .fullScreenCover(isPresented: $building) {
                BuilderView(onClose: { building = false }, onCreated: { id in
                    building = false
                    path.append(id)
                })
            }
            .alert(tr("Delete character?"), isPresented: Binding(get: { toDelete != nil }, set: { if !$0 { toDelete = nil } })) {
                Button(tr("Delete"), role: .destructive) {
                    if let item = toDelete { viewModel.delete(id: item.id) }
                    toDelete = nil
                }
                Button(tr("Cancel"), role: .cancel) { toDelete = nil }
            } message: {
                Text(tr("%1$@ will be removed. This cannot be undone.", toDelete?.name ?? ""))
            }
        }
    }

    /// The character opened last on top under "Last played", the rest under "All"; a single character needs no headings.
    @ViewBuilder private var cards: some View {
        let items = box.state.items
        let last = items.count > 1 ? items.first { $0.id == box.state.lastPlayedId } : nil
        if let last = last {
            heading(tr("Last played"))
            card(last, highlighted: true)
            heading(tr("All"))
        }
        ForEach(items.filter { $0.id != last?.id }, id: \.id) { card($0, highlighted: false) }
    }

    private func heading(_ text: String) -> some View {
        LanternHeading(text).padding(.leading, 6).padding(.top, 6)
    }

    private func card(_ item: CharacterListItem, highlighted: Bool) -> some View {
        CharacterCard(
            item: item,
            highlighted: highlighted,
            onOpen: { path.append(item.id) },
            onDuplicate: { viewModel.duplicate(id: item.id) },
            onDelete: { toDelete = item }
        )
        .swipeActions {
            Button(tr("Delete"), role: .destructive) { toDelete = item }
        }
    }

    private func applyStart(_ destination: StartDestination?) {
        guard !startHandled, let destination = destination else { return }
        startHandled = true
        if let open = destination as? StartDestinationOpenCharacter {
            path = [open.id]
        }
    }
}
