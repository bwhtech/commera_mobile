import Foundation

/// Errors raised while normalizing or probing a Commera Frappe store URL.
public enum SiteDiscoveryError: Error, Sendable, Equatable {
    case invalidURL
    case unreachable(String)
    case serverError(Int)
}
