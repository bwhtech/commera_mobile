import Foundation

/// `{ "key": ..., "label": ... }` pair used by Commera for order `state` and `payment_state`.
public struct AdminStateLabel: Codable, Sendable, Equatable, Hashable {
    public let key: String
    public let label: String

    public init(key: String, label: String) {
        self.key = key
        self.label = label
    }

    public var fulfilmentLabel: String {
        label == "To fulfil" ? OrderTabFilter.toShip.title : label
    }
}
