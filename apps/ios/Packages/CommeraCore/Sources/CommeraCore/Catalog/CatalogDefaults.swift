import Foundation

/// Placeholder attribute values Commera writes for products without a real option or size axis
/// (`catalog.DEFAULT_OPTION_VALUE`, `catalog.DEFAULT_SIZE_VALUE`). They are never shown to owners.
enum CatalogDefaults {
    static let lowStockThreshold = 5
    static let placeholderValues: Set<String> = ["Standard", "One Size"]

    static func isPlaceholder(_ value: String) -> Bool {
        placeholderValues.contains(value)
    }

    static func displayValue(_ value: String?) -> String? {
        guard let value = value?.trimmingCharacters(in: .whitespacesAndNewlines),
              !value.isEmpty,
              !isPlaceholder(value) else {
            return nil
        }
        return value
    }
}
