import SwiftUI

/// Original prototype pill palettes (`.green`, `.gold`, `.blue`, `.red`, `.gray`, `.peach`).
enum StatusPillTone: String, CaseIterable, Sendable {
    case green
    case gold
    case blue
    case red
    case gray
    case peach

    var foreground: Color {
        switch self {
        case .green: CommeraTheme.Colors.good
        case .gold: CommeraTheme.Colors.warn
        case .blue: CommeraTheme.Colors.cool
        case .red: CommeraTheme.Colors.bad
        case .gray: CommeraTheme.Colors.sub
        case .peach: CommeraTheme.Colors.hot
        }
    }

    var background: Color {
        switch self {
        case .green: CommeraTheme.Colors.mint
        case .gold: CommeraTheme.Colors.yellow
        case .blue: CommeraTheme.Colors.ice
        case .red: CommeraTheme.Colors.rose
        case .gray: CommeraTheme.Colors.light
        case .peach: CommeraTheme.Colors.tint
        }
    }

    /// The prototype draws the gold dot as a hollow ring ("waiting" states).
    var usesHollowDot: Bool {
        self == .gold
    }
}
