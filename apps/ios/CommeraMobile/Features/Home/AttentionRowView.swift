import SwiftUI

/// Needs attention row: what is waiting, who or what it is about, and up to three small previews.
struct AttentionRowView<Previews: View>: View {
    let title: String
    let names: [String]
    let total: Int
    let action: () -> Void
    @ViewBuilder let previews: Previews

    var body: some View {
        Button(action: action) {
            HStack(spacing: CommeraTheme.Spacing.md) {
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

                HStack(spacing: -8) { previews }
                    .accessibilityHidden(true)

                Image(systemName: "chevron.right")
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(CommeraTheme.Colors.sub)
                    .accessibilityHidden(true)
            }
            .padding(.vertical, CommeraTheme.Spacing.md)
            .frame(minHeight: 72)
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

extension View {
    /// Round 36pt preview with a paper ring so overlapping previews stay separate.
    func attentionPreview() -> some View {
        frame(width: 36, height: 36)
            .clipShape(.circle)
            .padding(2)
            .background(CommeraTheme.Colors.paper, in: .circle)
    }
}

/// Customer initials on a soft tint.
struct CustomerInitialsView: View {
    let name: String
    let fill: Color

    var body: some View {
        Text(initials)
            .font(.system(size: 13, weight: .semibold))
            .foregroundStyle(CommeraTheme.Colors.ink)
            .frame(width: 36, height: 36)
            .background(fill)
            .attentionPreview()
    }

    private var initials: String {
        let words = name.split(separator: " ")
        return [words.first, words.dropFirst().last].compactMap { $0?.first?.uppercased() }.joined()
    }
}

#Preview {
    AttentionRowView(title: "6 orders to ship", names: ["Olivia", "Noah"], total: 6, action: {}) {
        CustomerInitialsView(name: "Olivia Bennett", fill: CommeraTheme.Colors.tint)
        CustomerInitialsView(name: "Noah Williams", fill: CommeraTheme.Colors.tint)
    }
    .padding()
}
