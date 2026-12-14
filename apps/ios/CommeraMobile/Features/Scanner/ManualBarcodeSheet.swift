import CommeraCore
import SwiftUI

/// `Enter barcode` sheet (prototype `barcode`): type a barcode or item code and look it up with
/// `CatalogRepositoryProtocol.lookupSKU(barcode:)`, with a sample code from the store as a hint.
struct ManualBarcodeSheet: View {
    let repository: any CatalogRepositoryProtocol
    let sampleSKU: FlatInventorySKU?
    let onFound: (FlatInventorySKU) -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var code = ""
    @State private var isSearching = false
    @State private var isShowingNotFound = false
    @State private var notFoundMessage = ""
    @FocusState private var isFieldFocused: Bool

    private var trimmedCode: String {
        code.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    var body: some View {
        VStack(alignment: .leading, spacing: CommeraTheme.Spacing.lg) {
            Text("Enter barcode")
                .font(.title3.bold())
                .foregroundStyle(CommeraTheme.Colors.ink)
                .padding(.top, CommeraTheme.Spacing.sm)

            HStack(spacing: 8) {
                Image(.commeraIconBarcode)
                    .resizable()
                    .scaledToFit()
                    .frame(width: 20, height: 20)
                    .foregroundStyle(CommeraTheme.Colors.sub)
                    .accessibilityHidden(true)

                TextField("Barcode number", text: $code)
                    .font(.body)
                    .monospacedDigit()
                    .keyboardType(.numbersAndPunctuation)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    .submitLabel(.search)
                    .focused($isFieldFocused)
                    .onSubmit(find)
                    .frame(minHeight: 48)
                    .accessibilityLabel("Barcode")
            }
            .padding(.horizontal, 13)
            .background(CommeraTheme.Colors.light, in: .rect(cornerRadius: 14))
            .overlay {
                RoundedRectangle(cornerRadius: 14)
                    .strokeBorder(CommeraTheme.Colors.brand, lineWidth: isFieldFocused ? 1.5 : 0)
            }

            if let sampleSKU {
                Text("Try \(sampleSKU.barcode ?? sampleSKU.itemCode) for \(sampleSKU.productTitle) · \(sampleSKU.variantSubtitle).")
                    .font(.footnote)
                    .foregroundStyle(CommeraTheme.Colors.sub)
            }

            Spacer(minLength: 0)

            PrimaryCapsuleButton(title: "Find variant", isLoading: isSearching, action: find)
                .disabled(trimmedCode.isEmpty)
                .opacity(trimmedCode.isEmpty ? 0.45 : 1)
        }
        .padding(.horizontal, CommeraTheme.Spacing.xl)
        .padding(.bottom, CommeraTheme.Spacing.lg)
        .background(CommeraTheme.Colors.paper)
        .presentationDetents([.medium])
        .presentationDragIndicator(.visible)
        .presentationCornerRadius(28)
        .onAppear {
            isFieldFocused = true
        }
        .alert("No match", isPresented: $isShowingNotFound) {
            Button("OK", role: .cancel) {}
        } message: {
            Text(notFoundMessage)
        }
    }

    private func find() {
        guard !trimmedCode.isEmpty, !isSearching else { return }
        Task { await lookup(trimmedCode) }
    }

    private func lookup(_ code: String) async {
        isSearching = true
        defer { isSearching = false }
        do {
            if let sku = try await repository.lookupSKU(barcode: code) {
                onFound(sku)
                dismiss()
            } else {
                notFoundMessage = CatalogRepositoryError.skuNotFound(code).userMessage
                isShowingNotFound = true
            }
        } catch {
            notFoundMessage = ScanInventoryViewModel.message(for: error)
            isShowingNotFound = true
        }
    }
}

#Preview {
    Color.clear
        .sheet(isPresented: .constant(true)) {
            ManualBarcodeSheet(
                repository: DemoCatalogRepository(),
                sampleSKU: DemoCatalogSeed.makeSKUs().first
            ) { _ in }
        }
}
