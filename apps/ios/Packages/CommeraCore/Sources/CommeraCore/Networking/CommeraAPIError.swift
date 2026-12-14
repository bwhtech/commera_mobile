import Foundation

/// Typed client errors raised by `CommeraAPIClient`.
public enum CommeraAPIError: Error, Sendable, Equatable {
    case invalidURL
    case unauthorized
    case serverErrors(statusCode: Int, errors: [CommeraErrorItem])
    case unexpectedStatusCode(Int)
    case decodingFailed(String)
    case encodingFailed(String)

    /// First human-readable message suitable for an alert or toast.
    public var userMessage: String {
        switch self {
        case .invalidURL:
            "The store address is not valid."
        case .unauthorized:
            "Your session expired. Sign in to the store again."
        case .serverErrors(let statusCode, let errors):
            errors.first?.message ?? "The store returned HTTP \(statusCode)."
        case .unexpectedStatusCode(let statusCode):
            "The store returned HTTP \(statusCode)."
        case .decodingFailed:
            "The store sent a response this app could not read."
        case .encodingFailed:
            "This request could not be prepared."
        }
    }
}
