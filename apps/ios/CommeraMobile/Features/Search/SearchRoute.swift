import CommeraCore

/// Search page for one area of the store, opened with the filters that were already on.
enum SearchRoute: Hashable {
    case store
    case orders(OrderListQuery)
    case products(ProductTabFilter, query: String = "")

    var prompt: String {
        switch self {
        case .store: "Orders, customers, products"
        case .orders: "Order number or customer"
        case .products: "Products, colors, sizes"
        }
    }

    var noResultsHint: String {
        switch self {
        case .store: "Try an order number, customer or product name."
        case .orders: "Try another order number or customer."
        case .products: "Try another name, color or size."
        }
    }

    var searchesOrders: Bool {
        if case .products = self { false } else { true }
    }

    var searchesProducts: Bool {
        if case .orders = self { false } else { true }
    }
}
