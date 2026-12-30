import AuthenticationServices
import CommeraCore
import SwiftUI

struct StoreSignInView: View {
    @Environment(AppSessionStore.self) private var sessionStore
    @Environment(\.webAuthenticationSession) private var webAuthenticationSession
    @Environment(\.dismiss) private var dismiss

    let isModal: Bool
    var onSignedIn: (() -> Void)? = nil

    @State private var siteURLText = ""

    private var isBusy: Bool {
        sessionStore.isDiscoveringSite || sessionStore.isSigningIn
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: CommeraTheme.Spacing.xl) {
                VStack(alignment: .leading, spacing: CommeraTheme.Spacing.sm) {
                    CommeraMarkView(size: 44)

                    Text("Connect a Commera store")
                        .font(.title2.bold())
                        .foregroundStyle(CommeraTheme.Colors.ink)

                    Text("Enter your store's web address to sign in.")
                        .font(.subheadline)
                        .foregroundStyle(CommeraTheme.Colors.sub)
                }

                VStack(alignment: .leading, spacing: CommeraTheme.Spacing.md) {
                    VStack(alignment: .leading, spacing: CommeraTheme.Spacing.xs) {
                        Text("Web address")
                            .font(.footnote.bold())
                            .foregroundStyle(CommeraTheme.Colors.sub)

                        TextField("https://yourstore.com", text: $siteURLText)
                            .accessibilityIdentifier("storeURLField")
                            .textInputAutocapitalization(.never)
                            .autocorrectionDisabled()
                            .keyboardType(.URL)
                            .submitLabel(.continue)
                            .onSubmit(probeSite)
                            .padding(CommeraTheme.Spacing.md)
                            .background(CommeraTheme.Colors.light, in: .rect(cornerRadius: CommeraTheme.Radii.control))
                    }

                    if let errorMessage = sessionStore.errorMessage {
                        Label(errorMessage, systemImage: "exclamationmark.circle")
                            .accessibilityIdentifier("signInErrorLabel")
                            .font(.footnote)
                            .foregroundStyle(CommeraTheme.Colors.bad)
                    }

                    Button(action: probeSite) {
                        HStack(spacing: CommeraTheme.Spacing.sm) {
                            if isBusy {
                                ProgressView()
                                    .tint(.white)
                            }
                            Text(continueTitle)
                                .font(.body.bold())
                        }
                        .frame(maxWidth: .infinity, minHeight: 48)
                    }
                    .accessibilityIdentifier("continueStoreURLButton")
                    .buttonStyle(.borderedProminent)
                    .disabled(isBusy)

                    Text("By continuing, you agree to the [terms of use](https://commera.app/terms/#mobile-app)")
                        .font(.footnote)
                        .foregroundStyle(CommeraTheme.Colors.sub)
                        .tint(CommeraTheme.Colors.hot)

                    if !sessionStore.stores.contains(where: \.isDemo) {
                        Button(action: openDemoStore) {
                            Text("Try demo store")
                                .font(.body.weight(.semibold))
                                .foregroundStyle(CommeraTheme.Colors.ink)
                                .frame(maxWidth: .infinity, minHeight: 54)
                                .overlay { Capsule().stroke(CommeraTheme.Colors.line) }
                                .contentShape(.capsule)
                        }
                        .buttonStyle(.plain)
                        .disabled(isBusy)
                    }
                }
            }
            .padding(CommeraTheme.Spacing.lg)
        }
        .background(CommeraTheme.Colors.paper)
        .navigationTitle("Sign in")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            if isModal {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel", action: close)
                }
            }
        }
    }

    private var continueTitle: String {
        if sessionStore.isDiscoveringSite { return "Checking site..." }
        if sessionStore.isSigningIn { return "Signing in..." }
        return "Continue"
    }

    private func probeSite() {
        Task {
            guard let discovery = await sessionStore.discoverStore(rawInput: siteURLText) else { return }
            let signedIn = await sessionStore.signInWithOAuth(discovery: discovery) { url, scheme in
                try await webAuthenticationSession.authenticate(
                    using: url,
                    callbackURLScheme: scheme,
                    preferredBrowserSession: .ephemeral
                )
            }
            if signedIn {
                finish()
            }
        }
    }

    private func openDemoStore() {
        Task {
            await sessionStore.signInDemoStore()
            finish()
        }
    }

    private func finish() {
        onSignedIn?()
        if isModal {
            dismiss()
        }
    }

    private func close() {
        sessionStore.errorMessage = nil
        dismiss()
    }
}

#Preview {
    NavigationStack {
        StoreSignInView(isModal: false)
    }
    .environment(AppSessionStore())
}
