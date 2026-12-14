import Foundation

/// Converts raw APNs device token bytes into lowercase hexadecimal strings for backend storage.
public enum PushRegistrationFormatter {
    public static func hexToken(from deviceTokenData: Data) -> String {
        deviceTokenData.map { byte in
            let hex = String(byte, radix: 16, uppercase: false)
            return hex.count == 1 ? "0\(hex)" : hex
        }.joined()
    }
}
