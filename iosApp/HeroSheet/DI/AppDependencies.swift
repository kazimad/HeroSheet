import HeroSheetShared

/// The app's dependencies, each created on first use, once per process.
enum AppDependencies {
    /// The shared object graph, built by Metro in the shared code (ADR-035).
    static let graph: AppGraph = IosAppGraphKt.createAppGraph(
        databasePath: StoragePaths.database,
        settingsPath: StoragePaths.settings
    )

    static let packFileReader: PackFileReader = SecurityScopedPackFileReader()
}
