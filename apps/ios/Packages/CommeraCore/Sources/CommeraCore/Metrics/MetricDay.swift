import Foundation

/// One day of a metric, ready to show while the Home chart is touched.
public struct MetricDay: Codable, Sendable, Equatable {
    public let label: String
    public let value: Double?
    public let formattedValue: String

    enum CodingKeys: String, CodingKey {
        case label
        case value
        case formattedValue = "formatted_value"
    }

    public init(label: String, value: Double? = nil, formattedValue: String) {
        self.label = label
        self.value = value
        self.formattedValue = formattedValue
    }
}
