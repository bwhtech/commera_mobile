import Foundation

/// Semantic tone for listing and SKU stock notes (prototype `tone-bad` / `tone-warn` / plain / draft).
public enum ProductStockTone: String, Sendable, Equatable, Hashable {
    case normal
    case warning
    case critical
    case draft
}
