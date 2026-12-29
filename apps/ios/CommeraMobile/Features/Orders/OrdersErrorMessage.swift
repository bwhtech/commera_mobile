import CommeraCore
import Foundation

/// Turns repository and network failures into short, human-readable Orders copy.
enum OrdersErrorMessage {
    static func message(for error: any Error) -> String {
        (error as? OrdersRepositoryError)?.userMessage ?? error.localizedDescription
    }
}
