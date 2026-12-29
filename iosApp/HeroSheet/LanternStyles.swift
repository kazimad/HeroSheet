import SwiftUI

// Controls and containers in the Lantern look, shared by all screens.

// MARK: - Buttons

/// A filled button; neutral by default. Dims when pressed or disabled.
struct LanternButtonStyle: ButtonStyle {
    var container = Lantern.surfaceContainerHighest
    var content = Lantern.onSurface
    /// Half of the touch target, so a one-line button is a pill and a wrapped one keeps its corners.
    var radius: CGFloat = touchTarget / 2
    var minHeight: CGFloat = touchTarget
    var font = LanternFont.labelLarge
    var fullWidth = false
    var inset: CGFloat = 12

    func makeBody(configuration: Configuration) -> some View {
        ButtonBody(configuration: configuration, style: self)
    }

    private struct ButtonBody: View {
        let configuration: Configuration
        let style: LanternButtonStyle
        @Environment(\.isEnabled) private var isEnabled

        var body: some View {
            configuration.label
                .font(style.font)
                .multilineTextAlignment(.center)
                .padding(.horizontal, style.inset)
                .padding(.vertical, 8)
                .frame(minWidth: touchTarget, maxWidth: style.fullWidth ? .infinity : nil, minHeight: style.minHeight)
                .foregroundColor(style.content)
                .background(LanternShape.rounded(style.radius).fill(style.container))
                .contentShape(Rectangle())
                .opacity(isEnabled ? (configuration.isPressed ? 0.6 : 1) : 0.38)
        }
    }
}

extension ButtonStyle where Self == LanternButtonStyle {
    /// Neutral button.
    static var lantern: LanternButtonStyle { LanternButtonStyle() }
    /// A button without a container: amber text.
    static var lanternText: LanternButtonStyle { LanternButtonStyle(container: .clear, content: Lantern.primary, inset: 0) }
    /// The main action of a screen.
    static var lanternPrimary: LanternButtonStyle { LanternButtonStyle(container: Lantern.primary, content: Lantern.onPrimary) }
}

/// A filter or toggle chip: outlined, amber when selected. The touch target is taller than the visible chip.
struct LanternChipStyle: ButtonStyle {
    var selected = false

    func makeBody(configuration: Configuration) -> some View {
        let shape = LanternShape.rounded(LanternShape.small)
        configuration.label
            .font(LanternFont.labelLarge)
            .padding(.horizontal, 12)
            .padding(.vertical, 7)
            .foregroundColor(selected ? Lantern.onPrimaryContainer : Lantern.onSurfaceVariant)
            .background(shape.fill(selected ? Lantern.primaryContainer : .clear))
            .overlay(shape.strokeBorder(selected ? Lantern.primary.opacity(0.5) : Lantern.outline, lineWidth: 1))
            // The gap between wrapped rows when large text makes the chip taller than the touch target.
            .padding(.vertical, 4)
            .frame(minHeight: touchTarget)
            .contentShape(Rectangle())
            .opacity(configuration.isPressed ? 0.6 : 1)
    }
}

extension ButtonStyle where Self == LanternChipStyle {
    static func lanternChip(selected: Bool) -> LanternChipStyle { LanternChipStyle(selected: selected) }
}

/// One choice out of a few, side by side. `colors` gives the container and text colour of the selected segment.
struct LanternSegments<Value: Hashable>: View {
    let options: [(value: Value, title: String)]
    @Binding var selection: Value
    var colors: (Value) -> (container: Color, content: Color) = { _ in (Lantern.primaryContainer, Lantern.onPrimaryContainer) }

    var body: some View {
        HStack(spacing: 4) {
            ForEach(options, id: \.value) { option in
                let selected = option.value == selection
                Button { selection = option.value } label: {
                    Text(option.title)
                        .font(LanternFont.labelLarge)
                        .lineLimit(1)
                        .minimumScaleFactor(0.6)
                        .padding(.horizontal, 6)
                        .frame(maxWidth: .infinity, minHeight: touchTarget)
                        .foregroundColor(selected ? colors(option.value).content : Lantern.onSurfaceVariant)
                        .background(LanternShape.rounded(LanternShape.small).fill(selected ? colors(option.value).container : .clear))
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(selected ? .isSelected : [])
            }
        }
        // The options share one row, so very large text would only be cut off.
        .dynamicTypeSize(...DynamicTypeSize.accessibility1)
        .padding(3)
        .lanternCard(LanternShape.medium)
    }
}

// MARK: - Containers

/// A titled card.
struct LanternGroupBoxStyle: GroupBoxStyle {
    func makeBody(configuration: Configuration) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            configuration.label.font(LanternFont.titleMedium).foregroundColor(Lantern.primary).accessibilityAddTraits(.isHeader)
            configuration.content
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(14)
        .lanternCard()
    }
}

extension View {
    /// Card surface with a hairline border.
    func lanternCard(
        _ radius: CGFloat = LanternShape.medium,
        fill: Color = Lantern.surfaceContainer,
        border: Color = Lantern.outlineVariant
    ) -> some View {
        background(LanternShape.rounded(radius).fill(fill))
            .overlay(LanternShape.rounded(radius).strokeBorder(border, lineWidth: 1))
    }

    /// Ground colour and text colour of a screen or sheet. Apply inside `NavigationStack`, before `toolbar`: bar buttons keep the tint.
    func lanternPage() -> some View {
        foregroundColor(Lantern.onSurface)
            .groupBoxStyle(LanternGroupBoxStyle())
            .scrollContentBackground(.hidden)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
            .background(Lantern.surface.ignoresSafeArea())
    }

    /// Around the `NavigationStack` of a sheet opened from inside a page: the page's text colour would reach the bar buttons.
    func lanternSheet() -> some View {
        foregroundColor(nil)
    }

    /// Outlined text field or editor.
    func lanternField() -> some View {
        padding(.horizontal, 12)
            .padding(.vertical, 8)
            .frame(minHeight: touchTarget)
            .lanternCard(LanternShape.small, border: Lantern.outline)
    }

    /// Small secondary text under a title.
    func lanternSupporting() -> some View {
        font(LanternFont.bodySmall).foregroundColor(Lantern.onSurfaceVariant)
    }
}

/// A text and its controls: side by side, or the controls under the text at accessibility text sizes.
struct AdaptiveRow<Leading: View, Controls: View>: View {
    @ViewBuilder let leading: () -> Leading
    @ViewBuilder let controls: () -> Controls
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        if typeSize.isAccessibilitySize {
            VStack(alignment: .leading, spacing: 8) {
                leading()
                HStack(spacing: 8, content: controls).frame(maxWidth: .infinity, alignment: .trailing)
            }
        } else {
            HStack(spacing: 8) {
                leading().frame(maxWidth: .infinity, alignment: .leading)
                HStack(spacing: 8, content: controls).fixedSize()
            }
        }
    }
}

/// Text field with a readable hint; the system one is too pale on these surfaces.
struct LanternTextField: View {
    let title: String
    @Binding var text: String
    var axis = Axis.horizontal

    var body: some View {
        TextField(title, text: $text, prompt: Text(title).foregroundColor(Lantern.onSurfaceVariant), axis: axis).lanternField()
    }
}

/// Heading above a group, in small spaced capitals: "SPELL SLOTS". VoiceOver gets the text as written, since it may spell
/// out capitals.
struct LanternHeading: View {
    let text: String
    var color = Lantern.onSurfaceVariant

    init(_ text: String, color: Color = Lantern.onSurfaceVariant) {
        self.text = text
        self.color = color
    }

    var body: some View {
        Text(text.uppercased())
            .font(LanternFont.labelMedium)
            .tracking(0.6)
            .foregroundColor(color)
            .accessibilityLabel(text)
            .accessibilityAddTraits(.isHeader)
    }
}
