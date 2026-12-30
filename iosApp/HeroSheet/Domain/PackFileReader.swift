import Foundation

/// Reads the content pack file the player picked.
protocol PackFileReader {
    /// The text of the file, or nil when it cannot be read as UTF-8.
    func text(at url: URL) -> String?
}
