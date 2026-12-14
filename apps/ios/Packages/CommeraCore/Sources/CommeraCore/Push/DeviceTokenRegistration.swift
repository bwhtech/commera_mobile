import Foundation

/// Payload sent to a Commera site to register or update a mobile push device token.
public struct DeviceTokenRegistration: Codable, Sendable, Equatable {
    public let token: String
    public let platform: String
    public let environment: String
    public let preferences: NotificationPreferences

    public init(
        token: String,
        platform: String = "ios",
        environment: String,
        preferences: NotificationPreferences
    ) {
        self.token = token
        self.platform = platform
        self.environment = environment
        self.preferences = preferences
    }
}
