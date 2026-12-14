import Foundation

/// Encodes OAuth 2 form fields as `application/x-www-form-urlencoded` UTF-8 bytes.
public enum OAuthFormEncoder {
    public static func encode(_ fields: [(String, String)]) -> Data {
        var components = URLComponents()
        components.queryItems = fields.map { URLQueryItem(name: $0.0, value: $0.1) }
        let encoded = components.percentEncodedQuery ?? ""
        return Data(encoded.utf8)
    }
}
