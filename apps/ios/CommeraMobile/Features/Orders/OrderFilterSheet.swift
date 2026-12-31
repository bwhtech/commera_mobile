import CommeraCore
import SwiftUI

/// `Sort and filter` sheet for the Orders list. Choosing an option closes it.
struct OrderFilterSheet: View {
    @Binding var sort: OrderSortOption
    @Binding var payment: OrderPaymentFilter

    @Environment(\.dismiss) private var dismiss

    var body: some View {
        OrderSheetScaffold(title: "Sort and filter") {
            choices("Sort by", options: OrderSortOption.allCases, selection: $sort, title: \.title)
            choices("Payment", options: OrderPaymentFilter.allCases, selection: $payment, title: \.title)
                .padding(.top, CommeraTheme.Spacing.lg)
        }
        .sensoryFeedback(.selection, trigger: sort)
        .sensoryFeedback(.selection, trigger: payment)
    }

    private func choices<Option: Identifiable & Equatable>(
        _ heading: String,
        options: [Option],
        selection: Binding<Option>,
        title: @escaping (Option) -> String
    ) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(heading)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(CommeraTheme.Colors.sub)
                .accessibilityAddTraits(.isHeader)

            ForEach(options) { option in
                if option != options.first {
                    OrderHairlineDivider()
                }
                OrderChoiceRowView(title: title(option), isSelected: option == selection.wrappedValue) {
                    selection.wrappedValue = option
                    dismiss()
                }
            }
        }
    }
}

#Preview {
    @Previewable @State var sort = OrderSortOption.newest
    @Previewable @State var payment = OrderPaymentFilter.all
    Color.clear
        .sheet(isPresented: .constant(true)) {
            OrderFilterSheet(sort: $sort, payment: $payment)
        }
}
