import SwiftUI

extension View {
    /// Prototype `.panel`: white 18pt rounded card with a soft shadow, for grouped surfaces.
    func merchantCard() -> some View {
        background {
            RoundedRectangle(cornerRadius: CommeraTheme.Radii.card)
                .fill(CommeraTheme.Colors.paper)
                .shadow(color: .black.opacity(0.05), radius: 2, y: 1)
        }
    }

    /// Inset rows inside a white grouped card (prototype `.panel` with `.line` rows).
    func groupedCardPadding() -> some View {
        padding(.horizontal, CommeraTheme.Spacing.lg)
            .padding(.vertical, CommeraTheme.Spacing.xs)
            .merchantCard()
    }

    /// Prototype hairline row separator in the `line` token colour.
    func merchantHairline() -> some View {
        overlay(CommeraTheme.Colors.line)
    }
}
