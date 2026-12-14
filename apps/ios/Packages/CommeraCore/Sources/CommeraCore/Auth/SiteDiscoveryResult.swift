import Foundation

/// Output of probing a Commera Frappe site before authentication.
public struct SiteDiscoveryResult: Sendable, Equatable {
    public let siteURL: URL
    public let siteOrigin: String
    public let hostDisplay: String
    public let discoveredClientID: String?
    public let discoveredStoreName: String?

    public init(
        siteURL: URL,
        siteOrigin: String,
        hostDisplay: String,
        discoveredClientID: String?,
        discoveredStoreName: String?
    ) {
        self.siteURL = siteURL
        self.siteOrigin = siteOrigin
        self.hostDisplay = hostDisplay
        self.discoveredClientID = discoveredClientID
        self.discoveredStoreName = discoveredStoreName
    }
}
