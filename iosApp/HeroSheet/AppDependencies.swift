import Foundation
import HeroSheetShared

/// The app's object graph, built by Metro in the shared code (ADR-035). Created on first use, once per process.
enum AppDependencies {
    static let graph: AppGraph = {
        let docs = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
        return IosAppGraphKt.createAppGraph(
            databasePath: docs.appendingPathComponent("herosheet.db").path,
            settingsPath: docs.appendingPathComponent("settings.preferences_pb").path
        )
    }()
}
