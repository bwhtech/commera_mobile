import CommeraCore
import Foundation
import Observation

@Observable
final class ScanInventoryViewModel {
    private(set) var code: String?
    private(set) var currentSKU: FlatInventorySKU?
    private(set) var isSaving = false
    private(set) var lookupError: String?
    private(set) var needsRescan = false
    private(set) var saveError: String?
    var mode: StockAdjustMode = .add
    var quantity = 0
    var toastMessage: ToastMessage?

    init(initialBarcode: String?) {
        code = initialBarcode
    }

    func scan(_ value: String) {
        guard code == nil else { return }
        code = value.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    func reset() {
        guard !isSaving else { return }
        code = nil
        currentSKU = nil
        needsRescan = false
        lookupError = nil
        saveError = nil
        toastMessage = nil
        mode = .add
    }

    func lookup(using repository: any CatalogRepositoryProtocol) async {
        guard let code else { return }
        currentSKU = nil
        needsRescan = false
        lookupError = nil
        do {
            let result = try await repository.lookupSKU(barcode: code)
            guard !Task.isCancelled else { return }
            guard let result else { throw CatalogRepositoryError.skuNotFound(code) }
            currentSKU = result
            resetQuantity()
        } catch {
            guard !Task.isCancelled else { return }
            lookupError = Self.message(for: error)
        }
    }

    func resetQuantity() {
        quantity = mode == .add ? 1 : (currentSKU?.stock ?? 0)
        if !needsRescan { saveError = nil }
    }

    var canSave: Bool {
        guard let currentSKU, !isSaving, !needsRescan else { return false }
        return mode == .add ? quantity > 0 : quantity > currentSKU.stock
    }

    func submit(using repository: any CatalogRepositoryProtocol) async {
        guard canSave, let sku = currentSKU, let code else { return }
        isSaving = true
        var sendingReceipt = false
        saveError = nil
        defer { isSaving = false }

        do {
            // Commera accepts positive receipts. Check the baseline before converting an exact count.
            if mode == .setExact {
                guard let latest = try await repository.lookupSKU(barcode: code), latest.itemCode == sku.itemCode else {
                    currentSKU = nil
                    lookupError = "This code has changed. Scan the item again."
                    return
                }
                if latest.stock != sku.stock {
                    currentSKU = latest
                    resetQuantity()
                    saveError = "Stock changed to \(latest.stock). Review the new count before saving."
                    return
                }
            }
            sendingReceipt = true
            let updated = try await repository.adjustStock(sku: sku, mode: mode, quantity: quantity)
            currentSKU = updated
            mode = .setExact
            resetQuantity()
            toastMessage = ToastMessage(text: "Stock updated · \(updated.stock) in stock")
        } catch {
            // A receipt might have committed even if the response or subsequent refresh failed.
            needsRescan = sendingReceipt
            saveError = sendingReceipt
                ? "\(Self.message(for: error)) Scan again to check the current stock before retrying."
                : Self.message(for: error)
        }
    }

    private static func message(for error: any Error) -> String {
        if let catalogError = error as? CatalogRepositoryError { return catalogError.userMessage }
        if let apiError = error as? CommeraAPIError { return apiError.userMessage }
        return error.localizedDescription
    }
}
