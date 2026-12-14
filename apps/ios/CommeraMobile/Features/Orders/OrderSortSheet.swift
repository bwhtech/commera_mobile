import CommeraCore
import SwiftUI

/// `Sort orders` sheet: Newest first, Oldest first, Highest total. Choosing closes the sheet.
struct OrderSortSheet: View {
    @Binding var selection: OrderSortOption

    @Environment(\.dismiss) private var dismiss

    var body: some View {
        OrderSheetScaffold(title: "Sort orders") {
            ForEach(OrderSortOption.allCases) { option in
                if option != OrderSortOption.allCases.first {
                    OrderHairlineDivider()
                }
                OrderChoiceRowView(title: option.title, isSelected: option == selection) {
                    select(option)
                }
            }
        }
        .sensoryFeedback(.selection, trigger: selection)
    }

    private func select(_ option: OrderSortOption) {
        selection = option
        dismiss()
    }
}

#Preview {
    @Previewable @State var sort = OrderSortOption.newest
    Color.clear
        .sheet(isPresented: .constant(true)) {
            OrderSortSheet(selection: $sort)
        }
}
