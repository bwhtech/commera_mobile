import CommeraCore
import SwiftUI

/// `Mark as paid?` sheet: confirms the amount due and customer, picks how the money arrived,
/// and records the payment through the orders repository.
struct MarkPaidSheet: View {
    let order: OrderDetail
    let repository: any OrdersRepositoryProtocol
    let onPaid: (OrderDetail) -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var method: PaymentMethodOption
    @State private var isSubmitting = false
    @State private var errorMessage: String?
    @State private var didSucceed = false

    init(order: OrderDetail, repository: any OrdersRepositoryProtocol, onPaid: @escaping (OrderDetail) -> Void) {
        self.order = order
        self.repository = repository
        self.onPaid = onPaid
        _method = State(initialValue: PaymentMethodOption.defaultOption(forCurrency: order.currency))
    }

    var body: some View {
        OrderSheetScaffold(title: "Mark as paid?") {
            Text("Confirm you received \(order.amountDue, format: .storeCurrency(order.currency)) from \(order.customerName) for order \(order.displayNumber).")
                .font(.body)
                .foregroundStyle(CommeraTheme.Colors.ink)
                .fixedSize(horizontal: false, vertical: true)

            Text("Payment method")
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(CommeraTheme.Colors.sub)
                .padding(.top, CommeraTheme.Spacing.lg)
                .accessibilityAddTraits(.isHeader)

            ForEach(PaymentMethodOption.allCases) { option in
                if option != PaymentMethodOption.allCases.first {
                    OrderHairlineDivider()
                }
                OrderChoiceRowView(title: option.title, isSelected: option == method) {
                    method = option
                }
            }

            if let errorMessage {
                OrderErrorBanner(message: errorMessage)
                    .padding(.top, CommeraTheme.Spacing.sm)
            }

            PrimaryCapsuleButton(title: "Confirm payment", isLoading: isSubmitting) {
                Task { await confirmPayment() }
            }
            .padding(.top, CommeraTheme.Spacing.lg)
        }
        .interactiveDismissDisabled(isSubmitting)
        .sensoryFeedback(.selection, trigger: method)
        .sensoryFeedback(.success, trigger: didSucceed)
    }

    private func confirmPayment() async {
        guard !isSubmitting else { return }
        errorMessage = nil
        isSubmitting = true
        do {
            let updated = try await repository.markPaid(id: order.name, amount: nil, method: method.rawValue)
            didSucceed = true
            onPaid(updated)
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
            MarkPaidSheet(order: OrderPreviewData.detail, repository: DemoOrdersRepository()) { _ in }
        }
}
