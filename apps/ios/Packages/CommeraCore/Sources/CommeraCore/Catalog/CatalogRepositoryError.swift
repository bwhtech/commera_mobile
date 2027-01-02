import Foundation

/// Domain errors raised by catalog repositories.
public enum CatalogRepositoryError: Error, Sendable, Equatable {
    case listingNotFound(String)
    case skuNotFound(String)
    case ambiguousBarcode
    case invalidPrice
    case invalidQuantity
    case stockChanged(Int)
    case publishBlocked([String])

    public var userMessage: String {
        switch self {
        case .listingNotFound: "This product could not be found."
        case .skuNotFound(let code): "No product matches \(code)."
        case .ambiguousBarcode: "This barcode matches multiple items. Enter the item code instead."
        case .invalidPrice: "Enter a price above zero."
        case .invalidQuantity: "Enter a quantity above zero."
        case .stockChanged(let stock): "Stock changed to \(stock) while you were editing. Open the product again and check the count."
        case .publishBlocked(let blockers): "Cannot publish yet: \(blockers.formatted())."
        }
    }
}
