import CommeraCore
import Foundation

extension OrderListItem {
    /// Time the order was placed; `nil` when the store only knows the day.
    var clockCaption: String? {
        if let timeLabel { return timeLabel }
        guard let placedDate, placedDate != Calendar.current.startOfDay(for: placedDate) else { return nil }
        return placedDate.formatted(date: .omitted, time: .shortened)
    }
}
