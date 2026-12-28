import CommeraCore
import SwiftUI

/// 1-tap product editor (prototype `editor`): sibling colour rail, variant photo, price for all sizes,
/// publish toggle, and per-size stock steppers, saved together with a pinned `Save changes` CTA.
struct EditProductView: View {
    let listingID: String
    let focusSKU: String?

    @Environment(AppSessionStore.self) private var sessionStore
    @State private var viewModel: EditProductViewModel
    @State private var isShowingAddToAll = false
    @State private var pendingLeave: (() -> Void)?
    @Environment(\.dismiss) private var dismiss
    @FocusState private var isPriceFocused: Bool

    init(listingID: String, focusSKU: String? = nil) {
        self.listingID = listingID
        self.focusSKU = focusSKU
        _viewModel = State(initialValue: EditProductViewModel(listingID: listingID))
    }

    var body: some View {
        ScrollViewReader { proxy in
            ScrollView {
                if let listing = viewModel.listing {
                    editor(for: listing)
                } else if let loadErrorMessage = viewModel.loadErrorMessage {
                    ContentUnavailableView {
                        Label("Couldn't open product", image: .commeraIconTriangleAlert)
                    } description: {
                        Text(loadErrorMessage)
                    }
                    .padding(.top, 60)
                } else {
                    CommeraLoadingView(title: "Loading product", illustration: .catalogShuffle)
                        .padding(.top, 60)
                }
            }
            .scrollDismissesKeyboard(.interactively)
            .onChange(of: viewModel.hasLoaded) { _, hasLoaded in
                guard hasLoaded, let focusSKU else { return }
                withAnimation(.snappy) {
                    proxy.scrollTo(focusSKU, anchor: .center)
                }
            }
        }
        .background(CommeraTheme.Colors.surface)
        .navigationTitle("Edit product")
        .navigationBarTitleDisplayMode(.inline)
        .commeraBackButton { leave { dismiss() } }
        .alert("Discard changes?", isPresented: Binding(get: { pendingLeave != nil }, set: { if !$0 { pendingLeave = nil } })) {
            Button("Discard", role: .destructive) { [pendingLeave] in pendingLeave?() }
            Button("Keep editing", role: .cancel) {}
        } message: {
            Text("Your edits to \(viewModel.listing?.fullName ?? "this product") haven't been saved.")
        }
        .toolbarBackground(CommeraTheme.Colors.surface, for: .navigationBar)
        .safeAreaInset(edge: .bottom) {
            if viewModel.listing != nil {
                PrimaryCapsuleButton(title: "Save changes", isLoading: viewModel.isSaving, action: save)
                    .disabled(!viewModel.hasChanges && !isPriceFocused)
                .padding(.horizontal, CommeraTheme.Spacing.xl)
                .padding(.top, CommeraTheme.Spacing.sm)
                .padding(.bottom, CommeraTheme.Spacing.sm)
                .background(CommeraTheme.Colors.surface)
            }
        }
        .sheet(isPresented: $isShowingAddToAll) {
            if let listing = viewModel.listing {
                AddStockToAllSheet(listing: listing) { quantity in
                    try await viewModel.addStockToAll(quantity: quantity)
                }
            }
        }
        .toastBanner(message: $viewModel.toastMessage, bottomPadding: 84)
        .sensoryFeedback(.success, trigger: viewModel.toastMessage) { _, newValue in
            newValue == "Changes saved"
        }
        .toolbar {
            ToolbarItemGroup(placement: .keyboard) {
                Spacer()
                Button("Done") {
                    isPriceFocused = false
                }
            }
        }
        .task {
            await viewModel.load(using: sessionStore.makeCatalogRepository())
        }
    }

    private func leave(_ action: @escaping () -> Void) {
        isPriceFocused = false
        Task {
            guard !viewModel.isSaving else { return }
            if viewModel.hasChanges { pendingLeave = action } else { action() }
        }
    }

    /// Ends price editing first so the typed value is committed before saving.
    private func save() {
        isPriceFocused = false
        Task { await viewModel.save() }
    }

    private func editor(for listing: ProductListing) -> some View {
        VStack(alignment: .leading, spacing: CommeraTheme.Spacing.lg) {
            if viewModel.siblings.count > 1 {
                siblingRail(selectedID: listing.id)
            }

            AuthenticatedImageView(path: listing.imagePath, swatchHex: listing.swatchHex, cornerRadius: 20)
                .frame(maxWidth: .infinity)
                .frame(height: 180)
                .id(listing.id)
                .transition(.opacity)

            titleBlock(for: listing)
                .padding(.horizontal, CommeraTheme.Spacing.xs)

            priceCard(for: listing)

            inventoryCard(for: listing)

            if let errorMessage = viewModel.errorMessage {
                Label(errorMessage, image: .commeraIconTriangleAlert)
                    .font(.subheadline)
                    .foregroundStyle(CommeraTheme.Colors.bad)
                    .padding(.horizontal, CommeraTheme.Spacing.xs)
                    .accessibilityAddTraits(.isStaticText)
            }
        }
        .padding(.horizontal, CommeraTheme.Spacing.lg)
        .padding(.top, CommeraTheme.Spacing.xs)
        .padding(.bottom, CommeraTheme.Spacing.xl)
        .animation(.snappy, value: listing.id)
    }

    private func siblingRail(selectedID: String) -> some View {
        ScrollView(.horizontal) {
            HStack(spacing: CommeraTheme.Spacing.sm) {
                ForEach(viewModel.siblings) { sibling in
                    SiblingVariantPill(listing: sibling, isSelected: sibling.id == selectedID) {
                        guard sibling.id != selectedID else { return }
                        leave {
                            withAnimation(.snappy) {
                                viewModel.select(siblingID: sibling.id)
                            }
                        }
                    }
                }
            }
            .padding(.horizontal, CommeraTheme.Spacing.lg)
        }
        .scrollIndicators(.hidden)
        .padding(.horizontal, -CommeraTheme.Spacing.lg)
        .sensoryFeedback(.selection, trigger: selectedID)
        .accessibilityElement(children: .contain)
        .accessibilityLabel("Other colors of \(viewModel.listing?.title ?? "this product")")
    }

    private func titleBlock(for listing: ProductListing) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(listing.title)
                .font(.largeTitle.bold())
                .kerning(-0.6)
                .foregroundStyle(CommeraTheme.Colors.ink)
                .accessibilityAddTraits(.isHeader)

            HStack(spacing: 6) {
                if let swatchHex = listing.swatchHex, listing.optionLabel != nil {
                    SwatchDotView(hex: swatchHex)
                }
                Text(subtitle(for: listing))
                    .monospacedDigit()
                    .contentTransition(.numericText())
            }
            .font(.subheadline)
            .foregroundStyle(CommeraTheme.Colors.sub)
        }
    }

    /// `Tomato · 2 sizes · 15 in stock`, or `Single item · DO-T-22` without an option.
    private func subtitle(for listing: ProductListing) -> String {
        let stock = "\(viewModel.draftTotalStock) in stock"
        let sizes = listing.hasMultipleSizes ? "\(listing.sizes.count) sizes" : nil
        if let optionLabel = listing.optionLabel {
            return [optionLabel, sizes, stock].compactMap { $0 }.joined(separator: " · ")
        }
        if let sizes {
            return "\(sizes) · \(stock)"
        }
        return "Single item · \(listing.sizes.first?.itemCode ?? stock)"
    }

    private func priceCard(for listing: ProductListing) -> some View {
        VStack(alignment: .leading, spacing: CommeraTheme.Spacing.md) {
            HStack {
                Text("Price (\(listing.currency))")
                    .foregroundStyle(CommeraTheme.Colors.ink)

                Spacer()

                TextField("Price", value: $viewModel.draftPrice, format: .number)
                    .keyboardType(.decimalPad)
                    .multilineTextAlignment(.trailing)
                    .font(.title3.weight(.semibold))
                    .monospacedDigit()
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .padding(.horizontal, 14)
                    .frame(maxWidth: 140, minHeight: 44)
                    .background(CommeraTheme.Colors.light, in: .rect(cornerRadius: 12))
                    .focused($isPriceFocused)
            }

            if listing.hasMultipleSizes {
                Text("Applies to all \(listing.sizes.count) sizes.")
                    .font(.footnote)
                    .foregroundStyle(CommeraTheme.Colors.sub)
            }

            Divider()
                .overlay(CommeraTheme.Colors.line)

            Toggle("Published", isOn: $viewModel.draftPublished)
                .tint(CommeraTheme.Colors.good)
                .foregroundStyle(CommeraTheme.Colors.ink)
                .frame(minHeight: 44)

            if !listing.isPublished, !listing.publishBlockers.isEmpty {
                VStack(alignment: .leading, spacing: 6) {
                    ForEach(listing.publishBlockers, id: \.self) { blocker in
                        Label(blocker, image: .commeraIconTriangleAlert)
                    }
                }
                .font(.footnote)
                .foregroundStyle(CommeraTheme.Colors.warn)
            }
        }
        .padding(CommeraTheme.Spacing.lg)
        .background(CommeraTheme.Colors.paper, in: .rect(cornerRadius: 20))
    }

    @ViewBuilder
    private func inventoryCard(for listing: ProductListing) -> some View {
        VStack(alignment: .leading, spacing: CommeraTheme.Spacing.sm) {
            if listing.hasMultipleSizes {
                HStack(spacing: 10) {
                    cardIcon
                    Text("Sizes")
                        .font(.headline)
                        .foregroundStyle(CommeraTheme.Colors.ink)
                    Spacer()
                    Button {
                        isShowingAddToAll = true
                    } label: {
                        HStack(spacing: 5) {
                            Image(.commeraIconPackagePlus)
                                .resizable()
                                .scaledToFit()
                                .frame(width: 17, height: 17)
                            Text("Add to all")
                        }
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(CommeraTheme.Colors.brand)
                        .frame(minHeight: 44)
                        .contentShape(.rect)
                    }
                    .buttonStyle(.plain)
                }

                ForEach(listing.sizes) { size in
                    EditSizeRowView(
                        size: size,
                        quantity: stockBinding(for: size),
                        isFocused: viewModel.isShowingInitialListing && size.itemCode == focusSKU
                    )
                    .id(size.itemCode)

                    if size.id != listing.sizes.last?.id {
                        Divider()
                            .overlay(CommeraTheme.Colors.line)
                    }
                }
            } else if let size = listing.sizes.first {
                HStack(spacing: 10) {
                    cardIcon
                    Text("Main warehouse")
                        .font(.headline)
                        .foregroundStyle(CommeraTheme.Colors.ink)
                }
                .frame(minHeight: 44, alignment: .leading)

                HStack {
                    Text("In stock")
                        .foregroundStyle(CommeraTheme.Colors.ink)
                    Spacer()
                    StockStepperView(
                        value: stockBinding(for: size),
                        decreaseFloor: size.stock,
                        label: "Stock on hand"
                    )
                }
                .id(size.itemCode)

                if let barcode = size.barcode {
                    Divider()
                        .overlay(CommeraTheme.Colors.line)
                    LabeledContent("Barcode") {
                        Text(barcode)
                            .font(.subheadline)
                            .monospacedDigit()
                            .foregroundStyle(CommeraTheme.Colors.sub)
                    }
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .frame(minHeight: 44)
                }
            }

            Text("Stock can only be increased here.")
                .font(.footnote)
                .foregroundStyle(CommeraTheme.Colors.sub)
        }
        .padding(CommeraTheme.Spacing.lg)
        .background(CommeraTheme.Colors.paper, in: .rect(cornerRadius: 20))
    }

    /// Binding to one size's draft stock, keyed by item code.
    private func stockBinding(for size: ProductSizeSKU) -> Binding<Int> {
        $viewModel[dynamicMember: \.[draftStockFor: size.itemCode]]
    }

    private var cardIcon: some View {
        Image(.commeraIconStore)
            .resizable()
            .scaledToFit()
            .frame(width: 21, height: 21)
            .foregroundStyle(CommeraTheme.Colors.ink)
            .accessibilityHidden(true)
    }
}

#Preview {
    NavigationStack {
        EditProductView(listingID: DemoCatalogSeed.makeListings()[0].id, focusSKU: nil)
    }
    .environment(AppSessionStore())
}
