import Foundation

/// Files picked with `fileImporter` lie outside the app's sandbox and need security-scoped access while they are read.
struct SecurityScopedPackFileReader: PackFileReader {
    func text(at url: URL) -> String? {
        let scoped = url.startAccessingSecurityScopedResource()
        defer { if scoped { url.stopAccessingSecurityScopedResource() } }
        guard let data = try? Data(contentsOf: url) else { return nil }
        return String(data: data, encoding: .utf8)
    }
}
