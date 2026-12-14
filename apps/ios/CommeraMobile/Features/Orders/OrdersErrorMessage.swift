import CommeraCore
import Foundation

/// Turns repository and network failures into short, human-readable Orders copy.
enum OrdersErrorMessage {
    static func message(for error: any Error) -> String {
        if let ordersError = error as? OrdersRepositoryError {
            return ordersError.userMessage
        }
        if let apiError = error as? CommeraAPIError {
            return apiError.userMessage
        }
        if let urlError = error as? URLError, urlError.code == .notConnectedToInternet {
            return "You're offline. Check your connection and try again."
        }
        return error.localizedDescription
    }
}
