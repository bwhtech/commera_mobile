import Foundation

/// Product screens that can be pushed onto any tab's `NavigationStack`.
enum ProductsRoute: Hashable {
    /// 1-tap edit of one listing, optionally scrolled to and highlighting one size.
    case edit(listingID: String, focusSKU: String?)
    /// Barcode stock scanner, optionally opened on a known barcode or item code.
    case scanner(initialBarcode: String?)
}
