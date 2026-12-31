import SwiftUI

extension View {
    /// A `List` row that looks like the rest of the page: page margins, paper background, no separator.
    func plainListRow() -> some View {
        listRowInsets(EdgeInsets(top: 0, leading: CommeraTheme.Spacing.lg, bottom: 0, trailing: CommeraTheme.Spacing.lg))
            .listRowSeparator(.hidden)
            .listRowBackground(CommeraTheme.Colors.paper)
    }

    /// Plain `List` on the paper page.
    func plainList() -> some View {
        listStyle(.plain)
            .scrollContentBackground(.hidden)
            .environment(\.defaultMinListRowHeight, 1)
            .background(CommeraTheme.Colors.paper)
    }
}
