import SwiftUI

@main
struct CommeraMobileApp: App {
    @State private var sessionStore = AppSessionStore()
    @UIApplicationDelegateAdaptor private var appDelegate: AppDelegate
    @State private var pushManager = PushNotificationManager()
    @State private var notifications = NotificationsViewModel()
    @AppStorage(AppAppearance.storageKey) private var appearanceRawValue = AppAppearance.system.rawValue

    private var activeAppearance: AppAppearance {
        AppAppearance(rawValue: appearanceRawValue) ?? .system
    }

    var body: some Scene {
        WindowGroup {
            RootShellView()
                .environment(sessionStore)
                .environment(pushManager)
                .environment(notifications)
                .preferredColorScheme(activeAppearance.colorScheme)
                .onAppear {
                    activeAppearance.applyToWindows()
                }
                .onChange(of: appearanceRawValue) { _, _ in
                    activeAppearance.applyToWindows()
                }
                .task {
                    await pushManager.refreshAuthorizationStatus()
                }
        }
    }
}
