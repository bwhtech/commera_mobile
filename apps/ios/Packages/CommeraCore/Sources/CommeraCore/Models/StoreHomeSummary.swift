import Foundation

/// Store overview payload returned by `GET home.get_home`.
public struct StoreHomeSummary: Codable, Sendable, Equatable {
    public let published: Bool
    public let canPublish: Bool
    public let storeName: String
    public let storeCategory: String?
    public let country: String?
    public let primaryColor: String?
    public let theme: String?
    public let codEnabled: Bool
    public let preview: StorePreview?
    public let tasks: [HomeTask]

    enum CodingKeys: String, CodingKey {
        case published
        case canPublish = "can_publish"
        case storeName = "store_name"
        case storeCategory = "store_category"
        case country
        case primaryColor = "primary_color"
        case theme
        case codEnabled = "cod_enabled"
        case preview
        case tasks
    }

    public init(
        published: Bool,
        canPublish: Bool,
        storeName: String,
        storeCategory: String?,
        country: String?,
        primaryColor: String?,
        theme: String?,
        codEnabled: Bool,
        preview: StorePreview?,
        tasks: [HomeTask]
    ) {
        self.published = published
        self.canPublish = canPublish
        self.storeName = storeName
        self.storeCategory = storeCategory
        self.country = country
        self.primaryColor = primaryColor
        self.theme = theme
        self.codEnabled = codEnabled
        self.preview = preview
        self.tasks = tasks
    }
}
