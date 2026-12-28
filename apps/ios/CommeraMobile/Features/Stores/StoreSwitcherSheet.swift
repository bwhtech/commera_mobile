import CommeraCore
import SwiftUI

/// Multi-store switcher sheet supporting live store switching, adding Frappe sites, and local-first sign-out.
struct StoreSwitcherSheet: View {
    @Environment(AppSessionStore.self) private var sessionStore
    @Environment(\.dismiss) private var dismiss

    @State private var storePendingRemoval: StoreAccount?

    var body: some View {
        NavigationStack {
            List {
                Section("Connected stores") {
                    ForEach(sessionStore.stores) { store in
                        Button {
                            selectStore(store)
                        } label: {
                            HStack(spacing: CommeraTheme.Spacing.md) {
                                CommeraMarkView(size: 32)

                                VStack(alignment: .leading, spacing: 2) {
                                    HStack(spacing: CommeraTheme.Spacing.xs) {
                                        Text(store.storeName)
                                            .font(.body.bold())
                                            .foregroundStyle(CommeraTheme.Colors.ink)

                                        Text("Live")
                                            .font(.caption.bold())
                                            .foregroundStyle(CommeraTheme.Colors.good)
                                            .padding(.horizontal, 6)
                                            .padding(.vertical, 2)
                                            .background(CommeraTheme.Colors.mint, in: .capsule)
                                    }

                                    Text(store.hostDisplay)
                                        .font(.footnote)
                                        .foregroundStyle(CommeraTheme.Colors.sub)
                                }

                                Spacer()

                                if store.id == sessionStore.activeStore?.id {
                                    Image(systemName: "checkmark")
                                        .font(.body.bold())
                                        .foregroundStyle(CommeraTheme.Colors.hot)
                                        .accessibilityLabel("Current store")
                                }
                            }
                            .frame(minHeight: 44)
                        }
                        .swipeActions(edge: .trailing) {
                            Button("Sign out", systemImage: "rectangle.portrait.and.arrow.right", role: .destructive) {
                                storePendingRemoval = store
                            }
                        }
                    }

                    NavigationLink(value: StoreSwitcherRoute.addStore) {
                        Label("Connect another store", systemImage: "plus.circle")
                            .foregroundStyle(CommeraTheme.Colors.hot)
                            .frame(minHeight: 44)
                    }
                    .accessibilityIdentifier("connectFrappeStoreButton")
                }

                if let activeStore = sessionStore.activeStore {
                    Section("Current store") {
                        LabeledContent("Location", value: activeStore.locationName)
                        LabeledContent("Currency", value: activeStore.currencyCode)
                    }
                }
            }
            .navigationTitle("Stores")
            .navigationBarTitleDisplayMode(.inline)
            .navigationDestination(for: StoreSwitcherRoute.self) { route in
                switch route {
                case .addStore:
                    StoreSignInView(isModal: false) {
                        dismiss()
                    }
                }
            }
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done", action: close)
                }
            }
            .confirmationDialog(
                "Sign out of store?",
                item: $storePendingRemoval,
                titleVisibility: .visible
            ) { store in
                Button("Sign out of \(store.storeName)", role: .destructive) {
                    removeStore(store)
                }
            } message: { _ in
                Text("You'll need to sign in again to manage this store.")
            }
        }
    }

    private func selectStore(_ store: StoreAccount) {
        Task {
            await sessionStore.selectStore(store)
            dismiss()
        }
    }

    private func removeStore(_ store: StoreAccount) {
        storePendingRemoval = nil
        Task {
            await sessionStore.removeStore(store)
        }
    }

    private func close() {
        dismiss()
    }
}
