import CommeraCore
import Foundation

actor MockOAuthTransport: OAuthHTTPTransportProtocol {
    private var responses: [(statusCode: Int, data: Data)]
    private(set) var recordedRequests: [(url: URL, fields: [(String, String)])] = []

    init(responses: [(statusCode: Int, data: Data)]) {
        self.responses = responses
    }

    func postForm(to url: URL, fields: [(String, String)]) async throws -> (statusCode: Int, data: Data) {
        recordedRequests.append((url: url, fields: fields))
        if responses.isEmpty {
            throw OAuthExchangeError.transient(statusCode: nil)
        }
        return responses.removeFirst()
    }
}
