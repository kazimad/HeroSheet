import HeroSheetShared
import SwiftUI

/// Exhaustion has levels, so it is not one of the on/off conditions; its rules are found under this name.
let exhaustionName = "Exhaustion"

/// Sets conditions and the exhaustion level; opened from the combat strip.
struct ConditionsSheet: View {
    let vm: SheetViewModel
    let s: SheetUiState
    let exhaustion: Int32
    let onClose: () -> Void
    @State private var described: String?

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    Text(tr("Tap to apply or remove, long press for the rules.")).lanternSupporting()
                    FlowLayout(spacing: 8) {
                        let active = s.conditionNames()
                        ForEach(SheetRowsKt.ALL_CONDITIONS, id: \.self) { name in
                            ConditionChip(
                                title: L10n.strings.condition(name: name),
                                active: active.contains(name),
                                onTap: { vm.toggleCondition(name: name) },
                                onDescribe: { described = name }
                            )
                        }
                    }
                    HStack(spacing: 8) {
                        Button { described = exhaustionName } label: {
                            Text(tr("Exhaustion %1$@", "\(exhaustion)"))
                                .font(LanternFont.titleMedium)
                                .frame(maxWidth: .infinity, minHeight: touchTarget, alignment: .leading)
                                .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                        .accessibilityHint(tr("Show description"))
                        Button("−") { vm.setExhaustion(level: exhaustion - 1) }
                            .disabled(exhaustion <= 0)
                            .accessibilityLabel(tr("Lower exhaustion"))
                        Button("+") { vm.setExhaustion(level: exhaustion + 1) }
                            .disabled(exhaustion >= 6)
                            .accessibilityLabel(tr("Raise exhaustion"))
                    }
                    .buttonStyle(.lantern)
                }
                .padding()
            }
            .lanternPage()
            .navigationTitle(tr("Conditions"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { Button(tr("Done"), action: onClose) }
        }
        .lanternSheet()
        .presentationDetents([.medium, .large])
        .conditionDescription($described, in: s)
    }
}

/// A tap toggles the condition, a long press shows its SRD description (VoiceOver: "Show description" action).
struct ConditionChip: View {
    let title: String
    let active: Bool
    let onTap: () -> Void
    let onDescribe: () -> Void

    var body: some View {
        Button(title, action: onTap)
            .buttonStyle(.lanternChip(selected: active))
            // High priority: with `onLongPressGesture` the button took the press and toggled the condition.
            .highPriorityGesture(LongPressGesture().onEnded { _ in onDescribe() })
            .accessibilityAddTraits(active ? .isSelected : [])
            .accessibilityAction(named: tr("Show description"), onDescribe)
    }
}

extension View {
    /// The rules of the condition named in `name`, while it is set.
    func conditionDescription(_ name: Binding<String?>, in s: SheetUiState) -> some View {
        alert(
            name.wrappedValue.map { L10n.strings.condition(name: $0) } ?? "",
            isPresented: Binding(get: { name.wrappedValue != nil }, set: { if !$0 { name.wrappedValue = nil } })
        ) {
            Button(tr("Close"), role: .cancel) {}
        } message: {
            Text(name.wrappedValue.flatMap { s.conditionDescription(name: $0) } ?? tr("No description in the loaded content."))
        }
    }
}
