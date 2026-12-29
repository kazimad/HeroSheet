import SwiftUI
import UIKit

/// "Lantern" palettes (docs/design/lantern.md), the same values as `Theme.kt` on Android: one warm amber accent and fixed
/// colours instead of system ones, so contrast is predictable at a gaming table. Roles carry game meaning, so screens use
/// them consistently:
///   primary   = accent (selection, proficiency, HP bar)      secondary = magic (spell slots, temp HP, concentration)
///   tertiary  = healing                                       error     = damage and warnings
/// Generic buttons use `surfaceContainerHighest`, never `secondaryContainer` (that is magic).
/// `Assets.xcassets/AccentColor` repeats `primary` for system controls such as alerts; keep the two in step.
enum Lantern {
    static let primary = role(light: 0x8A4B10, dark: 0xF0A35B)
    static let onPrimary = role(light: 0xFFFFFF, dark: 0x2A1A08)
    static let primaryContainer = role(light: 0xFFDDBD, dark: 0x3A2E1F)
    static let onPrimaryContainer = role(light: 0x2E1500, dark: 0xF7C08A)

    static let secondary = role(light: 0x2F5BB0, dark: 0x8FB4FF)
    static let secondaryContainer = role(light: 0xDCE6FF, dark: 0x22304A)
    static let onSecondaryContainer = role(light: 0x0E1E3D, dark: 0xDCE6FF)

    static let tertiary = role(light: 0x1E6B47, dark: 0x86D8AE)
    static let tertiaryContainer = role(light: 0xBDEED3, dark: 0x1F3A2E)
    static let onTertiaryContainer = role(light: 0x002112, dark: 0xA8E8C6)

    static let error = role(light: 0xB3261E, dark: 0xF59A9C)
    static let errorContainer = role(light: 0xFFDAD6, dark: 0x3A2326)
    static let onErrorContainer = role(light: 0x410002, dark: 0xFFC9CA)

    static let surface = role(light: 0xF7F6F3, dark: 0x14161B)
    static let onSurface = role(light: 0x1B1C20, dark: 0xECEAE4)
    static let onSurfaceVariant = role(light: 0x4E525B, dark: 0xA3A7B0)
    static let surfaceContainer = role(light: 0xECEAE4, dark: 0x1D2027)
    static let surfaceContainerHigh = role(light: 0xE6E3DC, dark: 0x22252D)
    static let surfaceContainerHighest = role(light: 0xE0DDD5, dark: 0x262A33)
    static let outline = role(light: 0x737782, dark: 0x6D727D)
    static let outlineVariant = role(light: 0xC9C6BE, dark: 0x343944)

    /// Follows the trait collection, so it also follows the in-app theme set with `preferredColorScheme`.
    private static func role(light: UInt32, dark: UInt32) -> Color {
        Color(UIColor { $0.userInterfaceStyle == .dark ? UIColor(rgb: dark) : UIColor(rgb: light) })
    }
}

private extension UIColor {
    convenience init(rgb: UInt32) {
        self.init(
            red: CGFloat((rgb >> 16) & 0xFF) / 255,
            green: CGFloat((rgb >> 8) & 0xFF) / 255,
            blue: CGFloat(rgb & 0xFF) / 255,
            alpha: 1
        )
    }
}

/// Corner radii, as `LanternShapes` on Android.
enum LanternShape {
    static let extraSmall: CGFloat = 6
    static let small: CGFloat = 10
    static let medium: CGFloat = 14
    static let large: CGFloat = 18

    static func rounded(_ radius: CGFloat) -> RoundedRectangle { RoundedRectangle(cornerRadius: radius, style: .continuous) }
}

/// Text styles named as on Android and mapped to Dynamic Type. All use tabular figures, so numbers do not shift as they change.
enum LanternFont {
    static let displayMedium = tabular(.largeTitle, .semibold)
    static let headlineMedium = tabular(.title, .bold)
    static let headlineSmall = tabular(.title2, .bold)
    static let titleLarge = tabular(.title3, .semibold)
    static let titleMedium = tabular(.headline, .semibold)
    static let titleSmall = tabular(.subheadline, .semibold)
    static let bodyLarge = tabular(.body, .regular)
    static let bodyMedium = tabular(.subheadline, .regular)
    static let bodySmall = tabular(.caption, .regular)
    static let labelLarge = tabular(.subheadline, .medium)
    static let labelMedium = tabular(.caption, .semibold)
    static let labelSmall = tabular(.caption2, .semibold)

    private static func tabular(_ style: Font.TextStyle, _ weight: Font.Weight) -> Font {
        Font.system(style).weight(weight).monospacedDigit()
    }
}

/// Smallest side of anything that takes a tap.
let touchTarget: CGFloat = 44
