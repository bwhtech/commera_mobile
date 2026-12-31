import CommeraCore
import Foundation

/// Short storefront money (prototype `shortMoney`): `$128` for whole amounts, `$12.50` otherwise.
enum ProductPriceFormatter {
    static func string(_ amount: Double, currency: String) -> String {
        guard amount > 0 else { return "No price" }
        let isWhole = amount.rounded() == amount
        return amount.formatted(.storeCurrency(currency).precision(.fractionLength(isWhole ? 0 : 2)))
    }
}
