import CommeraCore
import SwiftUI

/// Prototype `.seg` control switching between `Set exact` and `Add (+)` stock modes.
struct StockModeSegmentedControl: View {
    @Binding var mode: StockAdjustMode

    var body: some View {
        HStack(spacing: 0) {
            ForEach(StockAdjustMode.allCases) { option in
                Button {
                    mode = option
                } label: {
                    Text(label(for: option))
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(option == mode ? CommeraTheme.Colors.ink : CommeraTheme.Colors.sub)
                        .frame(maxWidth: .infinity, minHeight: 38)
                        .background {
                            if option == mode {
                                RoundedRectangle(cornerRadius: 11)
                                    .fill(CommeraTheme.Colors.paper)
                                    .shadow(color: .black.opacity(0.08), radius: 2, y: 1)
                            }
                        }
                        .contentShape(.rect)
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(option == mode ? .isSelected : [])
            }
        }
        .padding(3)
        .background(CommeraTheme.Colors.light, in: .rect(cornerRadius: 14))
        .animation(.snappy(duration: 0.2), value: mode)
        .sensoryFeedback(.selection, trigger: mode)
        .accessibilityElement(children: .contain)
        .accessibilityLabel("Stock adjustment mode")
    }

    private func label(for option: StockAdjustMode) -> String {
        switch option {
        case .setExact: "Set exact"
        case .add: "Add (+)"
        }
    }
}

#Preview {
    @Previewable @State var mode = StockAdjustMode.setExact
    StockModeSegmentedControl(mode: $mode)
        .padding()
}
