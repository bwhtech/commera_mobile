import Foundation

/// Classifies OAuth exchange failures so transient outages never wipe valid local sessions.
public enum OAuthExchangeError: Error, Sendable, Equatable {
    /// Site explicitly rejected the grant (e.g. HTTP 4xx `invalid_grant`, revoked client, or no refresh token).
    case rejected(reason: String)
    /// Site returned HTTP 5xx or could not be reached; keep existing tokens and retry later.
    case transient(statusCode: Int?)
}
