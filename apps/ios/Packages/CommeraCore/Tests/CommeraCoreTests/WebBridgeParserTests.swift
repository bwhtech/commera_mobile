import CommeraCore
import Foundation
import Testing

@Suite("WebView JS Bridge Parser")
struct WebBridgeParserTests {
    @Test("Rejects unknown bridge message types and empty payloads")
    func rejectsMalformedMessages() {
        #expect(WebBridgeParser.parse(dictionary: ["type": "unknown"]) == nil)
        #expect(WebBridgeParser.parse(dictionary: ["type": "title", "payload": ["text": ""]]) == nil)
        #expect(WebBridgeParser.parse(dictionary: ["type": "toast", "payload": [:]]) == nil)
    }

    @Test("Parses scanner bridge call with and without callback ID")
    func parsesScannerBridgeCall() {
        #expect(WebBridgeParser.parse(dictionary: ["type": "scanner"]) == .openScanner(callbackID: nil))
        #expect(
            WebBridgeParser.parse(dictionary: ["type": "scanner", "payload": ["callback_id": "cb_42"]])
                == .openScanner(callbackID: "cb_42")
        )
    }
}
