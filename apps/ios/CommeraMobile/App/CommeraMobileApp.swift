import SwiftUI

@main
struct CommeraMobileApp: App {
    @State private var sessionStore = AppSessionStore()
    @State private var pushManager = PushNotificationManager()
    @AppStorage(AppAppearance.storageKey) private var appearanceRawValue = AppAppearance.system.rawValue

    private var activeAppearance: AppAppearance {
        AppAppearance(rawValue: appearanceRawValue) ?? .system
    }

    var body: some Scene {
        WindowGroup {
            RootShellView()
                .environment(sessionStore)
                .environment(pushManager)
                .preferredColorScheme(activeAppearance.colorScheme)
                .onAppear {
                    activeAppearance.applyToWindows()
                }
                .onChange(of: appearanceRawValue) { _, _ in
                    activeAppearance.applyToWindows()
                }
        }
    }
}
