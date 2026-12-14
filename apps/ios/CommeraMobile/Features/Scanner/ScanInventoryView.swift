import CommeraCore
import SwiftUI

/// Barcode stock scanner (prototype `scanner`): viewfinder with the scanned size, its details with a
/// 1-tap `Edit` link, set/add stock controls with a live preview, manual barcode entry, and a pinned CTA.
/// `Try another barcode` cycles through the store's sizes so the flow works in the Simulator.
struct ScanInventoryView: View {
    let initialBarcode: String?

    @Environment(AppSessionStore.self) private var sessionStore
    @State private var viewModel: ScanInventoryViewModel
    @State private var isShowingManualEntry = false

    init(initialBarcode: String? = nil) {
        self.initialBarcode = initialBarcode
        _viewModel = State(initialValue: ScanInventoryViewModel(initialBarcode: initialBarcode))
    }

    var body: some View {
        ScrollView {
            if let sku = viewModel.currentSKU {
                VStack(spacing: CommeraTheme.Spacing.lg) {
                    ScanViewfinderView(sku: sku, code: viewModel.scannedCode) {
                        viewModel.showNextSample()
                    }

                    detailsCard(for: sku)

                    manualEntryButton
                }
                .padding(.horizontal, CommeraTheme.Spacing.lg)
                .padding(.top, CommeraTheme.Spacing.xs)
                .padding(.bottom, CommeraTheme.Spacing.xl)
            } else if let loadErrorMessage = viewModel.loadErrorMessage {
                ContentUnavailableView {
                    Label("Couldn't load inventory", image: .commeraIconTriangleAlert)
                } description: {
                    Text(loadErrorMessage)
                }
                .padding(.top, 60)
            } else if viewModel.hasLoaded {
                ContentUnavailableView {
                    Label("No products to scan", image: .commeraIconScanBarcode)
                } description: {
                    Text("Add products with barcodes on the web dashboard, then scan them here.")
                }
                .padding(.top, 60)
            } else {
                CommeraLoadingView(title: "Loading inventory", subtitle: "Fetching barcodes and stock...")
                    .padding(.top, 60)
            }
        }
        .scrollDismissesKeyboard(.interactively)
        .background(CommeraTheme.Colors.surface)
        .navigationTitle("Scan inventory")
        .navigationBarTitleDisplayMode(.inline)
        .commeraBackButton()
        .toolbarBackground(CommeraTheme.Colors.surface, for: .navigationBar)
        .safeAreaInset(edge: .bottom) {
            if viewModel.currentSKU != nil {
                PrimaryCapsuleButton(title: viewModel.ctaTitle, isLoading: viewModel.isSaving) {
                    Task { await viewModel.submit() }
                }
                .padding(.horizontal, CommeraTheme.Spacing.xl)
                .padding(.vertical, CommeraTheme.Spacing.sm)
                .background(CommeraTheme.Colors.surface)
            }
        }
        .sheet(isPresented: $isShowingManualEntry) {
            ManualBarcodeSheet(
                repository: sessionStore.makeCatalogRepository(),
                sampleSKU: viewModel.sampleSKU
            ) { sku in
                viewModel.show(sku)
            }
        }
        .toastBanner(message: $viewModel.toastMessage, bottomPadding: 84)
        .sensoryFeedback(.success, trigger: viewModel.toastMessage) { _, newValue in
            newValue != nil
        }
        .onChange(of: viewModel.mode) {
            viewModel.resetQuantity()
        }
        .task {
            await viewModel.load(using: sessionStore.makeCatalogRepository())
        }
    }

    private func detailsCard(for sku: FlatInventorySKU) -> some View {
        VStack(alignment: .leading, spacing: CommeraTheme.Spacing.md) {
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
                        Text("\(sku.variantSubtitle) · \(sku.stock) in stock")
                            .monospacedDigit()
                            .lineLimit(1)
                    }
                    .font(.subheadline)
                    .foregroundStyle(CommeraTheme.Colors.sub)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .accessibilityElement(children: .combine)

                NavigationLink(value: ProductsRoute.edit(listingID: sku.variantName, focusSKU: sku.itemCode)) {
                    Text("Edit")
                        .font(.body.weight(.semibold))
                        .foregroundStyle(CommeraTheme.Colors.brand)
                        .frame(minWidth: 44, minHeight: 44)
                        .contentShape(.rect)
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Edit \(sku.productTitle)")
            }

            Divider()
                .overlay(CommeraTheme.Colors.line)

            StockModeSegmentedControl(mode: $viewModel.mode)

            HStack {
                Text(viewModel.mode == .add ? "Quantity to add" : "New on hand")
                    .foregroundStyle(CommeraTheme.Colors.ink)
                Spacer()
                StockStepperView(
                    value: $viewModel.quantity,
                    range: viewModel.mode.minimumQuantity ... 99_999,
                    label: viewModel.mode == .add ? "Quantity to add" : "Stock on hand"
                )
            }

            StockPreviewText(currentStock: sku.stock, mode: viewModel.mode, quantity: viewModel.quantity)

            if let errorMessage = viewModel.errorMessage {
                Label(errorMessage, image: .commeraIconTriangleAlert)
                    .font(.subheadline)
                    .foregroundStyle(CommeraTheme.Colors.bad)
                    .accessibilityAddTraits(.isStaticText)
            }
        }
        .padding(CommeraTheme.Spacing.lg)
        .background(CommeraTheme.Colors.paper, in: .rect(cornerRadius: 20))
    }

    private var manualEntryButton: some View {
        Button {
            isShowingManualEntry = true
        } label: {
            HStack(spacing: 8) {
                Image(.commeraIconKeyboard)
                    .resizable()
                    .scaledToFit()
                    .frame(width: 21, height: 21)
                Text("Enter barcode")
            }
            .font(.body.weight(.semibold))
            .foregroundStyle(CommeraTheme.Colors.brand)
            .frame(minHeight: 44)
            .padding(.horizontal, CommeraTheme.Spacing.md)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .frame(maxWidth: .infinity)
    }
}

#Preview {
    NavigationStack {
        ScanInventoryView()
    }
    .environment(AppSessionStore())
}
