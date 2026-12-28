import CommeraCore
import SwiftUI

/// Products tab root (prototype `productList`): grid or list of storefront listings, a flat Low stock
/// SKU queue with 1-tap restock, search, tabs and the barcode scanner. Every card opens `EditProductView`
/// one tap deep. Registers the `ProductsRoute` destination for its `NavigationStack`.
struct ProductsView: View {
    @Binding var path: NavigationPath
    @Bindable var viewModel: ProductsViewModel

    @Environment(AppSessionStore.self) private var sessionStore
    @State private var restockSKU: FlatInventorySKU?

    private let gridColumns = [
        GridItem(.flexible(), spacing: 14, alignment: .top),
        GridItem(.flexible(), spacing: 14, alignment: .top)
    ]

    var body: some View {
        ScrollViewReader { proxy in
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 0, pinnedViews: .sectionHeaders) {
                    header
                        .padding(.horizontal, CommeraTheme.Spacing.xl)
                        .padding(.top, CommeraTheme.Spacing.sm)
                        .id("top")

                    SearchFieldBar(text: $viewModel.searchText, prompt: viewModel.searchPrompt)
                        .padding(.horizontal, CommeraTheme.Spacing.xl)
                        .padding(.top, CommeraTheme.Spacing.lg)

                    Section {
                        content
                            .padding(.horizontal, CommeraTheme.Spacing.xl)
                            .padding(.top, CommeraTheme.Spacing.md)
                    } header: {
                        FilterTabStripView(
                            tabs: ProductTabFilter.allCases,
                            selection: $viewModel.selectedTab,
                            title: \.title
                        )
                        .padding(.vertical, CommeraTheme.Spacing.sm)
                        .background(CommeraTheme.Colors.paper)
                    }
                }
                .padding(.bottom, 110)
            }
            .overlay(alignment: .top) {
                Color.clear
                    .frame(height: 0)
                    .background(CommeraTheme.Colors.paper, ignoresSafeAreaEdges: .top)
            }
            .onChange(of: viewModel.selectedTab) { proxy.scrollTo("top", anchor: .top) }
        }
        .scrollDismissesKeyboard(.immediately)
        .background(CommeraTheme.Colors.paper)
        .navigationTitle("Products")
        .toolbarVisibility(.hidden, for: .navigationBar)
        .refreshable {
            await viewModel.refresh()
        }
        .task(id: sessionStore.activeStore?.siteOrigin) {
            await viewModel.load(
                using: sessionStore.makeCatalogRepository(),
                storeID: sessionStore.activeStore?.siteOrigin
            )
        }
        .sheet(item: $restockSKU) { sku in
            StockAdjustSheet(sku: sku) { mode, quantity in
                try await viewModel.adjustStock(sku: sku, mode: mode, quantity: quantity)
            }
        }
        .toastBanner(message: $viewModel.toastMessage)
        .navigationDestination(for: ProductsRoute.self) { route in
            switch route {
            case let .edit(listingID, focusSKU):
                EditProductView(listingID: listingID, focusSKU: focusSKU)
            case let .scanner(initialBarcode):
                ScanInventoryView(initialBarcode: initialBarcode)
                    .id(sessionStore.activeStore?.siteOrigin)
            }
        }
    }

    private var header: some View {
        HStack(spacing: CommeraTheme.Spacing.xs) {
            Text("Products")
                .font(.largeTitle.bold())
                .kerning(-0.6)
                .foregroundStyle(CommeraTheme.Colors.ink)
                .accessibilityAddTraits(.isHeader)

            Spacer()

            if !viewModel.selectedTab.showsSKURows {
                IconCircleButton(
                    title: viewModel.isListView ? "Show as grid" : "Show as list",
                    icon: viewModel.isListView ? .commeraIconLayoutGrid : .commeraIconList,
                    action: toggleLayout
                )
            }

            IconCircleButton(title: "Scan inventory", icon: .commeraIconScanBarcode, action: openScanner)
        }
    }

    @ViewBuilder
    private var content: some View {
        if viewModel.isLoading, !viewModel.hasLoaded {
            CommeraLoadingView(title: "Loading catalog", illustration: .catalogShuffle)
                .padding(.top, 40)
        } else if let errorMessage = viewModel.errorMessage, !viewModel.hasLoaded {
            ContentUnavailableView {
                Label("Couldn't load products", image: .commeraIconTriangleAlert)
            } description: {
                Text(errorMessage)
            } actions: {
                Button("Try again") {
                    Task {
                        await viewModel.load(
                            using: sessionStore.makeCatalogRepository(),
                            storeID: sessionStore.activeStore?.siteOrigin
                        )
                    }
                }
                .buttonStyle(.borderedProminent)
                .tint(CommeraTheme.Colors.ink)
            }
            .padding(.top, 40)
        } else if viewModel.selectedTab.showsSKURows {
            lowStockContent
        } else {
            listingContent
        }
    }

    @ViewBuilder
    private var listingContent: some View {
        let listings = viewModel.filteredListings
        if listings.isEmpty {
            emptyState(noun: "products")
        } else if viewModel.isListView {
            LazyVStack(spacing: 0) {
                ForEach(listings) { listing in
                    NavigationLink(value: ProductsRoute.edit(listingID: listing.id, focusSKU: nil)) {
                        ProductListRowView(listing: listing)
                    }
                    .buttonStyle(.plain)

                    if listing.id != listings.last?.id {
                        Divider()
                            .overlay(CommeraTheme.Colors.line)
                    }
                }
            }
        } else {
            LazyVGrid(columns: gridColumns, spacing: 24) {
                ForEach(listings) { listing in
                    NavigationLink(value: ProductsRoute.edit(listingID: listing.id, focusSKU: nil)) {
                        ProductGridCardView(listing: listing)
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(.top, CommeraTheme.Spacing.xs)
        }
    }

    @ViewBuilder
    private var lowStockContent: some View {
        let skus = viewModel.filteredLowStockSKUs
        if skus.isEmpty {
            emptyState(noun: "low-stock variants")
        } else {
            VStack(spacing: 0) {
                HStack {
                    Text(viewModel.lowStockBannerText)
                    Spacer()
                    Text("Tap + to restock")
                }
                .font(.subheadline)
                .foregroundStyle(CommeraTheme.Colors.sub)
                .padding(.bottom, CommeraTheme.Spacing.sm)

                LazyVStack(spacing: 0) {
                    ForEach(skus) { sku in
                        LowStockSKURowView(sku: sku) {
                            restockSKU = sku
                        }

                        if sku.id != skus.last?.id {
                            Divider()
                                .overlay(CommeraTheme.Colors.line)
                        }
                    }
                }
            }
        }
    }

    @ViewBuilder
    private func emptyState(noun: String) -> some View {
        if viewModel.hasSearchQuery {
            ContentUnavailableView.search(text: viewModel.searchText)
                .padding(.top, 40)
        } else {
            ContentUnavailableView {
                Label("No \(noun)", image: .commeraIconProducts)
            } description: {
                Text(viewModel.selectedTab == .lowStock ? "Every published size is above its low-stock level." : "Nothing to show in \(viewModel.selectedTab.title).")
            }
            .padding(.top, 40)
        }
    }

    private func toggleLayout() {
        withAnimation(.snappy) {
            viewModel.isListView.toggle()
        }
    }

    private func openScanner() {
        path.append(ProductsRoute.scanner(initialBarcode: nil))
    }
}

#Preview {
    @Previewable @State var path = NavigationPath()
    @Previewable @State var viewModel = ProductsViewModel()
    NavigationStack(path: $path) {
        ProductsView(path: $path, viewModel: viewModel)
    }
    .environment(AppSessionStore())
}
