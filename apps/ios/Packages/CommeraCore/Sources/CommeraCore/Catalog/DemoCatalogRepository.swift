import Foundation

/// Actor-backed in-memory catalog reproducing the Original prototype, with real mutations so edits,
/// publishing and stock changes show up immediately across screens during demos and tests.
public actor DemoCatalogRepository: CatalogRepositoryProtocol {
    private var listings: [ProductListing]

    public init(listings: [ProductListing] = DemoCatalogSeed.makeListings()) {
        self.listings = listings
    }

    public func fetchListings() async throws -> [ProductListing] {
        listings
    }

    public func fetchProductListings(productTemplate: String) async throws -> [ProductListing] {
        let matches = listings.filter { $0.productTemplate == productTemplate }
        guard !matches.isEmpty else {
            throw CatalogRepositoryError.listingNotFound(productTemplate)
        }
        return matches
    }

    public func fetchInventorySKUs() async throws -> [FlatInventorySKU] {
        flatSKUs()
    }

    public func fetchLowStockSKUs() async throws -> [FlatInventorySKU] {
        // Stable sort keeps prototype order among equal stock (`a.stock - b.stock || a.id - b.id`).
        flatSKUs()
            .enumerated()
            .filter { $0.element.isLowStock }
            .sorted { lhs, rhs in
                lhs.element.stock == rhs.element.stock ? lhs.offset < rhs.offset : lhs.element.stock < rhs.element.stock
            }
            .map(\.element)
    }

    public func lookupSKU(barcode: String) async throws -> FlatInventorySKU? {
        flatSKUs().first { $0.matches(scannedCode: barcode) }
    }

    public func updatePrice(listing: ProductListing, defaultRate: Double?, saleRate: Double?) async throws -> ProductListing {
        if let defaultRate, defaultRate <= 0 { throw CatalogRepositoryError.invalidPrice }
        if let saleRate, saleRate <= 0 { throw CatalogRepositoryError.invalidPrice }

        return try mutateListing(id: listing.id) { stored in
            if let defaultRate {
                stored.defaultRate = defaultRate
                for index in stored.sizes.indices { stored.sizes[index].defaultRate = defaultRate }
            }
            if let saleRate {
                stored.saleRate = saleRate
                for index in stored.sizes.indices { stored.sizes[index].saleRate = saleRate }
            }
        }
    }

    public func setPublished(listing: ProductListing, isPublished: Bool) async throws -> ProductListing {
        try mutateListing(id: listing.id) { stored in
            stored.isPublished = isPublished
        }
    }

    public func adjustStock(sku: FlatInventorySKU, mode: StockAdjustMode, quantity: Int) async throws -> FlatInventorySKU {
        if mode == .add, quantity <= 0 { throw CatalogRepositoryError.invalidQuantity }
        if mode == .setExact, quantity < 0 { throw CatalogRepositoryError.invalidQuantity }

        guard let listingIndex = listings.firstIndex(where: { $0.size(itemCode: sku.itemCode) != nil }),
              let sizeIndex = listings[listingIndex].sizes.firstIndex(where: { $0.itemCode == sku.itemCode }) else {
            throw CatalogRepositoryError.skuNotFound(sku.itemCode)
        }

        let current = listings[listingIndex].sizes[sizeIndex].stock
        listings[listingIndex].sizes[sizeIndex].stock = min(99_999, mode.resultingStock(currentStock: current, quantity: quantity))
        let listing = listings[listingIndex]
        return FlatInventorySKU(listing: listing, size: listing.sizes[sizeIndex])
    }

    public func receiveStock(listing: ProductListing, quantityPerSize: Int) async throws -> ProductListing {
        guard quantityPerSize > 0 else { throw CatalogRepositoryError.invalidQuantity }
        return try mutateListing(id: listing.id) { stored in
            for index in stored.sizes.indices {
                stored.sizes[index].stock = min(99_999, stored.sizes[index].stock + quantityPerSize)
            }
        }
    }

    private func flatSKUs() -> [FlatInventorySKU] {
        listings.flatMap { listing in
            listing.sizes.map { FlatInventorySKU(listing: listing, size: $0) }
        }
    }

    private func mutateListing(id: String, _ change: (inout ProductListing) -> Void) throws -> ProductListing {
        guard let index = listings.firstIndex(where: { $0.id == id }) else {
            throw CatalogRepositoryError.listingNotFound(id)
        }
        change(&listings[index])
        return listings[index]
    }
}
