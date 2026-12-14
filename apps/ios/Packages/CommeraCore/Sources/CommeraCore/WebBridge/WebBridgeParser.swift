import Foundation

/// Parses JS-to-native WebView bridge messages and provides the injected `window.commeraMobile` shim.
public enum WebBridgeParser {
    public static let handlerName = "commeraBridge"

    /// Injected at document start so Commera dashboard pages and plugins can call `window.commeraMobile.*`.
    public static let injectedShimScript = """
    (() => {
      if (window.commeraMobile) return;
      const post = (type, payload = {}) => {
        window.webkit?.messageHandlers?.commeraBridge?.postMessage({ type, payload });
      };
      window.commeraMobile = Object.freeze({
        isNative: true,
        platform: "ios",
        setTitle: (text) => post("title", { text: String(text ?? "") }),
        toast: (message) => post("toast", { message: String(message ?? "") }),
        back: () => post("back", {}),
        openScanner: (callbackId = null) => post("scanner", callbackId ? { callback_id: String(callbackId) } : {})
      });
    })();
    """

    public static func parse(dictionary: [String: Any]) -> WebBridgeMessage? {
        guard let type = dictionary["type"] as? String else { return nil }
        let payload = dictionary["payload"] as? [String: Any] ?? [:]

        switch type {
        case "title":
            guard let text = payload["text"] as? String, !text.isEmpty else { return nil }
            return .setTitle(text)
        case "toast":
            guard let message = payload["message"] as? String, !message.isEmpty else { return nil }
            return .showToast(message)
        case "back":
            return .navigateBack
        case "scanner":
            let callbackID = payload["callback_id"] as? String
            return .openScanner(callbackID: callbackID)
        default:
            return nil
        }
    }

    public static func parse(jsonData: Data) -> WebBridgeMessage? {
        guard let rawObject = try? JSONSerialization.jsonObject(with: jsonData),
              let dictionary = rawObject as? [String: Any] else {
            return nil
        }
        return parse(dictionary: dictionary)
    }
}
