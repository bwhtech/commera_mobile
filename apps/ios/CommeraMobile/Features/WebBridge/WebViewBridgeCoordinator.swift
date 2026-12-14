import CommeraCore
import Foundation
import WebKit

/// Receives `window.commeraMobile` messages from `WKWebView` and dispatches typed `WebBridgeMessage` events.
@MainActor
final class WebViewBridgeCoordinator: NSObject, WKScriptMessageHandler, WKNavigationDelegate {
    let onMessage: (WebBridgeMessage) -> Void
    let onLoadingChanged: (Bool) -> Void

    init(
        onMessage: @escaping (WebBridgeMessage) -> Void,
        onLoadingChanged: @escaping (Bool) -> Void
    ) {
        self.onMessage = onMessage
        self.onLoadingChanged = onLoadingChanged
    }

    func userContentController(
        _ userContentController: WKUserContentController,
        didReceive message: WKScriptMessage
    ) {
        guard message.name == WebBridgeParser.handlerName,
              let body = message.body as? [String: Any],
              let parsed = WebBridgeParser.parse(dictionary: body) else {
            return
        }
        onMessage(parsed)
    }

    func webView(_ webView: WKWebView, didStartProvisionalNavigation navigation: WKNavigation!) {
        onLoadingChanged(true)
    }

    func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
        onLoadingChanged(false)
    }

    func webView(_ webView: WKWebView, didFail navigation: WKNavigation!, withError error: Error) {
        onLoadingChanged(false)
    }
}
