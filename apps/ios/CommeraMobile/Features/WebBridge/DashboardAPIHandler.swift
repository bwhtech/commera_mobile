import CommeraCore
import Foundation
import WebKit

/// WebKit doesn't carry a navigation's Authorization header into the SPA's fetches.
/// Keep credentials native and return only the API response to the dashboard.
final class DashboardAPIHandler: NSObject, WKScriptMessageHandlerWithReply {
    static let name = "commeraAPI"
    static let script = """
    (() => {
      const fetch = window.fetch.bind(window);
      window.fetch = async (input, init) => {
        const url = new URL(input instanceof Request ? input.url : input, document.baseURI);
        if (url.origin !== location.origin || !url.pathname.startsWith('/api/')) {
          return fetch(input, init);
        }
        const request = new Request(input, init);
        request.signal.throwIfAborted();
        let body = null;
        if (request.method !== "GET" && request.method !== "HEAD") {
          const blob = await request.blob();
          body = await new Promise((resolve, reject) => {
            const reader = new FileReader();
            reader.onload = () => resolve(reader.result.split(',')[1]);
            reader.onerror = () => reject(reader.error);
            reader.readAsDataURL(blob);
          });
        }
        request.signal.throwIfAborted();
        const reply = await window.webkit.messageHandlers.commeraAPI.postMessage({
          url: request.url, method: request.method, body,
          'Accept': request.headers.get('accept'),
          'Content-Type': request.headers.get('content-type')
        });
        request.signal.throwIfAborted();
        const bytes = reply.body ? Uint8Array.from(atob(reply.body), c => c.charCodeAt(0)) : null;
        return new Response(bytes, { status: reply.status, headers: reply.headers });
      };
    })();
    """

    /// The app already shows the page title and its own bottom bar.
    static let hideWebsiteBarsScript = """
    (() => {
      const style = document.createElement('style');
      const title = 'h1:is([title="Customers"], [title="Discounts"], [title="Analytics"], [title="Settings"])';
      style.textContent = `
        [data-slot="mobile-nav"] { display: none !important; }
        [data-slot="mobile-shell"] header ${title} { visibility: hidden; }
        [data-slot="mobile-shell"] header:has(${title}):not(:has(a, button, input)) { display: none !important; }
      `;
      document.documentElement.append(style);
    })();
    """

    // The HTML finishes before Vue imports and mounts the mobile dashboard.
    static let readinessScript = """
    (() => {
      const app = document.getElementById('app');
      const report = ready => window.webkit.messageHandlers.commeraBridge.postMessage({dashboardReady: ready});
      // Flow renders inside a shadow root and marks the host once mounted.
      const ready = () => app.textContent.trim() || app.querySelector('[data-flow]');
      if (!app || ready()) return report(true);
      const finish = ready => {
        observer.disconnect();
        clearTimeout(timer);
        report(ready);
      };
      const observer = new MutationObserver(() => {
        if (ready()) finish(true);
      });
      observer.observe(app, {childList: true, subtree: true, characterData: true, attributeFilter: ["data-flow"]});
      const timer = setTimeout(() => finish(false), 30000);
    })();
    """

    let requests: DashboardRequests
    let client: CommeraAPIClient
    private let session = URLSession(configuration: .ephemeral)

    init(siteURL: URL, client: CommeraAPIClient) {
        requests = DashboardRequests(siteURL: siteURL)
        self.client = client
    }

    func cancel() {
        session.invalidateAndCancel()
    }

    func data(for request: URLRequest, authorization: String) async throws -> (Data, HTTPURLResponse) {
        var request = request
        request.httpShouldHandleCookies = false
        request.setValue(authorization, forHTTPHeaderField: "Authorization")
        let (data, response) = try await session.data(for: request, delegate: NoRedirects())
        guard let http = response as? HTTPURLResponse else { throw URLError(.badServerResponse) }
        return (data, http)
    }

    func userContentController(
        _ userContentController: WKUserContentController,
        didReceive message: WKScriptMessage,
        replyHandler: @escaping @MainActor (Any?, String?) -> Void
    ) {
        guard message.frameInfo.isMainFrame,
              let page = message.webView?.url,
              let payload = message.body as? [String: Any],
              let request = requests.apiRequest(from: page, message: payload) else {
            replyHandler(nil, "Invalid dashboard request.")
            return
        }
        Task {
            guard let authorization = await client.authorizationHeaderValue() else {
                replyHandler(nil, "Your store session has expired.")
                return
            }
            do {
                let (data, http) = try await data(for: request, authorization: authorization)
                replyHandler([
                    "status": http.statusCode,
                    "headers": ["Content-Type": http.value(forHTTPHeaderField: "Content-Type") ?? "application/json"],
                    "body": data.base64EncodedString()
                ], nil)
            } catch {
                replyHandler(nil, error.localizedDescription)
            }
        }
    }
}

private final class NoRedirects: NSObject, URLSessionTaskDelegate {
    nonisolated func urlSession(
        _ session: URLSession, task: URLSessionTask,
        willPerformHTTPRedirection response: HTTPURLResponse, newRequest request: URLRequest,
        completionHandler: @escaping @Sendable (URLRequest?) -> Void
    ) {
        completionHandler(nil)
    }
}
