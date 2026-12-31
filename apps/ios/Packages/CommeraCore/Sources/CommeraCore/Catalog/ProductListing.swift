import Foundation

/// One flat storefront listing at Commera's `Style Attribute Variant` grain (a product in one colour or
/// option), with its sizes as stock chips and its sibling colours for in-place switching.
public struct ProductListing: Sendable, Equatable, Hashable, Identifiable {
    /// `Style Attribute Variant` name.
    public let id: String
    /// Template `Item` name the listing belongs to.
    public let productTemplate: String
    public let title: String
    /// Colour/option value; `nil` for products without an option axis.
    public let optionLabel: String?
    public let swatchHex: String?
    public var imagePath: String?
    public var imagePaths: [String]
    /// Regular (MRP) price, shown struck through once a lower `saleRate` exists.
    public var defaultRate: Double?
    /// Price the shopper pays when set.
    public var saleRate: Double?
    public let currency: String
    public var isPublished: Bool
    public var sizes: [ProductSizeSKU]
    /// Every listing of the same template (this one included), in catalogue order.
    public var siblingVariantIDs: [String]
    /// Reasons Commera refuses to publish this listing yet (e.g. "Add a photo").
    public var publishBlockers: [String]

    public init(
        id: String,
        productTemplate: String,
        title: String,
        optionLabel: String?,
        swatchHex: String? = nil,
        imagePath: String? = nil,
        imagePaths: [String] = [],
        defaultRate: Double?,
        saleRate: Double? = nil,
        currency: String,
        isPublished: Bool,
        sizes: [ProductSizeSKU],
        siblingVariantIDs: [String] = [],
        publishBlockers: [String] = []
    ) {
        self.id = id
        self.productTemplate = productTemplate
        self.title = title
        self.optionLabel = optionLabel
        self.swatchHex = swatchHex
        self.imagePath = imagePath ?? imagePaths.first
        self.imagePaths = imagePaths
        self.defaultRate = defaultRate
        self.saleRate = saleRate
        self.currency = currency
        self.isPublished = isPublished
        self.sizes = sizes
        self.siblingVariantIDs = siblingVariantIDs.isEmpty ? [id] : siblingVariantIDs
        self.publishBlockers = publishBlockers
    }

    public var variantName: String { id }

    /// "Dutch Oven · Tomato", or the bare title without an option.
    public var fullName: String {
        if let optionLabel {
            "\(title) · \(optionLabel)"
        } else {
            title
        }
    }

    /// What the shopper pays: the sale price when set, else the regular price.
    public var price: Double {
        saleRate ?? defaultRate ?? 0
    }

    public var isOnSale: Bool {
        guard let saleRate, let defaultRate else { return false }
        return saleRate < defaultRate
    }

    public var totalStock: Int {
        sizes.reduce(0) { $0 + max(0, $1.stock) }
    }

    public var hasMultipleSizes: Bool {
        sizes.count > 1
    }

    public var hasSiblings: Bool {
        siblingVariantIDs.count > 1
    }

    /// Published sizes at or below their low-stock level, lowest first (prototype `listingLows`).
    public var lowStockSizes: [ProductSizeSKU] {
        guard isPublished else { return [] }
        return sizes.filter(\.isLowStock).sorted { $0.stock < $1.stock }
    }

    /// Prototype `listingNote` text: "Draft", "Sold out", "Sold out in 26 cm", "3 sizes running low", "14 in stock".
    public var lowStockSummary: String {
        stockNote.text
    }

    /// Tone matching `lowStockSummary`.
    public var stockTone: ProductStockTone {
        stockNote.tone
    }

    /// Prototype `listingFlag` pill shown on grid cards; `nil` when nothing needs attention.
    public var flagLabel: String? {
        guard isPublished else { return "Draft" }
        if totalStock == 0 { return "Sold out" }
        let lows = lowStockSizes
        let outs = lows.filter(\.isOutOfStock)
        if !outs.isEmpty {
            if outs.count == 1, hasMultipleSizes, let size = outs[0].sizeLabel {
                return "Sold out in \(size)"
            }
            return "\(outs.count) sizes sold out"
        }
        if !lows.isEmpty {
            if lows.count == 1, hasMultipleSizes, let size = lows[0].sizeLabel {
                return "\(lows[0].stock) left in \(size)"
            }
            return "Low stock"
        }
        return nil
    }

    /// "15 in stock", or "15 total" when a low size is named next to it.
    public var totalStockLabel: String {
        "\(totalStock) \(hasMultipleSizes && !lowStockSizes.isEmpty ? "total" : "in stock")"
    }

    /// Subtitle under the title: option, size count, or "Single item".
    public var subtitle: String {
        if let optionLabel { return optionLabel }
        return hasMultipleSizes ? "\(sizes.count) sizes" : "Single item"
    }

    /// Case- and diacritic-insensitive search over title, option, sizes, item codes and barcodes.
    public func matches(query: String) -> Bool {
        let trimmed = query.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return true }
        let haystack = ([title, optionLabel ?? ""] + sizes.flatMap { [$0.sizeLabel ?? "", $0.itemCode, $0.barcode ?? ""] })
            .joined(separator: " ")
        return haystack.localizedStandardContains(trimmed)
    }

    public func size(itemCode: String) -> ProductSizeSKU? {
        sizes.first { $0.itemCode == itemCode }
    }

    private var stockNote: (text: String, tone: ProductStockTone) {
        guard isPublished else { return ("Draft", .draft) }
        let total = totalStock
        if total == 0 { return ("Sold out", .critical) }
        let lows = lowStockSizes
        let outs = lows.filter(\.isOutOfStock)
        if !outs.isEmpty {
            if outs.count == 1, hasMultipleSizes, let size = outs[0].sizeLabel {
                return ("Sold out in \(size)", .critical)
            }
            return ("\(outs.count) sizes sold out", .critical)
        }
        if !lows.isEmpty {
            if lows.count == 1, hasMultipleSizes, let size = lows[0].sizeLabel {
                return ("\(lows[0].stock) left in \(size)", .warning)
            }
            if !hasMultipleSizes {
                return ("\(total) left", .warning)
            }
            return ("\(lows.count) sizes running low", .warning)
        }
        return ("\(total) in stock", .normal)
    }
}
