import Foundation

/// Default `URLSession` transport with bounded 8-second timeouts matching Frappe Raven's boot policy.
public struct URLSessionOAuthTransport: OAuthHTTPTransportProtocol {
    private let session: URLSession
    private let timeoutInterval: TimeInterval

    public init(session: URLSession = .shared, timeoutInterval: TimeInterval = 8) {
        self.session = session
        self.timeoutInterval = timeoutInterval
    }

    public func postForm(to url: URL, fields: [(String, String)]) async throws -> (statusCode: Int, data: Data) {
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.timeoutInterval = timeoutInterval
        request.setValue("application/x-www-form-urlencoded", forHTTPHeaderField: "Content-Type")
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        request.httpBody = OAuthFormEncoder.encode(fields)

        let (data, response) = try await session.data(for: request)
        guard let httpResponse = response as? HTTPURLResponse else {
            throw OAuthExchangeError.transient(statusCode: nil)
        }
        return (httpResponse.statusCode, data)
    }
}
