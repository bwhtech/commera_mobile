import CommeraCore
import SwiftUI

/// Menu switch for all notifications. Off until the phone allows them.
struct NotificationsToggleRow: View {
    @Environment(PushNotificationManager.self) private var pushManager
    @Environment(\.openURL) private var openURL
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        Toggle(isOn: Binding(get: { pushManager.isOn }, set: turn)) {
            HStack(spacing: CommeraTheme.Spacing.md) {
                Image(.commeraIconBell)
                    .resizable()
                    .scaledToFit()
                    .frame(width: 22, height: 22)
                    .frame(width: 34)
                    .accessibilityHidden(true)
                Text("Notifications")
                    .font(.body.weight(.medium))
            }
            .foregroundStyle(CommeraTheme.Colors.ink)
        }
        .tint(CommeraTheme.Colors.good)
        .padding(.trailing, 2)
        .frame(minHeight: 52)
        .task(id: scenePhase) {
            await pushManager.refreshAuthorizationStatus()
        }
    }

    private func turn(_ isOn: Bool) {
        pushManager.preferences = NotificationPreferences(newOrders: isOn, lowStock: isOn, payouts: isOn)
        pushManager.persistPreferences()
        guard isOn, !pushManager.isAuthorized else { return }
        if pushManager.authorizationStatus == .denied {
            openURL(URL(string: UIApplication.openNotificationSettingsURLString)!)
        } else {
            Task { await pushManager.requestAuthorization() }
        }
    }
}

#Preview {
    NotificationsToggleRow()
        .padding()
        .environment(PushNotificationManager())
}
