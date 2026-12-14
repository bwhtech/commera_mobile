import SwiftUI

@main
struct CommeraMobileApp: App {
    @State private var sessionStore = AppSessionStore()
    @State private var pushManager = PushNotificationManager()

    var body: some Scene {
        WindowGroup {
            RootShellView()
                .environment(sessionStore)
                .environment(pushManager)
        }
    }
}
