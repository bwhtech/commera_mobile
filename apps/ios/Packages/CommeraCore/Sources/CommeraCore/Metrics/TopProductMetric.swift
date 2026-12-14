import Foundation

/// Bestseller row rendered in the Home Top Products panel.
public struct TopProductMetric: Codable, Sendable, Equatable, Identifiable {
    public let id: String
    public let title: String
    public let optionLabel: String?
    public let unitsSold: Int
    public let revenue: Double
    public let swatchHex: String?
    /// Frappe file path or absolute URL of the product photo, when the store has one.
    public let imagePath: String?

    enum CodingKeys: String, CodingKey {
        case id
        case title
        case optionLabel = "option_label"
        case unitsSold = "units_sold"
        case revenue
        case swatchHex = "swatch_hex"
        case imagePath = "image_path"
    }

    public init(
        id: String,
        title: String,
        optionLabel: String?,
        unitsSold: Int,
        revenue: Double,
        swatchHex: String?,
        imagePath: String? = nil
    ) {
        self.id = id
        self.title = title
        self.optionLabel = optionLabel
        self.unitsSold = unitsSold
        self.revenue = revenue
        self.swatchHex = swatchHex
        self.imagePath = imagePath
    }
}
