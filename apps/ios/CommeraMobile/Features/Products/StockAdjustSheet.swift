import CommeraCore
import SwiftUI

/// `Adjust stock` sheet for one size (prototype `stockSheetBody`): set an exact count or add units,
/// with a live preview and inline errors such as `.stockDecreaseNotSupported` on live stores.
struct StockAdjustSheet: View {
    let sku: FlatInventorySKU
    /// Applies the change; throwing keeps the sheet open and shows the error.
    let onSubmit: (StockAdjustMode, Int) async throws -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var mode: StockAdjustMode = .add
    @State private var quantity: Int
    @State private var errorMessage: String?
    @State private var isSaving = false

    init(sku: FlatInventorySKU, onSubmit: @escaping (StockAdjustMode, Int) async throws -> Void) {
        self.sku = sku
        self.onSubmit = onSubmit
        _quantity = State(initialValue: 5)
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: CommeraTheme.Spacing.lg) {
                Text("Adjust stock")
                    .font(.title3.bold())
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .padding(.top, CommeraTheme.Spacing.sm)

                header

                StockModeSegmentedControl(mode: $mode)

                HStack {
                    Text(mode == .add ? "Quantity to add" : "In stock")
                        .font(.body.weight(.semibold))
                        .foregroundStyle(CommeraTheme.Colors.ink)
                    Spacer()
                    StockStepperView(
                        value: $quantity,
                        range: mode.minimumQuantity ... 99_999,
                        decreaseFloor: mode == .add ? 1 : sku.stock,
                        label: mode == .add ? "Quantity to add" : "Stock on hand"
                    )
                }

                StockPreviewText(currentStock: sku.stock, mode: mode, quantity: quantity)

                if let errorMessage {
                    Label(errorMessage, image: .commeraIconTriangleAlert)
                        .font(.subheadline)
                        .foregroundStyle(CommeraTheme.Colors.bad)
                        .accessibilityAddTraits(.isStaticText)
                }

                PrimaryCapsuleButton(title: mode == .add ? "Add stock" : "Update stock", isLoading: isSaving) {
                    Task { await submit() }
                }
                .disabled(mode == .setExact && quantity <= sku.stock)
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
        .onChange(of: mode) { _, newMode in
            quantity = newMode == .add ? 5 : sku.stock
            errorMessage = nil
        }
        .onChange(of: quantity) {
            errorMessage = nil
        }
    }

    private var header: some View {
        HStack(spacing: CommeraTheme.Spacing.md) {
            AuthenticatedImageView(path: sku.imagePath, swatchHex: sku.swatchHex)
                .frame(width: 52, height: 52)

            VStack(alignment: .leading, spacing: 3) {
                Text(sku.productTitle)
                    .font(.headline)
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .lineLimit(1)

                HStack(spacing: 6) {
                    if let swatchHex = sku.swatchHex, sku.optionLabel != nil {
                        SwatchDotView(hex: swatchHex)
                    }
                    Text("\(sku.variantSubtitle) · Currently \(sku.stock)")
                        .lineLimit(1)
                }
                .font(.subheadline)
                .foregroundStyle(CommeraTheme.Colors.sub)
            }
        }
        .accessibilityElement(children: .combine)
    }

    private func submit() async {
        guard !isSaving else { return }
        isSaving = true
        do {
            try await onSubmit(mode, quantity)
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
            StockAdjustSheet(sku: DemoCatalogSeed.makeSKUs()[0]) { _, _ in }
        }
        .environment(AppSessionStore())
}
