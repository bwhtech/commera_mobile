import SwiftUI

/// Needs attention row: a pile of up to three photos, what is waiting, and who or what it is about.
struct AttentionRowView: View {
    let title: String
    let names: [String]
    let total: Int
    let previews: [AttentionPreview]
    let action: () -> Void

    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        Button(action: action) {
            HStack(spacing: CommeraTheme.Spacing.md) {
                if !typeSize.isAccessibilitySize {
                    AttentionPileView(previews: previews)
                }

                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.headline)
                        .foregroundStyle(CommeraTheme.Colors.ink)
                    if !names.isEmpty {
                        Text(summary)
                            .font(.subheadline)
                            .foregroundStyle(CommeraTheme.Colors.sub)
                            .lineLimit(1)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)

                Image(systemName: "chevron.right")
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(CommeraTheme.Colors.sub)
                    .accessibilityHidden(true)
            }
            .padding(.vertical, CommeraTheme.Spacing.md)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .combine)
    }

    /// `Olivia, Noah and 4 more`.
    private var summary: String {
        var shown: [String] = []
        for name in names where !shown.contains(name) && shown.count < 2 {
            shown.append(name)
        }
        let more = total - shown.count
        return more > 0 ? "\(shown.joined(separator: ", ")) and \(more) more" : shown.joined(separator: " and ")
    }
}

/// One tile in the pile: a product photo, or the customer's initials when the order has no photo.
struct AttentionPreview: Identifiable {
    let id: String
    let imagePath: String?
    var swatchHex: String?
    var customerName: String?
    var fill = CommeraTheme.Colors.light

    var initials: String? {
        guard imagePath == nil, let words = customerName?.split(separator: " ") else { return nil }
        return [words.first, words.dropFirst().last].compactMap { $0?.first?.uppercased() }.joined()
    }
}

/// Photos stacked front to back, each one behind smaller and further right.
private struct AttentionPileView: View {
    let previews: [AttentionPreview]

    var body: some View {
        ZStack(alignment: .leading) {
            if previews.isEmpty {
                RoundedRectangle(cornerRadius: CommeraTheme.Radii.control)
                    .fill(CommeraTheme.Colors.light)
                    .frame(width: 52, height: 52)
            }
            ForEach(Array(previews.enumerated().reversed()), id: \.element.id) { depth, preview in
                tile(preview)
                    .frame(width: 52, height: 52)
                    .background(CommeraTheme.Colors.paper, in: .rect(cornerRadius: CommeraTheme.Radii.control + 2).inset(by: -2))
                    .scaleEffect(1 - 0.14 * Double(depth))
                    .offset(x: 13 * Double(depth))
            }
        }
        .frame(width: 72, alignment: .leading)
        .accessibilityHidden(true)
    }

    @ViewBuilder
    private func tile(_ preview: AttentionPreview) -> some View {
        if let initials = preview.initials {
            Text(initials)
                .font(.system(size: 17, weight: .semibold))
                .foregroundStyle(CommeraTheme.Colors.ink)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(preview.fill, in: .rect(cornerRadius: CommeraTheme.Radii.control))
        } else {
            AuthenticatedImageView(path: preview.imagePath, swatchHex: preview.swatchHex)
        }
    }
}

#Preview {
    AttentionRowView(
        title: "6 orders to ship",
        names: ["Olivia", "Noah"],
        total: 6,
        previews: ["Olivia Bennett", "Noah Williams"].map {
            AttentionPreview(id: $0, imagePath: nil, customerName: $0, fill: CommeraTheme.Colors.tint)
        },
        action: {}
    )
    .padding()
    .environment(AppSessionStore())
}
