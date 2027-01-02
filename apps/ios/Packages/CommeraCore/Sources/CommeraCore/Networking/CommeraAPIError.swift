import Foundation

/// Typed client errors raised by `CommeraAPIClient`.
public enum CommeraAPIError: LocalizedError, Sendable, Equatable {
    case offline
    case invalidURL
    case unauthorized
    case serverErrors(statusCode: Int, errors: [CommeraErrorItem])
    case unexpectedStatusCode(Int)
    case decodingFailed(String)
    case encodingFailed(String)

    public var errorDescription: String? { userMessage }

    /// First human-readable message suitable for an alert or toast.
    public var userMessage: String {
        switch self {
        case .offline:
            "We couldn't reach your store. Check your internet connection."
        case .invalidURL:
            "The store address is not valid."
        case .unauthorized:
            "Your session expired. Sign in to the store again."
        case .serverErrors(429, _), .unexpectedStatusCode(429):
            "Too many requests. Wait a minute and try again."
        case .serverErrors(let statusCode, let errors):
            errors.first?.message ?? "Your store had a problem (error \(statusCode)). Try again in a minute."
        case .unexpectedStatusCode(let statusCode):
            "Your store had a problem (error \(statusCode)). Try again in a minute."
        case .decodingFailed:
            "The store sent a response this app could not read."
        case .encodingFailed:
            "This request could not be prepared."
        }
    }
}
