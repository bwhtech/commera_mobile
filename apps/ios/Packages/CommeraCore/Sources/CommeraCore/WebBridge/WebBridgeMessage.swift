import Foundation

/// Native actions invokable from embedded Commera dashboard and plugin WebViews.
public enum WebBridgeMessage: Sendable, Equatable {
    case setTitle(String)
    case showToast(String)
    case navigateBack
    case openScanner(callbackID: String?)
}
