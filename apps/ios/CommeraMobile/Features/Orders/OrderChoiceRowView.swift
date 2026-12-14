import SwiftUI

/// One option line in an Orders sheet (`choice()`): label, brand checkmark and brand tint when selected.
struct OrderChoiceRowView: View {
    let title: String
    let isSelected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: CommeraTheme.Spacing.md) {
                Text(title)
                    .font(.body.weight(.medium))
                    .frame(maxWidth: .infinity, alignment: .leading)

                if isSelected {
                    Image(.commeraIconCheck)
                        .resizable()
                        .scaledToFit()
                        .frame(width: 20, height: 20)
                        .accessibilityHidden(true)
                }
            }
            .foregroundStyle(isSelected ? CommeraTheme.Colors.hot : CommeraTheme.Colors.ink)
            .frame(minHeight: 57)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

#Preview {
    VStack(spacing: 0) {
        OrderChoiceRowView(title: "Newest first", isSelected: true) {}
        OrderHairlineDivider()
        OrderChoiceRowView(title: "Oldest first", isSelected: false) {}
    }
    .padding()
}
