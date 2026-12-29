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

    @State private var isConfirmingSignOut = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: CommeraTheme.Spacing.sm) {
                VStack(spacing: 0) {
                    storeRow
                    row("Connect another store", icon: .commeraIconPlus, action: onOpenSignIn)
                }

                Divider().merchantHairline()

                row("Scan inventory", icon: .commeraIconScanBarcode, action: onOpenScanner)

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
                VStack(spacing: 0) {
                    row("Privacy policy", icon: .commeraIconReceiptText, opensBrowser: true) {
                        openURL(URL(string: "https://commera.app/privacy")!)
                    }
                    row("Report content or user", icon: .commeraIconTriangleAlert, opensBrowser: true) {
                        openURL(URL(string: "https://commera.app/report/")!)
                    }
                }

                Divider().merchantHairline()

                signOutRow
            }
            .padding(.horizontal, CommeraTheme.Spacing.lg)
            .padding(.top, CommeraTheme.Spacing.sm)
            .padding(.bottom, CommeraTheme.Spacing.xl)
        }
        .background(CommeraTheme.Colors.paper)
        .navigationTitle("Menu")
        .navigationBarTitleDisplayMode(.large)
    }

    private var signOutRow: some View {
        Button {
            isConfirmingSignOut = true
        } label: {
            HStack(spacing: CommeraTheme.Spacing.md) {
                Image(systemName: "rectangle.portrait.and.arrow.right")
                    .font(.title3)
                    .frame(width: 34)
                    .accessibilityHidden(true)
                Text("Sign out")
                    .font(.body.weight(.medium))
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            .foregroundStyle(CommeraTheme.Colors.bad)
            .frame(minHeight: 48)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .confirmationDialog("Sign out?", isPresented: $isConfirmingSignOut, titleVisibility: .visible) {
            Button("Sign out", role: .destructive) {
                guard let store = sessionStore.activeStore else { return }
                Task { await sessionStore.removeStore(store) }
            }
        } message: {
            Text("You'll need to sign in again to manage this store.")
        }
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

    private func row(_ title: String, icon: ImageResource, opensBrowser: Bool = false, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            MenuRowLabel(title: title, icon: icon, opensBrowser: opensBrowser)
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
