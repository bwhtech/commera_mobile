import CommeraCore
import Foundation
import WebKit

/// Receives `window.commeraMobile` messages from `WKWebView` and dispatches typed `WebBridgeMessage` events.
@MainActor
final class WebViewBridgeCoordinator: NSObject, WKScriptMessageHandler, WKNavigationDelegate {
    let api: DashboardAPIHandler?
    private var loadTask: Task<Void, Never>?
    let onFailure: (String) -> Void
    let onMessage: (WebBridgeMessage) -> Void
    let onLoadingChanged: (Bool) -> Void

    init(
        api: DashboardAPIHandler?,
        onFailure: @escaping (String) -> Void,
        onMessage: @escaping (WebBridgeMessage) -> Void,
        onLoadingChanged: @escaping (Bool) -> Void
    ) {
        self.api = api
        self.onFailure = onFailure
        self.onMessage = onMessage
        self.onLoadingChanged = onLoadingChanged
    }

    func load(_ webView: WKWebView, url: URL?) {
        loadTask?.cancel()
        loadTask = Task { [weak webView] in
            guard let api, let url, api.requests.isDashboard(url),
                  let authorization = await api.client.authorizationHeaderValue() else {
                if !Task.isCancelled { onFailure("Connect your store again to continue.") }
                return
            }
            guard !Task.isCancelled else { return }
            var request = URLRequest(url: url)
            request.setValue(authorization, forHTTPHeaderField: "Authorization")
            webView?.load(request)
        }
    }

    func cancel() {
        loadTask?.cancel()
        api?.cancel()
    }

    func webView(_ webView: WKWebView, decidePolicyFor action: WKNavigationAction) async -> WKNavigationActionPolicy {
        guard let api, action.targetFrame?.isMainFrame == true else { return .allow }
        guard let url = action.request.url, api.requests.isDashboard(url) else {
            if action.request.url?.path == "/login" {
                onFailure("Your session has expired. Connect your store again to continue.")
            }
            return .cancel
        }
        if action.request.httpMethod == "GET", action.request.value(forHTTPHeaderField: "Authorization") == nil {
            load(webView, url: url)
            return .cancel
        }
        return .allow
    }

    func webView(_ webView: WKWebView, decidePolicyFor response: WKNavigationResponse) async -> WKNavigationResponsePolicy {
        if response.isForMainFrame, let http = response.response as? HTTPURLResponse, http.statusCode >= 400 {
            onFailure("The store returned an error (HTTP \(http.statusCode)).")
            return .cancel
        }
        return .allow
    }

    func userContentController(
        _ userContentController: WKUserContentController,
        didReceive message: WKScriptMessage
    ) {
        guard message.frameInfo.isMainFrame, message.name == WebBridgeParser.handlerName,
              let body = message.body as? [String: Any] else { return }
        if api != nil, let ready = body["dashboardReady"] as? Bool {
            if ready {
                onLoadingChanged(false)
            } else {
                onFailure("The dashboard didn’t finish loading. Please try again.")
            }
        } else if let parsed = WebBridgeParser.parse(dictionary: body) {
            onMessage(parsed)
        }
    }

    func webView(_ webView: WKWebView, didStartProvisionalNavigation navigation: WKNavigation!) {
        loadTask?.cancel()
        onLoadingChanged(true)
    }

    func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
        if api == nil { onLoadingChanged(false) }
    }

    func webViewWebContentProcessDidTerminate(_ webView: WKWebView) {
        onFailure("The dashboard closed unexpectedly. Please try again.")
    }

    func webView(_ webView: WKWebView, didFail navigation: WKNavigation!, withError error: Error) {
        report(error)
    }

    func webView(_ webView: WKWebView, didFailProvisionalNavigation navigation: WKNavigation!, withError error: Error) {
        report(error)
    }

    private func report(_ error: Error) {
        guard (error as? URLError)?.code != .cancelled else { return }
        onFailure(error.localizedDescription)
    }
}
