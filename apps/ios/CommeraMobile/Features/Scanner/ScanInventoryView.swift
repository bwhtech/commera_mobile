import CommeraCore
import SwiftUI

struct ScanInventoryView: View {
    @Environment(AppSessionStore.self) private var sessionStore
    @State private var viewModel: ScanInventoryViewModel

    init(initialBarcode: String? = nil) {
        _viewModel = State(initialValue: ScanInventoryViewModel(initialBarcode: initialBarcode))
    }

    var body: some View {
        ScrollView {
            VStack(spacing: CommeraTheme.Spacing.lg) {
                if let sku = viewModel.currentSKU {
                    detailsCard(for: sku)
                        .disabled(viewModel.needsRescan)
                    scanAgainButton
                } else if let error = viewModel.lookupError {
                    ContentUnavailableView {
                        Label("Couldn’t find item", image: .commeraIconScanBarcode)
                    } description: {
                        Text(error)
                    } actions: {
                        scanAgainButton
                    }
                } else if viewModel.code != nil {
                    CommeraLoadingView(title: "Finding variant")
                        .padding(.top, 60)
                } else {
                    ScanViewfinderView(onCode: viewModel.scan)
                }
            }
            .padding(.horizontal, CommeraTheme.Spacing.lg)
            .padding(.top, CommeraTheme.Spacing.sm)
            .padding(.bottom, CommeraTheme.Spacing.xl)
            .disabled(viewModel.isSaving)
        }
        .scrollDismissesKeyboard(.interactively)
        .background(CommeraTheme.Colors.surface)
        .navigationTitle("Scan inventory")
        .navigationBarTitleDisplayMode(.inline)
        .commeraBackButton()
        .toolbarBackground(CommeraTheme.Colors.surface, for: .navigationBar)
        .safeAreaInset(edge: .bottom) {
            if viewModel.currentSKU != nil {
                PrimaryCapsuleButton(
                    title: viewModel.mode == .add ? "Add stock" : "Update stock",
                    isLoading: viewModel.isSaving
                ) {
                    Task { await viewModel.submit(using: sessionStore.makeCatalogRepository()) }
                }
                .disabled(!viewModel.canSave)
                .opacity(viewModel.canSave || viewModel.isSaving ? 1 : 0.45)
                .padding(.horizontal, CommeraTheme.Spacing.xl)
                .padding(.vertical, CommeraTheme.Spacing.sm)
                .background(CommeraTheme.Colors.surface)
            }
        }
        .toastBanner(message: $viewModel.toastMessage, bottomPadding: 84)
        .sensoryFeedback(.success, trigger: viewModel.currentSKU?.itemCode) { _, newValue in
            newValue != nil
        }
        .sensoryFeedback(.success, trigger: viewModel.toastMessage) { _, newValue in
            newValue != nil
        }
        .onChange(of: viewModel.mode) {
            viewModel.resetQuantity()
        }
        .task(id: viewModel.code) {
            await viewModel.lookup(using: sessionStore.makeCatalogRepository())
        }
    }

    private var scanAgainButton: some View {
        Button(action: viewModel.reset) {
            Label("Scan again", systemImage: "barcode.viewfinder")
                .font(.headline)
                .frame(minHeight: 44)
        }
        .tint(CommeraTheme.Colors.brand)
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

            Label(viewModel.code == sku.itemCode ? sku.itemCode : "\(viewModel.code ?? "") · \(sku.itemCode)", systemImage: "barcode")
                .font(.subheadline.monospaced())
                .foregroundStyle(CommeraTheme.Colors.sub)
                .textSelection(.enabled)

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
                    decreaseFloor: viewModel.mode == .add ? 1 : sku.stock,
                    label: viewModel.mode == .add ? "Quantity to add" : "Stock on hand"
                )
            }

            StockPreviewText(currentStock: sku.stock, mode: viewModel.mode, quantity: viewModel.quantity)

            if viewModel.mode == .setExact && viewModel.quantity < sku.stock {
                Text(CatalogRepositoryError.stockDecreaseNotSupported.userMessage)
                    .font(.subheadline)
                    .foregroundStyle(CommeraTheme.Colors.bad)
            } else if let errorMessage = viewModel.saveError {
                Label(errorMessage, image: .commeraIconTriangleAlert)
                    .font(.subheadline)
                    .foregroundStyle(CommeraTheme.Colors.bad)
                    .accessibilityAddTraits(.isStaticText)
            }
        }
        .padding(CommeraTheme.Spacing.lg)
        .background(CommeraTheme.Colors.paper, in: .rect(cornerRadius: 20))
    }
}
