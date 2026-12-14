import Foundation

/// Fetches compact Home metrics for a specific store and date range.
public protocol MetricsRepositoryProtocol: Sendable {
    func fetchMetrics(for store: StoreAccount, range: MetricsRange) async throws -> HomeMetricsPayload
}
