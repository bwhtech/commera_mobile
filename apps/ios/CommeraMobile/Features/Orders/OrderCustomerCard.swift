import CommeraCore
import SwiftUI

/// Customer name with tappable email and phone, then the shipping address.
struct OrderCustomerCard: View {
    let order: OrderDetail

    var body: some View {
        OrderPanel(spacing: 6) {
            Text(order.customerName)
                .font(.headline)
                .foregroundStyle(CommeraTheme.Colors.ink)
                .accessibilityAddTraits(.isHeader)

            if let email = order.email { contactLink(email, scheme: "mailto") }
            if let phone = order.phone { contactLink(phone, scheme: "tel") }

            OrderHairlineDivider()

            OrderAddressView(addressLines: order.shippingAddressLines)
        }
    }

    @ViewBuilder
    private func contactLink(_ value: String, scheme: String) -> some View {
        if let url = URL(string: "\(scheme):\(value.filter { !$0.isWhitespace })") {
            Link(value, destination: url)
                .foregroundStyle(CommeraTheme.Colors.hot)
                .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
                .contentShape(.rect)
        }
    }
}

#Preview {
    OrderCustomerCard(order: OrderPreviewData.detail)
        .padding()
        .background(CommeraTheme.Colors.surface)
}
