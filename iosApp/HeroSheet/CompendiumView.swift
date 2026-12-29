import HeroSheetShared
import SwiftUI

struct CompendiumView: View {
    @StateObject private var box: ViewModelBox<CompendiumViewModel, CompendiumUiState> = {
        let vm = SharedFactory.shared.compendiumViewModel()
        vm.setStrings(strings: L10n.strings)
        return ViewModelBox(vm, flow: vm.state)
    }()
    private var vm: CompendiumViewModel { box.vm }
    private var s: CompendiumUiState { box.state }

    var body: some View {
        NavigationStack {
            VStack(alignment: .leading) {
                chips {
                    ForEach(CompendiumCategory.entries, id: \.name) { c in
                        chip(c.title(strings: L10n.strings), s.category == c) { vm.selectCategory(category: c) }
                    }
                }
                TextField(
                    tr("Search %1$@", s.category.title(strings: L10n.strings).lowercased()),
                    text: Binding(get: { s.query }, set: { vm.setQuery(query: $0) })
                )
                    .lanternField()
                    .padding(.horizontal)
                filters
                Text(tr("%1$@ of %2$@", "\(s.rows.count)", "\(s.total)")).lanternSupporting().padding(.horizontal)
                List(s.rows, id: \.id) { row in
                    Button { vm.open(id: row.id) } label: {
                        VStack(alignment: .leading) {
                            Text(row.name).font(LanternFont.titleMedium).foregroundColor(Lantern.onSurface)
                            if !row.subtitle.isEmpty { Text(row.subtitle).lanternSupporting() }
                        }
                    }
                    .listRowBackground(Color.clear)
                    .listRowSeparatorTint(Lantern.outlineVariant)
                }
                .listStyle(.plain)
            }
            .lanternPage()
            .navigationTitle(tr("Compendium"))
            .sheet(isPresented: Binding(get: { s.detail != nil }, set: { if !$0 { vm.closeDetail() } })) {
                if let d = s.detail { DetailView(detail: d, close: { vm.closeDetail() }) }
            }
        }
    }

    @ViewBuilder private var filters: some View {
        if s.category == .spells {
            chips {
                ForEach(0..<10, id: \.self) { l in
                    let title = l == 0 ? L10n.strings.spellLevel(level: 0) : tr("Lv %1$@", "\(l)")
                    chip(title, vm.isSpellLevelSelected(level: Int32(l))) { vm.toggleSpellLevel(level: Int32(l)) }
                }
            }
            chips {
                chip(L10n.strings.concentration, s.filters.concentration) { vm.toggleConcentration() }
                chip(L10n.strings.ritual, s.filters.ritual) { vm.toggleRitual() }
                ForEach(s.schools, id: \.id) { o in chip(o.label, s.filters.school == o.id) { vm.toggleSchool(id: o.id) } }
            }
            chips {
                ForEach(s.spellClasses, id: \.id) { o in chip(o.label, s.filters.spellClass == o.id) { vm.toggleSpellClass(id: o.id) } }
            }
        } else if s.category == .items {
            chips { ForEach(s.itemCategories, id: \.id) { o in chip(o.label, s.filters.itemCategory == o.id) { vm.toggleItemCategory(id: o.id) } } }
        } else if s.category == .feats {
            chips { ForEach(s.featCategories, id: \.id) { o in chip(o.label, s.filters.featCategory == o.id) { vm.toggleFeatCategory(id: o.id) } } }
        }
    }

    private func chips<Content: View>(@ViewBuilder _ content: () -> Content) -> some View {
        ScrollView(.horizontal, showsIndicators: false) { HStack { content() }.padding(.horizontal) }
    }

    private func chip(_ title: String, _ on: Bool, _ action: @escaping () -> Void) -> some View {
        Button(title, action: action).buttonStyle(.lanternChip(selected: on)).accessibilityAddTraits(on ? .isSelected : [])
    }
}

private struct DetailView: View {
    let detail: CompendiumDetail
    let close: () -> Void
    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 8) {
                    Text(detail.subtitle).foregroundColor(Lantern.onSurfaceVariant)
                    ForEach(detail.facts, id: \.self) { Text($0) }
                    ForEach(detail.sections, id: \.title) { sec in
                        Text(sec.title).font(LanternFont.titleMedium).foregroundColor(Lantern.primary).accessibilityAddTraits(.isHeader).padding(.top, 8)
                        Text(sec.text)
                    }
                }
                .padding()
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .lanternPage()
            .navigationTitle(detail.title)
            .toolbar { Button(tr("Close"), action: close) }
        }
    }
}
