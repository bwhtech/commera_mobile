import CommeraCore
import SwiftUI
import WidgetKit

@main
struct SalesWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "SalesWidget", provider: SalesProvider()) { entry in
            SalesWidgetView(snapshot: entry.snapshot)
        }
        .configurationDisplayName("Today's sales")
        .description("Today's sales and orders to ship")
        .supportedFamilies([.systemSmall])
    }
}

struct SalesEntry: TimelineEntry {
    let date: Date
    let snapshot: SalesSnapshot?
}

/// Shows what the app last loaded, then clears at midnight so yesterday's sales never read as today's.
struct SalesProvider: TimelineProvider {
    private static let sample = SalesSnapshot(salesToday: 2891.29, currency: "USD", ordersToShip: 6)

    func placeholder(in context: Context) -> SalesEntry {
        SalesEntry(date: .now, snapshot: Self.sample)
    }

    func getSnapshot(in context: Context, completion: @escaping (SalesEntry) -> Void) {
        completion(SalesEntry(date: .now, snapshot: context.isPreview ? Self.sample : todaysSnapshot()))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<SalesEntry>) -> Void) {
        let tomorrow = Calendar.current.startOfDay(for: .now.addingTimeInterval(86_400))
        completion(Timeline(
            entries: [SalesEntry(date: .now, snapshot: todaysSnapshot()), SalesEntry(date: tomorrow, snapshot: nil)],
            policy: .never
        ))
    }

    private func todaysSnapshot() -> SalesSnapshot? {
        SalesSnapshot.load().flatMap { Calendar.current.isDateInToday($0.updatedAt) ? $0 : nil }
    }
}

struct SalesWidgetView: View {
    let snapshot: SalesSnapshot?

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            if let snapshot {
                Text("Sales today")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                Text(snapshot.salesToday, format: .currency(code: snapshot.currency))
                    .font(.title2.bold())
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
                Text("^[\(snapshot.ordersToShip) order](inflect: true) to ship")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(Color(.widgetHot))
                    .padding(.top, 4)
                Spacer(minLength: 0)
                Text("As of \(snapshot.updatedAt, format: .dateTime.hour().minute())")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            } else {
                Text("Open Commera to see today's sales")
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .containerBackground(Color(.widgetPaper), for: .widget)
    }
}

#Preview(as: .systemSmall) {
    SalesWidget()
} timeline: {
    SalesEntry(date: .now, snapshot: SalesSnapshot(salesToday: 2891.29, currency: "USD", ordersToShip: 6))
    SalesEntry(date: .now, snapshot: nil)
}
