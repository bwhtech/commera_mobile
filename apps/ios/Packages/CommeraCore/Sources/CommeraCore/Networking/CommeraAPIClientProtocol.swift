import Foundation

/// Headless API client contract for Commera v2 merchant endpoints.
public protocol CommeraAPIClientProtocol: Sendable {
    /// Performs the endpoint with its own HTTP method and query items, decoding the `{ "data": ... }` envelope.
    func request<Payload: Decodable & Sendable>(
        _ endpoint: CommeraEndpoint,
        as type: Payload.Type
    ) async throws -> Payload

    /// Sends `body` as a JSON (`Content-Type: application/json`) `POST`, decoding the `{ "data": ... }` envelope.
    func post<Body: Encodable & Sendable, Payload: Decodable & Sendable>(
        _ endpoint: CommeraEndpoint,
        body: Body,
        as type: Payload.Type
    ) async throws -> Payload
}

extension CommeraAPIClientProtocol {
    /// Convenience `POST` taking Frappe keyword arguments as a Sendable JSON object,
    /// e.g. `["sales_order": "SAL-ORD-0001", "amount": 120.0]`.
    public func post<Payload: Decodable & Sendable>(
        _ endpoint: CommeraEndpoint,
        parameters: [String: CommeraJSONValue],
        as type: Payload.Type
    ) async throws -> Payload {
        try await post(endpoint, body: parameters, as: type)
    }
}
