import Foundation

/// Turns Frappe Sales Order names into the short `#1048` style numbers the prototype shows.
enum OrderNumberFormatter {
    static func displayNumber(for name: String) -> String {
        if name.allSatisfy(\.isNumber) {
            return "#\(name)"
        }
        let trailingDigits = String(name.reversed().prefix { $0.isNumber }.reversed())
        guard !trailingDigits.isEmpty, let number = Int(trailingDigits) else {
            return "#\(name)"
        }
        return "#\(number)"
    }
}
