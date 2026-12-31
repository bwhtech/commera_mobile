import CommeraCore
import SwiftUI

/// Orders tab: title with search and `Sort and filter`, status tabs, and day-grouped order rows.
///
/// The caller owns `viewModel` (so tab, filters and toasts survive pushes and tab switches).
struct OrdersView: View {
    @Bindable var viewModel: OrdersViewModel
    let onOpen: (OrdersRoute) -> Void
    let onOpenSearch: () -> Void

    @Environment(AppSessionStore.self) private var sessionStore
    @Environment(\.isPresented) private var isPresented
    @State private var isShowingFilterSheet = false

    var body: some View {
        ScrollViewReader { proxy in
            List {
                Color.clear
                    .frame(height: 1)
                    .plainListRow()
                    .id("top")
                results
            }
            .plainList()
            .fadesInAfter(isLoading: viewModel.isInitialLoading)
            .savedDataBanner(isShown: sessionStore.isStoreUnreachable && viewModel.page != nil)
            .refreshable {
                await viewModel.refresh(using: sessionStore.makeOrdersRepository(), storeOrigin: storeOrigin)
            }
            .onChange(of: viewModel.selectedTab) {
                proxy.scrollTo("top", anchor: .top)
            }
        }
        .glassHeader(hidesOnScroll: true) {
            VStack(spacing: 0) {
                header

                FilterTabStripView(
                    tabs: OrderTabFilter.allCases,
                    selection: $viewModel.selectedTab,
                    title: \.title
                )
                .padding(.vertical, CommeraTheme.Spacing.xs)
            }
        }
        .background(CommeraTheme.Colors.paper)
        .navigationBarTitleDisplayMode(.inline)
        .toolbarVisibility(isPresented ? .visible : .hidden, for: .navigationBar)
        .task(id: reloadKey) {
            await viewModel.load(
                using: sessionStore.makeOrdersRepository(),
                storeOrigin: storeOrigin,
                saved: sessionStore.savedOrdersRepository()
            )
        }
        .sheet(isPresented: $isShowingFilterSheet) {
            OrderFilterSheet(sort: $viewModel.sortOption, payment: $viewModel.paymentFilter)
        }
        .toastBanner(message: $viewModel.toastMessage)
    }

    private var storeOrigin: String {
        sessionStore.activeStore?.siteOrigin ?? ""
    }

    private var reloadKey: OrdersReloadKey {
        OrdersReloadKey(storeOrigin: storeOrigin, query: viewModel.query, token: viewModel.reloadToken, reconnects: sessionStore.reconnects)
    }

    private var header: some View {
        HStack(spacing: CommeraTheme.Spacing.xs) {
            Text("Orders")
                .font(.largeTitle.bold())
                .kerning(-0.6)
                .lineLimit(1)
                .minimumScaleFactor(0.5)
                .foregroundStyle(CommeraTheme.Colors.ink)
                .frame(maxWidth: .infinity, alignment: .leading)
                .accessibilityAddTraits(.isHeader)

            IconCircleButton(title: "Search orders", icon: .commeraIconSearch, action: onOpenSearch)

            IconCircleButton(
                title: "Sort and filter orders",
                icon: .commeraIconListFilter,
                dotDescription: viewModel.hasCustomSort || viewModel.hasPaymentFilter ? "On" : nil
            ) {
                isShowingFilterSheet = true
            }
        }
        .padding(.leading, CommeraTheme.Spacing.lg)
        .padding(.trailing, CommeraTheme.Spacing.lg)
        .padding(.top, CommeraTheme.Spacing.sm)
    }

    @ViewBuilder
    private var results: some View {
        if let errorMessage = viewModel.errorMessage, viewModel.page == nil {
            StateNoticeView(title: "Couldn't load orders", message: errorMessage, actionTitle: "Try again", action: viewModel.retry)
                .plainListRow()
        } else if viewModel.page == nil {
            LoadingSkeletonView(title: "Loading orders")
                .padding(.top, CommeraTheme.Spacing.lg)
                .plainListRow()
        } else if viewModel.orders.isEmpty, viewModel.hasAllOrders {
            if viewModel.hasFilters {
                StateNoticeView(
                    title: "No matching orders",
                    message: "Try changing your filters.",
                    actionTitle: "Clear filters",
                    action: viewModel.clearFilters
                )
                .plainListRow()
            } else {
                StateNoticeView(title: "No orders yet", message: "New orders will appear here.")
                    .plainListRow()
            }
        } else {
            ForEach(viewModel.dayGroups) { group in
                if let label = group.label {
                    dayHeader(label, count: viewModel.isComplete(group) ? group.orders.count : nil)
                }
                ForEach(group.orders) { order in
                    OrderRowView(order: order, caption: viewModel.rowCaption(for: order), onOpen: onOpen)
                        .onAppear {
                            if viewModel.isNearEnd(order) { loadMore() }
                        }
                }
            }
            if viewModel.hasLoadMoreFailed {
                Button("Load more orders", action: loadMore)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(CommeraTheme.Colors.hot)
                    .frame(maxWidth: .infinity, minHeight: 44)
                    .buttonStyle(.plain)
                    .plainListRow()
            } else if !viewModel.hasAllOrders {
                LoadingSkeletonView(title: "Loading more orders", rows: 1)
                    .padding(.vertical, CommeraTheme.Spacing.md)
                    .plainListRow()
                    .onAppear(perform: loadMore)
            }
        }
    }

    private func loadMore() {
        Task { await viewModel.loadMore(using: sessionStore.makeOrdersRepository()) }
    }

    private func dayHeader(_ label: String, count: Int?) -> some View {
        HStack(alignment: .firstTextBaseline) {
            Text(label)
                .font(.headline)
                .foregroundStyle(CommeraTheme.Colors.ink)
                .frame(maxWidth: .infinity, alignment: .leading)
                .accessibilityAddTraits(.isHeader)
            if let count {
                Text("^[\(count) order](inflect: true)")
                    .font(.subheadline)
                    .foregroundStyle(CommeraTheme.Colors.sub)
            }
        }
        .padding(.top, 14)
        .plainListRow()
    }
}

#Preview {
    @Previewable @State var viewModel = OrdersViewModel()
    NavigationStack {
        OrdersView(viewModel: viewModel, onOpen: { _ in }, onOpenSearch: {})
    }
    .environment(AppSessionStore())
}
