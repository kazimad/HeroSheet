import SwiftUI
import HeroSheetShared

@main
struct HeroSheetApp: App {
    @Environment(\.scenePhase) private var scenePhase
    @StateObject private var settings: ViewModelBox<SettingsViewModel, SettingsUiState> = {
        let vm = SharedFactory.shared.settingsViewModel()
        return ViewModelBox(vm, flow: vm.state)
    }()

    init() {
        let docs = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
        KoinIosKt.doInitKoin(
            databasePath: docs.appendingPathComponent("herosheet.db").path,
            settingsPath: docs.appendingPathComponent("settings.preferences_pb").path
        )
    }

    var body: some Scene {
        WindowGroup {
            // The in-app language override (ADR-029): set before the views read it, and rebuild them when it changes.
            let _ = {
                L10n.overrideTag = settings.state.language?.tag
                // Pack content (names, descriptions) follows the same language (ADR-030).
                SharedFactory.shared.setContentLanguage(tag: L10n.languageCode)
            }()
            ContentView()
                .id(settings.state.language?.tag ?? "system")
                .preferredColorScheme(colorScheme(for: settings.state.themeMode))
        }
        .onChange(of: scenePhase) { phase in
            // Keep the screen awake only while the app is in the foreground.
            UIApplication.shared.isIdleTimerDisabled = (phase == .active) && KeepScreenOn.shared.enabled
        }
    }
}

/// Mirrors the shared `keepScreenOn` setting (default on) for the scene-phase handler.
final class KeepScreenOn {
    static let shared = KeepScreenOn()
    var enabled = true
}

/// `nil` follows the system setting.
private func colorScheme(for mode: ThemeMode) -> ColorScheme? {
    switch mode {
    case .light: return .light
    case .dark: return .dark
    default: return nil
    }
}
