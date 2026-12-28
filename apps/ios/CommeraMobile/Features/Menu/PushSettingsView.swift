import CommeraCore
import SwiftUI
import UserNotifications

/// Notification settings (prototype `sheet:settings`): per-type merchant toggles,
/// then APNs permission, device token status and the target store.
struct PushSettingsView: View {
    @Environment(PushNotificationManager.self) private var pushManager
    @Environment(AppSessionStore.self) private var sessionStore
    @Environment(\.openURL) private var openURL
    @Environment(\.scenePhase) private var scenePhase

    private var isAuthorized: Bool {
        switch pushManager.authorizationStatus {
        case .authorized, .provisional, .ephemeral: true
        default: false
        }
    }

    var body: some View {
        @Bindable var push = pushManager

        ScrollView {
            VStack(alignment: .leading, spacing: CommeraTheme.Spacing.lg) {
                VStack(spacing: 0) {
                    toggleRow("Orders", isOn: $push.preferences.newOrders)
                    rowDivider
                    toggleRow("Low stock", isOn: $push.preferences.lowStock)
                }
                .merchantSection()

                sectionTitle("On this phone")

                VStack(spacing: 0) {
                    valueRow("Permission", value: pushManager.statusLabel)

                    if let tokenHex = pushManager.deviceTokenHex {
                        rowDivider
                        HStack {
                            Text("APNs token")
                                .foregroundStyle(CommeraTheme.Colors.ink)
                            Spacer()
                            Text("\(tokenHex.prefix(12))…")
                                .font(.footnote.monospaced())
                                .foregroundStyle(CommeraTheme.Colors.sub)
                        }
                        .rowFrame()
                    }

                    if !isAuthorized {
                        rowDivider
                        Button(action: requestPushPermission) {
                            HStack {
                                Text(pushManager.authorizationStatus == .denied ? "Turn on in phone settings" : "Turn on notifications")
                                    .font(.body.weight(.semibold))
                                    .foregroundStyle(CommeraTheme.Colors.hot)
                                Spacer()
                            }
                            .rowFrame()
                            .contentShape(.rect)
                        }
                        .buttonStyle(.plain)
                    }
                }
                .merchantSection()

                if let syncMessage = pushManager.lastSyncMessage {
                    Text(syncMessage)
                        .font(.footnote)
                        .foregroundStyle(CommeraTheme.Colors.good)
                        .padding(.horizontal, CommeraTheme.Spacing.xs)
                }

                if let store = sessionStore.activeStore {
                    sectionTitle("Store")

                    VStack(spacing: 0) {
                        valueRow("Name", value: store.storeName)
                        rowDivider
                        valueRow("Web address", value: store.hostDisplay)
                    }
                    .merchantSection()
                }
            }
            .padding(.horizontal, CommeraTheme.Spacing.lg)
            .padding(.vertical, CommeraTheme.Spacing.lg)
        }
        .background(CommeraTheme.Colors.paper)
        .navigationTitle("Notification settings")
        .navigationBarTitleDisplayMode(.inline)
        .onChange(of: pushManager.preferences) {
            pushManager.persistPreferences()
        }
        .task(id: scenePhase) {
            await pushManager.refreshAuthorizationStatus()
        }
    }

    private var rowDivider: some View {
        Divider()
            .merchantHairline()
    }

    private func toggleRow(_ title: String, isOn: Binding<Bool>) -> some View {
        Toggle(title, isOn: isOn)
            .foregroundStyle(CommeraTheme.Colors.ink)
            .tint(CommeraTheme.Colors.good)
            .rowFrame()
    }

    private func valueRow(_ title: String, value: String) -> some View {
        HStack {
            Text(title)
                .foregroundStyle(CommeraTheme.Colors.ink)
            Spacer(minLength: CommeraTheme.Spacing.md)
            Text(value)
                .foregroundStyle(CommeraTheme.Colors.sub)
                .lineLimit(1)
                .truncationMode(.middle)
        }
        .rowFrame()
        .accessibilityElement(children: .combine)
    }

    private func sectionTitle(_ title: String) -> some View {
        Text(title)
            .font(.subheadline.weight(.semibold))
            .foregroundStyle(CommeraTheme.Colors.sub)
            .padding(.top, CommeraTheme.Spacing.sm)
            .accessibilityAddTraits(.isHeader)
    }

    private func requestPushPermission() {
        if pushManager.authorizationStatus == .denied {
            openURL(URL(string: UIApplication.openNotificationSettingsURLString)!)
            return
        }
        Task {
            await pushManager.requestAuthorization()
        }
    }
}

private extension View {
    func rowFrame() -> some View {
        font(.body)
            .padding(.vertical, 11)
            .frame(minHeight: 44)
    }
}

#Preview {
    NavigationStack {
        PushSettingsView()
    }
    .environment(AppSessionStore())
    .environment(PushNotificationManager())
}
