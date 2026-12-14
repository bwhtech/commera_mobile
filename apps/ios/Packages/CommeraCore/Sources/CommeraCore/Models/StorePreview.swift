import Foundation

/// Storefront preview link returned by `home.get_home`.
public struct StorePreview: Codable, Sendable, Equatable {
    public let url: String

    public init(url: String) {
        self.url = url
    }
}
