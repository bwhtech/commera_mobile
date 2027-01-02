import Foundation

/// The Android demo catalogue: 13 products, 14 colour/option listings and 21 sellable sizes.
/// `imagePath` names a photo in the app's `DemoPhotos`.
public enum DemoCatalogSeed {
    public static let currency = "USD"
    public static let lowStockLevel = 5

    /// Listings in prototype order.
    public static func makeListings() -> [ProductListing] {
        typealias Unit = (size: String?, stock: Int, code: String)
        typealias Group = (label: String?, swatch: String?, price: Double, active: Bool, photo: String?, units: [Unit])
        typealias Product = (name: String, groups: [Group])

        let products: [Product] = [
            ("Studio Chair", [
                ("Black", "#2b2d30", 189, true, "chair", [(nil, 12, "8901003110")])
            ]),
            ("Dome Pendant", [
                ("Brass", "#b0894f", 145, true, "pendant", [("Small", 9, "8901003120"), ("Large", 3, "8901003121")]),
                ("White", "#eceae4", 145, true, "pendant-white", [("Small", 14, "8901003122"), ("Large", 8, "8901003123")])
            ]),
            ("Round Vase", [
                ("Ivory", "#e8e0d2", 68, true, "vase", [("Medium", 11, "8901003124"), ("Large", 0, "8901003125")])
            ]),
            ("Desk Planter", [
                ("Mint", "#a9dccb", 24, true, "planter", [("Small", 26, "8901003126"), ("Large", 12, "8901003127")])
            ]),
            ("Everyday Mug", [
                ("White", "#eceae4", 18, true, "mug", [(nil, 40, "8901003130")])
            ]),
            ("Velvet Sofa", [
                ("Forest", "#1f4f47", 1290, true, "sofa", [("2 seat", 4, "8901003140"), ("3 seat", 6, "8901003141")])
            ]),
            ("Dining Chair", [
                ("Dove", "#8d8a88", 165, true, "dining", [(nil, 22, "8901003142")])
            ]),
            ("Stoneware Cups", [
                ("Sand", "#d8c3a0", 42, true, "cups", [("Set of 2", 18, "8901003150"), ("Set of 4", 3, "8901003151")])
            ]),
            ("Task Lamp", [
                ("Graphite", "#4b4d50", 95, true, "task", [(nil, 16, "8901003152")])
            ]),
            ("Wood Stool", [
                ("Grey", "#b9bcc0", 79, true, "stool", [(nil, 13, "8901003160")])
            ]),
            ("Amber Candle", [
                (nil, nil, 28, true, "candle", [(nil, 5, "8901003170")])
            ]),
            ("Steel Bottle", [
                ("Sage", "#5f8a6b", 32, false, "bottle", [("500 ml", 21, "8901003180"), ("750 ml", 17, "8901003181")])
            ]),
            ("The Product-Minded Engineer", [
                (nil, nil, 18, true, nil, [(nil, 10, "X002H650WL")])
            ])
        ]

        return products.flatMap { product -> [ProductListing] in
            let slug = slugify(product.name)
            let template = "ITEM-\(slug)"
            let ids = product.groups.map { group in
                group.label.map { "SAV-\(slug)-\(slugify($0))" } ?? "SAV-\(slug)"
            }
            return zip(ids, product.groups).map { id, group in
                ProductListing(
                    id: id,
                    productTemplate: template,
                    title: product.name,
                    optionLabel: group.label,
                    swatchHex: group.swatch,
                    imagePath: group.photo,
                    defaultRate: group.price,
                    currency: currency,
                    isPublished: group.active,
                    sizes: group.units.map { unit in
                        ProductSizeSKU(
                            itemCode: unit.code,
                            sizeLabel: unit.size,
                            barcode: unit.code,
                            stock: unit.stock,
                            lowStockLevel: lowStockLevel,
                            defaultRate: group.price
                        )
                    },
                    siblingVariantIDs: ids
                )
            }
        }
    }

    /// Every size flattened in prototype `skus` order, so prototype SKU indices (used by demo orders) line up.
    public static func makeSKUs() -> [FlatInventorySKU] {
        makeListings().flatMap { listing in
            listing.sizes.map { FlatInventorySKU(listing: listing, size: $0) }
        }
    }

    private static func slugify(_ value: String) -> String {
        value.uppercased().split(whereSeparator: { !$0.isLetter && !$0.isNumber }).joined(separator: "-")
    }
}
