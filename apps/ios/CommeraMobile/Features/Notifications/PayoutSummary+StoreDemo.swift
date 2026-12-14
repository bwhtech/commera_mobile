import CommeraCore
import Foundation

extension PayoutSummary {
    /// Rough USD conversion factors so the demo payout reads naturally in each store's currency.
    private static let demoConversionRates: [String: Double] = [
        "USD": 1,
        "EUR": 0.92,
        "GBP": 0.79,
        "INR": 83,
        "AUD": 1.52,
        "CAD": 1.36,
        "AED": 3.67,
        "SGD": 1.34,
        "JPY": 150
    ]

    /// The prototype payout (`PayoutSummary.demo`) scaled and labelled in the store's currency.
    static func storeDemo(for store: StoreAccount?) -> PayoutSummary {
        let base = PayoutSummary.demo
        guard let currency = store?.currencyCode.uppercased(), currency != base.currency else {
            return base
        }
        let rate = demoConversionRates[currency] ?? 1
        return PayoutSummary(
            amount: (base.amount * rate).rounded(),
            currency: currency,
            scheduledDateLabel: base.scheduledDateLabel,
            bankSummary: base.bankSummary
        )
    }

    /// Amount formatted in the payout currency, e.g. "$2,840.00".
    var formattedAmount: String {
        amount.formatted(.currency(code: currency))
    }
}
