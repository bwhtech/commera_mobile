import Foundation

/// How the store received money when marking an order paid. `rawValue` is sent as `method`
/// to `fulfilment.record_payment`.
enum PaymentMethodOption: String, CaseIterable, Identifiable {
    case cash = "Cash"
    case upi = "UPI"
    case bankTransfer = "Bank Transfer"

    var id: String { rawValue }

    var title: String { rawValue }

    /// UPI is the everyday default for rupee stores; cash elsewhere.
    static func defaultOption(forCurrency currency: String) -> PaymentMethodOption {
        currency.uppercased() == "INR" ? .upi : .cash
    }
}
