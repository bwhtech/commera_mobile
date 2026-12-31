import CommeraCore
import Foundation
import Observation

/// Draft state for `EditProductView`: the listing being edited and its sibling colours, editable price,
/// publish flag and per-size stock, saved through `CatalogRepositoryProtocol`.
@Observable
final class EditProductViewModel {
    /// The listing and its sibling colours, in catalogue order.
    private(set) var siblings: [ProductListing] = []
    private(set) var currentID: String
    var draftPrice: Double = 0
    var draftPublished = false
    /// Draft stock per item code.
    var draftStocks: [String: Int] = [:]
    private(set) var isLoading = false
    private(set) var isSaving = false
    private(set) var hasLoaded = false
    var loadErrorMessage: String?
    var errorMessage: String?
    var toastMessage: ToastMessage?

    private let initialListingID: String
    @ObservationIgnored private var repository: (any CatalogRepositoryProtocol)?

    init(listingID: String) {
        self.initialListingID = listingID
        self.currentID = listingID
    }

    var listing: ProductListing? {
        siblings.first { $0.id == currentID }
    }

    var isShowingInitialListing: Bool {
        currentID == initialListingID
    }

    var hasPriceChange: Bool {
        guard let listing else { return false }
        return abs(draftPrice - listing.price) > 0.000_1
    }

    var hasChanges: Bool {
        guard let listing else { return false }
        return hasPriceChange
            || draftPublished != listing.isPublished
            || listing.sizes.contains { draftStocks[$0.itemCode, default: $0.stock] != $0.stock }
    }

    /// Draft stock for one size, falling back to its saved stock.
    subscript(draftStockFor itemCode: String) -> Int {
        get { draftStocks[itemCode] ?? listing?.size(itemCode: itemCode)?.stock ?? 0 }
        set { draftStocks[itemCode] = newValue }
    }

    /// Sum of draft stock across sizes, for the subtitle.
    var draftTotalStock: Int {
        guard let listing else { return 0 }
        return listing.sizes.reduce(0) { $0 + max(0, draftStocks[$1.itemCode, default: $1.stock]) }
    }

    func load(using repository: any CatalogRepositoryProtocol) async {
        self.repository = repository
        guard !hasLoaded else { return }
        isLoading = true
        defer { isLoading = false }

        do {
            let all = try await repository.fetchListings()
            guard let base = all.first(where: { $0.id == initialListingID }) else {
                throw CatalogRepositoryError.listingNotFound(initialListingID)
            }
            let family: [ProductListing]
            do {
                family = try await repository.fetchProductListings(productTemplate: base.productTemplate)
            } catch {
                family = all.filter { $0.productTemplate == base.productTemplate }
            }
            siblings = ordered(family.isEmpty ? [base] : family, by: base.siblingVariantIDs)
            if listing == nil {
                siblings.insert(base, at: 0)
            }
            resetDraft()
            loadErrorMessage = nil
            hasLoaded = true
        } catch {
            guard !Task.isCancelled else { return }
            loadErrorMessage = ProductsViewModel.message(for: error)
        }
    }

    /// Switches to a sibling colour. The view confirms before unsaved edits are discarded.
    func select(siblingID: String) {
        guard siblingID != currentID, siblings.contains(where: { $0.id == siblingID }) else { return }
        currentID = siblingID
        errorMessage = nil
        resetDraft()
    }

    /// Saves price, publish state and stock changes in order. Each step updates the saved baseline, so a
    /// failure (for example `.stockDecreaseNotSupported`) keeps only the unsaved edits pending.
    func save() async {
        guard !isSaving, let repository, var current = listing else { return }
        guard hasChanges else {
            toastMessage = ToastMessage(text: "No changes to save", isSuccess: false)
            return
        }
        guard draftPrice > 0 || !hasPriceChange else {
            errorMessage = CatalogRepositoryError.invalidPrice.userMessage
            return
        }
        guard current.sizes.allSatisfy({ self[draftStockFor: $0.itemCode] >= $0.stock }) else {
            errorMessage = CatalogRepositoryError.stockDecreaseNotSupported.userMessage
            return
        }

        isSaving = true
        errorMessage = nil
        defer { isSaving = false }

        do {
            if hasPriceChange {
                let isSalePrice = current.saleRate != nil
                current = try await repository.updatePrice(
                    listing: current,
                    defaultRate: isSalePrice ? nil : draftPrice,
                    saleRate: isSalePrice ? draftPrice : nil
                )
                replace(current)
            }

            if draftPublished != current.isPublished {
                current = try await repository.setPublished(listing: current, isPublished: draftPublished)
                replace(current)
            }

            for size in current.sizes {
                let target = draftStocks[size.itemCode, default: size.stock]
                guard target != size.stock else { continue }
                let updated = try await repository.adjustStock(
                    sku: FlatInventorySKU(listing: current, size: size),
                    mode: .setExact,
                    quantity: target
                )
                if let index = current.sizes.firstIndex(where: { $0.itemCode == size.itemCode }) {
                    current.sizes[index].stock = updated.stock
                    current.sizes[index].committed = updated.committed
                }
                replace(current)
            }

            resetDraft()
            toastMessage = ToastMessage(text: "Changes saved")
        } catch {
            errorMessage = ProductsViewModel.message(for: error)
        }
    }

    /// Receives `quantity` more units into every size, keeping any pending per-size edits relative.
    func addStockToAll(quantity: Int) async throws {
        guard let repository, let current = listing else { return }
        let updated = try await repository.receiveStock(listing: current, quantityPerSize: quantity)
        for size in current.sizes {
            draftStocks[size.itemCode] = min(99_999, draftStocks[size.itemCode, default: size.stock] + quantity)
        }
        replace(updated)
        errorMessage = nil
        toastMessage = ToastMessage(text: "Added \(quantity) to all \(updated.sizes.count) sizes")
    }

    private func resetDraft() {
        guard let listing else { return }
        draftPrice = listing.price
        draftPublished = listing.isPublished
        draftStocks = Dictionary(uniqueKeysWithValues: listing.sizes.map { ($0.itemCode, $0.stock) })
    }

    private func replace(_ updated: ProductListing) {
        guard let index = siblings.firstIndex(where: { $0.id == updated.id }) else { return }
        siblings[index] = updated
    }

    private func ordered(_ listings: [ProductListing], by ids: [String]) -> [ProductListing] {
        listings.sorted { lhs, rhs in
            (ids.firstIndex(of: lhs.id) ?? .max) < (ids.firstIndex(of: rhs.id) ?? .max)
        }
    }
}
