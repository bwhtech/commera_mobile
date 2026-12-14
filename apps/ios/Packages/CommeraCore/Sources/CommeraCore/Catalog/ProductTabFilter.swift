import Foundation

/// Products screen tabs from the prototype: `All`, `Active`, `Low stock`, `Draft`.
public enum ProductTabFilter: String, Codable, Sendable, Equatable, Hashable, CaseIterable, Identifiable {
    case all
    case active
    case lowStock = "low_stock"
    case draft

    public var id: String { rawValue }

    public var title: String {
        switch self {
        case .all: "All"
        case .active: "Active"
        case .lowStock: "Low stock"
        case .draft: "Draft"
        }
    }

    /// The Low stock tab lists individual sizes (SKU rows) rather than listings.
    public var showsSKURows: Bool {
        self == .lowStock
    }

    public func matches(_ listing: ProductListing) -> Bool {
        switch self {
        case .all: true
        case .active: listing.isPublished
        case .lowStock: !listing.lowStockSizes.isEmpty
        case .draft: !listing.isPublished
        }
    }

    public func matches(_ sku: FlatInventorySKU) -> Bool {
        switch self {
        case .all: true
        case .active: sku.isPublished
        case .lowStock: sku.isLowStock
        case .draft: !sku.isPublished
        }
    }
}
