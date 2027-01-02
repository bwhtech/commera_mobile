import Foundation

/// Typed factories for the live `commera.api.admin.*` endpoints used by the native merchant screens.
extension CommeraEndpoint {
    // MARK: Orders

    /// `GET orders.get_orders` — one Orders screen page with `tab_counts`.
    public static func orders(
        status: OrderTabFilter = .all,
        search: String? = nil,
        sort: OrderSortOption = .newest,
        start: Int = 0,
        pageLength: Int = 20
    ) -> CommeraEndpoint {
        var items = [
            URLQueryItem(name: "start", value: String(start)),
            URLQueryItem(name: "page_length", value: String(pageLength)),
            URLQueryItem(name: "sort_by", value: sort.apiSortBy),
            URLQueryItem(name: "sort_order", value: sort.apiSortOrder)
        ]
        if let apiValue = status.apiValue {
            items.append(URLQueryItem(name: "status", value: apiValue))
        }
        if let search = search?.trimmingCharacters(in: CharacterSet(charactersIn: "#").union(.whitespacesAndNewlines)), !search.isEmpty {
            items.append(URLQueryItem(name: "search", value: search))
        }
        return CommeraEndpoint(methodPath: "orders.get_orders", queryItems: items)
    }

    /// `GET orders.get_order` — everything one order's screen needs.
    public static func order(_ salesOrder: String) -> CommeraEndpoint {
        CommeraEndpoint(
            methodPath: "orders.get_order",
            queryItems: [URLQueryItem(name: "sales_order", value: salesOrder)]
        )
    }

    /// `POST orders.confirm_order { sales_order }`.
    public static let confirmOrder = CommeraEndpoint(methodPath: "orders.confirm_order", httpMethod: "POST")
    /// `POST orders.fulfil_order { sales_order }`.
    public static let fulfilOrder = CommeraEndpoint(methodPath: "orders.fulfil_order", httpMethod: "POST")

    // MARK: Fulfilment

    /// `POST fulfilment.fulfil_items { sales_order, items? }` — ships selected (or all) unshipped lines.
    public static let fulfilItems = CommeraEndpoint(methodPath: "fulfilment.fulfil_items", httpMethod: "POST")
    /// `POST fulfilment.set_package_tracking { sales_order, delivery_note, courier, number, url?, notify? }`.
    public static let setPackageTracking = CommeraEndpoint(methodPath: "fulfilment.set_package_tracking", httpMethod: "POST")
    /// `POST fulfilment.record_payment { sales_order, amount, method }`.
    public static let recordPayment = CommeraEndpoint(methodPath: "fulfilment.record_payment", httpMethod: "POST")
    /// `POST fulfilment.mark_package_delivered { sales_order, delivery_note, collected?, amount? }`.
    public static let markPackageDelivered = CommeraEndpoint(methodPath: "fulfilment.mark_package_delivered", httpMethod: "POST")

    // MARK: Catalog

    /// `GET catalog.get_pricing_rows` — one row per `Style Attribute Variant`.
    public static func pricingRows(search: String? = nil, start: Int = 0, pageLength: Int = 500) -> CommeraEndpoint {
        var items = [
            URLQueryItem(name: "start", value: String(start)),
            URLQueryItem(name: "page_length", value: String(pageLength))
        ]
        if let search, !search.isEmpty {
            items.append(URLQueryItem(name: "search", value: search))
        }
        return CommeraEndpoint(methodPath: "catalog.get_pricing_rows", queryItems: items)
    }

    /// `GET catalog.get_product` — one product template with every variant, size, price and stock figure.
    public static func product(_ itemTemplate: String) -> CommeraEndpoint {
        CommeraEndpoint(
            methodPath: "catalog.get_product",
            queryItems: [URLQueryItem(name: "item_template", value: itemTemplate)]
        )
    }

    /// `POST catalog.set_variant_price { style_attribute_variant, default_rate?, sale_rate? }`.
    public static let setVariantPrice = CommeraEndpoint(methodPath: "catalog.set_variant_price", httpMethod: "POST")
    /// `POST catalog.set_variant_published { style_attribute_variant, publish }`.
    public static let setVariantPublished = CommeraEndpoint(methodPath: "catalog.set_variant_published", httpMethod: "POST")
    /// `POST catalog.receive_product_stock { style_attribute_variant, received_quantities }`.
    public static let receiveProductStock = CommeraEndpoint(methodPath: "catalog.receive_product_stock", httpMethod: "POST")

    // MARK: Inventory

    /// `GET inventory.get_inventory` — every sellable size (`Color Size Item`) and its stock.
    /// `availability` is `low` or `out`; `sorted: false` keeps catalogue (size) order instead of stock-ascending.
    public static func inventory(
        availability: String? = nil,
        search: String? = nil,
        start: Int = 0,
        pageLength: Int = 1000,
        includeImages: Bool = true,
        sorted: Bool = false
    ) -> CommeraEndpoint {
        var items = [
            URLQueryItem(name: "start", value: String(start)),
            URLQueryItem(name: "page_length", value: String(pageLength)),
            URLQueryItem(name: "include_images", value: includeImages ? "1" : "0"),
            URLQueryItem(name: "sort", value: sorted ? "1" : "0")
        ]
        if let availability {
            items.append(URLQueryItem(name: "availability", value: availability))
        }
        if let search, !search.isEmpty {
            items.append(URLQueryItem(name: "search", value: search))
        }
        return CommeraEndpoint(methodPath: "inventory.get_inventory", queryItems: items)
    }

    /// `POST inventory.receive_stock { received_quantities: { item_code: qty } }` — positive receipts only.
    public static let receiveStock = CommeraEndpoint(methodPath: "inventory.receive_stock", httpMethod: "POST")

    /// `POST inventory.set_stock { counts: [{ item_code, quantity, expected_quantity }] }` — stores updated after 17 December 2026.
    public static let setStock = CommeraEndpoint(methodPath: "inventory.set_stock", httpMethod: "POST")

    // MARK: Analytics

    /// `GET analytics.get_revenue_report` — daily revenue/orders for the last `days` (7 or 30).
    public static func revenueReport(days: Int = 30) -> CommeraEndpoint {
        CommeraEndpoint(
            methodPath: "analytics.get_revenue_report",
            queryItems: [URLQueryItem(name: "days", value: String(days))]
        )
    }

    /// `GET analytics.get_storefront_report` — daily visits for the last `days` (7 or 30).
    public static func storefrontReport(days: Int = 30) -> CommeraEndpoint {
        CommeraEndpoint(
            methodPath: "analytics.get_storefront_report",
            queryItems: [URLQueryItem(name: "days", value: String(days))]
        )
    }
}
