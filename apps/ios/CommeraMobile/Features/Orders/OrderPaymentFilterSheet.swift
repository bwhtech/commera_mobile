import CommeraCore
import SwiftUI

/// `Payment status` sheet: All payments, Paid, Unpaid. Choosing closes the sheet.
struct OrderPaymentFilterSheet: View {
    @Binding var selection: OrderPaymentFilter

    @Environment(\.dismiss) private var dismiss

    var body: some View {
        OrderSheetScaffold(title: "Payment status") {
            ForEach(OrderPaymentFilter.allCases) { filter in
                if filter != OrderPaymentFilter.allCases.first {
                    OrderHairlineDivider()
                }
                OrderChoiceRowView(title: filter.title, isSelected: filter == selection) {
                    select(filter)
                }
            }
        }
        .sensoryFeedback(.selection, trigger: selection)
    }

    private func select(_ filter: OrderPaymentFilter) {
        selection = filter
        dismiss()
    }
}

#Preview {
    @Previewable @State var payment = OrderPaymentFilter.all
    Color.clear
        .sheet(isPresented: .constant(true)) {
            OrderPaymentFilterSheet(selection: $payment)
        }
}
