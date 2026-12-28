import SwiftUI

/// Centralized Original visual direction design constants matching `packages/contracts/tokens/design-tokens.json`.
enum CommeraTheme {
    enum Colors {
        static let paper = Color(.commeraPaper)
        static let surface = Color(.commeraSurface)
        static let light = Color(.commeraLight)
        static let ink = Color(.commeraInk)
        static let sub = Color(.commeraSub)
        static let line = Color(.commeraLine)
        static let brand = Color(.commeraBrand)
        static let hot = Color(.commeraHot)
        static let swipeAction = Color(red: 0.725, green: 0.298, blue: 0.027)
        static let tint = Color(.commeraTint)
        static let good = Color(.commeraGood)
        static let mint = Color(.commeraMint)
        static let warn = Color(.commeraWarn)
        static let yellow = Color(.commeraYellow)
        static let bad = Color(.commeraBad)
        static let rose = Color(.commeraRose)
        static let cool = Color(.commeraCool)
        static let ice = Color(.commeraIce)
    }

    enum Radii {
        static let badge: Double = 10
        static let control: Double = 12
        static let card: Double = 18
        static let pill: Double = 999
    }

    enum Spacing {
        static let xs: Double = 4
        static let sm: Double = 8
        static let md: Double = 12
        static let lg: Double = 16
        static let xl: Double = 20
    }
}
