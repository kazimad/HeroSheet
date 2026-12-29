import HeroSheetShared
import SwiftUI

/// Death saving throws; the Main tab shows them only at 0 HP.
struct DeathSaves: View {
    let vm: SheetViewModel
    let header: SheetHeader

    var body: some View {
        GroupBox(tr("Death saves")) {
            MarkRow(title: tr("Successes"), count: Int(header.deathSuccesses), icon: "checkmark.circle.fill", color: Lantern.primary) {
                tr("Death save success %1$@", "\($0)")
            } onChange: {
                vm.setDeathSaves(success: Int32($0), failure: header.deathFailures)
            }
            MarkRow(title: tr("Failures"), count: Int(header.deathFailures), icon: "xmark.circle.fill", color: Lantern.error) {
                tr("Death save failure %1$@", "\($0)")
            } onChange: {
                vm.setDeathSaves(success: header.deathSuccesses, failure: Int32($0))
            }
        }
    }
}

/// Three marks; a tap on an empty one fills up to it, a tap on a filled one clears from it.
private struct MarkRow: View {
    let title: String
    let count: Int
    let icon: String
    let color: Color
    /// VoiceOver label of the mark with this number.
    let spoken: (Int) -> String
    let onChange: (Int) -> Void

    var body: some View {
        HStack(spacing: 0) {
            Text(title).frame(maxWidth: .infinity, alignment: .leading)
            ForEach(1...3, id: \.self) { n in
                let filled = n <= count
                Button { onChange(filled ? n - 1 : n) } label: {
                    Image(systemName: filled ? icon : "circle")
                        .font(.title2)
                        .foregroundColor(filled ? color : Lantern.outline)
                        .frame(minWidth: touchTarget, minHeight: touchTarget)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(spoken(n))
                .accessibilityAddTraits(filled ? .isSelected : [])
            }
        }
    }
}
