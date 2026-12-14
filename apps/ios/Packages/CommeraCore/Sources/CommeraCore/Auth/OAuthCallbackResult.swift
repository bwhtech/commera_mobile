import Foundation

/// Validated result of a Frappe OAuth 2 browser redirect callback.
public enum OAuthCallbackResult: Sendable, Equatable {
    case authorized(code: String)
    case denied(error: String, description: String?)
    case invalidCallback
    case stateMismatch
    case missingCode

    /// Parses a custom-scheme redirect URL against the expected `scheme://oauth` prefix and CSRF state.
    public static func parse(
        callbackURL: URL,
        expectedRedirectURI: String,
        expectedState: String
    ) -> OAuthCallbackResult {
        let raw = callbackURL.absoluteString
        let withoutFragment = raw.split(separator: "#", maxSplits: 1, omittingEmptySubsequences: false).first.map(String.init) ?? raw
        let parts = withoutFragment.split(separator: "?", maxSplits: 1, omittingEmptySubsequences: false)
        let base = parts.first.map(String.init) ?? ""

        guard base == expectedRedirectURI || base == "\(expectedRedirectURI)/" else {
            return .invalidCallback
        }

        let queryItems = URLComponents(string: withoutFragment)?.queryItems ?? []
        let query = Dictionary(uniqueKeysWithValues: queryItems.compactMap { item in
            item.value.map { (item.name, $0) }
        })

        let returnedState = query["state"]

        // Frappe's deny redirect may omit `state`; accept either nil or a matching state on error.
        if let error = query["error"] {
            if returnedState == nil || returnedState == expectedState {
                return .denied(error: error, description: query["error_description"])
            }
            return .stateMismatch
        }

        guard returnedState == expectedState else {
            return .stateMismatch
        }

        guard let code = query["code"], !code.isEmpty else {
            return .missingCode
        }

        return .authorized(code: code)
    }
}
