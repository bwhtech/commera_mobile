import SwiftUI

/// Prototype `noResults('orders')`: search glyph, "No orders found" and a brand link that clears
/// the search box, tab and payment filter.
struct OrdersEmptyStateView: View {
    let onClear: () -> Void

    var body: some View {
        VStack(spacing: 10) {
            Image(.commeraIconSearch)
                .resizable()
                .scaledToFit()
                .frame(width: 29, height: 29)
                .foregroundStyle(CommeraTheme.Colors.sub)
                .accessibilityHidden(true)

            Text("No orders found")
                .font(.headline)
                .foregroundStyle(CommeraTheme.Colors.ink)

            Button("Clear search and filters", action: onClear)
                .font(.subheadline.weight(.medium))
                .foregroundStyle(CommeraTheme.Colors.hot)
                .frame(minHeight: 44)
                .buttonStyle(.plain)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 65)
        .padding(.horizontal, 10)
    }
}

#Preview {
    OrdersEmptyStateView {}
}
