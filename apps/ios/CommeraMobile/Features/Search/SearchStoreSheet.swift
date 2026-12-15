import CommeraCore
import SwiftUI

/// Global store search sheet launched from the detached Search button on the floating bottom bar.
/// Searches orders, storefront product listings, and long-tail dashboard destinations.
struct SearchStoreSheet: View {
    @Environment(AppSessionStore.self) private var sessionStore
    @Environment(\.dismiss) private var dismiss

    let onSelectOrder: (String) -> Void
    let onSelectProduct: (String) -> Void
    let onOpenDestination: (DashboardDestination) -> Void

    @State private var query = ""
    @State private var orders: [OrderListItem] = []
    @State private var listings: [ProductListing] = []
    @State private var isLoading = false

    private let dashboardDestinations: [DashboardDestination] = [
        .flow,
        .bridgePlayground,
        .customers,
        .discounts,
        .analytics,
        .storeSettings
    ]

    private var trimmedQuery: String {
        query.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private var matchingOrders: [OrderListItem] {
        guard !trimmedQuery.isEmpty else { return Array(orders.prefix(2)) }
        return Array(orders.filter { order in
            order.displayNumber.localizedStandardContains(trimmedQuery)
                || order.name.localizedStandardContains(trimmedQuery)
                || order.customerName.localizedStandardContains(trimmedQuery)
        }.prefix(8))
    }

    private var matchingListings: [ProductListing] {
        guard !trimmedQuery.isEmpty else { return Array(listings.prefix(3)) }
        return Array(listings.filter { listing in
            listing.title.localizedStandardContains(trimmedQuery)
                || (listing.optionLabel?.localizedStandardContains(trimmedQuery) ?? false)
                || listing.sizes.contains { size in
                    size.itemCode.localizedStandardContains(trimmedQuery)
                        || (size.barcode?.localizedStandardContains(trimmedQuery) ?? false)
                }
        }.prefix(8))
    }

    private var matchingDestinations: [DashboardDestination] {
        guard !trimmedQuery.isEmpty else { return [] }
        return dashboardDestinations.filter { destination in
            destination.title.localizedStandardContains(trimmedQuery)
                || destination.path.localizedStandardContains(trimmedQuery)
        }
    }

    var body: some View {
        NavigationStack {
            Group {
                if isLoading && orders.isEmpty && listings.isEmpty {
                    CommeraLoadingView(title: "Loading store index", size: 92)
                } else if matchingOrders.isEmpty && matchingListings.isEmpty && matchingDestinations.isEmpty {
                    ContentUnavailableView.search
                } else {
                    List {
                        if !matchingOrders.isEmpty {
                            Section("Orders") {
                                ForEach(matchingOrders) { order in
                                    Button {
                                        openOrder(order.id)
                                    } label: {
                                        HStack(spacing: CommeraTheme.Spacing.md) {
                                            Image(.commeraIconOrders)
                                                .resizable()
                                                .scaledToFit()
                                                .frame(width: 18, height: 18)
                                                .foregroundStyle(CommeraTheme.Colors.brand)
                                                .frame(width: 34, height: 34)
                                                .background(CommeraTheme.Colors.tint, in: .rect(cornerRadius: 10))

                                            VStack(alignment: .leading, spacing: 2) {
                                                Text("\(order.displayNumber) · \(order.customerName)")
                                                    .font(.body.bold())
                                                    .foregroundStyle(CommeraTheme.Colors.ink)

                                                Text(order.grandTotal, format: .currency(code: order.currency))
                                                    .font(.footnote)
                                                    .foregroundStyle(CommeraTheme.Colors.sub)
                                            }
                                            .frame(minHeight: 44)
                                        }
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }

                        if !matchingListings.isEmpty {
                            Section("Products") {
                                ForEach(matchingListings) { listing in
                                    Button {
                                        openProduct(listing.id)
                                    } label: {
                                        HStack(spacing: CommeraTheme.Spacing.md) {
                                            AuthenticatedImageView(
                                                path: listing.imagePath,
                                                swatchHex: listing.swatchHex,
                                                cornerRadius: 10
                                            )
                                            .frame(width: 44, height: 44)

                                            VStack(alignment: .leading, spacing: 2) {
                                                Text(listing.title)
                                                    .font(.body.bold())
                                                    .foregroundStyle(CommeraTheme.Colors.ink)

                                                Text(listingSubtitle(for: listing))
                                                    .font(.footnote)
                                                    .foregroundStyle(CommeraTheme.Colors.sub)
                                            }
                                            .frame(minHeight: 44)
                                        }
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }

                        if !matchingDestinations.isEmpty {
                            Section("Dashboard areas") {
                                ForEach(matchingDestinations) { destination in
                                    Button {
                                        openDestination(destination)
                                    } label: {
                                        Label(destination.title, image: destination == .flow ? .commeraIconFlow : .commeraIconStorefront)
                                            .foregroundStyle(CommeraTheme.Colors.ink)
                                            .frame(minHeight: 44)
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }
                    }
                }
            }
            .navigationTitle("Search store")
            .navigationBarTitleDisplayMode(.inline)
            .searchable(text: $query, placement: .navigationBarDrawer(displayMode: .always), prompt: "Orders, customers, products")
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done", action: close)
                }
            }
            .task {
                await loadSearchData()
            }
        }
        .presentationDetents([.medium, .large])
    }

    private func loadSearchData() async {
        isLoading = true
        defer { isLoading = false }
        let ordersRepo = sessionStore.makeOrdersRepository()
        let catalogRepo = sessionStore.makeCatalogRepository()
        async let fetchedOrders = try? ordersRepo.fetchOrders(OrderListQuery(tab: .all, pageLength: 40))
        async let fetchedListings = try? catalogRepo.fetchListings()
        orders = (await fetchedOrders)?.orders ?? []
        listings = (await fetchedListings) ?? []
    }

    private func listingSubtitle(for listing: ProductListing) -> String {
        let priceText = listing.price.formatted(.currency(code: listing.currency).precision(.fractionLength(0)))
        return [listing.optionLabel, priceText, listing.lowStockSummary]
            .compactMap { $0 }
            .filter { !$0.isEmpty }
            .joined(separator: " · ")
    }

    private func openOrder(_ orderID: String) {
        dismiss()
        onSelectOrder(orderID)
    }

    private func openProduct(_ listingID: String) {
        dismiss()
        onSelectProduct(listingID)
    }

    private func openDestination(_ destination: DashboardDestination) {
        dismiss()
        onOpenDestination(destination)
    }

    private func close() {
        dismiss()
    }
}
