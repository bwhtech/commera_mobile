import Foundation

/// Navigation routes owned by the Products tab's `NavigationStack`.
/// `ProductsView` registers the destination for this type, so any screen in the stack can push it.
enum ProductsRoute: Hashable {
    /// 1-tap edit of one listing, optionally scrolled to and highlighting one size.
    case edit(listingID: String, focusSKU: String?)
    /// Barcode stock scanner, optionally opened on a known barcode or item code.
    case scanner(initialBarcode: String?)
}
