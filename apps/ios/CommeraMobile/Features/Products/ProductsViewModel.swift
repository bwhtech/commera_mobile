import CommeraCore
import Foundation
import Observation

/// State for the Products tab: listings for the grid/list, low-stock sizes for the SKU view,
/// tab filtering, and in-place restocking through `CatalogRepositoryProtocol`.
@Observable
final class ProductsViewModel {
    var listings: [ProductListing] = []
    var lowStockSKUs: [FlatInventorySKU] = []
    var selectedTab: ProductTabFilter = .all
    var isListView = false
    var isLoading = false
    var errorMessage: String?
    var toastMessage: String?

    private(set) var hasLoaded = false
    @ObservationIgnored private var isShowingSaved = false
    @ObservationIgnored private var repository: (any CatalogRepositoryProtocol)?
    @ObservationIgnored private var loadedStoreID: String?

    func listings(in tab: ProductTabFilter) -> [ProductListing] {
        listings.filter(tab.matches)
    }

    /// `7 items low on stock`.
    var lowStockBannerText: String {
        "\(lowStockSKUs.count) \(lowStockSKUs.count == 1 ? "item" : "items") low on stock"
    }

    /// Loads the catalogue from `repository`. Shows the loading state only on the first load;
    /// later calls (returning from Edit) refresh quietly in place. A new `storeID` clears the old store's data first.
    func load(using repository: any CatalogRepositoryProtocol, storeID: String? = nil, saved: (any CatalogRepositoryProtocol)? = nil) async {
        if let storeID, storeID != loadedStoreID {
            if loadedStoreID != nil {
                reset()
            }
            loadedStoreID = storeID
        }
        self.repository = repository
        if !hasLoaded {
            isLoading = true
        }
        defer { isLoading = false }

        do {
            if !hasLoaded, let copy = try? await saved?.fetchListings() {
                show(copy, isSaved: true)
            }
            show(try await repository.fetchListings(), isSaved: false)
        } catch {
            guard !Task.isCancelled else { return }
            errorMessage = Self.message(for: error)
        }
    }

    private func show(_ newListings: [ProductListing], isSaved: Bool) {
        listings = newListings
        let skus: [FlatInventorySKU] = newListings.flatMap { listing in
            listing.sizes.map { FlatInventorySKU(listing: listing, size: $0) }
        }
        lowStockSKUs = skus.filter(\.isLowStock).sorted { ($0.stock, $0.productTitle) < ($1.stock, $1.productTitle) }
        isShowingSaved = isSaved
        errorMessage = nil
        hasLoaded = true
    }

    /// Pull-to-refresh.
    func refresh() async {
        guard let repository else { return }
        await load(using: repository, storeID: loadedStoreID)
    }

    /// Sets or adds stock for one size, then refreshes listings and the low-stock queue.
    /// Throws so the stock sheet can show the error inline (e.g. `.stockDecreaseNotSupported`).
    func adjustStock(sku: FlatInventorySKU, mode: StockAdjustMode, quantity: Int) async throws {
        guard let repository else { return }
        if isShowingSaved { throw CommeraAPIError.offline }
        let updated = try await repository.adjustStock(sku: sku, mode: mode, quantity: quantity)
        toastMessage = "\(updated.productTitle) · \(updated.variantSubtitle): \(updated.stock) in stock"
        await load(using: repository, storeID: loadedStoreID)
    }

    /// Clears cached data when the active store changes.
    private func reset() {
        listings = []
        lowStockSKUs = []
        hasLoaded = false
        errorMessage = nil
    }

    static func message(for error: any Error) -> String {
        if let catalogError = error as? CatalogRepositoryError {
            return catalogError.userMessage
        }
        return error.localizedDescription
    }
}
