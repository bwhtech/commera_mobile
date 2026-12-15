import CommeraCore
import Foundation
import Testing

@Suite("Embedded dashboard requests")
struct DashboardRequestsTests {
    let origin = "https://shop.example.com:8444"
    var policy: DashboardRequests { DashboardRequests(siteURL: URL(string: origin)!) }
    var page: URL { URL(string: origin + "/commera/discounts")! }

    @Test(arguments: ["customers", "discounts", "discounts/WELCOME15", "analytics/revenue", "settings/general"])
    func dashboardRoutes(path: String) {
        #expect(policy.isDashboard(URL(string: origin + "/commera/" + path)!))
    }

    @Test(arguments: ["/flow", "/flow/", "/flow/s/chat-1", "/flow/agents/new"])
    func flowUsesTheStoreBridge(path: String) throws {
        let flow = try #require(URL(string: origin + path))
        let api = origin + "/api/method/frappe.flow.api.list_sessions"
        let request = try #require(policy.apiRequest(from: flow, message: ["url": api, "method": "POST"]))
        #expect(request.url?.absoluteString == api)
        #expect(!request.httpShouldHandleCookies)
        #expect(policy.apiRequest(from: flow, message: [
            "url": "https://other.example.com/api/method/frappe.flow.api.boot", "method": "GET"
        ]) == nil)
    }

    @Test(arguments: [
        "https://shop.example.com:8444/flow-other",
        "https://shop.example.com:8444/flow/%2e%2e/login",
        "https://shop.example.com:8445/flow",
        "https://other.example.com:8444/flow/s/chat-1",
        "https://shop.example.com:8444/dashboard/discounts",
        "https://shop.example.com:8444/commera-other",
        "https://shop.example.com:8444/commera/../login",
        "https://shop.example.com:8444/commera/%2e%2e/login",
        "https://shop.example.com/commera/discounts",
        "http://shop.example.com:8444/commera",
        "https://other.example.com:8444/commera"
    ])
    func untrustedPageCannotRequestCredentials(source: String) {
        let sourceURL = URL(string: source)!
        #expect(!policy.isDashboard(sourceURL))
        let payload = ["url": origin + "/api/method/example", "method": "GET"]
        #expect(policy.apiRequest(from: sourceURL, message: payload) == nil)
    }

    @Test(arguments: [
        "https://shop.example.com:8444/api/../private/file",
        "https://shop.example.com:8444/api/%2e%2e%2fprivate/file",
        "https://shop.example.com:8444/login",
        "https://shop.example.com:8444/api2/method/test",
        "https://shop.example.com:8445/api/method/test",
        "http://shop.example.com:8444/api/method/test",
        "https://shop.example.com.evil.example:8444/api/method/test",
        "https://user:password@shop.example.com:8444/api/method/test",
        "//shop.example.com:8444/api/method/test"
    ])
    func rejectsUntrustedTarget(target: String) {
        #expect(policy.apiRequest(from: page, message: ["url": target, "method": "GET"]) == nil)
    }

    @Test func preservesQueryAndOnlyPermittedHeaders() throws {
        let url = origin + "/api/v2/method/commera.api.admin.discounts.get_discounts?tab=active&search=a%2Bb"
        let request = try #require(policy.apiRequest(from: page, message: [
            "url": url, "method": "GET", "Accept": "application/json", "Authorization": "untrusted",
            "Cookie": "untrusted", "Host": "other.example"
        ]))
        #expect(request.url?.absoluteString == url)
        #expect(request.httpMethod == "GET")
        #expect(request.allHTTPHeaderFields == ["Accept": "application/json"])
        #expect(!request.httpShouldHandleCookies)
    }

    @Test func preservesBodyAndRejectsMalformedMessages() throws {
        let body = Data(#"{"name":"Summer sale"}"#.utf8)
        var message = [
            "url": origin + "/api/v2/method/example", "method": "POST",
            "Content-Type": "application/json", "body": body.base64EncodedString()
        ]
        let request = try #require(policy.apiRequest(from: page, message: message))
        #expect(request.httpMethod == "POST")
        #expect(request.httpBody == body)
        #expect(request.value(forHTTPHeaderField: "Content-Type") == "application/json")
        message["body"] = "?"
        #expect(policy.apiRequest(from: page, message: message) == nil)
        message["method"] = "CONNECT"
        message["body"] = nil
        #expect(policy.apiRequest(from: page, message: message) == nil)
    }
}
