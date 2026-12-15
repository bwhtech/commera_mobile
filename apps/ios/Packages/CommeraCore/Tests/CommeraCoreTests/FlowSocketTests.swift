import CommeraCore
import Foundation
import Testing

@Suite("Flow Socket.IO handshake")
struct FlowSocketTests {
    private let origin = "https://shop.example.com:8444"
    private let realtime = "https://shop.example.com:9443"
    private var policy: DashboardRequests { DashboardRequests(siteURL: URL(string: origin)!) }
    private let boot = """
    <script type="module">
        const boot = {"site_name":"shop.localhost","socketio_port":9443,"flow_boot":{"socketio_port":1234}};
    </script>
    """

    @Test func flowOnly() {
        #expect(policy.isFlowPage(URL(string: origin + "/flow")!))
        #expect(policy.isFlowPage(URL(string: origin + "/flow/s/one")!))
        #expect(!policy.isFlowPage(URL(string: origin + "/commera")!))
        #expect(!policy.isFlowPage(URL(string: origin + "/flow-fake")!))
        #expect(!policy.isFlowPage(URL(string: realtime + "/flow")!))
        #expect(!policy.isFlowPage(URL(string: origin + "/flow/%2e%2e/login")!))
    }

    @Test func sameOriginNeedsNoExtraFetch() throws {
        let site = "https://shop.example.com"
        let requests = DashboardRequests(siteURL: URL(string: site)!)
        let request = try #require(requests.flowHandshake(origin: site))
        #expect(request.url?.absoluteString == site + "/socket.io/?EIO=4&transport=polling&b64=1")
        #expect(request.value(forHTTPHeaderField: "Origin") == site)
        #expect(requests.flowHandshake(origin: realtime, bootHTML: boot) == nil)
    }

    @Test func alternatePortRequiresStoreBoot() throws {
        #expect(policy.flowBootURL.absoluteString == origin + "/flow")
        #expect(policy.flowHandshake(origin: realtime) == nil)
        let request = try #require(policy.flowHandshake(origin: realtime, bootHTML: boot))
        #expect(request.httpMethod == "GET")
        #expect(request.url?.absoluteString == realtime + "/socket.io/?EIO=4&transport=polling&b64=1")
        #expect(request.value(forHTTPHeaderField: "X-Frappe-Site-Name") == "shop.localhost")
        #expect(request.value(forHTTPHeaderField: "Origin") == origin)
        #expect(request.value(forHTTPHeaderField: "Authorization") == nil)
        #expect(!request.httpShouldHandleCookies)
        #expect(policy.flowHandshake(origin: realtime, bootHTML: boot.replacing("9443", with: "\"9443\"")) != nil)
    }

    @Test(arguments: [
        "https://other.example.com:9443", "http://shop.example.com:9443",
        "https://shop.example.com:1234", "https://shop.example.com:9443/api/",
        "https://user@shop.example.com:9443", "https://shop.example.com:9443?sid=old"
    ])
    func blocksUntrustedTargets(target: String) {
        #expect(policy.flowHandshake(origin: target, bootHTML: boot) == nil)
    }

    @Test(arguments: ["", "socketio_port:9443", "const boot = {};", "const boot = invalid;"])
    func failsClosedIfBootIsMissingOrMalformed(html: String) {
        #expect(policy.flowHandshake(origin: realtime, bootHTML: html) == nil)
    }
}
