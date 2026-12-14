import CommeraCore
import SwiftUI

/// Horizontally scrolling pill tabs matching the prototype `.tabs` strip: light pills, with the
/// selected tab inverted to ink. Each pill keeps a 44pt tall tap target around its 34pt visual.
struct FilterTabStripView<Tab: Hashable & Identifiable>: View {
    let tabs: [Tab]
    @Binding var selection: Tab
    let title: (Tab) -> String
    var count: (Tab) -> Int? = { _ in nil }

    var body: some View {
        ScrollView(.horizontal) {
            HStack(spacing: 5) {
                ForEach(tabs) { tab in
                    FilterTabPill(
                        title: title(tab),
                        count: count(tab),
                        isSelected: tab == selection
                    ) {
                        selection = tab
                    }
                }
            }
            .padding(.horizontal, CommeraTheme.Spacing.xl)
        }
        .scrollIndicators(.hidden)
        .sensoryFeedback(.selection, trigger: selection)
    }
}

#Preview {
    @Previewable @State var selection = OrderTabFilter.all
    FilterTabStripView(
        tabs: OrderTabFilter.allCases,
        selection: $selection,
        title: \.title,
        count: { $0 == .toShip ? 6 : nil }
    )
}
