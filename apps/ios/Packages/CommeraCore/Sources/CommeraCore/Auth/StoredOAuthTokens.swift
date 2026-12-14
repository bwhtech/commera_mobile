import Foundation

/// Persisted OAuth token bundle stored per Frappe store origin in the device Keychain.
public struct StoredOAuthTokens: Codable, Sendable, Equatable {
    /// Refresh proactively once 80% of the token lifetime has elapsed (matching Frappe Raven).
    public static let proactiveRefreshFraction: Double = 0.8

    public let accessToken: String
    public let refreshToken: String?
    public let issuedAt: Date
    public let expiresAt: Date

    public init(
        accessToken: String,
        refreshToken: String?,
        issuedAt: Date,
        expiresAt: Date
    ) {
        self.accessToken = accessToken
        self.refreshToken = refreshToken
        self.issuedAt = issuedAt
        self.expiresAt = expiresAt
    }

    public init(response: OAuthTokenResponse, previous: StoredOAuthTokens?, now: Date = .now) {
        let lifetime = TimeInterval(max(response.expiresIn, 1))
        self.accessToken = response.accessToken
        self.refreshToken = response.refreshToken ?? previous?.refreshToken
        self.issuedAt = now
        self.expiresAt = now.addingTimeInterval(lifetime)
    }

    public func isExpired(at date: Date = .now) -> Bool {
        date >= expiresAt
    }

    public func shouldProactivelyRefresh(at date: Date = .now) -> Bool {
        let lifetime = expiresAt.timeIntervalSince(issuedAt)
        guard lifetime > 0 else { return true }
        let threshold = issuedAt.addingTimeInterval(lifetime * Self.proactiveRefreshFraction)
        return date >= threshold
    }
}
