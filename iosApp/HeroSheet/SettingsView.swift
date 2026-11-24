import SwiftUI
import UniformTypeIdentifiers
import HeroSheetShared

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
    @State private var keepScreenOn = true
    @State private var importing = false
    @State private var toRemove: PackInfo?
    private var vm: PacksViewModel { box.vm }
    private var s: PacksUiState { box.state }

    var body: some View {
        NavigationStack {
            Form {
                Toggle("Keep screen on", isOn: $keepScreenOn)
                    .onChange(of: keepScreenOn) { value in
                        viewModel.onKeepScreenOnChanged(enabled: value)
                        KeepScreenOn.shared.enabled = value
                        UIApplication.shared.isIdleTimerDisabled = value
                    }
                Section("Theme") {
                    Picker("Theme", selection: Binding(get: { themeBox.state.themeMode }, set: { viewModel.onThemeModeChanged(mode: $0) })) {
                        Text("System").tag(ThemeMode.system)
                        Text("Light").tag(ThemeMode.light)
                        Text("Dark").tag(ThemeMode.dark)
                    }
                    .pickerStyle(.segmented)
                }
                Section("Content packs") {
                    ForEach(s.packs, id: \.id) { p in
                        HStack {
                            VStack(alignment: .leading) {
                                Text(p.name)
                                Text("\(p.entityCount) entries · version \(p.version) · \(p.license)\(p.isPrivate ? " · private" : "")")
                                    .font(.caption).foregroundColor(.secondary)
                            }
                            Spacer()
                            if p.isPrivate { Button("Remove") { toRemove = p }.buttonStyle(.borderless) }
                            Toggle("", isOn: Binding(get: { p.enabled }, set: { vm.setEnabled(packId: p.id, enabled: $0) })).labelsHidden()
                        }
                    }
                    Button("Import pack…") { importing = true }.disabled(s.importing)
                    Text("A pack bundle is one JSON file (see docs/data-model/pack-bundle.md). A switched-off pack takes no part in choices or calculations.")
                        .font(.caption)
                }
                Section { NavigationLink("About & legal") { AboutView(state: s) } }
            }
            .navigationTitle("Settings")
            .fileImporter(isPresented: $importing, allowedContentTypes: [.json, .plainText]) { result in
                switch result {
                case .success(let url):
                    let scoped = url.startAccessingSecurityScopedResource()
                    defer { if scoped { url.stopAccessingSecurityScopedResource() } }
                    if let data = try? Data(contentsOf: url), let text = String(data: data, encoding: .utf8) {
                        vm.importPack(json: text)
                    } else {
                        vm.importFailed(message: "The file could not be read as UTF-8 text.")
                    }
                case .failure(let error):
                    vm.importFailed(message: "Could not open the file: \(error.localizedDescription)")
                }
            }
            .alert("Remove pack?", isPresented: Binding(get: { toRemove != nil }, set: { if !$0 { toRemove = nil } })) {
                Button("Remove", role: .destructive) { if let p = toRemove { vm.delete(packId: p.id) }; toRemove = nil }
                Button("Cancel", role: .cancel) { toRemove = nil }
            } message: {
                Text("Characters that use this pack keep working but will list its content as missing.")
            }
            .alert(s.importErrors.isEmpty ? "Pack imported" : "Could not import this file",
                   isPresented: Binding(get: { s.importMessage != nil || !s.importErrors.isEmpty }, set: { if !$0 { vm.dismissImportResult() } })) {
                Button("OK") { vm.dismissImportResult() }
            } message: {
                Text(s.importMessage ?? (s.importErrors.map { "• \($0)" }.joined(separator: "\n") + "\nNothing was changed."))
            }
        }
    }
}

struct AboutView: View {
    let state: PacksUiState
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                Text(AboutText.shared.APP_NAME).font(.title2)
                Text(AboutText.shared.DISCLAIMER)
                Text("Content licences").font(.headline)
                Text(AboutText.shared.SRD_NOTE)
                ForEach(Array(state.attributions.enumerated()), id: \.offset) { _, pair in
                    Text(pair.first as! String).font(.subheadline).bold()
                    Text(pair.second as! String)
                }
                Text("Content versions").font(.headline)
                ForEach(state.packs, id: \.id) { p in Text("\(p.name): \(p.version)\(p.enabled ? "" : " (off)")") }
            }
            .padding()
        }
        .navigationTitle("About & legal")
    }
}
