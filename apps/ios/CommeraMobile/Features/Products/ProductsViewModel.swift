import CommeraCore
import Foundation
import Observation

/// State for the Products tab: listings for the grid/list, low-stock sizes for the SKU view,
/// tab/search filtering, and in-place restocking through `CatalogRepositoryProtocol`.
@Observable
final class ProductsViewModel {
    var listings: [ProductListing] = []
    var lowStockSKUs: [FlatInventorySKU] = []
    var selectedTab: ProductTabFilter = .all
    var isListView = false
    var searchText = ""
    var isLoading = false
    var errorMessage: String?
    var toastMessage: String?

    private(set) var hasLoaded = false
    @ObservationIgnored private var repository: (any CatalogRepositoryProtocol)?
    @ObservationIgnored private var loadedStoreID: String?

    /// Listings for the current tab and search query (title, colour, sizes, item codes, barcodes).
    var filteredListings: [ProductListing] {
        listings.filter { selectedTab.matches($0) && $0.matches(query: searchText) }
    }

    /// Low-stock sizes matching the search query, lowest stock first.
    var filteredLowStockSKUs: [FlatInventorySKU] {
        lowStockSKUs.filter { $0.matches(query: searchText) }
    }

    var searchPrompt: String {
        selectedTab.showsSKURows ? "Search product, variant, SKU" : "Search products, colors, sizes"
    }

    var hasSearchQuery: Bool {
        !searchText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
    }

    /// `Showing 7 low-stock variants`.
    var lowStockBannerText: String {
        let count = filteredLowStockSKUs.count
        return "Showing \(count) low-stock \(count == 1 ? "variant" : "variants")"
    }

    /// Loads the catalogue from `repository`. Shows the loading state only on the first load;
    /// later calls (returning from Edit) refresh quietly in place. A new `storeID` clears the old store's data first.
    func load(using repository: any CatalogRepositoryProtocol, storeID: String? = nil) async {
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
            async let fetchedListings = repository.fetchListings()
            async let fetchedLowStock = repository.fetchLowStockSKUs()
            let (newListings, newLowStock) = try await (fetchedListings, fetchedLowStock)
            listings = newListings
            lowStockSKUs = newLowStock
            errorMessage = nil
            hasLoaded = true
        } catch {
            guard !Task.isCancelled else { return }
            errorMessage = Self.message(for: error)
        }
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
