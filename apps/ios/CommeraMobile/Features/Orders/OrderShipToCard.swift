import CommeraCore
import SwiftUI

/// `Ship to` card for the shipping screen.
struct OrderShipToCard: View {
    var wording = OrderWording.delivery
    let addressLines: [String]

    var body: some View {
        OrderPanel {
            OrderAddressView(wording: wording, addressLines: addressLines)
        }
    }
}

struct OrderAddressView: View {
    var wording = OrderWording.delivery
    let addressLines: [String]

    var body: some View {
        HStack(alignment: .top) {
            VStack(alignment: .leading, spacing: 3) {
                Text(wording.address)
                    .font(.headline)
                    .accessibilityAddTraits(.isHeader)

                Text(addressLines.isEmpty ? wording == .pickup ? "No pickup address" : "No shipping address" : addressLines.joined(separator: "\n"))
                    .foregroundStyle(addressLines.isEmpty ? CommeraTheme.Colors.sub : CommeraTheme.Colors.ink)
                    .textSelection(.enabled)
            }
            .foregroundStyle(CommeraTheme.Colors.ink)
            .padding(.top, 8)

            Spacer(minLength: CommeraTheme.Spacing.sm)

            if !addressLines.isEmpty {
                CopyButton(title: "Copy address", text: addressLines.joined(separator: "\n"))
            }
        }
    }
}

struct CopyButton: View {
    let title: LocalizedStringKey
    let text: String

    @State private var copies = 0

    var body: some View {
        Button(title, systemImage: "doc.on.doc") {
            UIPasteboard.general.string = text
            copies += 1
        }
        .labelStyle(.iconOnly)
        .symbolEffect(.bounce, value: copies)
        .sensoryFeedback(.success, trigger: copies)
        .foregroundStyle(CommeraTheme.Colors.sub)
        .frame(width: 44, height: 44, alignment: .trailing)
        .contentShape(.rect)
    }
}

#Preview {
    OrderShipToCard(addressLines: OrderPreviewData.detail.shippingAddressLines)
        .padding()
        .background(CommeraTheme.Colors.paper)
}
