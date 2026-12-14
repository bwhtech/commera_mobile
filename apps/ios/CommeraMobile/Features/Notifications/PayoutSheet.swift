import CommeraCore
import SwiftUI

/// Prototype `Next payout` sheet: amount, scheduled date and the receiving bank account.
struct PayoutSheet: View {
    let summary: PayoutSummary

    @Environment(\.dismiss) private var dismiss

    var body: some View {
        VStack(alignment: .leading, spacing: CommeraTheme.Spacing.lg) {
            MerchantSheetHeaderView(title: "Next payout") {
                dismiss()
            }

            VStack(alignment: .leading, spacing: CommeraTheme.Spacing.sm) {
                Text(summary.formattedAmount)
                    .font(.largeTitle.bold())
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .monospacedDigit()

                Text("Scheduled for \(summary.scheduledDateLabel)")
                    .font(.body)
                    .foregroundStyle(CommeraTheme.Colors.ink)

                Text(summary.bankSummary)
                    .font(.subheadline)
                    .foregroundStyle(CommeraTheme.Colors.sub)
            }
            .accessibilityElement(children: .combine)

            Spacer(minLength: 0)
        }
        .padding(.horizontal, CommeraTheme.Spacing.xl)
        .padding(.top, CommeraTheme.Spacing.xl)
        .presentationDetents([.height(280), .medium])
        .presentationDragIndicator(.visible)
        .presentationBackground(CommeraTheme.Colors.paper)
    }
}

#Preview {
    Text("Home")
        .sheet(isPresented: .constant(true)) {
            PayoutSheet(summary: .demo)
        }
}
