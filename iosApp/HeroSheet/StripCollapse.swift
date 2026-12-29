import SwiftUI

/// When the combat strip is one line and when it is full (`StripCollapse.kt` on Android).
///
/// Main tab: collapses once the content is scrolled down and opens again at the top. Collapsing makes the scroll area taller,
/// so short content can stop being scrollable and jump to the top by itself; that must not reopen the strip (it would
/// flicker). It reopens when the player scrolls back to the top, pulls down while there, or taps the strip.
/// Other tabs: one line; a tap opens it until the next scroll down or tab change.
struct StripCollapse: Equatable {
    private(set) var expanded = true
    private var onMain = true
    /// Where the content was when a tap opened the strip on a tab other than Main.
    private var openedAt: CGFloat?

    private static let collapseAfter: CGFloat = 90
    private static let pullToOpen: CGFloat = 24
    private static let closeAfter: CGFloat = 12

    mutating func tabChanged(toMain: Bool) {
        self = StripCollapse(expanded: toMain, onMain: toMain)
    }

    mutating func opened(at scroll: ScrollMetrics) {
        expanded = true
        openedAt = onMain ? nil : scroll.reach
    }

    mutating func scrolled(_ scroll: ScrollMetrics) {
        if onMain {
            if scroll.reach > Self.collapseAfter {
                expanded = false
            } else if scroll.offset < -Self.pullToOpen || (scroll.offset <= 0 && scroll.isScrollable) {
                expanded = true
            }
        } else if let start = openedAt, scroll.reach > start + Self.closeAfter {
            expanded = false
            openedAt = nil
        }
    }

    init(expanded: Bool = true, onMain: Bool = true) {
        self.expanded = expanded
        self.onMain = onMain
    }
}

/// Position of a scroll view: `offset` is above 0 when scrolled down and below 0 when pulled down at the top.
struct ScrollMetrics: Equatable {
    var offset: CGFloat = 0
    var contentHeight: CGFloat = 0
    var viewportHeight: CGFloat = 0

    var isScrollable: Bool { contentHeight > viewportHeight }
    /// The offset without the bounce past the end.
    var reach: CGFloat { min(offset, max(0, contentHeight - viewportHeight)) }
}

/// The last reported position, kept without redrawing the views that hold it.
final class ScrollPosition {
    var metrics = ScrollMetrics()
}

private struct ScrollMetricsKey: PreferenceKey {
    static let defaultValue = ScrollMetrics()
    /// Views without the preference report the default; it must not replace the measured value.
    static func reduce(value: inout ScrollMetrics, nextValue: () -> ScrollMetrics) {
        let next = nextValue()
        if next != defaultValue { value = next }
    }
}

/// A vertical scroll view that reports its position (iOS 16 has no API for it).
struct MeasuredScrollView<Content: View>: View {
    let onScroll: (ScrollMetrics) -> Void
    @ViewBuilder let content: () -> Content
    private let space = "MeasuredScrollView"

    var body: some View {
        GeometryReader { viewport in
            ScrollView {
                content().background(
                    GeometryReader { geo in
                        Color.clear.preference(
                            key: ScrollMetricsKey.self,
                            value: ScrollMetrics(
                                offset: -geo.frame(in: .named(space)).minY,
                                contentHeight: geo.size.height,
                                viewportHeight: viewport.size.height
                            )
                        )
                    }
                )
            }
            .coordinateSpace(name: space)
            .scrollDismissesKeyboard(.interactively)
            .onPreferenceChange(ScrollMetricsKey.self, perform: onScroll)
        }
    }
}
