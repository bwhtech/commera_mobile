import Foundation

/// Live payload returned by `GET /api/v2/method/commera.api.admin.home.get_home`.
public struct AdminHomeResponse: Codable, Sendable, Equatable {
    public let published: Bool
    public let canPublish: Bool
    public let storeName: String
    public let storeCategory: String?
    public let country: String?
    public let primaryColor: String?
    public let theme: String?
    public let codEnabled: Bool

    enum CodingKeys: String, CodingKey {
        case published
        case canPublish = "can_publish"
        case storeName = "store_name"
        case storeCategory = "store_category"
        case country
        case primaryColor = "primary_color"
        case theme
        case codEnabled = "cod_enabled"
    }

    public init(
        published: Bool,
        canPublish: Bool,
        storeName: String,
        storeCategory: String?,
        country: String?,
        primaryColor: String?,
        theme: String?,
        codEnabled: Bool
    ) {
        self.published = published
        self.canPublish = canPublish
        self.storeName = storeName
        self.storeCategory = storeCategory
        self.country = country
        self.primaryColor = primaryColor
        self.theme = theme
        self.codEnabled = codEnabled
    }
}
