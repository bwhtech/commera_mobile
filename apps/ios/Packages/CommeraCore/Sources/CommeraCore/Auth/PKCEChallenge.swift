import CryptoKit
import Foundation

/// RFC 7636 PKCE verifier and S256 challenge pair for public native OAuth clients.
public struct PKCEChallenge: Sendable, Equatable {
    public let codeVerifier: String
    public let codeChallenge: String

    public init(codeVerifier: String) {
        self.codeVerifier = codeVerifier
        let digest = SHA256.hash(data: Data(codeVerifier.utf8))
        self.codeChallenge = Self.base64URLEncode(Data(digest))
    }

    public static func generate(byteCount: Int = 32) -> PKCEChallenge {
        var bytes = [UInt8](repeating: 0, count: max(byteCount, 32))
        for index in bytes.indices {
            bytes[index] = UInt8.random(in: .min ... .max)
        }
        return PKCEChallenge(codeVerifier: base64URLEncode(Data(bytes)))
    }

    private static func base64URLEncode(_ data: Data) -> String {
        data.base64EncodedString()
            .replacing("+", with: "-")
            .replacing("/", with: "_")
            .replacing("=", with: "")
    }
}
