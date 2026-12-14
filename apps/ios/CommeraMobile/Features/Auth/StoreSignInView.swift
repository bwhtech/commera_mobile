import AuthenticationServices
import CommeraCore
import SwiftUI

/// Two-step Original Frappe store sign-in flow:
/// 1. Enter Tailscale or production Commera site URL and verify reachability / OAuth discovery.
/// 2. Authenticate via ephemeral `ASWebAuthenticationSession` (OAuth 2 PKCE) or Frappe API Key/Secret.
struct StoreSignInView: View {
    @Environment(AppSessionStore.self) private var sessionStore
    @Environment(\.webAuthenticationSession) private var webAuthenticationSession
    @Environment(\.dismiss) private var dismiss

    let isModal: Bool
    var onSignedIn: (() -> Void)? = nil

    @State private var siteURLText = ""
    @State private var discovery: SiteDiscoveryResult?
    @State private var loginMethod: LoginMethod = .oauthPKCE
    @State private var clientIDText = ""
    @State private var apiKeyText = ""
    @State private var apiSecretText = ""
    @State private var copiedRedirectURI = false

    private var redirectURI: String {
        "\(FrappeOAuthConfiguration.defaultRedirectScheme)://oauth"
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: CommeraTheme.Spacing.xl) {
                VStack(alignment: .leading, spacing: CommeraTheme.Spacing.sm) {
                    CommeraMarkView(size: 44)

                    Text("Connect a Commera store")
                        .font(.title2.bold())
                        .foregroundStyle(CommeraTheme.Colors.ink)

                    Text("Works with production stores or a local bench exposed over Tailscale.")
                        .font(.subheadline)
                        .foregroundStyle(CommeraTheme.Colors.sub)
                }

                if let discovery {
                    VStack(alignment: .leading, spacing: CommeraTheme.Spacing.lg) {
                        HStack(spacing: CommeraTheme.Spacing.md) {
                            Image(systemName: "checkmark.circle.fill")
                                .font(.title3)
                                .foregroundStyle(CommeraTheme.Colors.good)

                            VStack(alignment: .leading, spacing: 2) {
                                Text(discovery.discoveredStoreName ?? discovery.hostDisplay)
                                    .font(.headline.bold())
                                    .foregroundStyle(CommeraTheme.Colors.ink)

                                Text(discovery.siteOrigin)
                                    .font(.footnote)
                                    .foregroundStyle(CommeraTheme.Colors.sub)
                            }

                            Spacer()

                            Button("Change", action: resetSiteDiscovery)
                                .font(.subheadline.bold())
                        }
                        .padding(CommeraTheme.Spacing.md)
                        .background(CommeraTheme.Colors.mint.opacity(0.6), in: .rect(cornerRadius: CommeraTheme.Radii.control))

                        Picker("Authentication method", selection: $loginMethod) {
                            ForEach(LoginMethod.allCases) { method in
                                Text(method.title).tag(method)
                            }
                        }
                        .pickerStyle(.segmented)

                        if loginMethod == .oauthPKCE {
                            VStack(alignment: .leading, spacing: CommeraTheme.Spacing.md) {
                                if discovery.discoveredClientID != nil {
                                    Label("OAuth Client ID auto-discovered from site", systemImage: "sparkles")
                                        .font(.footnote.bold())
                                        .foregroundStyle(CommeraTheme.Colors.good)
                                } else {
                                    VStack(alignment: .leading, spacing: CommeraTheme.Spacing.xs) {
                                        Text("OAuth Client ID")
                                            .font(.footnote.bold())
                                            .foregroundStyle(CommeraTheme.Colors.sub)

                                        TextField("Paste OAuth Client ID from Frappe Desk", text: $clientIDText)
                                            .accessibilityIdentifier("oauthClientIDField")
                                            .textInputAutocapitalization(.never)
                                            .autocorrectionDisabled()
                                            .padding(CommeraTheme.Spacing.md)
                                            .background(CommeraTheme.Colors.surface, in: .rect(cornerRadius: CommeraTheme.Radii.control))
                                    }

                                    VStack(alignment: .leading, spacing: CommeraTheme.Spacing.xs) {
                                        HStack {
                                            Text("Redirect URI: \(redirectURI)")
                                                .font(.footnote.monospaced())
                                                .foregroundStyle(CommeraTheme.Colors.sub)
                                                .lineLimit(1)

                                            Spacer()

                                            Button(copiedRedirectURI ? "Copied" : "Copy", action: copyRedirectURI)
                                                .font(.footnote.bold())
                                        }

                                        Text("In Frappe Desk → OAuth Client: Grant Type = Authorization Code, Token Endpoint Auth Method = None.")
                                            .font(.footnote)
                                            .foregroundStyle(CommeraTheme.Colors.sub)
                                    }
                                    .padding(CommeraTheme.Spacing.md)
                                    .background(CommeraTheme.Colors.surface, in: .rect(cornerRadius: CommeraTheme.Radii.control))
                                }

                                Button(action: signInWithOAuth) {
                                    HStack(spacing: CommeraTheme.Spacing.sm) {
                                        if sessionStore.isSigningIn {
                                            ProgressView()
                                                .tint(.white)
                                        }
                                        Text(sessionStore.isSigningIn ? "Signing in..." : "Sign in with Frappe OAuth")
                                            .font(.body.bold())
                                    }
                                    .frame(maxWidth: .infinity, minHeight: 48)
                                }
                                .accessibilityIdentifier("signInWithOAuthButton")
                                .buttonStyle(.borderedProminent)
                                .disabled(sessionStore.isSigningIn)
                            }
                        } else {
                            VStack(alignment: .leading, spacing: CommeraTheme.Spacing.md) {
                                VStack(alignment: .leading, spacing: CommeraTheme.Spacing.xs) {
                                    Text("API Key")
                                        .font(.footnote.bold())
                                        .foregroundStyle(CommeraTheme.Colors.sub)

                                    TextField("From Frappe User → API Access", text: $apiKeyText)
                                        .textInputAutocapitalization(.never)
                                        .autocorrectionDisabled()
                                        .padding(CommeraTheme.Spacing.md)
                                        .background(CommeraTheme.Colors.surface, in: .rect(cornerRadius: CommeraTheme.Radii.control))
                                }

                                VStack(alignment: .leading, spacing: CommeraTheme.Spacing.xs) {
                                    Text("API Secret")
                                        .font(.footnote.bold())
                                        .foregroundStyle(CommeraTheme.Colors.sub)

                                    SecureField("Paste API Secret", text: $apiSecretText)
                                        .textInputAutocapitalization(.never)
                                        .autocorrectionDisabled()
                                        .padding(CommeraTheme.Spacing.md)
                                        .background(CommeraTheme.Colors.surface, in: .rect(cornerRadius: CommeraTheme.Radii.control))
                                }

                                Text("Stored in this device's Keychain per site origin. Ideal for quick Tailscale bench testing before setting up an OAuth Client.")
                                    .font(.footnote)
                                    .foregroundStyle(CommeraTheme.Colors.sub)

                                Button(action: signInWithAPIToken) {
                                    HStack(spacing: CommeraTheme.Spacing.sm) {
                                        if sessionStore.isSigningIn {
                                            ProgressView()
                                                .tint(.white)
                                        }
                                        Text(sessionStore.isSigningIn ? "Verifying store..." : "Verify & Sign in")
                                            .font(.body.bold())
                                    }
                                    .frame(maxWidth: .infinity, minHeight: 48)
                                }
                                .buttonStyle(.borderedProminent)
                                .disabled(sessionStore.isSigningIn)
                            }
                        }

                        if let errorMessage = sessionStore.errorMessage {
                            Label(errorMessage, systemImage: "exclamationmark.circle")
                                .accessibilityIdentifier("signInErrorLabel")
                                .font(.footnote)
                                .foregroundStyle(CommeraTheme.Colors.bad)
                        }
                    }
                    .padding(CommeraTheme.Spacing.lg)
                    .background(CommeraTheme.Colors.paper, in: .rect(cornerRadius: CommeraTheme.Radii.card))
                } else {
                    VStack(alignment: .leading, spacing: CommeraTheme.Spacing.md) {
                        VStack(alignment: .leading, spacing: CommeraTheme.Spacing.xs) {
                            Text("Store URL")
                                .font(.footnote.bold())
                                .foregroundStyle(CommeraTheme.Colors.sub)

                            TextField("https://my-mac.tailxxxx.ts.net", text: $siteURLText)
                                .accessibilityIdentifier("storeURLField")
                                .textInputAutocapitalization(.never)
                                .autocorrectionDisabled()
                                .keyboardType(.URL)
                                .submitLabel(.continue)
                                .onSubmit(probeSite)
                                .padding(CommeraTheme.Spacing.md)
                                .background(CommeraTheme.Colors.surface, in: .rect(cornerRadius: CommeraTheme.Radii.control))
                        }

                        Text("Accepts Tailscale HTTPS (`*.ts.net`), Tailscale IP with port (`http://100.x.y.z:8000`), or any Frappe Commera domain.")
                            .font(.footnote)
                            .foregroundStyle(CommeraTheme.Colors.sub)

                        if let errorMessage = sessionStore.errorMessage {
                            Label(errorMessage, systemImage: "exclamationmark.circle")
                                .accessibilityIdentifier("signInErrorLabel")
                                .font(.footnote)
                                .foregroundStyle(CommeraTheme.Colors.bad)
                        }

                        Button(action: probeSite) {
                            HStack(spacing: CommeraTheme.Spacing.sm) {
                                if sessionStore.isDiscoveringSite {
                                    ProgressView()
                                        .tint(.white)
                                }
                                Text(sessionStore.isDiscoveringSite ? "Checking site..." : "Continue")
                                    .font(.body.bold())
                            }
                            .frame(maxWidth: .infinity, minHeight: 48)
                        }
                        .accessibilityIdentifier("continueStoreURLButton")
                        .buttonStyle(.borderedProminent)
                        .disabled(sessionStore.isDiscoveringSite)
                    }
                    .padding(CommeraTheme.Spacing.lg)
                    .background(CommeraTheme.Colors.paper, in: .rect(cornerRadius: CommeraTheme.Radii.card))
                }

                if !isModal {
                    Button("Preview demo stores instead", systemImage: "sparkles", action: loadDemoStores)
                        .font(.subheadline.bold())
                        .padding(.horizontal, CommeraTheme.Spacing.xs)
                }
            }
            .padding(CommeraTheme.Spacing.lg)
        }
        .background(CommeraTheme.Colors.surface)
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

    private func probeSite() {
        Task {
            if let result = await sessionStore.discoverStore(rawInput: siteURLText) {
                discovery = result
                if let discoveredID = result.discoveredClientID {
                    clientIDText = discoveredID
                    loginMethod = .oauthPKCE
                }
            }
        }
    }

    private func resetSiteDiscovery() {
        discovery = nil
        sessionStore.errorMessage = nil
    }

    private func copyRedirectURI() {
        UIPasteboard.general.string = redirectURI
        copiedRedirectURI = true
        Task {
            try? await Task.sleep(for: .seconds(2))
            copiedRedirectURI = false
        }
    }

    private func signInWithOAuth() {
        guard let discovery else { return }
        Task {
            let signedIn = await sessionStore.signInWithOAuth(
                discovery: discovery,
                clientID: clientIDText
            ) { url, scheme in
                try await webAuthenticationSession.authenticate(
                    using: url,
                    callbackURLScheme: scheme,
                    preferredBrowserSession: .ephemeral
                )
            }
            if signedIn {
                onSignedIn?()
                if isModal {
                    dismiss()
                }
            }
        }
    }

    private func signInWithAPIToken() {
        guard let discovery else { return }
        Task {
            let signedIn = await sessionStore.signInWithAPIToken(
                discovery: discovery,
                apiKey: apiKeyText,
                apiSecret: apiSecretText
            )
            if signedIn {
                onSignedIn?()
                if isModal {
                    dismiss()
                }
            }
        }
    }

    private func loadDemoStores() {
        Task {
            await sessionStore.addDemoStoresIfNeeded()
            if isModal {
                dismiss()
            }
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
