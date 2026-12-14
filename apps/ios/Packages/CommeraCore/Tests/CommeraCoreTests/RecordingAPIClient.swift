import CommeraCore
import Foundation

/// In-memory `CommeraAPIClientProtocol` returning canned `{ "data": ... }` bodies keyed by method path,
/// and recording every POST body for assertions.
actor RecordingAPIClient: CommeraAPIClientProtocol {
    struct RecordedPost: Sendable {
        let methodPath: String
        let body: [String: CommeraJSONValue]
    }

    private let responses: [String: Data]
    private(set) var posts: [RecordedPost] = []
    private(set) var requests: [CommeraEndpoint] = []

    init(responses: [String: Data]) {
        self.responses = responses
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
        return try decode(endpoint, as: type)
    }

    private func decode<Payload: Decodable & Sendable>(_ endpoint: CommeraEndpoint, as type: Payload.Type) throws -> Payload {
        guard let data = responses[endpoint.methodPath] else {
            throw CommeraAPIError.unexpectedStatusCode(404)
        }
        return try JSONDecoder().decode(CommeraEnvelope<Payload>.self, from: data).data
    }
}
