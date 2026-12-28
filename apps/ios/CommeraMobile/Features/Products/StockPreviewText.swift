import CommeraCore
import SwiftUI

/// Live stock preview under a stepper (prototype `stockPreviewText`):
/// `New on hand: 17 in stock (12 + 5)`, `Change: +3 → 15 in stock`, or the current stock.
struct StockPreviewText: View {
    let currentStock: Int
    let mode: StockAdjustMode
    let quantity: Int

    var body: some View {
        preview
            .font(.subheadline)
            .foregroundStyle(CommeraTheme.Colors.sub)
            .frame(maxWidth: .infinity, alignment: .leading)
            .contentTransition(.numericText())
            .animation(.snappy, value: quantity)
    }

    private var preview: Text {
        let quantity = max(0, quantity)
        switch mode {
        case .add:
            let total = min(99_999, currentStock + quantity)
            return Text("New on hand: \(emphasis("\(total) in stock")) (\(currentStock) + \(quantity))")
        case .setExact:
            let difference = quantity - currentStock
            if difference == 0 {
                return Text("\(emphasis("\(currentStock) in stock")). Stock can only be increased here.")
            }
            let signed = difference > 0 ? "+\(difference)" : "\(difference)"
            return Text("Change: \(emphasis(signed)) → \(emphasis("\(quantity) in stock"))")
        }
    }

    private func emphasis(_ string: String) -> Text {
        Text(string)
            .fontWeight(.semibold)
            .foregroundStyle(CommeraTheme.Colors.ink)
    }
}

#Preview {
    VStack(alignment: .leading, spacing: 12) {
        StockPreviewText(currentStock: 12, mode: .setExact, quantity: 12)
        StockPreviewText(currentStock: 12, mode: .setExact, quantity: 15)
        StockPreviewText(currentStock: 12, mode: .add, quantity: 5)
    }
    .padding()
}
