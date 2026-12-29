import HeroSheetShared
import SwiftUI
import UniformTypeIdentifiers

struct SettingsView: View {
    @StateObject private var themeBox: ViewModelBox<SettingsViewModel, SettingsUiState> = {
        let vm = SharedFactory.shared.settingsViewModel()
        return ViewModelBox(vm, flow: vm.state)
    }()
    private var viewModel: SettingsViewModel { themeBox.vm }
    @StateObject private var box: ViewModelBox<PacksViewModel, PacksUiState> = {
        let vm = SharedFactory.shared.packsViewModel()
        return ViewModelBox(vm, flow: vm.state)
    }()
    @State private var importing = false
    @State private var toRemove: PackInfo?
    private var vm: PacksViewModel { box.vm }
    private var s: PacksUiState { box.state }

    var body: some View {
        NavigationStack {
            Form {
                Group {
                    // HeroSheetApp watches the same setting and switches the idle timer.
                    Toggle(tr("Keep screen on"), isOn: Binding(
                        get: { themeBox.state.keepScreenOn },
                        set: { viewModel.onKeepScreenOnChanged(enabled: $0) }
                    ))
                    Section(tr("Theme")) {
                        LanternSegments(
                            options: [(ThemeMode.system, tr("System")), (.light, tr("Light")), (.dark, tr("Dark"))],
                            selection: Binding(get: { themeBox.state.themeMode }, set: { viewModel.onThemeModeChanged(mode: $0) })
                        )
                        .listRowInsets(EdgeInsets())
                    }
                    Section(tr("Language")) {
                        // Language names stay in their own language. The app rebuilds its screens on a change (ADR-029).
                        Picker(tr("Language"), selection: Binding(
                            get: { themeBox.state.language?.tag ?? "" },
                            set: { tag in viewModel.onLanguageChanged(language: AppLanguage.entries.first { $0.tag == tag }) }
                        )) {
                            Text(tr("System language")).tag("")
                            Text("English").tag("en")
                            Text("Русский").tag("ru")
                        }
                        // A menu: "System language" does not fit in a segment.
                        .pickerStyle(.menu)
                    }
                    Section(tr("Content packs")) {
                        ForEach(s.packs, id: \.id) { p in
                            HStack {
                                VStack(alignment: .leading) {
                                    Text(p.name)
                                    Text(tr("%1$@ entries · version %2$@ · %3$@", "\(p.entityCount)", p.version, p.license)
                                         + (p.isPrivate ? " · " + tr("private") : ""))
                                        .lanternSupporting()
                                }
                                Spacer()
                                if p.isPrivate { Button(tr("Remove")) { toRemove = p }.buttonStyle(.lanternText) }
                                Toggle("", isOn: Binding(get: { p.enabled }, set: { vm.setEnabled(packId: p.id, enabled: $0) })).labelsHidden()
                            }
                        }
                        Button(tr("Import pack…")) { importing = true }.foregroundColor(Lantern.primary).disabled(s.importing)
                        // swiftlint:disable:next line_length - the English text is the translation key.
                        Text(tr("A pack bundle is one JSON file (see docs/data-model/pack-bundle.md). A switched-off pack takes no part in choices or calculations."))
                            .font(LanternFont.bodySmall)
                    }
                    Section { NavigationLink(tr("About & legal")) { AboutView(state: s) } }
                }
                .listRowBackground(Lantern.surfaceContainer)
            }
            .lanternPage()
            .navigationTitle(tr("Settings"))
            .fileImporter(isPresented: $importing, allowedContentTypes: [.json, .plainText]) { result in
                switch result {
                case .success(let url):
                    let scoped = url.startAccessingSecurityScopedResource()
                    defer { if scoped { url.stopAccessingSecurityScopedResource() } }
                    if let data = try? Data(contentsOf: url), let text = String(data: data, encoding: .utf8) {
                        vm.importPack(json: text)
                    } else {
                        vm.importFailed(message: tr("The file could not be read as UTF-8 text."))
                    }
                case .failure(let error):
                    vm.importFailed(message: tr("Could not open the file: %1$@", error.localizedDescription))
                }
            }
            .alert(tr("Remove pack?"), isPresented: Binding(get: { toRemove != nil }, set: { if !$0 { toRemove = nil } })) {
                Button(tr("Remove"), role: .destructive) { if let p = toRemove { vm.delete(packId: p.id) }; toRemove = nil }
                Button(tr("Cancel"), role: .cancel) { toRemove = nil }
            } message: {
                Text(tr("Characters that use this pack keep working but will list its content as missing."))
            }
            .alert(tr(s.importErrors.isEmpty ? "Pack imported" : "Could not import this file"),
                   isPresented: Binding(get: { s.importMessage != nil || !s.importErrors.isEmpty }, set: { if !$0 { vm.dismissImportResult() } })) {
                Button(tr("OK")) { vm.dismissImportResult() }
            } message: {
                Text(s.importMessage?.resolve(strings: L10n.strings)
                     ?? (s.importErrors.map { "• \($0)" } + [tr("Nothing was changed.")]).joined(separator: "\n"))
            }
        }
    }
}

struct AboutView: View {
    let state: PacksUiState
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                Text(AboutText.shared.APP_NAME).font(LanternFont.titleLarge)
                Text(L10n.strings.aboutDisclaimer)
                Text(tr("Content licences")).font(LanternFont.titleMedium).foregroundColor(Lantern.primary)
                Text(L10n.strings.aboutSrdNote)
                ForEach(Array(state.attributions.enumerated()), id: \.offset) { _, pair in
                    Text((pair.first ?? "") as String).font(LanternFont.titleSmall)
                    Text((pair.second ?? "") as String)
                }
                Text(tr("Content versions")).font(LanternFont.titleMedium).foregroundColor(Lantern.primary)
                ForEach(state.packs, id: \.id) { p in Text("\(p.name): \(p.version)" + (p.enabled ? "" : " (\(tr("off")))")) }
            }
            .padding()
        }
        .lanternPage()
        .navigationTitle(tr("About & legal"))
    }
}
