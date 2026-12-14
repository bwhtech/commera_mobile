import Foundation

/// Standard Frappe `/api/v2/method/...` success wire envelope: `{ "data": <payload> }`.
public struct CommeraEnvelope<Payload: Decodable & Sendable>: Decodable, Sendable {
    public let data: Payload

    public init(data: Payload) {
        self.data = data
    }
}
