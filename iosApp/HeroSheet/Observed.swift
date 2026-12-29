import HeroSheetShared
import SwiftUI

/// Publishes a Kotlin `StateFlow` to SwiftUI. See docs/decisions.md ADR-017.
final class Observed<T: AnyObject>: ObservableObject {
    @Published private(set) var value: T
    private var subscription: Subscription?

    init(_ flow: Kotlinx_coroutines_coreStateFlow) {
        let watcher = StateWatcher<T>(flow: flow)
        value = watcher.value
        subscription = watcher.watch { [weak self] next in
            self?.value = next
        }
    }

    deinit { subscription?.close() }
}

/// Owns one Kotlin view model for the lifetime of a screen (via @StateObject), publishes its state and clears it when the
/// screen is gone (ADR-034). Create the view model inside the `StateObject` autoclosure, never before it.
final class ViewModelBox<VM: AnyObject, S: AnyObject>: ObservableObject {
    let vm: VM
    @Published private(set) var state: S
    private var subscription: Subscription?
    private let owner: ViewModelOwner

    init(_ vm: VM, flow: Kotlinx_coroutines_coreStateFlow) {
        self.vm = vm
        owner = ViewModelOwner(owned: vm)
        let watcher = StateWatcher<S>(flow: flow)
        state = watcher.value
        subscription = watcher.watch { [weak self] next in
            self?.state = next
        }
    }

    deinit {
        subscription?.close()
        owner.clear()
    }
}

/// Shared look for rows of text with a trailing value.
struct ValueRow: View {
    let label: String
    let value: String
    var body: some View {
        HStack { Text(label); Spacer(); Text(value).bold() }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("\(label) \(value)")
    }
}

func signed(_ n: Int32) -> String { n >= 0 ? "+\(n)" : "−\(-n)" }

/// A tappable list row that shows a selection mark (radio or checkbox style).
struct SelectRow: View {
    let title: String
    var subtitle: String?
    let selected: Bool
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            HStack {
                Image(systemName: selected ? "checkmark.circle.fill" : "circle").accessibilityHidden(true)
                VStack(alignment: .leading) {
                    Text(title)
                    if let subtitle = subtitle { Text(subtitle).font(.caption).foregroundColor(.secondary) }
                }
                Spacer()
            }
            .frame(minHeight: 44)
            // Without it only the text and the mark take taps, not the empty part of the row.
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

/// Picker for one `ChoiceInfo`: radio for one pick, checkboxes for several, counters for repeatable (ability scores).
struct ChoicePickerView: View {
    let info: ChoiceInfo
    let onChange: ([String]) -> Void

    var body: some View {
        VStack(alignment: .leading) {
            Text(I18nKt.engineText(L10n.strings, text: info.prompt)).font(.headline)
            Text(tr("%1$@ of %2$@ chosen · %3$@", "\(info.picked.count)", "\(info.choose)", I18nKt.engineText(L10n.strings, text: info.sourceName)))
                .font(.caption).foregroundColor(.secondary)
            if info.repeatable {
                ForEach(info.options, id: \.id) { option in
                    let count = info.picked.filter { $0 == option.id }.count
                    HStack {
                        Text(I18nKt.refName(L10n.strings, id: option.id, fallback: option.name))
                        Spacer()
                        Button("−") { onChange(removingOne(option.id)) }.disabled(count == 0)
                        Text("+\(count)").frame(minWidth: 36)
                        Button("+") { onChange(info.picked + [option.id]) }
                            .disabled(info.picked.count >= Int(info.choose))
                    }
                    .buttonStyle(.bordered)
                }
            } else {
                ForEach(info.options, id: \.id) { option in
                    let selected = info.picked.contains(option.id)
                    SelectRow(title: I18nKt.refName(L10n.strings, id: option.id, fallback: option.name), selected: selected) {
                        if selected {
                            onChange(info.picked.filter { $0 != option.id })
                        } else if info.choose == 1 {
                            onChange([option.id])
                        } else if info.picked.count < Int(info.choose) {
                            onChange(info.picked + [option.id])
                        }
                    }
                }
            }
        }
        .padding(.vertical, 4)
    }

    private func removingOne(_ id: String) -> [String] {
        var list = info.picked
        if let i = list.firstIndex(of: id) { list.remove(at: i) }
        return list
    }
}
