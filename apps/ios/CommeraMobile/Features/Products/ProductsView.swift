import CommeraCore
import SwiftUI

/// Products tab root (prototype `productList`): grid or list of storefront listings, a flat Low stock
/// SKU queue with 1-tap restock, tabs, and buttons for search and the barcode scanner. Every product opens
/// `EditProductView` one tap deep.
struct ProductsView: View {
    @Bindable var viewModel: ProductsViewModel
    let onOpenSearch: () -> Void
    let onOpenScanner: () -> Void

    @Environment(AppSessionStore.self) private var sessionStore
    @Environment(\.isPresented) private var isPresented
    @State private var restockSKU: FlatInventorySKU?
    @State private var editedListing: ProductListing?
    @State private var phoneWidths = 1
    @AppStorage("commera.productsListView") private var isListView = false
    @Namespace private var photoNamespace

    @Environment(\.dynamicTypeSize) private var typeSize

    private var gridColumns: [GridItem] {
        Array(repeating: GridItem(.flexible(), spacing: 14, alignment: .top), count: (typeSize.isAccessibilitySize ? 1 : 2) * phoneWidths)
    }

    var body: some View {
        ScrollView {
            content
                .padding(.horizontal, CommeraTheme.Spacing.lg)
                .padding(.top, CommeraTheme.Spacing.md)
                .padding(.bottom, CommeraTheme.Spacing.xl)
        }
        .id(viewModel.selectedTab)
        .onGeometryChange(for: Int.self) { max(1, Int($0.size.width / 360)) } action: { phoneWidths = $0 }
        .fadesInAfter(isLoading: !viewModel.hasLoaded && viewModel.errorMessage == nil)
        .savedDataBanner(isShown: sessionStore.isStoreUnreachable && viewModel.hasLoaded)
        .refreshable {
            await viewModel.refresh()
        }
        .glassHeader(hidesOnScroll: true) {
            VStack(spacing: 0) {
                header

                FilterTabStripView(
                    tabs: ProductTabFilter.allCases,
                    selection: $viewModel.selectedTab,
                    title: \.title
                )
                .padding(.vertical, CommeraTheme.Spacing.xs)
            }
        }
        .background(CommeraTheme.Colors.paper)
        .navigationBarTitleDisplayMode(.inline)
        .toolbarVisibility(isPresented ? .visible : .hidden, for: .navigationBar)
        .task(id: "\(sessionStore.activeStore?.siteOrigin ?? "") \(sessionStore.reconnects)") {
            await viewModel.load(
                using: sessionStore.makeCatalogRepository(),
                storeID: sessionStore.activeStore?.siteOrigin,
                saved: sessionStore.savedCatalogRepository()
            )
        }
        .sheet(item: $restockSKU) { sku in
            StockAdjustSheet(sku: sku) { mode, quantity in
                try await viewModel.adjustStock(sku: sku, mode: mode, quantity: quantity)
            }
        }
        .fullScreenCover(item: $editedListing, onDismiss: reload) { listing in
            NavigationStack {
                EditProductView(listingID: listing.id)
            }
            .navigationTransition(.zoom(sourceID: listing.id, in: photoNamespace))
        }
        .toastBanner(message: $viewModel.toastMessage)
    }

    private func reload() {
        Task { await viewModel.refresh() }
    }

    private var header: some View {
        HStack(spacing: CommeraTheme.Spacing.xs) {
            Text("Products")
                .font(.largeTitle.bold())
                .kerning(-0.6)
                .lineLimit(1)
                .minimumScaleFactor(0.5)
                .foregroundStyle(CommeraTheme.Colors.ink)
                .accessibilityAddTraits(.isHeader)

            Spacer()

            IconCircleButton(title: "Search products", icon: .commeraIconSearch, action: onOpenSearch)

            if !viewModel.selectedTab.showsSKURows {
                IconCircleButton(
                    title: isListView ? "Show as grid" : "Show as list",
                    icon: isListView ? .commeraIconLayoutGrid : .commeraIconList,
                    action: toggleLayout
                )
            }

            IconCircleButton(title: "Scan inventory", icon: .commeraIconScanBarcode, action: onOpenScanner)
        }
        .padding(.leading, CommeraTheme.Spacing.lg)
        .padding(.trailing, CommeraTheme.Spacing.lg)
        .padding(.top, CommeraTheme.Spacing.sm)
    }

    @ViewBuilder
    private var content: some View {
        if viewModel.isLoading, !viewModel.hasLoaded {
            CommeraLoadingView(title: "Loading catalog", illustration: .catalogShuffle)
                .padding(.top, 40)
        } else if let errorMessage = viewModel.errorMessage, !viewModel.hasLoaded {
            StateNoticeView(title: "Couldn't load products", message: errorMessage, actionTitle: "Try again") {
                Task {
                    await viewModel.load(
                        using: sessionStore.makeCatalogRepository(),
                        storeID: sessionStore.activeStore?.siteOrigin,
                        saved: sessionStore.savedCatalogRepository()
                    )
                }
            }
        } else if viewModel.selectedTab.showsSKURows {
            lowStockContent
        } else {
            listingContent
        }
    }

    @ViewBuilder
    private var listingContent: some View {
        let listings = viewModel.listings(in: viewModel.selectedTab)
        if listings.isEmpty {
            emptyState
        } else if isListView {
            LazyVStack(spacing: 0) {
                ForEach(listings) { listing in
                    NavigationLink(value: ProductsRoute.edit(listingID: listing.id, focusSKU: nil)) {
                        ProductListRowView(listing: listing)
                    }
                    .buttonStyle(.plain)
                    .restockMenu(for: listing) { restockSKU = $0 }

                    if listing.id != listings.last?.id {
                        Divider()
                            .overlay(CommeraTheme.Colors.line)
                    }
                }
            }
        } else {
            LazyVGrid(columns: gridColumns, spacing: 24) {
                ForEach(listings) { listing in
                    Button {
                        editedListing = listing
                    } label: {
                        ProductGridCardView(listing: listing, photoNamespace: photoNamespace)
                    }
                    .buttonStyle(.plain)
                    .restockMenu(for: listing) { restockSKU = $0 }
                }
            }
            .padding(.top, CommeraTheme.Spacing.xs)
        }
    }

    @ViewBuilder
    private var lowStockContent: some View {
        let skus = viewModel.lowStockSKUs
        if skus.isEmpty {
            emptyState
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

    private var emptyState: some View {
        switch viewModel.selectedTab {
        case .all: StateNoticeView(title: "No products yet", message: "Products you add to your store will appear here.")
        case .active: StateNoticeView(title: "No active products", message: "Published products will appear here.")
        case .lowStock: StateNoticeView(title: "Nothing low on stock", message: "Every published size is above its low-stock level.")
        case .draft: StateNoticeView(title: "No drafts", message: "Unpublished products will appear here.")
        }
    }

    private func toggleLayout() {
        withAnimation(.snappy) {
            isListView.toggle()
        }
    }
}

#Preview {
    @Previewable @State var viewModel = ProductsViewModel()
    NavigationStack {
        ProductsView(viewModel: viewModel, onOpenSearch: {}, onOpenScanner: {})
    }
    .environment(AppSessionStore())
}
