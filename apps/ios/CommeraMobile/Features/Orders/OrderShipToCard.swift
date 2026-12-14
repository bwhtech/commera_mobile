import SwiftUI

/// `Ship to` card with map-pin header: recipient in ink, remaining address lines muted.
struct OrderShipToCard: View {
    let addressLines: [String]

    var body: some View {
        OrderPanel {
            HStack(spacing: 10) {
                Image(.commeraIconMapPin)
                    .resizable()
                    .scaledToFit()
                    .frame(width: 20, height: 20)
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .accessibilityHidden(true)

                Text("Ship to")
                    .font(.headline)
                    .foregroundStyle(CommeraTheme.Colors.ink)
            }
            .accessibilityAddTraits(.isHeader)

            if let recipient = addressLines.first {
                VStack(alignment: .leading, spacing: 3) {
                    Text(recipient)
                        .foregroundStyle(CommeraTheme.Colors.ink)

                    ForEach(Array(addressLines.dropFirst()), id: \.self) { line in
                        Text(line)
                            .foregroundStyle(CommeraTheme.Colors.sub)
                    }
                }
                .font(.body)
                .textSelection(.enabled)
                .accessibilityElement(children: .combine)
            } else {
                Text("No shipping address")
                    .font(.body)
                    .foregroundStyle(CommeraTheme.Colors.sub)
            }
        }
    }
}

#Preview {
    OrderShipToCard(addressLines: OrderPreviewData.detail.shippingAddressLines)
        .padding()
        .background(CommeraTheme.Colors.surface)
}
