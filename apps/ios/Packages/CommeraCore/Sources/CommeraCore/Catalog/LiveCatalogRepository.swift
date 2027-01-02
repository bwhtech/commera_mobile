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
        async let inventoryTask = allInventory()
        async let pricingTask = allPricing()

        let (inventory, pricing) = try await (inventoryTask, pricingTask)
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

    /// Resolve ERPNext Item Barcodes, then verify the exact sellable size in the store warehouse.
    public func lookupSKU(barcode: String) async throws -> FlatInventorySKU? {
        let code = barcode.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !code.isEmpty else { return nil }

        let match: BarcodeMatch
        do {
            match = try await client.request(.scanBarcode(code), as: BarcodeMatch.self)
        } catch let error as CommeraAPIError {
            // Some store roles can read Commera inventory but cannot access ERPNext's scanner.
            switch error {
            case .serverErrors(403, _), .serverErrors(404, _), .unexpectedStatusCode(403), .unexpectedStatusCode(404):
                if let sku = try await inventorySKU(itemCode: code, barcode: nil) { return sku }
                throw error
            default:
                throw error
            }
        }
        let item = try match.item(for: code)
        let sku = try await inventorySKU(itemCode: item ?? code, barcode: item == nil ? nil : code)
        // Vision reports UPC-A labels as EAN-13 with a leading zero.
        if sku == nil, item == nil, code.count == 13, code.first == "0", code.allSatisfy(\.isNumber) {
            return try await lookupSKU(barcode: String(code.dropFirst()))
        }
        return sku
    }

    private func inventorySKU(itemCode: String, barcode: String?) async throws -> FlatInventorySKU? {
        var start = 0
        while true {
            try Task.checkCancellation()
            let response = try await client.request(
                .inventory(search: itemCode, start: start, pageLength: 100, sorted: true),
                as: AdminInventoryResponse.self
            )
            if let row = response.rows.first(where: { $0.itemCode.caseInsensitiveCompare(itemCode) == .orderedSame }) {
                let option = CatalogDefaults.displayValue(row.option)
                return FlatInventorySKU(
                    itemCode: row.itemCode,
                    variantName: row.variant,
                    productTemplate: row.productTemplate,
                    productTitle: row.productTitle,
                    optionLabel: option,
                    swatchHex: CatalogSwatchPalette.hex(for: option),
                    sizeLabel: CatalogDefaults.displayValue(row.size),
                    barcode: barcode,
                    imagePath: row.image,
                    stock: Int(row.stock.rounded()),
                    committed: Int(row.committed.rounded()),
                    lowStockLevel: row.lowStockLevel,
                    isPublished: row.isPublished,
                    currency: currency
                )
            }
            start += response.rows.count
            guard !response.rows.isEmpty, start < response.total else { return nil }
        }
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

        if mode == .setExact {
            let latest = try await refreshedSKU(itemCode: sku.itemCode, variant: sku.variantName, productTemplate: sku.productTemplate)
            guard latest.stock == sku.stock else { throw CatalogRepositoryError.stockChanged(latest.stock) }
            if delta == 0 { return latest }
        }
        if delta < 0 {
            let count: CommeraJSONValue = .object(["item_code": .string(sku.itemCode), "quantity": .int(target), "expected_quantity": .int(sku.stock)])
            _ = try await client.post(.setStock, parameters: ["counts": .array([count])], as: CommeraJSONValue.self)
            return try await refreshedSKU(itemCode: sku.itemCode, variant: sku.variantName, productTemplate: sku.productTemplate)
        }

        let booking = "receive \(sku.itemCode) \(delta) onto \(sku.stock)"
        _ = try await client.post(
            .receiveStock,
            parameters: [
                "received_quantities": .object([sku.itemCode: .int(delta)]),
                "request_key": await UnconfirmedBookings.shared.requestKey(for: booking)
            ],
            as: CommeraJSONValue.self
        )
        let updated = try await refreshedSKU(itemCode: sku.itemCode, variant: sku.variantName, productTemplate: sku.productTemplate)
        await UnconfirmedBookings.shared.confirm(booking)
        return updated
    }

    public func receiveStock(listing: ProductListing, quantityPerSize: Int) async throws -> ProductListing {
        guard quantityPerSize > 0 else { throw CatalogRepositoryError.invalidQuantity }
        let quantities = Dictionary(uniqueKeysWithValues: listing.sizes.map { ($0.itemCode, CommeraJSONValue.int(quantityPerSize)) })

        let booking = "receive \(listing.id) \(quantityPerSize) onto \(listing.sizes.map(\.stock))"
        _ = try await client.post(
            .receiveProductStock,
            parameters: [
                "style_attribute_variant": .string(listing.id),
                "received_quantities": .object(quantities),
                "request_key": await UnconfirmedBookings.shared.requestKey(for: booking)
            ],
            as: CommeraJSONValue.self
        )
        let updated = try await refreshedListing(listing)
        await UnconfirmedBookings.shared.confirm(booking)
        return updated
    }

    // MARK: Helpers

    private func allInventory() async throws -> AdminInventoryResponse {
        let page = try await client.request(.inventory(), as: AdminInventoryResponse.self)
        guard page.rows.count < page.total else { return page }
        return try await client.request(.inventory(pageLength: page.total), as: AdminInventoryResponse.self)
    }

    private func allPricing() async throws -> AdminPricingRowsResponse? {
        do {
            let page = try await client.request(.pricingRows(), as: AdminPricingRowsResponse.self)
            guard page.rows.count < page.total else { return page }
            return try await client.request(.pricingRows(pageLength: page.total), as: AdminPricingRowsResponse.self)
        } catch CommeraAPIError.serverErrors(403, _) {
            return nil
        }
    }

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
