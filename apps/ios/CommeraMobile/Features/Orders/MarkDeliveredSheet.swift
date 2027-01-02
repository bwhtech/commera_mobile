import CommeraCore
import SwiftUI

/// Sheet shown when marking a COD package delivered with an unpaid balance, matching desktop's
/// `fulfilment.mark_package_delivered` collection choices (`cash`, `upi`, or `no`).
struct MarkDeliveredSheet: View {
    let order: OrderDetail
    let package: OrderPackage
    let repository: any OrdersRepositoryProtocol
    let onDelivered: (OrderDetail) -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var collection: DeliveryCollectionOption = .cash
    @State private var isSubmitting = false
    @State private var errorMessage: String?
    @State private var didSucceed = false

    var body: some View {
        OrderSheetScaffold(title: "Mark Package \(package.packageNumber) \(order.wording.delivered.lowercased())?") {
            Text("Did you collect \(order.amountDue, format: .storeCurrency(order.currency)) \(order.wording == .pickup ? "at pickup" : "on delivery") for order \(order.displayNumber)?")
                .font(.body)
                .foregroundStyle(CommeraTheme.Colors.ink)
                .fixedSize(horizontal: false, vertical: true)

            Text(order.wording == .pickup ? "Pay at pickup" : "Cash on delivery")
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(CommeraTheme.Colors.sub)
                .padding(.top, CommeraTheme.Spacing.lg)
                .accessibilityAddTraits(.isHeader)

            ForEach(DeliveryCollectionOption.allCases) { option in
                if option != DeliveryCollectionOption.allCases.first {
                    OrderHairlineDivider()
                }
                OrderChoiceRowView(title: option.title, isSelected: option == collection) {
                    collection = option
                }
            }

            if let errorMessage {
                OrderErrorBanner(message: errorMessage)
                    .padding(.top, CommeraTheme.Spacing.sm)
            }

            PrimaryCapsuleButton(title: order.wording.markDelivered, isLoading: isSubmitting) {
                Task { await confirmDelivered() }
            }
            .padding(.top, CommeraTheme.Spacing.lg)
        }
        .interactiveDismissDisabled(isSubmitting)
        .sensoryFeedback(.selection, trigger: collection)
        .sensoryFeedback(.success, trigger: didSucceed)
    }

    private func confirmDelivered() async {
        guard !isSubmitting else { return }
        errorMessage = nil
        isSubmitting = true
        do {
            let updated = try await repository.markPackageDelivered(
                orderID: order.name,
                deliveryNote: package.deliveryNote,
                collected: collection,
                amount: collection.recordsPayment ? order.amountDue : nil
            )
            didSucceed = true
            onDelivered(updated)
            dismiss()
        } catch {
            errorMessage = OrdersErrorMessage.message(for: error)
            isSubmitting = false
        }
    }
}

#Preview {
    Color.clear
        .sheet(isPresented: .constant(true)) {
            MarkDeliveredSheet(
                order: OrderPreviewData.detail,
                package: OrderPackage(deliveryNote: "DN-1048-1", packageNumber: 1, status: "fulfilled"),
                repository: DemoOrdersRepository()
            ) { _ in }
        }
}
