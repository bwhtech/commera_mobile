import Foundation

/// Sendable, Codable JSON value used to build `POST` request bodies under Swift 6 strict concurrency
/// (a type-safe replacement for `[String: Any]`) and to decode loosely typed Frappe responses.
public enum CommeraJSONValue: Codable, Sendable, Equatable, Hashable {
    case null
    case bool(Bool)
    case int(Int)
    case double(Double)
    case string(String)
    case array([CommeraJSONValue])
    case object([String: CommeraJSONValue])

    public init(from decoder: Decoder) throws {
        let container = try decoder.singleValueContainer()
        if container.decodeNil() {
            self = .null
        } else if let value = try? container.decode(Bool.self) {
            self = .bool(value)
        } else if let value = try? container.decode(Int.self) {
            self = .int(value)
        } else if let value = try? container.decode(Double.self) {
            self = .double(value)
        } else if let value = try? container.decode(String.self) {
            self = .string(value)
        } else if let value = try? container.decode([CommeraJSONValue].self) {
            self = .array(value)
        } else if let value = try? container.decode([String: CommeraJSONValue].self) {
            self = .object(value)
        } else {
            throw DecodingError.dataCorruptedError(in: container, debugDescription: "Unsupported JSON value.")
        }
    }

    public func encode(to encoder: Encoder) throws {
        var container = encoder.singleValueContainer()
        switch self {
        case .null: try container.encodeNil()
        case .bool(let value): try container.encode(value)
        case .int(let value): try container.encode(value)
        case .double(let value): try container.encode(value)
        case .string(let value): try container.encode(value)
        case .array(let value): try container.encode(value)
        case .object(let value): try container.encode(value)
        }
    }

    /// String payload for `.string`, or the textual form of a number.
    public var stringValue: String? {
        switch self {
        case .string(let value): value
        case .int(let value): String(value)
        case .double(let value): String(value)
        default: nil
        }
    }

    /// Numeric payload for `.int`, `.double`, or a numeric `.string`.
    public var doubleValue: Double? {
        switch self {
        case .int(let value): Double(value)
        case .double(let value): value
        case .string(let value): Double(value)
        default: nil
        }
    }

    public subscript(key: String) -> CommeraJSONValue? {
        if case .object(let object) = self {
            return object[key]
        }
        return nil
    }
}

extension CommeraJSONValue: ExpressibleByNilLiteral {
    public init(nilLiteral: ()) { self = .null }
}

extension CommeraJSONValue: ExpressibleByBooleanLiteral {
    public init(booleanLiteral value: Bool) { self = .bool(value) }
}

extension CommeraJSONValue: ExpressibleByIntegerLiteral {
    public init(integerLiteral value: Int) { self = .int(value) }
}

extension CommeraJSONValue: ExpressibleByFloatLiteral {
    public init(floatLiteral value: Double) { self = .double(value) }
}

extension CommeraJSONValue: ExpressibleByStringLiteral {
    public init(stringLiteral value: String) { self = .string(value) }
}

extension CommeraJSONValue: ExpressibleByArrayLiteral {
    public init(arrayLiteral elements: CommeraJSONValue...) { self = .array(elements) }
}

extension CommeraJSONValue: ExpressibleByDictionaryLiteral {
    public init(dictionaryLiteral elements: (String, CommeraJSONValue)...) {
        self = .object(Dictionary(elements) { _, last in last })
    }
}
