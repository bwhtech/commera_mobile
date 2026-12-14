import Foundation

/// Single error entry inside a Frappe v2 error response.
public struct CommeraErrorItem: Codable, Sendable, Equatable {
    public let type: String
    public let message: String

    public init(type: String, message: String) {
        self.type = type
        self.message = message
    }
}
