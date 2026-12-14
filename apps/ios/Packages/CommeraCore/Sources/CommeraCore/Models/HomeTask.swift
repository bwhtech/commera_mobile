import Foundation

/// Actionable attention queue item returned by `home.get_home`.
public struct HomeTask: Codable, Sendable, Equatable, Identifiable {
    public let id: String
    public let title: String
    public let completed: Bool
    public let count: Int?

    public init(id: String, title: String, completed: Bool, count: Int?) {
        self.id = id
        self.title = title
        self.completed = completed
        self.count = count
    }
}
