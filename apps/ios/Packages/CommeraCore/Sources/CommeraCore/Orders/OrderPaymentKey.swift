import Foundation

/// Payment state keys emitted by `orders.describe_payment_state`.
enum OrderPaymentKey {
    static let paidKeys: Set<String> = ["paid", "refunded", "partially_refunded"]

    static func isPaid(_ key: String) -> Bool {
        paidKeys.contains(key)
    }

    /// Short pill wording ("Paid" / "Unpaid" / "COD" ...) for a backend payment key and label.
    static func pillLabel(key: String, fallback: String, wording: OrderWording = .delivery) -> String {
        switch key {
        case "paid": "Paid"
        case "pending": "Unpaid"
        case "cod": wording == .pickup ? "Pay at pickup" : "COD"
        case "partially_paid": "Partly paid"
        case "not_charged": "Not charged"
        case "refunded": "Refunded"
        case "partially_refunded": "Partly refunded"
        default: fallback
        }
    }
}
