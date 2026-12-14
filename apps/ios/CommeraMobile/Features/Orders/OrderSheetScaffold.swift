import SwiftUI

/// Prototype bottom sheet frame: bold title with a round `×` dismiss, content beneath, and a
/// height that hugs its content (`.sheet`, `.handle`).
struct OrderSheetScaffold<Content: View>: View {
    let title: String
    let content: Content

    @Environment(\.dismiss) private var dismiss
    @State private var contentHeight: Double = 320

    init(title: String, @ViewBuilder content: () -> Content) {
        self.title = title
        self.content = content()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack {
                Text(title)
                    .font(.title2.weight(.bold))
                    .tracking(-0.5)
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .accessibilityAddTraits(.isHeader)

                Spacer(minLength: CommeraTheme.Spacing.sm)

                IconCircleButton(title: "Dismiss", icon: .commeraIconX) {
                    dismiss()
                }
            }

            VStack(alignment: .leading, spacing: 0) {
                content
            }
            .padding(.top, CommeraTheme.Spacing.md)
        }
        .padding(.horizontal, 21)
        .padding(.top, 20)
        .padding(.bottom, CommeraTheme.Spacing.lg)
        .frame(maxWidth: .infinity, alignment: .leading)
        .fixedSize(horizontal: false, vertical: true)
        .onGeometryChange(for: Double.self) { proxy in
            proxy.size.height
        } action: { height in
            contentHeight = height
        }
        .presentationDetents([.height(contentHeight)])
        .presentationDragIndicator(.visible)
        .presentationCornerRadius(30)
        .presentationBackground(CommeraTheme.Colors.paper)
    }
}

#Preview {
    Color.clear
        .sheet(isPresented: .constant(true)) {
            OrderSheetScaffold(title: "Sort orders") {
                Text("Newest first")
                    .frame(minHeight: 57)
            }
        }
}
