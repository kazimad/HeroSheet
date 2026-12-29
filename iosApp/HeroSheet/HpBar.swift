import SwiftUI

/// Hit point bar. Low HP switches to the damage colour so the state reads at a glance. The number next to it is what
/// VoiceOver reads.
struct HpBar: View {
    let current: Int32
    let max: Int32

    private var fraction: CGFloat { max > 0 ? Swift.min(1, Swift.max(0, CGFloat(current) / CGFloat(max))) : 0 }

    var body: some View {
        GeometryReader { geo in
            ZStack(alignment: .leading) {
                Capsule().fill(Lantern.surfaceContainerHighest)
                Capsule().fill(fraction <= 0.25 ? Lantern.error : Lantern.primary).frame(width: geo.size.width * fraction)
            }
        }
        .frame(height: 6)
        .accessibilityHidden(true)
    }
}
