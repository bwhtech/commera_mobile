import Foundation
import WebKit

/// Sign only the initial Engine.IO poll. Once it has a sid, Flow's own Socket.IO
/// client handles polling, the WebSocket upgrade, subscriptions and reconnects.
final class FlowSocketBridge: NSObject, WKScriptMessageHandlerWithReply {
    static let name = "commeraFlowSocket"
    static let script = """
    (() => {
      if (!(location.pathname === '/flow' || location.pathname.startsWith('/flow/'))) return;
      window.XMLHttpRequest = class extends XMLHttpRequest {
        #origin;
        #reply;

        open(method, target, ...args) {
          const url = new URL(target, document.baseURI);
          const query = url.searchParams;
          const handshake = method === 'GET' && url.pathname === '/socket.io/' &&
            url.hostname === location.hostname && url.protocol === location.protocol &&
            query.get('EIO') === '4' && query.get('transport') === 'polling' && !query.has('sid');
          this.#origin = handshake ? url.origin : null;
          this.#reply = null;
          super.open(method, target, ...args);
        }

        send(body) {
          if (!this.#origin) return super.send(body);
          const origin = this.#origin;
          const finish = (status, text) => {
            if (this.#origin !== origin) return;
            this.#reply = { status, text };
            this.dispatchEvent(new Event('readystatechange'));
          };
          window.webkit.messageHandlers.commeraFlowSocket.postMessage(origin)
            .then(text => finish(200, text), () => finish(0, ''));
        }

        abort() {
          this.#origin = null;
          super.abort();
        }

        get readyState() { return this.#reply ? 4 : super.readyState; }
        get status() { return this.#reply?.status ?? super.status; }
        get responseText() { return this.#reply?.text ?? super.responseText; }
      };
    })();
    """

    private let api: DashboardAPIHandler
    private var verified: (origin: String, request: URLRequest)?

    init(api: DashboardAPIHandler) {
        self.api = api
    }

    func userContentController(
        _ userContentController: WKUserContentController,
        didReceive message: WKScriptMessage,
        replyHandler: @escaping @MainActor (Any?, String?) -> Void
    ) {
        guard message.frameInfo.isMainFrame, let page = message.webView?.url,
              api.requests.isFlowPage(page), let origin = message.body as? String else {
            replyHandler(nil, "Invalid Flow page.")
            return
        }
        Task {
            do {
                guard let auth = await api.client.authorizationHeaderValue() else {
                    throw URLError(.userAuthenticationRequired)
                }
                let request = try await handshakeRequest(origin: origin, authorization: auth)
                let packet = try await get(request, authorization: auth)
                guard packet.hasPrefix("0{") else { throw URLError(.badServerResponse) }
                replyHandler(packet, nil)
            } catch {
                replyHandler(nil, "Flow connection failed.")
            }
        }
    }

    private func handshakeRequest(origin: String, authorization: String) async throws -> URLRequest {
        if let request = api.requests.flowHandshake(origin: origin) { return request }
        if let verified, verified.origin == origin { return verified.request }
        let html = try await get(URLRequest(url: api.requests.flowBootURL), authorization: authorization)
        guard let request = api.requests.flowHandshake(origin: origin, bootHTML: html) else {
            throw URLError(.badURL)
        }
        verified = (origin, request)
        return request
    }

    private func get(_ request: URLRequest, authorization: String) async throws -> String {
        let (data, response) = try await api.data(for: request, authorization: authorization)
        guard response.statusCode == 200, let text = String(data: data, encoding: .utf8)
        else { throw URLError(.badServerResponse) }
        return text
    }
}
