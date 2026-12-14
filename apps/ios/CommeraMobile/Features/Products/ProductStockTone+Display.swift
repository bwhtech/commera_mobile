import CommeraCore
import SwiftUI

extension ProductStockTone {
    /// Text colour for stock notes (prototype `tone-bad`, `tone-warn`, plain).
    var textColor: Color {
        switch self {
        case .normal, .draft: CommeraTheme.Colors.sub
        case .warning: CommeraTheme.Colors.warn
        case .critical: CommeraTheme.Colors.bad
        }
    }

    /// Pill palette for grid flags such as `26 cm low`, `26 cm out` and `Draft`.
    var pillTone: StatusPillTone {
        switch self {
        case .normal, .draft: .gray
        case .warning: .gold
        case .critical: .red
        }
    }

    /// Tone for one size's stock against its low-stock level.
    static func forStock(_ stock: Int, lowStockLevel: Int) -> ProductStockTone {
        if stock <= 0 { return .critical }
        if stock <= lowStockLevel { return .warning }
        return .normal
    }
}
