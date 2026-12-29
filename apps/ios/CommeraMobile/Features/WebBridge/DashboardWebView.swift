import CommeraCore
import SwiftUI

/// SwiftUI container for long-tail Commera dashboard and plugin pages backed by the native JS bridge.
struct DashboardWebView: View {
    @Environment(AppSessionStore.self) private var sessionStore
    @Environment(\.dismiss) private var dismiss

    let destination: DashboardDestination

    @State private var navigationTitleText: String
    @State private var toastMessage: String?
    @State private var isLoading = true
    @State private var failure: String?

    init(destination: DashboardDestination) {
        self.destination = destination
        self._navigationTitleText = State(initialValue: destination.title)
    }

    var body: some View {
        ZStack(alignment: .bottom) {
            if sessionStore.activeStore?.isDemo == true {
                ContentUnavailableView(
                    "Not in the demo store",
                    systemImage: "storefront",
                    description: Text("Connect your own store to open \(destination.title).")
                )
            } else if let failure {
                ContentUnavailableView {
                    Label("Couldn’t open \(destination.title)", systemImage: "exclamationmark.triangle")
                } description: {
                    Text(failure)
                } actions: {
                    Button("Try Again") {
                        self.failure = nil
                        isLoading = true
                    }
                }
            } else {
                WebViewRepresentable(
                    destination: destination,
                    store: sessionStore.activeStore,
                    onMessage: handleBridgeMessage,
                    onLoadingChanged: { isLoading = $0 },
                    onFailure: {
                        failure = $0
                        isLoading = false
                    }
                )
                .id(ObjectIdentifier(sessionStore.dashboardDataStore))
                .overlay {
                    if isLoading {
                        CommeraLoadingView(title: destination == .flow ? "Loading Flow" : "Loading \(destination.title.lowercased())")
                            .frame(maxHeight: .infinity)
                            .background(CommeraTheme.Colors.paper)
                    }
                }
                .ignoresSafeArea(edges: destination == .flow ? [] : .bottom)
            }

            if let toastMessage {
                Label(toastMessage, systemImage: "checkmark.circle.fill")
                    .font(.subheadline.bold())
                    .foregroundStyle(.white)
                    .padding(.horizontal, CommeraTheme.Spacing.lg)
                    .padding(.vertical, CommeraTheme.Spacing.md)
                    .background(CommeraTheme.Colors.ink, in: .capsule)
                    .padding(.bottom, CommeraTheme.Spacing.xl)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
            }
        }
        .animation(.snappy, value: toastMessage)
        .background(CommeraTheme.Colors.paper)
        .navigationTitle(navigationTitleText)
        .navigationBarTitleDisplayMode(.inline)
    }

    private func handleBridgeMessage(_ message: WebBridgeMessage) {
        switch message {
        case .setTitle(let newTitle):
            navigationTitleText = newTitle
        case .showToast(let text):
            presentToast(text)
        case .navigateBack:
            dismiss()
        case .openScanner(let callbackID):
            let suffix = callbackID.map { " (\($0))" } ?? ""
            presentToast("Scanner bridge invoked\(suffix)")
        }
    }

    private func presentToast(_ message: String) {
        toastMessage = message
        Task {
            try? await Task.sleep(for: .seconds(2.4))
            if toastMessage == message {
                toastMessage = nil
            }
        }
    }
}
