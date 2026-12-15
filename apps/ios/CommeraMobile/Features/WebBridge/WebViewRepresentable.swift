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
            guard !destination.isBridgeDemo, let url = store.siteURL else { return nil }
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
        configuration.websiteDataStore = destination.isBridgeDemo ? .nonPersistent() : sessionStore.dashboardDataStore
        configuration.userContentController = controller
        configuration.defaultWebpagePreferences.allowsContentJavaScript = true

        let webView = WKWebView(frame: .zero, configuration: configuration)
        webView.navigationDelegate = context.coordinator
        webView.allowsBackForwardNavigationGestures = true

        if destination.isBridgeDemo {
            webView.loadHTMLString(Self.bridgeDemoHTML(destination: destination, store: store), baseURL: nil)
        } else {
            context.coordinator.load(webView, url: store?.siteURL?.appending(path: destination.path))
        }
        return webView
    }

    func updateUIView(_ uiView: WKWebView, context: Context) {}

    static func dismantleUIView(_ uiView: WKWebView, coordinator: WebViewBridgeCoordinator) {
        coordinator.cancel()
        uiView.navigationDelegate = nil
        uiView.stopLoading()
        uiView.configuration.userContentController.removeAllScriptMessageHandlers()
    }

    private static func bridgeDemoHTML(destination: DashboardDestination, store: StoreAccount?) -> String {
        let storeName = store?.storeName ?? "Commera"
        let host = store?.hostDisplay ?? ""
        return """
        <!doctype html>
        <html lang="en">
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover" />
          <style>
            :root { color-scheme: light dark; }
            body {
              margin: 0; padding: 20px;
              font: -apple-system-body;
              font-family: -apple-system, BlinkMacSystemFont, sans-serif;
              background: #f4f4f6; color: #191a1c;
            }
            @media (prefers-color-scheme: dark) {
              body { background: #101012; color: #fafafa; }
              .card { background: #1d1d1f !important; border-color: #343437 !important; }
              .sub { color: #b1b1b8 !important; }
            }
            .card {
              background: #ffffff; border: 1px solid #e9e9eb;
              border-radius: 18px; padding: 18px; margin-bottom: 14px;
            }
            h2 { margin: 0 0 6px; font-size: 20px; }
            .sub { margin: 0 0 14px; color: #696a70; font-size: 14px; }
            button {
              display: block; width: 100%; min-height: 46px;
              margin: 8px 0; padding: 12px 14px; border: 0; border-radius: 12px;
              font-size: 16px; font-weight: 600; cursor: pointer;
              background: #ef6c13; color: #ffffff;
            }
            button.secondary { background: #fff0e4; color: #c45108; }
          </style>
        </head>
        <body>
          <div class="card">
            <h2>\(destination.title)</h2>
            <p class="sub">\(storeName) · \(host)\(destination.path)</p>
            <p class="sub">Embedded dashboard &amp; plugin WebView with <code>window.commeraMobile</code> bridge active.</p>
          </div>
          <div class="card">
            <h2>Test native JS bridge</h2>
            <p class="sub">Each button sends a message to SwiftUI through <code>commeraBridge</code>.</p>
            <button onclick="window.commeraMobile.setTitle('Summer Sale · Live')">Update native title</button>
            <button class="secondary" onclick="window.commeraMobile.toast('Saved from embedded dashboard')">Show native toast</button>
            <button class="secondary" onclick="window.commeraMobile.openScanner('scan_demo_1')">Request barcode scanner</button>
            <button class="secondary" onclick="window.commeraMobile.back()">Navigate back</button>
          </div>
        </body>
        </html>
        """
    }
}
