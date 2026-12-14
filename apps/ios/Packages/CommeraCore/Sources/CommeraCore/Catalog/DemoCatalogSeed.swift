import Foundation

/// The Original prototype catalogue (`productsSeed`): 8 products, 16 colour/option listings and
/// 28 sellable sizes, with the prototype's stock levels and barcodes.
public enum DemoCatalogSeed {
    public static let currency = "USD"
    public static let lowStockLevel = 5

    /// Listings in prototype order.
    public static func makeListings() -> [ProductListing] {
        typealias Unit = (size: String?, stock: Int, code: String)
        typealias Group = (label: String?, swatch: String?, price: Double, active: Bool, units: [Unit])
        typealias Product = (name: String, groups: [Group])

        let products: [Product] = [
            ("Dutch Oven", [
                ("Tomato", "#c94a32", 128, true, [("22 cm", 12, "8901003110"), ("26 cm", 3, "8901003111")]),
                ("Onyx", "#2b2d30", 136, true, [("22 cm", 8, "8901003112"), ("26 cm", 0, "8901003113")]),
                ("Cream", "#e8e0cc", 128, true, [("22 cm", 6, "8901003114"), ("26 cm", 9, "8901003115")])
            ]),
            ("Coffee Pot", [
                ("Sand", "#d4c1a3", 68, true, [("600 ml", 3, "8901003120"), ("1 L", 7, "8901003121")]),
                ("White", "#eceae4", 68, true, [("600 ml", 9, "8901003122"), ("1 L", 4, "8901003123")])
            ]),
            ("Enamel Cup", [
                ("Jade", "#4f8a74", 24, true, [(nil, 26, "8901003130")]),
                ("Seafoam", "#9ac4b4", 24, true, [(nil, 16, "8901003131")]),
                ("Sky", "#8db4d4", 26, false, [(nil, 10, "8901003132")])
            ]),
            ("Gratin Pan", [
                ("Saffron", "#e0a52a", 56, true, [("Medium", 9, "8901003140"), ("Large", 7, "8901003141")]),
                ("Apricot", "#e39468", 56, true, [("Medium", 11, "8901003142"), ("Large", 6, "8901003143")]),
                ("Tangerine", "#d65f34", 62, true, [("Medium", 8, "8901003144"), ("Large", 0, "8901003145")])
            ]),
            ("Colander", [
                (nil, nil, 46, true, [("18 cm", 2, "8901003150"), ("22 cm", 11, "8901003151"), ("26 cm", 6, "8901003152")])
            ]),
            ("Delft Jug", [
                (nil, nil, 58, true, [(nil, 0, "8901003160")])
            ]),
            ("Saucepan", [
                ("Butter", "#ead074", 64, false, [("16 cm", 10, "8901003170"), ("20 cm", 8, "8901003171")]),
                ("Sage", "#8ea48d", 68, false, [("16 cm", 6, "8901003172"), ("20 cm", 6, "8901003173")])
            ]),
            ("Butter Dish", [
                (nil, nil, 34, true, [(nil, 14, "8901003180")])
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
