import Foundation

/// Next payout card from the prototype Menu and Payout sheet.
public struct PayoutSummary: Codable, Sendable, Equatable, Hashable {
    public let amount: Double
    public let currency: String
    public let scheduledDateLabel: String
    public let bankSummary: String

    public init(amount: Double, currency: String, scheduledDateLabel: String, bankSummary: String) {
        self.amount = amount
        self.currency = currency
        self.scheduledDateLabel = scheduledDateLabel
        self.bankSummary = bankSummary
    }

    enum CodingKeys: String, CodingKey {
        case amount
        case currency
        case scheduledDateLabel = "scheduled_date_label"
        case bankSummary = "bank_summary"
    }

    /// Prototype payout: $2,840.00 on Dec 16 to the account ending 2490.
    public static let demo = PayoutSummary(
        amount: 2840,
        currency: "USD",
        scheduledDateLabel: "Dec 16",
        bankSummary: "Bank account ending in 2490"
    )
}
