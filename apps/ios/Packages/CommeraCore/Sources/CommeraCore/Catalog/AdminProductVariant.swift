import Foundation

/// One option inside `catalog.get_product.variants`:
/// `{ name, option, is_published, route, storefront_url, sizes, images, blockers }`.
public struct AdminProductVariant: Decodable, Sendable, Equatable, Identifiable {
    public let name: String
    public let option: String?
    public let isPublished: Bool
    public let storefrontURL: String?
    public let sizes: [AdminProductSize]
    public let images: [String]
    public let blockers: [String]

    public var id: String { name }

    enum CodingKeys: String, CodingKey {
        case name
        case option
        case isPublished = "is_published"
        case storefrontURL = "storefront_url"
        case sizes
        case images
        case blockers
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.name = try container.lossyString(forKey: .name)
        self.option = container.lossyNonEmptyString(forKey: .option)
        self.isPublished = container.lossyBool(forKey: .isPublished)
        self.storefrontURL = container.lossyNonEmptyString(forKey: .storefrontURL)
        self.sizes = (try? container.decodeIfPresent([AdminProductSize].self, forKey: .sizes)) ?? []
        self.images = container.lossyStringArray(forKey: .images)
        self.blockers = container.lossyStringArray(forKey: .blockers)
    }
}
