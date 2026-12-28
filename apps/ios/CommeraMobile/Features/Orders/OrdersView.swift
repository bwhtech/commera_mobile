import CommeraCore
import SwiftUI

/// Native Orders queue (prototype `02-orders`): large title with sort and payment-filter buttons,
/// search, status tabs, and day-grouped order rows on the white paper canvas.
///
/// The caller owns `viewModel` (so tab, filters and toasts survive pushes and tab switches) and
/// drives navigation through `onSelectOrder`, which receives the order `name` for `OrdersRoute.detail`.
struct OrdersView: View {
    @Bindable var viewModel: OrdersViewModel
    let onSelectOrder: (String) -> Void

    @Environment(AppSessionStore.self) private var sessionStore
    @State private var isShowingSortSheet = false
    @State private var isShowingPaymentSheet = false

    var body: some View {
        ScrollViewReader { proxy in
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 0, pinnedViews: .sectionHeaders) {
                    header
                        .id("top")

                    SearchFieldBar(text: $viewModel.searchText, prompt: "Search orders")
                        .padding(.horizontal, CommeraTheme.Spacing.xl)

                    Section {
                        results
                            .padding(.horizontal, CommeraTheme.Spacing.xl)
                            .padding(.top, CommeraTheme.Spacing.md)
                    } header: {
                        FilterTabStripView(
                            tabs: OrderTabFilter.allCases,
                            selection: $viewModel.selectedTab,
                            title: \.title
                        )
                        .padding(.vertical, 8)
                        .background(CommeraTheme.Colors.paper)
                    }
                }
                .padding(.bottom, CommeraTheme.Spacing.xl)
            }
            .overlay(alignment: .top) {
                Color.clear
                    .frame(height: 0)
                    .background(CommeraTheme.Colors.paper, ignoresSafeAreaEdges: .top)
            }
            .onChange(of: viewModel.selectedTab) { proxy.scrollTo("top", anchor: .top) }
        }
        .scrollDismissesKeyboard(.interactively)
        .background(CommeraTheme.Colors.paper)
        .toolbarVisibility(.hidden, for: .navigationBar)
        .refreshable {
            await viewModel.refresh(using: sessionStore.makeOrdersRepository(), storeOrigin: storeOrigin)
        }
        .task(id: reloadKey) {
            await viewModel.load(using: sessionStore.makeOrdersRepository(), storeOrigin: storeOrigin)
        }
        .sheet(isPresented: $isShowingSortSheet) {
            OrderSortSheet(selection: $viewModel.sortOption)
        }
        .sheet(isPresented: $isShowingPaymentSheet) {
            OrderPaymentFilterSheet(selection: $viewModel.paymentFilter)
        }
        .toastBanner(message: $viewModel.toastMessage)
    }

    private var storeOrigin: String {
        sessionStore.activeStore?.siteOrigin ?? ""
    }

    private var reloadKey: OrdersReloadKey {
        OrdersReloadKey(storeOrigin: storeOrigin, query: viewModel.query, token: viewModel.reloadToken)
    }

    private var header: some View {
        HStack(spacing: 9) {
            Text("Orders")
                .font(.largeTitle.weight(.bold))
                .tracking(-1.4)
                .foregroundStyle(CommeraTheme.Colors.ink)
                .frame(maxWidth: .infinity, alignment: .leading)
                .accessibilityAddTraits(.isHeader)

            IconCircleButton(title: "Sort orders", icon: .commeraIconArrowDownUp) {
                isShowingSortSheet = true
            }
            .overlay(alignment: .topTrailing) {
                activeDot(isVisible: viewModel.hasCustomSort)
            }
            .accessibilityValue(viewModel.sortOption.title)

            IconCircleButton(title: "Filter orders", icon: .commeraIconListFilter) {
                isShowingPaymentSheet = true
            }
            .overlay(alignment: .topTrailing) {
                activeDot(isVisible: viewModel.hasPaymentFilter)
            }
            .accessibilityValue(viewModel.paymentFilter.title)
        }
        .padding(.horizontal, CommeraTheme.Spacing.xl)
        .padding(.top, 10)
        .padding(.bottom, 17)
    }

    @ViewBuilder
    private var results: some View {
        if let errorMessage = viewModel.errorMessage, viewModel.page == nil {
            OrdersLoadErrorView(message: errorMessage) {
                viewModel.retry()
            }
        } else if viewModel.page == nil {
            CommeraLoadingView(title: "Loading orders", illustration: .onTheMove)
                .padding(.top, 40)
        } else if viewModel.orders.isEmpty {
            OrdersEmptyStateView {
                viewModel.clearSearchAndFilters()
            }
        } else {
            LazyVStack(alignment: .leading, spacing: 0) {
                ForEach(viewModel.dayGroups) { group in
                    if let label = group.label {
                        Text(label)
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(CommeraTheme.Colors.sub)
                            .padding(.top, 9)
                            .padding(.bottom, 3)
                            .accessibilityAddTraits(.isHeader)
                    }

                    ForEach(group.orders) { order in
                        if order.id != group.orders.first?.id {
                            OrderHairlineDivider()
                        }
                        Button {
                            onSelectOrder(order.name)
                        } label: {
                            OrderRowView(order: order, caption: viewModel.rowCaption(for: order))
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
        }
    }

    @ViewBuilder
    private func activeDot(isVisible: Bool) -> some View {
        if isVisible {
            Circle()
                .fill(CommeraTheme.Colors.brand)
                .stroke(CommeraTheme.Colors.paper, lineWidth: 1.5)
                .frame(width: 9, height: 9)
                .offset(x: -7, y: 7)
                .allowsHitTesting(false)
                .accessibilityHidden(true)
        }
    }
}

#Preview {
    @Previewable @State var viewModel = OrdersViewModel()
    NavigationStack {
        OrdersView(viewModel: viewModel) { _ in }
    }
    .environment(AppSessionStore())
}
