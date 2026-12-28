import SwiftUI

extension View {
    /// Full-width block on the plain paper page, separated from its neighbours by whitespace.
    func merchantSection() -> some View {
        frame(maxWidth: .infinity, alignment: .leading)
            .padding(.vertical, CommeraTheme.Spacing.xs)
    }

    /// Prototype hairline row separator in the `line` token colour.
    func merchantHairline() -> some View {
        overlay(CommeraTheme.Colors.line)
    }
}
