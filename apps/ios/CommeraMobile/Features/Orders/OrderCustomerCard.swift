import CommeraCore
import SwiftUI

/// Shipping address, then tappable email and phone.
struct OrderCustomerCard: View {
    let order: OrderDetail

    var body: some View {
        OrderPanel(spacing: 6) {
            OrderAddressView(wording: order.wording, addressLines: order.shippingAddressLines)

            if let email = order.email { contactLink(email, scheme: "mailto") }
            if let phone = order.phone { contactLink(phone, scheme: "tel") }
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
        .background(CommeraTheme.Colors.paper)
}
