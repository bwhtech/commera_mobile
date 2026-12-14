import Foundation

/// Payment status filter from the prototype filter sheet (`All payments`, `Paid`, `Unpaid`).
public enum OrderPaymentFilter: String, Codable, Sendable, Equatable, Hashable, CaseIterable, Identifiable {
    case all
    case paid
    case unpaid

    public var id: String { rawValue }

    public var title: String {
        switch self {
        case .all: "All payments"
        case .paid: "Paid"
        case .unpaid: "Unpaid"
        }
    }

    public func matches(isPaid: Bool) -> Bool {
        switch self {
        case .all: true
        case .paid: isPaid
        case .unpaid: !isPaid
        }
    }
}
