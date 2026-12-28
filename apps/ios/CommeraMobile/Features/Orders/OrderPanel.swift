import SwiftUI

/// Full-width block on the order screens, separated from the next one by a hairline.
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
        .merchantSection()
    }
}

#Preview {
    OrderPanel {
        Text("Customer")
            .font(.headline)
        Text("Olivia Bennett")
    }
    .padding()
    .background(CommeraTheme.Colors.paper)
}
