import CommeraCore
import SwiftUI

/// Prototype `Sales period` sheet (`sheet:dates`): range choices with a checkmark on the active one.
struct SalesPeriodSheet: View {
    let selectedRange: MetricsRange
    let onSelect: (MetricsRange) -> Void

    @Environment(\.dismiss) private var dismiss

    var body: some View {
        VStack(alignment: .leading, spacing: CommeraTheme.Spacing.lg) {
            MerchantSheetHeaderView(title: "Sales period") {
                dismiss()
            }

            VStack(spacing: 0) {
                ForEach(MetricsRange.allCases) { range in
                    rangeRow(range)
                    if range != MetricsRange.allCases.last {
                        Divider()
                            .merchantHairline()
                    }
                }
            }

            Text("The dashed line shows the previous period.")
                .font(.footnote)
                .foregroundStyle(CommeraTheme.Colors.sub)

            Spacer(minLength: 0)
        }
        .padding(.horizontal, CommeraTheme.Spacing.xl)
        .padding(.top, CommeraTheme.Spacing.xl)
        .presentationDetents([.medium])
        .presentationDragIndicator(.visible)
        .presentationBackground(CommeraTheme.Colors.paper)
    }

    private func rangeRow(_ range: MetricsRange) -> some View {
        let isSelected = range == selectedRange
        return Button {
            onSelect(range)
            dismiss()
        } label: {
            HStack {
                Text(range.displayLabel)
                    .font(isSelected ? .body.weight(.semibold) : .body)
                    .foregroundStyle(CommeraTheme.Colors.ink)

                Spacer()

                if isSelected {
                    Image(.commeraIconCheck)
                        .resizable()
                        .scaledToFit()
                        .frame(width: 20, height: 20)
                        .foregroundStyle(CommeraTheme.Colors.brand)
                        .accessibilityHidden(true)
                }
            }
            .padding(.vertical, 13)
            .frame(minHeight: 44)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

#Preview {
    Text("Home")
        .sheet(isPresented: .constant(true)) {
            SalesPeriodSheet(selectedRange: .today) { _ in }
        }
}
