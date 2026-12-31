import SwiftUI

/// Original prototype `- [number] +` stock stepper (`.stepper`) with 44pt tap targets and a
/// number-pad field, clamped to `range`.
struct StockStepperView: View {
    @Binding var value: Int
    var range: ClosedRange<Int> = 0 ... 99_999
    var decreaseFloor = 0
    var label = "Quantity"

    private var floor: Int { max(range.lowerBound, decreaseFloor) }

    var body: some View {
        HStack(spacing: 0) {
            Button("Decrease \(label)", image: .commeraIconMinus, action: decrement)
                .labelStyle(.iconOnly)
                .frame(width: 44, height: 44)
                .contentShape(.rect)
                .disabled(value <= floor)

            TextField(label, value: $value, format: .number)
                .keyboardType(.numberPad)
                .multilineTextAlignment(.center)
                .font(.title3.weight(.medium))
                .monospacedDigit()
                .frame(width: 63, height: 44)

            Button("Increase \(label)", image: .commeraIconPlus, action: increment)
                .labelStyle(.iconOnly)
                .frame(width: 44, height: 44)
                .contentShape(.rect)
                .disabled(value >= range.upperBound)
        }
        .buttonStyle(.plain)
        .foregroundStyle(CommeraTheme.Colors.ink)
        .background(CommeraTheme.Colors.light, in: .rect(cornerRadius: 14))
        .sensoryFeedback(.increase, trigger: value)
        .onChange(of: value) { _, newValue in
            clamp(newValue)
        }
        .accessibilityElement(children: .contain)
        .accessibilityAdjustableAction { direction in
            switch direction {
            case .increment: increment()
            case .decrement: decrement()
            @unknown default: break
            }
        }
    }

    private func increment() {
        value = min(range.upperBound, value + 1)
    }

    private func decrement() {
        guard value > floor else { return }
        value -= 1
    }

    private func clamp(_ newValue: Int) {
        let clamped = min(range.upperBound, max(range.lowerBound, newValue))
        if clamped != newValue {
            value = clamped
        }
    }
}

#Preview {
    @Previewable @State var quantity = 3
    StockStepperView(value: $quantity, range: 0 ... 99)
        .padding()
}
