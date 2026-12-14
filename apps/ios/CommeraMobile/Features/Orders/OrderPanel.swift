import SwiftUI

/// White rounded card on the grouped detail canvas (`.detail .panel`).
struct OrderPanel<Content: View>: View {
    var spacing: Double = 10
    let content: Content

    init(spacing: Double = 10, @ViewBuilder content: () -> Content) {
        self.spacing = spacing
        self.content = content()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: spacing) {
            content
        }
        .padding(.horizontal, 17)
        .padding(.vertical, 15)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(CommeraTheme.Colors.paper, in: .rect(cornerRadius: 22))
        .shadow(color: .black.opacity(0.035), radius: 1.5, y: 1)
    }
}

#Preview {
    OrderPanel {
        Text("Customer")
            .font(.headline)
        Text("Olivia Bennett")
    }
    .padding()
    .background(CommeraTheme.Colors.surface)
}
