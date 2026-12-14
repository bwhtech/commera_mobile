import Foundation
import Synchronization

/// Captures requests sent through a stubbed `URLSession` and replies with a canned response.
final class StubURLProtocol: URLProtocol {
    struct CapturedRequest: Sendable {
        let url: URL?
        let method: String?
        let headers: [String: String]
        let body: Data?
    }

    struct StubResponse: Sendable {
        let statusCode: Int
        let body: Data
    }

    private static let state = Mutex<(responses: [StubResponse], captured: [CapturedRequest])>(([], []))

    static func reset(responses: [StubResponse]) {
        state.withLock { $0 = (responses, []) }
    }

    static var capturedRequests: [CapturedRequest] {
        state.withLock { $0.captured }
    }

    static func makeSession() -> URLSession {
        let configuration = URLSessionConfiguration.ephemeral
        configuration.protocolClasses = [StubURLProtocol.self]
        return URLSession(configuration: configuration)
    }

    override class func canInit(with request: URLRequest) -> Bool { true }

    override class func canonicalRequest(for request: URLRequest) -> URLRequest { request }

    override func startLoading() {
        let body = request.httpBody ?? request.httpBodyStream.map(Self.readStream)
        let captured = CapturedRequest(
            url: request.url,
            method: request.httpMethod,
            headers: request.allHTTPHeaderFields ?? [:],
            body: body
        )
        let response = Self.state.withLock { state -> StubResponse in
            state.captured.append(captured)
            return state.responses.isEmpty ? StubResponse(statusCode: 500, body: Data()) : state.responses.removeFirst()
        }

        guard let url = request.url,
              let httpResponse = HTTPURLResponse(url: url, statusCode: response.statusCode, httpVersion: nil, headerFields: nil) else {
            client?.urlProtocol(self, didFailWithError: URLError(.badURL))
            return
        }
        client?.urlProtocol(self, didReceive: httpResponse, cacheStoragePolicy: .notAllowed)
        client?.urlProtocol(self, didLoad: response.body)
        client?.urlProtocolDidFinishLoading(self)
    }

    override func stopLoading() {}

    private static func readStream(_ stream: InputStream) -> Data {
        stream.open()
        defer { stream.close() }
        var data = Data()
        var buffer = [UInt8](repeating: 0, count: 1024)
        while stream.hasBytesAvailable {
            let count = stream.read(&buffer, maxLength: buffer.count)
            guard count > 0 else { break }
            data.append(buffer, count: count)
        }
        return data
    }
}
