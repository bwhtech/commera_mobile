import Foundation

/// One sellable size flattened with its listing context, for the Low stock tab and the barcode scanner.
public struct FlatInventorySKU: Sendable, Equatable, Hashable, Identifiable {
    public let itemCode: String
    public let variantName: String
    public let productTemplate: String
    public let productTitle: String
    public let optionLabel: String?
    public let swatchHex: String?
    public let sizeLabel: String?
    public let barcode: String?
    public let imagePath: String?
    public var stock: Int
    public var committed: Int
    public var lowStockLevel: Int
    public var isPublished: Bool
    public var saleRate: Double?
    public let currency: String

    public var id: String { itemCode }

    public init(
        itemCode: String,
        variantName: String,
        productTemplate: String,
        productTitle: String,
        optionLabel: String?,
        swatchHex: String? = nil,
        sizeLabel: String?,
        barcode: String? = nil,
        imagePath: String? = nil,
        stock: Int,
        committed: Int = 0,
        lowStockLevel: Int = 5,
        isPublished: Bool,
        saleRate: Double? = nil,
        currency: String
    ) {
        self.itemCode = itemCode
        self.variantName = variantName
        self.productTemplate = productTemplate
        self.productTitle = productTitle
        self.optionLabel = optionLabel
        self.swatchHex = swatchHex
        self.sizeLabel = sizeLabel
        self.barcode = barcode
        self.imagePath = imagePath
        self.stock = stock
        self.committed = committed
        self.lowStockLevel = lowStockLevel
        self.isPublished = isPublished
        self.saleRate = saleRate
        self.currency = currency
    }

    /// Flattens one size of a listing.
    public init(listing: ProductListing, size: ProductSizeSKU) {
        self.init(
            itemCode: size.itemCode,
            variantName: listing.id,
            productTemplate: listing.productTemplate,
            productTitle: listing.title,
            optionLabel: listing.optionLabel,
            swatchHex: listing.swatchHex,
            sizeLabel: size.sizeLabel,
            barcode: size.barcode,
            imagePath: listing.imagePath,
            stock: size.stock,
            committed: size.committed,
            lowStockLevel: size.lowStockLevel,
            isPublished: listing.isPublished,
            saleRate: size.saleRate ?? size.defaultRate ?? (listing.price > 0 ? listing.price : nil),
            currency: listing.currency
        )
    }

    public var availability: InventoryAvailability {
        InventoryAvailability.classify(stock: stock, lowStockLevel: lowStockLevel)
    }

    /// Published and at or below the low-stock level, sold out included (prototype `skuLow`).
    public var isLowStock: Bool {
        isPublished && stock <= lowStockLevel
    }

    public var isOutOfStock: Bool {
        stock <= 0
    }

    /// "Tomato · 26 cm", or "Single item" (prototype `skuSubtitle`).
    public var variantSubtitle: String {
        let parts = [optionLabel, sizeLabel].compactMap { $0 }
        return parts.isEmpty ? "Single item" : parts.joined(separator: " · ")
    }

    /// True when a scanned code identifies this SKU (barcode first, then item code).
    public func matches(scannedCode: String) -> Bool {
        let code = scannedCode.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !code.isEmpty else { return false }
        return barcode == code || itemCode.caseInsensitiveCompare(code) == .orderedSame
    }

    public func matches(query: String) -> Bool {
        let trimmed = query.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return true }
        return [productTitle, variantSubtitle, itemCode, barcode ?? ""]
            .joined(separator: " ")
            .localizedStandardContains(trimmed)
    }
}
