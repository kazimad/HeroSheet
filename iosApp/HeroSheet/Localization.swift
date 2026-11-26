import Foundation
import HeroSheetShared

/// UI language (ADR-029). Screen text comes from `ru.lproj/Localizable.strings` (keys are the English text); shared-layer
/// text and game terms come from the Kotlin `Strings` catalogue. UNVERIFIED: written without Xcode (B-019).
enum L10n {
    /// The in-app override ("en", "ru"); nil follows the system (including the per-app language in iOS Settings).
    static var overrideTag: String?

    static var languageCode: String {
        overrideTag ?? Bundle.main.preferredLocalizations.first ?? "en"
    }

    /// Shared-layer strings in the UI language.
    static var strings: Strings { I18nKt.stringsForTag(tag: languageCode) }

    static var bundle: Bundle {
        if let path = Bundle.main.path(forResource: languageCode, ofType: "lproj"), let b = Bundle(path: path) {
            return b
        }
        return Bundle.main
    }
}

/// Translates [key] (the English text, with `%1$@`-style placeholders) and fills in [args].
func tr(_ key: String, _ args: String...) -> String {
    let format = L10n.bundle.localizedString(forKey: key, value: key, table: nil)
    return args.isEmpty ? format : String(format: format, arguments: args)
}
