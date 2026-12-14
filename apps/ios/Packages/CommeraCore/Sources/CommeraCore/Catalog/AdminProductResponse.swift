import Foundation

/// Live `catalog.get_product` payload (the fields the native screens use):
/// `{ name, title, image, category, disabled, restock_level?, option_attribute, size_order, variants }`.
public struct AdminProductResponse: Decodable, Sendable, Equatable, Identifiable {
    public let name: String
    public let title: String
    public let image: String?
    public let category: String?
    public let disabled: Bool
    public let restockLevel: Int?
    public let optionAttribute: String?
    public let sizeOrder: [String]
    public let variants: [AdminProductVariant]

    public var id: String { name }

    enum CodingKeys: String, CodingKey {
        case name
        case title
        case image
        case category
        case disabled
        case restockLevel = "restock_level"
        case optionAttribute = "option_attribute"
        case sizeOrder = "size_order"
        case variants
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.name = try container.lossyString(forKey: .name)
        self.title = container.lossyNonEmptyString(forKey: .title) ?? name
        self.image = container.lossyNonEmptyString(forKey: .image)
        self.category = container.lossyNonEmptyString(forKey: .category)
        self.disabled = container.lossyBool(forKey: .disabled)
        self.restockLevel = container.lossyDoubleIfPresent(forKey: .restockLevel).map { Int($0) }
        self.optionAttribute = container.lossyNonEmptyString(forKey: .optionAttribute)
        self.sizeOrder = container.lossyStringArray(forKey: .sizeOrder)
        self.variants = (try? container.decodeIfPresent([AdminProductVariant].self, forKey: .variants)) ?? []
    }

    /// Flat listings for every variant that has at least one sellable size.
    public func makeListings(currency: String, swatchHexByOption: [String: String] = [:]) -> [ProductListing] {
        let lowLevel = (restockLevel ?? 0) > 0 ? (restockLevel ?? CatalogDefaults.lowStockThreshold) : CatalogDefaults.lowStockThreshold
        let sellable = variants.filter { variant in variant.sizes.contains { $0.itemCode != nil } }
        let siblingIDs = sellable.map(\.name)

        return sellable.map { variant in
            let sizes = variant.sizes.compactMap { size -> ProductSizeSKU? in
                guard let itemCode = size.itemCode else { return nil }
                return ProductSizeSKU(
                    itemCode: itemCode,
                    sizeLabel: CatalogDefaults.displayValue(size.size),
                    stock: Int(size.stock.rounded()),
                    committed: Int(size.committed.rounded()),
                    lowStockLevel: lowLevel,
                    defaultRate: size.defaultRate,
                    saleRate: size.saleRate
                )
            }
            let option = CatalogDefaults.displayValue(variant.option)
            let images = variant.images.isEmpty ? [image].compactMap { $0 } : variant.images
            return ProductListing(
                id: variant.name,
                productTemplate: name,
                title: title,
                optionLabel: option,
                swatchHex: option.flatMap { swatchHexByOption[$0] },
                imagePaths: images,
                defaultRate: sizes.first?.defaultRate,
                saleRate: sizes.first?.saleRate,
                currency: currency,
                isPublished: variant.isPublished,
                sizes: sizes,
                siblingVariantIDs: siblingIDs,
                publishBlockers: variant.blockers
            )
        }
    }
}
