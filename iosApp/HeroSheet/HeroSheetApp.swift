import SwiftUI
import HeroSheetShared

@main
struct HeroSheetApp: App {
    @Environment(\.scenePhase) private var scenePhase

    init() {
        let docs = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
        KoinIosKt.doInitKoin(
            databasePath: docs.appendingPathComponent("herosheet.db").path,
            settingsPath: docs.appendingPathComponent("settings.preferences_pb").path
        )
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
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
