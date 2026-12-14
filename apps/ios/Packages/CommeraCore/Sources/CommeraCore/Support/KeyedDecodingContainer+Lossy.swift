import Foundation

/// Tolerant decoding for Frappe payloads, where names may be autoincrement integers, quantities arrive
/// as floats, flags arrive as `0`/`1`, and optional figures arrive as `null`.
extension KeyedDecodingContainer {
    func lossyString(forKey key: Key) throws -> String {
        guard let value = lossyStringIfPresent(forKey: key) else {
            throw DecodingError.keyNotFound(
                key,
                DecodingError.Context(codingPath: codingPath, debugDescription: "Missing string-like value for \(key.stringValue).")
            )
        }
        return value
    }

    func lossyStringIfPresent(forKey key: Key) -> String? {
        if let value = try? decodeIfPresent(String.self, forKey: key) {
            return value
        }
        if let value = try? decodeIfPresent(Int.self, forKey: key) {
            return String(value)
        }
        if let value = try? decodeIfPresent(Double.self, forKey: key) {
            return value.rounded() == value ? String(Int(value)) : String(value)
        }
        return nil
    }

    /// Non-empty string or `nil`.
    func lossyNonEmptyString(forKey key: Key) -> String? {
        guard let value = lossyStringIfPresent(forKey: key)?.trimmingCharacters(in: .whitespacesAndNewlines),
              !value.isEmpty else {
            return nil
        }
        return value
    }

    func lossyDoubleIfPresent(forKey key: Key) -> Double? {
        if let value = try? decodeIfPresent(Double.self, forKey: key) {
            return value
        }
        if let value = try? decodeIfPresent(String.self, forKey: key) {
            return Double(value)
        }
        if let value = try? decodeIfPresent(Bool.self, forKey: key) {
            return value ? 1 : 0
        }
        return nil
    }

    func lossyDouble(forKey key: Key, default defaultValue: Double = 0) -> Double {
        lossyDoubleIfPresent(forKey: key) ?? defaultValue
    }

    func lossyInt(forKey key: Key, default defaultValue: Int = 0) -> Int {
        guard let value = lossyDoubleIfPresent(forKey: key), value.isFinite else {
            return defaultValue
        }
        return Int(value.rounded())
    }

    func lossyBool(forKey key: Key, default defaultValue: Bool = false) -> Bool {
        if let value = try? decodeIfPresent(Bool.self, forKey: key) {
            return value
        }
        if let value = try? decodeIfPresent(Double.self, forKey: key) {
            return value != 0
        }
        if let value = try? decodeIfPresent(String.self, forKey: key) {
            return ["1", "true", "yes"].contains(value.lowercased())
        }
        return defaultValue
    }

    func lossyStringArray(forKey key: Key) -> [String] {
        guard let values = try? decodeIfPresent([CommeraJSONValue].self, forKey: key) else {
            return []
        }
        return values.compactMap(\.stringValue)
    }
}
