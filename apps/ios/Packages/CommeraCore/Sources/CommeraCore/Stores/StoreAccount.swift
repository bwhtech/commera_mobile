import Foundation

/// Non-sensitive metadata for a connected Commera Frappe store.
/// Access tokens and API secrets live exclusively in the Keychain keyed by `siteOrigin`.
public struct StoreAccount: Codable, Sendable, Equatable, Identifiable {
    public let id: String
    public let siteOrigin: String
    public let storeName: String
    public let hostDisplay: String
    public let clientID: String
    public let currencyCode: String
    public let locationName: String
    public let isDemo: Bool
    public let authMode: StoreAuthMode
    public let lastSignedInAt: Date

    public init(
        siteOrigin: String,
        storeName: String,
        hostDisplay: String,
        clientID: String,
        currencyCode: String = "USD",
        locationName: String = "Main warehouse",
        isDemo: Bool = false,
        authMode: StoreAuthMode? = nil,
        lastSignedInAt: Date = .now
    ) {
        self.id = siteOrigin
        self.siteOrigin = siteOrigin
        self.storeName = storeName
        self.hostDisplay = hostDisplay
        self.clientID = clientID
        self.currencyCode = currencyCode
        self.locationName = locationName
        self.isDemo = isDemo
        self.authMode = authMode ?? (isDemo ? .demo : .oauthPKCE)
        self.lastSignedInAt = lastSignedInAt
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        let siteOrigin = try container.decode(String.self, forKey: .siteOrigin)
        self.id = try container.decodeIfPresent(String.self, forKey: .id) ?? siteOrigin
        self.siteOrigin = siteOrigin
        self.storeName = try container.decode(String.self, forKey: .storeName)
        self.hostDisplay = try container.decode(String.self, forKey: .hostDisplay)
        self.clientID = try container.decode(String.self, forKey: .clientID)
        self.currencyCode = try container.decodeIfPresent(String.self, forKey: .currencyCode) ?? "USD"
        self.locationName = try container.decodeIfPresent(String.self, forKey: .locationName) ?? "Main warehouse"
        let isDemo = try container.decodeIfPresent(Bool.self, forKey: .isDemo) ?? false
        self.isDemo = isDemo
        self.authMode = try container.decodeIfPresent(StoreAuthMode.self, forKey: .authMode) ?? (isDemo ? .demo : .oauthPKCE)
        self.lastSignedInAt = try container.decodeIfPresent(Date.self, forKey: .lastSignedInAt) ?? .now
    }

    public var siteURL: URL? {
        URL(string: siteOrigin)
    }

    public static let formaHomeDemo = StoreAccount(
        siteOrigin: "https://forma.example.com",
        storeName: "Forma Home",
        hostDisplay: "forma.example.com",
        clientID: "demo_forma_home",
        currencyCode: "USD",
        locationName: "Main warehouse",
        isDemo: true,
        authMode: .demo
    )

    public static let hearthAndKilnDemo = StoreAccount(
        siteOrigin: "https://hearthandkiln.commera.store",
        storeName: "Hearth & Kiln",
        hostDisplay: "hearthandkiln.commera.store",
        clientID: "demo_hearth_kiln",
        currencyCode: "USD",
        locationName: "Studio fulfillment",
        isDemo: true,
        authMode: .demo
    )
}
