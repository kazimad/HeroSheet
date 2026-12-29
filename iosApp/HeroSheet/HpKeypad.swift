import HeroSheetShared
import SwiftUI

/// Which mode the HP keypad opens in; `Identifiable` for `sheet(item:)`.
struct HpKeypadRequest: Identifiable {
    let mode: HpChangeMode
    var id: String { mode.name }
}

/// HP keypad bottom sheet (docs/design/lantern.md): pick Damage / Heal / Temp HP, type the amount on large keys, see the
/// result before applying it. No system keyboard, so the sheet does not jump and the keys stay where the thumb is.
struct HpKeypadSheet: View {
    let vm: SheetViewModel
    let hp: Hp
    let hpMax: Int32
    let onClose: () -> Void
    @State var mode: HpChangeMode
    @State private var digits = ""
    @State private var contentHeight: CGFloat = 600
    @Environment(\.dynamicTypeSize) private var typeSize

    private static let maxDigits = 3
    private static let keyHeight: CGFloat = 56

    private var amount: Int32 { Int32(digits) ?? 0 }
    private var preview: HpPreview { HpChangeKt.previewHpChange(hp: hp, hpMax: hpMax, mode: mode, amount: amount) }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                LanternSegments(
                    options: [HpChangeMode.damage, .heal, .temp].map { ($0, $0.title) },
                    selection: $mode,
                    colors: { ($0.container, $0.content) }
                )
                numbers
                message
                quickKeys
                keys
                apply
            }
            .padding(.horizontal, 16)
            .padding(.top, 28)
            .padding(.bottom, 12)
            .background(GeometryReader { geo in Color.clear.preference(key: HeightKey.self, value: geo.size.height) })
        }
        .onPreferenceChange(HeightKey.self) { contentHeight = $0 }
        .lanternPage()
        .presentationDetents([.height(contentHeight)])
        .presentationDragIndicator(.visible)
        .onChange(of: digits) { _ in announce() }
    }

    // MARK: Amount and result

    /// Side by side; under each other at accessibility text sizes.
    private var numbers: some View {
        let layout = typeSize.isAccessibilitySize
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: 4))
            : AnyLayout(HStackLayout(alignment: .lastTextBaseline, spacing: 8))
        return layout {
            VStack(alignment: .leading, spacing: 0) {
                Text(tr("Amount").uppercased()).font(LanternFont.labelSmall).tracking(0.6).foregroundColor(Lantern.onSurfaceVariant)
                Text(digits.isEmpty ? "0" : (mode == .damage ? "−" : "+") + "\(amount)")
                    .font(LanternFont.displayMedium)
                    .foregroundColor(digits.isEmpty ? Lantern.onSurfaceVariant : mode.accent)
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(amountSpoken)
            if !typeSize.isAccessibilitySize { Spacer(minLength: 0) }
            VStack(alignment: typeSize.isAccessibilitySize ? .leading : .trailing, spacing: 2) {
                if preview.absorbedByTemp > 0 {
                    Text(tr("Temp absorbs %1$@", "\(preview.absorbedByTemp)")).lanternSupporting()
                }
                Text(mode == .temp
                     ? tr("Temp %1$@ → %2$@", "\(hp.temp)", "\(preview.after.temp)")
                     : "\(hp.current) → \(preview.after.current) / \(hpMax)")
                    .font(LanternFont.titleLarge)
                    .accessibilityLabel(resultSpoken)
            }
        }
    }

    private var amountSpoken: String { tr("%1$@ amount %2$@", mode.title, "\(amount)") }
    private var resultSpoken: String {
        mode == .temp
            ? tr("Temp HP %1$@", "\(preview.after.temp)")
            : tr("Hit points %1$@ of %2$@", "\(preview.after.current)", "\(hpMax)")
    }

    /// The numbers change away from the key in focus, so VoiceOver has to be told.
    private func announce() {
        UIAccessibility.post(notification: .announcement, argument: "\(amountSpoken). \(resultSpoken)")
    }

    /// A warning or a rule. Its two lines stay reserved, so the keys do not move when it appears.
    @ViewBuilder private var message: some View {
        let warning = preview.instantDeath
            ? tr("Damage left over reaches the HP maximum: instant death.")
            : (preview.dropsToZero ? tr("Drops to 0 HP: unconscious, death saves start.") : nil)
        let rule = mode == .temp && hp.temp > 0 ? tr("Temporary HP don't stack: the higher value is kept.") : nil
        let text = Text(warning ?? rule ?? " ")
            .font(LanternFont.bodyMedium)
            .foregroundColor(warning == nil ? Lantern.onSurfaceVariant : Lantern.error)
            .accessibilityHidden(warning == nil && rule == nil)
        if typeSize.isAccessibilitySize {
            text.fixedSize(horizontal: false, vertical: true)
        } else {
            text.lineLimit(2, reservesSpace: true)
        }
    }

    // MARK: Keys

    private var quickKeys: some View {
        HStack(spacing: 8) {
            ForEach([Int32(1), 5, 10], id: \.self) { n in
                quickKey("+\(n)", spoken: tr("Add %1$@", "\(n)")) { digits = "\(min(999, amount + n))" }
            }
            if mode == .damage {
                // Resistance halves damage, rounded down.
                quickKey("½", spoken: tr("Halve the amount (resistance)")) { digits = "\(amount / 2)" }.disabled(amount <= 1)
            }
        }
    }

    private func quickKey(_ label: String, spoken: String, action: @escaping () -> Void) -> some View {
        Button(action: action) { Text(label).lineLimit(1).minimumScaleFactor(0.5) }
            .buttonStyle(LanternButtonStyle(container: .clear, radius: LanternShape.small, fullWidth: true))
            .overlay(LanternShape.rounded(LanternShape.small).strokeBorder(Lantern.outline, lineWidth: 1).allowsHitTesting(false))
            .accessibilityLabel(spoken)
    }

    private var keys: some View {
        VStack(spacing: 8) {
            ForEach([["1", "2", "3"], ["4", "5", "6"], ["7", "8", "9"]], id: \.self) { row in
                HStack(spacing: 8) {
                    ForEach(row, id: \.self) { d in key(d) { type(d) } }
                }
            }
            HStack(spacing: 8) {
                key("C") { digits = "" }.accessibilityLabel(tr("Clear"))
                key("0") { type("0") }
                key("⌫") { digits = String(digits.dropLast()) }.accessibilityLabel(tr("Delete last digit"))
            }
        }
    }

    private func key(_ label: String, action: @escaping () -> Void) -> some View {
        Button(label, action: action).buttonStyle(
            LanternButtonStyle(radius: LanternShape.medium, minHeight: Self.keyHeight, font: LanternFont.headlineSmall, fullWidth: true)
        )
    }

    private func type(_ digit: String) {
        digits = String((digits + digit).drop { $0 == "0" }.prefix(Self.maxDigits))
    }

    private var apply: some View {
        Button {
            switch mode {
            case .damage: vm.damage(amount: amount)
            case .heal: vm.heal(amount: amount)
            default: vm.setTempHp(value: HpChangeKt.tempHpAfter(currentTemp: hp.temp, amount: amount))
            }
            onClose()
        } label: {
            switch mode {
            case .damage: Text(tr("Apply %1$@ damage", "\(amount)"))
            case .heal: Text(tr("Heal %1$@", "\(amount)"))
            default: Text(tr("Set %1$@ temp HP", "\(amount)"))
            }
        }
        .buttonStyle(LanternButtonStyle(
            container: mode.accent,
            content: Lantern.surface,
            radius: LanternShape.medium,
            minHeight: Self.keyHeight,
            font: LanternFont.titleMedium,
            fullWidth: true
        ))
        .disabled(amount == 0)
    }
}

private struct HeightKey: PreferenceKey {
    static let defaultValue: CGFloat = 0
    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) { value = max(value, nextValue()) }
}

/// Damage = error, healing = tertiary, temporary HP = secondary ("magic").
private extension HpChangeMode {
    var title: String {
        switch self {
        case .damage: return tr("Damage")
        case .heal: return tr("Heal")
        default: return tr("Temp HP")
        }
    }

    var accent: Color {
        switch self {
        case .damage: return Lantern.error
        case .heal: return Lantern.tertiary
        default: return Lantern.secondary
        }
    }

    var container: Color {
        switch self {
        case .damage: return Lantern.errorContainer
        case .heal: return Lantern.tertiaryContainer
        default: return Lantern.secondaryContainer
        }
    }

    var content: Color {
        switch self {
        case .damage: return Lantern.onErrorContainer
        case .heal: return Lantern.onTertiaryContainer
        default: return Lantern.onSecondaryContainer
        }
    }
}
