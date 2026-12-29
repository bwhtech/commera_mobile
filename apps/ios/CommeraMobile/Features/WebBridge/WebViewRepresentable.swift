import CommeraCore
import SwiftUI
import WebKit

/// Hosts long-tail Commera dashboard pages, plugins and Flow with the injected `window.commeraMobile` bridge.
struct WebViewRepresentable: UIViewRepresentable {
    @Environment(AppSessionStore.self) private var sessionStore
    let destination: DashboardDestination
    let store: StoreAccount?
    let onMessage: (WebBridgeMessage) -> Void
    let onLoadingChanged: (Bool) -> Void
    let onFailure: (String) -> Void

    func makeCoordinator() -> WebViewBridgeCoordinator {
        let api: DashboardAPIHandler? = store.flatMap { store in
            guard let url = store.siteURL else { return nil }
            return DashboardAPIHandler(siteURL: url, client: sessionStore.makeAPIClient(for: store))
        }
        return WebViewBridgeCoordinator(
            api: api,
            onFailure: onFailure,
            onMessage: onMessage,
            onLoadingChanged: onLoadingChanged
        )
    }

    func makeUIView(context: Context) -> WKWebView {
        let controller = WKUserContentController()
        let shim = WKUserScript(
            source: WebBridgeParser.injectedShimScript,
            injectionTime: .atDocumentStart,
            forMainFrameOnly: true
        )
        controller.addUserScript(shim)
        controller.add(context.coordinator, name: WebBridgeParser.handlerName)

        if let api = context.coordinator.api {
            if destination == .flow {
                let bridge = FlowSocketBridge(api: api)
                controller.addScriptMessageHandler(bridge, contentWorld: .page, name: FlowSocketBridge.name)
                controller.addUserScript(WKUserScript(
                    source: FlowSocketBridge.script, injectionTime: .atDocumentStart, forMainFrameOnly: true
                ))
            } else {
                controller.addUserScript(WKUserScript(
                    source: DashboardAPIHandler.hideWebsiteBarsScript, injectionTime: .atDocumentStart, forMainFrameOnly: true
                ))
            }
            controller.addScriptMessageHandler(api, contentWorld: .page, name: DashboardAPIHandler.name)
            controller.addUserScript(WKUserScript(
                source: DashboardAPIHandler.script, injectionTime: .atDocumentStart, forMainFrameOnly: true
            ))
            controller.addUserScript(WKUserScript(
                source: DashboardAPIHandler.readinessScript, injectionTime: .atDocumentEnd, forMainFrameOnly: true
            ))
        }

        let configuration = WKWebViewConfiguration()
        configuration.websiteDataStore = sessionStore.dashboardDataStore
        configuration.userContentController = controller
        configuration.defaultWebpagePreferences.allowsContentJavaScript = true

        let webView = WKWebView(frame: .zero, configuration: configuration)
        webView.navigationDelegate = context.coordinator
        webView.allowsBackForwardNavigationGestures = true

        context.coordinator.load(webView, url: store?.siteURL?.appending(path: destination.path))
        return webView
    }

    func updateUIView(_ uiView: WKWebView, context: Context) {}

    static func dismantleUIView(_ uiView: WKWebView, coordinator: WebViewBridgeCoordinator) {
        coordinator.cancel()
        uiView.navigationDelegate = nil
        uiView.stopLoading()
        uiView.configuration.userContentController.removeAllScriptMessageHandlers()
    }
}
