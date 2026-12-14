import CommeraCore
import Foundation

/// Sample order used by Orders previews (prototype order #1048).
enum OrderPreviewData {
    static let detail = OrderDetail(
        name: "1048",
        displayNumber: "#1048",
        customerName: "Olivia Bennett",
        email: "olivia.bennett@example.com",
        placedDate: .now,
        placedDateLabel: "Today, 9:38 AM",
        grandTotal: 176,
        paidAmount: 176,
        currency: "USD",
        isPaid: true,
        paymentLabel: "Paid",
        fulfilmentStateKey: "to_fulfil",
        fulfilmentLabel: "Unfulfilled",
        tabStatus: .toShip,
        shippingAddressLines: [
            "Olivia Bennett",
            "132 NW Everett St, Apt 2B",
            "Portland, OR 97209",
            "United States"
        ],
        items: [
            OrderLineItem(
                id: "line-1",
                itemCode: "DO-TOM-22",
                title: "Dutch Oven",
                variantLabel: "Tomato · 22 cm",
                swatchHex: "#c94a32",
                quantity: 1,
                rate: 128,
                amount: 128
            ),
            OrderLineItem(
                id: "line-2",
                itemCode: "EC-JADE",
                title: "Enamel Cup",
                variantLabel: "Jade",
                swatchHex: "#4f8a74",
                quantity: 2,
                rate: 24,
                amount: 48
            )
        ],
        packages: [],
        canMarkPaid: false,
        canShip: true
    )
}
