import SwiftUI
import UIKit

/// Actions offered when the merchant holds the app icon on the Home Screen.
enum AppShortcut: String, CaseIterable {
    case scan
    case toShip
    case lowStock

    private var item: UIApplicationShortcutItem {
        let (title, symbol) = switch self {
        case .scan: ("Scan inventory", "barcode.viewfinder")
        case .toShip: ("Orders to ship", "shippingbox")
        case .lowStock: ("Low stock", "exclamationmark.triangle")
        }
        return UIApplicationShortcutItem(type: rawValue, localizedTitle: title, localizedSubtitle: nil, icon: .init(systemImageName: symbol))
    }

    static func setAvailable(_ isAvailable: Bool) {
        UIApplication.shared.shortcutItems = isAvailable ? allCases.map(\.item) : []
    }
}

/// Holds the tapped shortcut until the signed-in shell is ready to open it.
@Observable
final class AppShortcutInbox {
    static let shared = AppShortcutInbox()
    var pending: AppShortcut?
}

final class AppDelegate: NSObject, UIApplicationDelegate {
    func application(
        _ application: UIApplication,
        configurationForConnecting session: UISceneSession,
        options: UIScene.ConnectionOptions
    ) -> UISceneConfiguration {
        AppShortcutInbox.shared.pending = options.shortcutItem.flatMap { AppShortcut(rawValue: $0.type) }
        let configuration = UISceneConfiguration(name: nil, sessionRole: session.role)
        configuration.delegateClass = SceneDelegate.self
        return configuration
    }
}

final class SceneDelegate: NSObject, UIWindowSceneDelegate {
    func windowScene(_ windowScene: UIWindowScene, performActionFor item: UIApplicationShortcutItem) async -> Bool {
        AppShortcutInbox.shared.pending = AppShortcut(rawValue: item.type)
        return true
    }
}
