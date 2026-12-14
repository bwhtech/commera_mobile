import Foundation

/// Parses the date and datetime strings Frappe's JSON handler emits (`2026-12-10`,
/// `2026-12-10 09:38:12.123456`, `2026-12-10T09:38:12`) as wall-clock times in the device time zone,
/// and produces the relative labels the Original prototype shows ("Today", "Yesterday", "Dec 10").
public enum CommeraDateParser {
    public static func parse(_ rawValue: String?, calendar: Calendar = .current) -> Date? {
        guard let rawValue = rawValue?.trimmingCharacters(in: .whitespacesAndNewlines), rawValue.count >= 10 else {
            return nil
        }

        let datePart = rawValue.prefix(10).split(separator: "-").compactMap { Int($0) }
        guard datePart.count == 3 else { return nil }

        var components = DateComponents(year: datePart[0], month: datePart[1], day: datePart[2])

        let remainder = rawValue.dropFirst(10).trimmingCharacters(in: CharacterSet(charactersIn: " T"))
        if !remainder.isEmpty {
            let timePart = remainder.prefix { $0.isNumber || $0 == ":" || $0 == "." }
            let pieces = timePart.split(separator: ":")
            if pieces.count >= 2 {
                components.hour = Int(pieces[0])
                components.minute = Int(pieces[1])
                if pieces.count >= 3 {
                    components.second = Int(Double(pieces[2]) ?? 0)
                }
            }
        }

        return calendar.date(from: components)
    }

    /// "Today", "Yesterday", or an abbreviated month and day such as "Dec 10".
    public static func dayGroupLabel(for date: Date?, now: Date = .now, calendar: Calendar = .current) -> String {
        guard let date else { return "Earlier" }
        if calendar.isDate(date, inSameDayAs: now) {
            return "Today"
        }
        if let yesterday = calendar.date(byAdding: .day, value: -1, to: now),
           calendar.isDate(date, inSameDayAs: yesterday) {
            return "Yesterday"
        }
        if calendar.isDate(date, equalTo: now, toGranularity: .year) {
            return date.formatted(.dateTime.month(.abbreviated).day())
        }
        return date.formatted(.dateTime.month(.abbreviated).day().year())
    }

    /// Short time such as "9:38 AM".
    public static func timeLabel(for date: Date) -> String {
        date.formatted(date: .omitted, time: .shortened)
    }
}
