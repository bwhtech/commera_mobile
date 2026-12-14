import CommeraCore
import SwiftUI

/// `Customer` card: name, then email and phone in muted text.
struct OrderCustomerCard: View {
    let order: OrderDetail

    var body: some View {
        OrderPanel {
            Text("Customer")
                .font(.headline)
                .foregroundStyle(CommeraTheme.Colors.ink)
                .accessibilityAddTraits(.isHeader)

            VStack(alignment: .leading, spacing: 3) {
                Text(order.customerName)
                    .font(.body)
                    .foregroundStyle(CommeraTheme.Colors.ink)

                if let email = order.email {
                    Text(email)
                        .font(.subheadline)
                        .foregroundStyle(CommeraTheme.Colors.sub)
                }

                if let phone = order.phone {
                    Text(phone)
                        .font(.subheadline)
                        .foregroundStyle(CommeraTheme.Colors.sub)
                }
            }
            .textSelection(.enabled)
        }
    }
}

#Preview {
    OrderCustomerCard(order: OrderPreviewData.detail)
        .padding()
        .background(CommeraTheme.Colors.surface)
}
