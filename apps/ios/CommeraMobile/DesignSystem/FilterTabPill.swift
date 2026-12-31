import SwiftUI

/// One pill in `FilterTabStripView` (`.tab`, `.tab[aria-pressed=true]`).
struct FilterTabPill: View {
    let title: String
    let count: Int?
    let isSelected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 5) {
                Text(title)
                if let count {
                    Text(count, format: .number)
                        .monospacedDigit()
                        .foregroundStyle(isSelected ? CommeraTheme.Colors.paper.opacity(0.7) : CommeraTheme.Colors.sub)
                }
            }
            .font(.subheadline.weight(.medium))
            .foregroundStyle(isSelected ? CommeraTheme.Colors.paper : CommeraTheme.Colors.ink)
            .padding(.horizontal, 11)
            .frame(minHeight: 34)
            .background(isSelected ? CommeraTheme.Colors.ink : .clear, in: .capsule)
            .glassButton(in: .capsule)
            .frame(minHeight: 44)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}
