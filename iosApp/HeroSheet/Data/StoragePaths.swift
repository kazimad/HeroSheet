import Foundation

/// Where the app keeps its data on iOS.
enum StoragePaths {
    static var database: String { path("herosheet.db") }
    static var settings: String { path("settings.preferences_pb") }

    private static func path(_ name: String) -> String {
        FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0].appendingPathComponent(name).path
    }
}
