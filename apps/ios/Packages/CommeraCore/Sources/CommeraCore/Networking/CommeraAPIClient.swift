import Foundation

/// Default `URLSession`-backed Commera v2 Admin API client.
/// Scopes Authorization headers strictly to the configured store's exact origin,
/// supports both Frappe OAuth 2 Bearer tokens (with proactive refresh + single 401 retry)
/// and Frappe API Key/Secret pairs.
public actor CommeraAPIClient: CommeraAPIClientProtocol {
    private let configuration: CommeraClientConfiguration
    private let session: URLSession
    private let tokenStore: (any TokenStoreProtocol)?
    private let credentialStore: (any SiteCredentialStoreProtocol)?
    private let oauthConfiguration: FrappeOAuthConfiguration?
    private let oauthClient: FrappeOAuthClient?
    private let saved: SavedResponses?
    private let savedOnly: Bool
    private let onReachable: @Sendable (Bool) -> Void
    private let decoder: JSONDecoder
    private let encoder: JSONEncoder

    public init(
        configuration: CommeraClientConfiguration,
        session: URLSession = .shared,
        tokenStore: (any TokenStoreProtocol)? = nil,
        credentialStore: (any SiteCredentialStoreProtocol)? = nil,
        oauthConfiguration: FrappeOAuthConfiguration? = nil,
        oauthClient: FrappeOAuthClient? = nil,
        saved: SavedResponses? = nil,
        savedOnly: Bool = false,
        onReachable: @escaping @Sendable (Bool) -> Void = { _ in }
    ) {
        self.configuration = configuration
        self.session = session
        self.tokenStore = tokenStore
        self.credentialStore = credentialStore
        self.oauthConfiguration = oauthConfiguration
        self.oauthClient = oauthClient
        self.saved = saved
        self.savedOnly = savedOnly
        self.onReachable = onReachable
        if !savedOnly { saved?.open(for: configuration.siteOrigin) }
        self.decoder = JSONDecoder()
        self.encoder = JSONEncoder()
    }

    public func request<Payload: Decodable & Sendable>(
        _ endpoint: CommeraEndpoint,
        as type: Payload.Type
    ) async throws -> Payload {
        try await performRequest(endpoint, method: endpoint.httpMethod, body: nil, as: type, allowUnauthorizedRetry: true)
    }

    public func post<Body: Encodable & Sendable, Payload: Decodable & Sendable>(
        _ endpoint: CommeraEndpoint,
        body: Body,
        as type: Payload.Type
    ) async throws -> Payload {
        let bodyData: Data
        do {
            bodyData = try encoder.encode(body)
        } catch {
            throw CommeraAPIError.encodingFailed(error.localizedDescription)
        }
        return try await performRequest(endpoint, method: "POST", body: bodyData, as: type, allowUnauthorizedRetry: true)
    }

    private func performRequest<Payload: Decodable & Sendable>(
        _ endpoint: CommeraEndpoint,
        method: String,
        body: Data?,
        as type: Payload.Type,
        allowUnauthorizedRetry: Bool
    ) async throws -> Payload {
        guard let url = endpoint.url(relativeTo: configuration.baseURL) else {
            throw CommeraAPIError.invalidURL
        }

        if savedOnly {
            guard method == "GET", let data = saved?.data(for: url) else {
                throw CommeraAPIError.unexpectedStatusCode(504)
            }
            return try decode(type, from: data)
        }

        var urlRequest = URLRequest(url: url)
        urlRequest.httpMethod = method
        urlRequest.setValue("application/json", forHTTPHeaderField: "Accept")
        if let body {
            urlRequest.httpBody = body
            urlRequest.setValue("application/json", forHTTPHeaderField: "Content-Type")
        }

        if configuration.matchesOrigin(of: url),
           let authHeader = try await resolvedAuthorizationHeader() {
            urlRequest.setValue(authHeader, forHTTPHeaderField: "Authorization")
        }

        let data: Data
        let response: URLResponse
        do {
            (data, response) = try await session.data(for: urlRequest)
            onReachable(true)
        } catch let error as URLError where error.code != .cancelled {
            onReachable(false)
            throw CommeraAPIError.offline
        }

        guard let httpResponse = response as? HTTPURLResponse else {
            throw CommeraAPIError.unexpectedStatusCode(-1)
        }

        if httpResponse.statusCode == 401 {
            if allowUnauthorizedRetry,
               let oauthClient,
               let oauthConfiguration,
               (try? await oauthClient.refreshTokens(for: oauthConfiguration)) != nil {
                return try await performRequest(endpoint, method: method, body: body, as: type, allowUnauthorizedRetry: false)
            }
            saved?.removeAll(for: configuration.siteOrigin)
            throw CommeraAPIError.unauthorized
        }
        if httpResponse.statusCode == 403 { saved?.remove(url) }

        guard (200 ..< 300).contains(httpResponse.statusCode) else {
            if let errorEnvelope = try? decoder.decode(CommeraErrorEnvelope.self, from: data) {
                throw CommeraAPIError.serverErrors(
                    statusCode: httpResponse.statusCode,
                    errors: errorEnvelope.errors
                )
            }
            throw CommeraAPIError.unexpectedStatusCode(httpResponse.statusCode)
        }

        let payload = try decode(type, from: data)
        if method == "GET" { saved?.save(data, for: url) }
        return payload
    }

    private func decode<Payload: Decodable & Sendable>(_ type: Payload.Type, from data: Data) throws -> Payload {
        do {
            return try decoder.decode(CommeraEnvelope<Payload>.self, from: data).data
        } catch {
            throw CommeraAPIError.decodingFailed(error.localizedDescription)
        }
    }

    /// Authorization header value for same-origin requests made outside this client (e.g. authenticated
    /// `/files/...` image loads), applying the same proactive OAuth refresh as API calls.
    public func authorizationHeaderValue() async -> String? {
        try? await resolvedAuthorizationHeader()
    }

    private func resolvedAuthorizationHeader() async throws -> String? {
        if let credentialStore,
           let credential = try await credentialStore.credential(for: configuration.siteOrigin) {
            switch credential {
            case .apiToken:
                return credential.authorizationHeaderValue
            case .oauth(let tokens):
                if let oauthClient, let oauthConfiguration, tokens.shouldProactivelyRefresh() {
                    if let refreshedToken = try? await oauthClient.validAccessToken(for: oauthConfiguration) {
                        return "Bearer \(refreshedToken)"
                    }
                }
                return credential.authorizationHeaderValue
            }
        }

        if let oauthClient, let oauthConfiguration {
            if let accessToken = try? await oauthClient.validAccessToken(for: oauthConfiguration) {
                return "Bearer \(accessToken)"
            }
        }

        if let tokens = try await tokenStore?.tokens(for: configuration.siteOrigin) {
            return "Bearer \(tokens.accessToken)"
        }

        return nil
    }
}
