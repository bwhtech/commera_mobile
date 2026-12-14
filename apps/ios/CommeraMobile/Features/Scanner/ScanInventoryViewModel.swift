import CommeraCore
import Foundation
import Observation

/// State for `ScanInventoryView`: the scanned size, sample cycling for the Simulator, and the
/// set/add stock adjustment saved through `CatalogRepositoryProtocol`.
@Observable
final class ScanInventoryViewModel {
    private(set) var skus: [FlatInventorySKU] = []
    private(set) var currentSKU: FlatInventorySKU?
    var mode: StockAdjustMode = .setExact
    var quantity = 0
    private(set) var isLoading = false
    private(set) var isSaving = false
    private(set) var hasLoaded = false
    var loadErrorMessage: String?
    var errorMessage: String?
    var toastMessage: String?

    private let initialBarcode: String?
    @ObservationIgnored private var repository: (any CatalogRepositoryProtocol)?

    init(initialBarcode: String?) {
        self.initialBarcode = initialBarcode
    }

    /// A size with a barcode, for the manual entry hint (`Try 8901003110 for ...`).
    var sampleSKU: FlatInventorySKU? {
        skus.first { $0.barcode != nil } ?? skus.first
    }

    /// The code printed on the barcode tag: the barcode, or the item code when none is set.
    var scannedCode: String {
        guard let currentSKU else { return "" }
        return currentSKU.barcode ?? currentSKU.itemCode
    }

    var ctaTitle: String {
        mode == .add ? "Add stock" : "Update stock"
    }

    /// Loads every size. The first load opens `initialBarcode` (or a sample); later loads, such as
    /// returning from the editor, refresh the current size in place.
    func load(using repository: any CatalogRepositoryProtocol) async {
        self.repository = repository
        if !hasLoaded {
            isLoading = true
        }
        defer { isLoading = false }

        do {
            skus = try await repository.fetchInventorySKUs()
            if let currentSKU, let refreshed = skus.first(where: { $0.itemCode == currentSKU.itemCode }) {
                if refreshed.stock != currentSKU.stock {
                    show(refreshed)
                }
            } else if let initialBarcode, let match = try await repository.lookupSKU(barcode: initialBarcode) {
                show(match)
            } else if let sample = sampleSKU {
                show(sample)
            }
            loadErrorMessage = nil
            hasLoaded = true
        } catch {
            guard !Task.isCancelled else { return }
            loadErrorMessage = Self.message(for: error)
        }
    }

    /// `Try another barcode`: cycles through the store's sizes so scanning works in the Simulator.
    func showNextSample() {
        guard !skus.isEmpty else { return }
        let currentIndex = currentSKU.flatMap { current in skus.firstIndex { $0.itemCode == current.itemCode } } ?? -1
        show(skus[(currentIndex + 1) % skus.count])
    }

    func show(_ sku: FlatInventorySKU) {
        currentSKU = sku
        errorMessage = nil
        resetQuantity()
    }

    /// Starting stepper value for the mode: the current count, or one unit to add.
    func resetQuantity() {
        quantity = mode == .add ? 1 : (currentSKU?.stock ?? 0)
        errorMessage = nil
    }

    func submit() async {
        guard let repository, let sku = currentSKU else { return }
        isSaving = true
        errorMessage = nil
        defer { isSaving = false }

        do {
            let updated = try await repository.adjustStock(sku: sku, mode: mode, quantity: quantity)
            if let index = skus.firstIndex(where: { $0.itemCode == updated.itemCode }) {
                skus[index] = updated
            }
            let wasAdd = mode == .add
            show(updated)
            toastMessage = wasAdd
                ? "Added \(updated.stock - sku.stock) · \(updated.stock) in stock"
                : "Stock updated · \(updated.stock) in stock"
        } catch {
            errorMessage = Self.message(for: error)
        }
    }

    static func message(for error: any Error) -> String {
        if let catalogError = error as? CatalogRepositoryError {
            return catalogError.userMessage
        }
        return error.localizedDescription
    }
}
