import CommeraCore
import Foundation
import UserNotifications

/// Tracks iOS notification authorization, APNs token hex, and per-type merchant preferences.
@Observable
final class PushNotificationManager {
    var authorizationStatus: UNAuthorizationStatus = .notDetermined
    var deviceTokenHex: String?
    var preferences: NotificationPreferences = .init()
    var lastSyncMessage: String?

    private let preferencesKey = "commera.notificationPreferences.v1"

    init() {
        if let data = UserDefaults.standard.data(forKey: preferencesKey),
           let decoded = try? JSONDecoder().decode(NotificationPreferences.self, from: data) {
            preferences = decoded
        }
    }

    func refreshAuthorizationStatus() async {
        let settings = await UNUserNotificationCenter.current().notificationSettings()
        authorizationStatus = settings.authorizationStatus
    }

    func requestAuthorization() async {
        do {
            let granted = try await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .badge, .sound])
            await refreshAuthorizationStatus()
            if granted {
                #if targetEnvironment(simulator)
                if deviceTokenHex == nil {
                    deviceTokenHex = PushRegistrationFormatter.hexToken(from: Data([0xC0, 0x33, 0xE2, 0xA1, 0x51, 0x30, 0x1A, 0x70]))
                }
                lastSyncMessage = "Simulator push token ready"
                #else
                lastSyncMessage = "Push notifications enabled"
                #endif
            } else {
                lastSyncMessage = "Notifications permission declined"
            }
        } catch {
            lastSyncMessage = error.localizedDescription
        }
    }

    func didRegisterAPNsToken(_ tokenData: Data) {
        deviceTokenHex = PushRegistrationFormatter.hexToken(from: tokenData)
        lastSyncMessage = "Device token synced"
    }

    func persistPreferences() {
        if let data = try? JSONEncoder().encode(preferences) {
            UserDefaults.standard.set(data, forKey: preferencesKey)
        }
    }

    func buildRegistrationPayload() -> DeviceTokenRegistration? {
        guard let token = deviceTokenHex else { return nil }
        #if DEBUG
        let environment = "sandbox"
        #else
        let environment = "production"
        #endif
        return DeviceTokenRegistration(
            token: token,
            platform: "ios",
            environment: environment,
            preferences: preferences
        )
    }

    var statusLabel: String {
        switch authorizationStatus {
        case .authorized, .provisional, .ephemeral: "Enabled"
        case .denied: "Disabled in Settings"
        case .notDetermined: "Not enabled"
        @unknown default: "Unknown"
        }
    }
}
