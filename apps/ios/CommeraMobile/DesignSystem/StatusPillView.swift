import SwiftUI

/// Original prototype status pill: tinted rounded label with a leading dot (`.pill`).
struct StatusPillView: View {
    let text: String
    let tone: StatusPillTone
    var showsDot = true

    var body: some View {
        HStack(spacing: 5) {
            if showsDot {
                Circle()
                    .fill(tone.usesHollowDot ? .clear : tone.foreground.opacity(0.83))
                    .strokeBorder(tone.usesHollowDot ? tone.foreground : .clear, lineWidth: 1.5)
                    .frame(width: 7, height: 7)
                    .accessibilityHidden(true)
            }

            Text(text)
                .font(.footnote.weight(.medium))
                .lineLimit(1)
        }
        .foregroundStyle(tone.foreground)
        .padding(.horizontal, 9)
        .padding(.vertical, 4)
        .background(tone.background, in: .rect(cornerRadius: 8))
        .fixedSize()
    }
}

#Preview {
    VStack(alignment: .leading, spacing: 8) {
        StatusPillView(text: "Paid", tone: .green)
        StatusPillView(text: "Unfulfilled", tone: .gold)
        StatusPillView(text: "Shipped", tone: .blue)
        StatusPillView(text: "Sold out", tone: .red)
        StatusPillView(text: "Unpaid", tone: .gray)
        StatusPillView(text: "Draft", tone: .gray, showsDot: false)
    }
    .padding()
}
