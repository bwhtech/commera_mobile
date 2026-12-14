import SwiftUI

/// Parses 6-digit hex strings from API/token payloads into SwiftUI `Color` values without UIKit.
enum ColorHexParser {
    static func color(from hex: String?) -> Color {
        guard let hex else { return CommeraTheme.Colors.brand }
        let cleaned = hex.trimmingCharacters(in: .whitespacesAndNewlines).replacing("#", with: "")
        guard cleaned.count == 6, let value = UInt64(cleaned, radix: 16) else {
            return CommeraTheme.Colors.brand
        }
        let red = Double((value >> 16) & 0xFF) / 255.0
        let green = Double((value >> 8) & 0xFF) / 255.0
        let blue = Double(value & 0xFF) / 255.0
        return Color(red: red, green: green, blue: blue)
    }
}
