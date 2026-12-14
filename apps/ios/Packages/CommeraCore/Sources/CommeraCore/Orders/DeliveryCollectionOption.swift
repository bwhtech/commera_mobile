import Foundation

/// COD payment collection outcome passed to `fulfilment.mark_package_delivered`.
public enum DeliveryCollectionOption: String, Sendable, Equatable, Hashable, CaseIterable, Identifiable {
    case cash
    case upi
    case notCollected = "no"

    public var id: String { rawValue }

    public var title: String {
        switch self {
        case .cash: "Collected in cash"
        case .upi: "Collected via UPI"
        case .notCollected: "Not collected yet"
        }
    }

    public var recordsPayment: Bool {
        self != .notCollected
    }
}
