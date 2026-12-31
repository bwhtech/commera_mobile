import Foundation

public extension FormatStyle where Self == FloatingPointFormatStyle<Double>.Currency {
    static func storeCurrency(_ code: String) -> Self {
        let region = switch code {
        case "INR": "en_IN"
        case "GBP": "en_GB"
        case "EUR": "de_DE"
        default: "en_US"
        }
        return Self(code: code, locale: Locale(identifier: region))
    }
}
