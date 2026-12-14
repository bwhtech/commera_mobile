import Foundation

/// Fallback hex swatch palette for live Frappe stores when `catalog.get_pricing_rows` omits
/// explicit hex swatch metadata, ensuring colour pills and variant dots match the prototype.
public enum CatalogSwatchPalette {
    private static let namedSwatches: [String: String] = [
        "tomato": "#E04428",
        "onyx": "#1C1C1E",
        "cream": "#EFE6D5",
        "sand": "#D6C5AE",
        "white": "#F7F7F5",
        "jade": "#5FA58E",
        "seafoam": "#84BFB1",
        "sky": "#9CC4E4",
        "tangerine": "#E86A33",
        "cobalt": "#2B59C3",
        "slate": "#5B6470",
        "terracotta": "#C86446",
        "sage": "#8FA68B",
        "black": "#1A1A1A",
        "charcoal": "#36383B",
        "ivory": "#F5F1E6",
        "beige": "#D8C8B0",
        "navy": "#1F355E",
        "olive": "#6B7344",
        "red": "#D63B2F",
        "blue": "#2D6CDF",
        "green": "#2E8B57",
        "yellow": "#E5B43C",
        "orange": "#F57519",
        "pink": "#E38DA3",
        "brown": "#7A5236",
        "gray": "#8E8E93",
        "grey": "#8E8E93"
    ]

    public static func hex(for optionLabel: String?) -> String? {
        guard let optionLabel else { return nil }
        let normalized = optionLabel
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .lowercased()
        guard !normalized.isEmpty else { return nil }
        if let exact = namedSwatches[normalized] {
            return exact
        }
        return namedSwatches.first { normalized.contains($0.key) }?.value
    }
}
