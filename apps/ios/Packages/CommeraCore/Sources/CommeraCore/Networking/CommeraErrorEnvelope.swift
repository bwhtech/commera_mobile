import Foundation

/// Standard Frappe `/api/v2/method/...` error wire envelope: `{ "errors": [{ "type": "...", "message": "..." }] }`.
public struct CommeraErrorEnvelope: Codable, Sendable, Equatable {
    public let errors: [CommeraErrorItem]

    public init(errors: [CommeraErrorItem]) {
        self.errors = errors
    }
}
