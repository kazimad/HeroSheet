import SwiftUI

/// The scrollable tab row of the sheet: the selected tab is amber and underlined, and is scrolled into view.
struct SheetTabBar: View {
    let titles: [String]
    @Binding var selection: Int

    var body: some View {
        ScrollViewReader { proxy in
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 0) {
                    ForEach(titles.indices, id: \.self) { i in
                        let selected = selection == i
                        Button { selection = i } label: {
                            Text(titles[i])
                                .font(LanternFont.labelLarge)
                                .foregroundColor(selected ? Lantern.primary : Lantern.onSurfaceVariant)
                                .padding(.horizontal, 14)
                                .frame(minHeight: touchTarget)
                                .overlay(alignment: .bottom) {
                                    Capsule().fill(selected ? Lantern.primary : .clear).frame(height: 3).padding(.horizontal, 14)
                                }
                                .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                        .accessibilityAddTraits(selected ? .isSelected : [])
                        .id(i)
                    }
                }
                .padding(.horizontal, 4)
            }
            .overlay(alignment: .bottom) { Lantern.outlineVariant.frame(height: 1) }
            .onChange(of: selection) { i in withAnimation { proxy.scrollTo(i, anchor: .center) } }
        }
    }
}
