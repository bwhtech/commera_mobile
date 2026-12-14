import Foundation

/// Catalog repository backed by the live Commera backend. Listings join `inventory.get_inventory`
/// (per-size stock, publish state, template, images) with `catalog.get_pricing_rows` (prices); product
/// detail and post-mutation refreshes read `catalog.get_product` (per-size prices, publish blockers).
public struct LiveCatalogRepository: CatalogRepositoryProtocol {
    private let client: any CommeraAPIClientProtocol
    private let currency: String

    /// `currency` is the store's currency, used when an endpoint does not report one.
    public init(client: any CommeraAPIClientProtocol, currency: String) {
        self.client = client
        self.currency = currency
    }

    public func fetchListings() async throws -> [ProductListing] {
        async let inventoryTask = client.request(.inventory(), as: AdminInventoryResponse.self)
        async let pricingTask = client.request(.pricingRows(), as: AdminPricingRowsResponse.self)

        let inventory = try await inventoryTask
        let pricing = try? await pricingTask
        return Self.composeListings(
            inventory: inventory.rows,
            pricing: pricing?.rows ?? [],
            currency: pricing?.currency ?? currency
        )
    }

    public func fetchProductListings(productTemplate: String) async throws -> [ProductListing] {
        let product = try await client.request(.product(productTemplate), as: AdminProductResponse.self)
        return product.makeListings(currency: currency)
    }

    public func fetchInventorySKUs() async throws -> [FlatInventorySKU] {
        try await fetchListings().flatMap { listing in
            listing.sizes.map { FlatInventorySKU(listing: listing, size: $0) }
        }
    }

    public func fetchLowStockSKUs() async throws -> [FlatInventorySKU] {
        try await fetchInventorySKUs()
            .filter(\.isLowStock)
            .sorted { lhs, rhs in
                lhs.stock == rhs.stock ? lhs.productTitle < rhs.productTitle : lhs.stock < rhs.stock
            }
    }

    /// Commera does not expose Item Barcodes through the merchant API, so scans match item codes.
    public func lookupSKU(barcode: String) async throws -> FlatInventorySKU? {
        let code = barcode.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !code.isEmpty else { return nil }

        let response = try await client.request(
            .inventory(search: code, pageLength: 20, includeImages: false),
            as: AdminInventoryResponse.self
        )
        guard let row = response.rows.first(where: { $0.itemCode.caseInsensitiveCompare(code) == .orderedSame }) else {
            return nil
        }
        return try await refreshedSKU(itemCode: row.itemCode, variant: row.variant, productTemplate: row.productTemplate)
    }

    public func updatePrice(listing: ProductListing, defaultRate: Double?, saleRate: Double?) async throws -> ProductListing {
        if let defaultRate, defaultRate <= 0 { throw CatalogRepositoryError.invalidPrice }
        if let saleRate, saleRate <= 0 { throw CatalogRepositoryError.invalidPrice }
        guard defaultRate != nil || saleRate != nil else { return listing }

        var parameters: [String: CommeraJSONValue] = ["style_attribute_variant": .string(listing.id)]
        if let defaultRate { parameters["default_rate"] = .double(defaultRate) }
        if let saleRate { parameters["sale_rate"] = .double(saleRate) }

        _ = try await client.post(.setVariantPrice, parameters: parameters, as: CommeraJSONValue.self)
        return try await refreshedListing(listing)
    }

    public func setPublished(listing: ProductListing, isPublished: Bool) async throws -> ProductListing {
        _ = try await client.post(
            .setVariantPublished,
            parameters: [
                "style_attribute_variant": .string(listing.id),
                "publish": .int(isPublished ? 1 : 0)
            ],
            as: CommeraJSONValue.self
        )
        return try await refreshedListing(listing)
    }

    public func adjustStock(sku: FlatInventorySKU, mode: StockAdjustMode, quantity: Int) async throws -> FlatInventorySKU {
        let target = mode.resultingStock(currentStock: sku.stock, quantity: quantity)
        let delta = target - sku.stock
        if mode == .add, quantity <= 0 { throw CatalogRepositoryError.invalidQuantity }
        if delta < 0 { throw CatalogRepositoryError.stockDecreaseNotSupported }

        if delta > 0 {
            _ = try await client.post(
                .receiveStock,
                parameters: ["received_quantities": .object([sku.itemCode: .int(delta)])],
                as: CommeraJSONValue.self
            )
        }
        return try await refreshedSKU(itemCode: sku.itemCode, variant: sku.variantName, productTemplate: sku.productTemplate)
    }

    public func receiveStock(listing: ProductListing, quantityPerSize: Int) async throws -> ProductListing {
        guard quantityPerSize > 0 else { throw CatalogRepositoryError.invalidQuantity }
        let quantities = Dictionary(uniqueKeysWithValues: listing.sizes.map { ($0.itemCode, CommeraJSONValue.int(quantityPerSize)) })

        _ = try await client.post(
            .receiveProductStock,
            parameters: [
                "style_attribute_variant": .string(listing.id),
                "received_quantities": .object(quantities)
            ],
            as: CommeraJSONValue.self
        )
        return try await refreshedListing(listing)
    }

    // MARK: Helpers

    private func refreshedListing(_ listing: ProductListing) async throws -> ProductListing {
        let listings = try await fetchProductListings(productTemplate: listing.productTemplate)
        guard var refreshed = listings.first(where: { $0.id == listing.id }) else {
            throw CatalogRepositoryError.listingNotFound(listing.id)
        }
        if refreshed.imagePath == nil {
            refreshed.imagePath = listing.imagePath
        }
        return refreshed
    }

    private func refreshedSKU(itemCode: String, variant: String, productTemplate: String) async throws -> FlatInventorySKU {
        let listings = try await fetchProductListings(productTemplate: productTemplate)
        guard let listing = listings.first(where: { $0.id == variant }) ?? listings.first(where: { $0.size(itemCode: itemCode) != nil }),
              let size = listing.size(itemCode: itemCode) else {
            throw CatalogRepositoryError.skuNotFound(itemCode)
        }
        return FlatInventorySKU(listing: listing, size: size)
    }

    /// Groups inventory rows into listings (one per variant), ordered by product as the pricing screen
    /// orders them (most recently edited first), with sibling colours kept together.
    static func composeListings(
        inventory: [AdminInventoryRow],
        pricing: [AdminPricingRow],
        currency: String
    ) -> [ProductListing] {
        var rowsByVariant: [String: [AdminInventoryRow]] = [:]
        var variantOrder: [String] = []
        for row in inventory {
            if rowsByVariant[row.variant] == nil {
                variantOrder.append(row.variant)
            }
            rowsByVariant[row.variant, default: []].append(row)
        }

        var templateByVariant: [String: String] = [:]
        var variantsByTemplate: [String: [String]] = [:]
        var inventoryTemplateOrder: [String] = []
        for variant in variantOrder {
            guard let template = rowsByVariant[variant]?.first?.productTemplate else { continue }
            templateByVariant[variant] = template
            if variantsByTemplate[template] == nil {
                inventoryTemplateOrder.append(template)
            }
            variantsByTemplate[template, default: []].append(variant)
        }

        let pricingByVariant = Dictionary(pricing.map { ($0.name, $0) }) { first, _ in first }
        var templateOrder: [String] = []
        for row in pricing {
            if let template = templateByVariant[row.name], !templateOrder.contains(template) {
                templateOrder.append(template)
            }
        }
        templateOrder += inventoryTemplateOrder.filter { !templateOrder.contains($0) }

        return templateOrder.flatMap { template -> [ProductListing] in
            let siblings = variantsByTemplate[template] ?? []
            return siblings.compactMap { variant -> ProductListing? in
                guard let rows = rowsByVariant[variant], let first = rows.first else { return nil }
                let price = pricingByVariant[variant]
                let sizes = rows.map { row in
                    ProductSizeSKU(
                        itemCode: row.itemCode,
                        sizeLabel: CatalogDefaults.displayValue(row.size),
                        stock: Int(row.stock.rounded()),
                        committed: Int(row.committed.rounded()),
                        lowStockLevel: row.lowStockLevel,
                        defaultRate: price?.sku == row.itemCode ? price?.defaultRate : nil,
                        saleRate: price?.sku == row.itemCode ? price?.saleRate : nil
                    )
                }
                let optionLabel = CatalogDefaults.displayValue(first.option)
                return ProductListing(
                    id: variant,
                    productTemplate: template,
                    title: first.productTitle,
                    optionLabel: optionLabel,
                    swatchHex: CatalogSwatchPalette.hex(for: optionLabel),
                    imagePath: rows.lazy.compactMap(\.image).first ?? price?.image,
                    defaultRate: price?.defaultRate,
                    saleRate: price?.saleRate,
                    currency: currency,
                    isPublished: first.isPublished,
                    sizes: sizes,
                    siblingVariantIDs: siblings
                )
            }
        }
    }
}
