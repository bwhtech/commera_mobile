import CommeraCore

/// Reject late requests from views being dismissed after the last store signs out.
nonisolated struct SignedOutClient: CommeraAPIClientProtocol {
    func request<Payload: Decodable & Sendable>(
        _ endpoint: CommeraEndpoint, as type: Payload.Type
    ) async throws -> Payload {
        throw CommeraAPIError.unauthorized
    }

    func post<Body: Encodable & Sendable, Payload: Decodable & Sendable>(
        _ endpoint: CommeraEndpoint, body: Body, as type: Payload.Type
    ) async throws -> Payload {
        throw CommeraAPIError.unauthorized
    }
}
