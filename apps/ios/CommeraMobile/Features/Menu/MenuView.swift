import CommeraCore
import SwiftUI

/// Menu tab: store, stock tools, notification and appearance settings, and the store dashboard pages.
struct MenuView: View {
    @Environment(AppSessionStore.self) private var sessionStore
    @Environment(\.openURL) private var openURL

    let onOpenStoreSwitcher: () -> Void
    let onOpenSignIn: () -> Void
    let onOpenDestination: (DashboardDestination) -> Void
    var onOpenScanner: () -> Void = {}
    var onOpenLowStock: () -> Void = {}

    private var lowStockValue: String {
        sessionStore.homeMetrics.map { "\($0.attention.lowStock)" } ?? ""
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: CommeraTheme.Spacing.sm) {
                VStack(spacing: 0) {
                    storeRow
                    row("Connect another store", icon: .commeraIconPlus, action: onOpenSignIn)
                }

                Divider().merchantHairline()

                VStack(spacing: 0) {
                    row("Scan inventory", icon: .commeraIconScanBarcode, action: onOpenScanner)
                    row("Low stock", icon: .commeraIconPackage, value: lowStockValue, action: onOpenLowStock)
                }

                Divider().merchantHairline()

                NavigationLink(value: MenuRoute.pushSettings) {
                    MenuRowLabel(title: "Notification settings", icon: .commeraIconSettings2)
                }
                .buttonStyle(.plain)
                AppearanceView()

                Divider().merchantHairline()

                heading("Store dashboard")
                VStack(spacing: 0) {
                    row("Customers", icon: .commeraIconCustomers) { onOpenDestination(.customers) }
                    row("Discounts", icon: .commeraIconDiscounts) { onOpenDestination(.discounts) }
                    row("Full analytics", icon: .commeraIconAnalytics) { onOpenDestination(.analytics) }
                    row("Store settings", icon: .commeraIconStorefront) { onOpenDestination(.storeSettings) }
                }

                Divider().merchantHairline()

                heading("Help and legal")
                row("Privacy policy", icon: .commeraIconReceiptText) {
                    openURL(URL(string: "https://commera.app/privacy")!)
                }
            }
            .padding(.horizontal, CommeraTheme.Spacing.lg)
            .padding(.top, CommeraTheme.Spacing.sm)
            .padding(.bottom, CommeraTheme.Spacing.xl)
        }
        .background(CommeraTheme.Colors.paper)
        .navigationTitle("Menu")
        .navigationBarTitleDisplayMode(.large)
    }

    private var storeRow: some View {
        Button(action: onOpenStoreSwitcher) {
            HStack(spacing: CommeraTheme.Spacing.md) {
                CommeraMarkView(size: 34)

                VStack(alignment: .leading, spacing: 1) {
                    Text(sessionStore.activeStore?.storeName ?? "Commera")
                        .font(.headline)
                        .foregroundStyle(CommeraTheme.Colors.ink)
                    Text("Store details")
                        .font(.subheadline)
                        .foregroundStyle(CommeraTheme.Colors.sub)
                }
                .frame(maxWidth: .infinity, alignment: .leading)

                Image(systemName: "chevron.right")
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(CommeraTheme.Colors.sub)
                    .accessibilityHidden(true)
            }
            .padding(.vertical, CommeraTheme.Spacing.md)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityHint("Switch store")
    }

    private func heading(_ title: String) -> some View {
        Text(title)
            .font(.subheadline.weight(.semibold))
            .foregroundStyle(CommeraTheme.Colors.sub)
            .padding(.top, CommeraTheme.Spacing.sm)
            .accessibilityAddTraits(.isHeader)
    }

    private func row(_ title: String, icon: ImageResource, value: String = "", action: @escaping () -> Void) -> some View {
        Button(action: action) {
            MenuRowLabel(title: title, icon: icon, value: value)
        }
        .buttonStyle(.plain)
    }
}

#Preview {
    NavigationStack {
        MenuView(
            onOpenStoreSwitcher: {},
            onOpenSignIn: {},
            onOpenDestination: { _ in }
        )
    }
    .environment(AppSessionStore())
}
