import CommeraCore
import Foundation
import Testing

@Suite("Push Device Token Formatting")
struct PushRegistrationTests {
    @Test("Formats raw APNs token bytes into zero-padded lowercase hex")
    func formatsHexDeviceToken() {
        let bytes = Data([0x00, 0x0A, 0x1F, 0xFF])
        #expect(PushRegistrationFormatter.hexToken(from: bytes) == "000a1fff")
    }
}
