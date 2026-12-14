import Foundation

/// Products and inventory data source shared by the live Commera backend and the offline demo store.
/// Mutations return the refreshed listing or SKU so screens can update in place.
public protocol CatalogRepositoryProtocol: Sendable {
    /// Every storefront listing (colour/option grain) with per-size stock chips.
    func fetchListings() async throws -> [ProductListing]
    /// All sibling listings of one product template, with per-size prices and publish blockers.
    func fetchProductListings(productTemplate: String) async throws -> [ProductListing]
    /// Every sellable size, flattened.
    func fetchInventorySKUs() async throws -> [FlatInventorySKU]
    /// Published sizes at or below their low-stock level, lowest stock first.
    func fetchLowStockSKUs() async throws -> [FlatInventorySKU]
    /// Finds a size by scanned barcode, falling back to its item code.
    func lookupSKU(barcode: String) async throws -> FlatInventorySKU?
    func updatePrice(listing: ProductListing, defaultRate: Double?, saleRate: Double?) async throws -> ProductListing
    func setPublished(listing: ProductListing, isPublished: Bool) async throws -> ProductListing
    /// Sets or adds stock for one size.
    func adjustStock(sku: FlatInventorySKU, mode: StockAdjustMode, quantity: Int) async throws -> FlatInventorySKU
    /// Receives `quantity` more units into every size of a listing.
    func receiveStock(listing: ProductListing, quantityPerSize: Int) async throws -> ProductListing
}
