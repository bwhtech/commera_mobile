import CommeraCore
import SwiftUI

/// `Add stock to all` sheet (prototype `listingStock`): receives the same quantity into every size of a listing.
struct AddStockToAllSheet: View {
    let listing: ProductListing
    /// Applies the receipt; throwing keeps the sheet open and shows the error.
    let onSubmit: (Int) async throws -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var quantity = 5
    @State private var errorMessage: String?
    @State private var isSaving = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: CommeraTheme.Spacing.lg) {
                Text("Add stock to all")
                    .font(.title3.bold())
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .padding(.top, CommeraTheme.Spacing.sm)

                Text("Adds this quantity to all \(listing.sizes.count) sizes of \(listing.fullName).")
                    .font(.body)
                    .foregroundStyle(CommeraTheme.Colors.sub)

                HStack {
                    Text("Quantity to add")
                        .font(.body.weight(.semibold))
                        .foregroundStyle(CommeraTheme.Colors.ink)
                    Spacer()
                    StockStepperView(value: $quantity, range: 1 ... 99_999, label: "Quantity to add")
                }

                if let errorMessage {
                    Label(errorMessage, image: .commeraIconTriangleAlert)
                        .font(.subheadline)
                        .foregroundStyle(CommeraTheme.Colors.bad)
                }

                PrimaryCapsuleButton(title: "Add stock", isLoading: isSaving) {
                    Task { await submit() }
                }
                .padding(.top, CommeraTheme.Spacing.xs)
            }
            .padding(.horizontal, CommeraTheme.Spacing.lg)
            .padding(.bottom, CommeraTheme.Spacing.xl)
        }
        .scrollBounceBehavior(.basedOnSize)
        .scrollDismissesKeyboard(.interactively)
        .background(CommeraTheme.Colors.paper)
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
        .presentationCornerRadius(28)
        .onChange(of: quantity) {
            errorMessage = nil
        }
    }

    private func submit() async {
        guard !isSaving else { return }
        isSaving = true
        do {
            try await onSubmit(quantity)
            dismiss()
        } catch {
            errorMessage = ProductsViewModel.message(for: error)
            isSaving = false
        }
    }
}

#Preview {
    Color.clear
        .sheet(isPresented: .constant(true)) {
            AddStockToAllSheet(listing: DemoCatalogSeed.makeListings()[0]) { _ in }
        }
}
