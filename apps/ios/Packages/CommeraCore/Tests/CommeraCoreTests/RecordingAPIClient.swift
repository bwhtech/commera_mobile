import CommeraCore
import Foundation

/// In-memory `CommeraAPIClientProtocol` returning canned `{ "data": ... }` bodies keyed by method path,
/// and recording every POST body for assertions.
actor RecordingAPIClient: CommeraAPIClientProtocol {
    struct RecordedPost: Sendable {
        let methodPath: String
        let body: [String: CommeraJSONValue]
    }

    private var responses: [String: Data]
    private var losesNextReply = false
    private var orderAfterLostReply: Data?
    private(set) var posts: [RecordedPost] = []
    private(set) var requests: [CommeraEndpoint] = []

    init(responses: [String: Data]) {
        self.responses = responses
    }

    /// Books the next write but loses its reply, then answers `get_order` with `order`.
    func loseNextReply(order: Data? = nil) {
        losesNextReply = true
        orderAfterLostReply = order
    }

    func request<Payload: Decodable & Sendable>(_ endpoint: CommeraEndpoint, as type: Payload.Type) async throws -> Payload {
        requests.append(endpoint)
        return try decode(endpoint, as: type)
    }

    func post<Body: Encodable & Sendable, Payload: Decodable & Sendable>(
        _ endpoint: CommeraEndpoint,
        body: Body,
        as type: Payload.Type
    ) async throws -> Payload {
        let data = try JSONEncoder().encode(body)
        let object = try JSONDecoder().decode([String: CommeraJSONValue].self, from: data)
        posts.append(RecordedPost(methodPath: endpoint.methodPath, body: object))
        if losesNextReply {
            losesNextReply = false
            if let orderAfterLostReply { responses["orders.get_order"] = orderAfterLostReply }
            throw CommeraAPIError.offline
        }
        return try decode(endpoint, as: type)
    }

    private func decode<Payload: Decodable & Sendable>(_ endpoint: CommeraEndpoint, as type: Payload.Type) throws -> Payload {
        guard let data = responses[endpoint.methodPath] else {
            throw CommeraAPIError.unexpectedStatusCode(404)
        }
        return try JSONDecoder().decode(CommeraEnvelope<Payload>.self, from: data).data
    }
}
