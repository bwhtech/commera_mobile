import Foundation

enum FixtureLoader {
    /// Resolves `packages/contracts/fixtures/<name>` relative to the repository root.
    static func loadData(named fileName: String, sourceFile: StaticString = #filePath) throws -> Data {
        let testFileURL = URL(filePath: "\(sourceFile)")
        let repoRoot = testFileURL
            .deletingLastPathComponent() // CommeraCoreTests
            .deletingLastPathComponent() // Tests
            .deletingLastPathComponent() // CommeraCore
            .deletingLastPathComponent() // Packages
            .deletingLastPathComponent() // ios
            .deletingLastPathComponent() // apps
            .deletingLastPathComponent() // commera_mobile
        let fixtureURL = repoRoot
            .appending(path: "packages/contracts/fixtures")
            .appending(path: fileName)
        return try Data(contentsOf: fixtureURL)
    }
}
