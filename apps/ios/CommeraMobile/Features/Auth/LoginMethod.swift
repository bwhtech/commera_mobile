import Foundation

/// Authentication methods offered in the two-step Frappe store sign-in flow.
enum LoginMethod: String, CaseIterable, Identifiable {
    case oauthPKCE
    case apiToken

    var id: Self { self }

    var title: String {
        switch self {
        case .oauthPKCE: "Frappe OAuth"
        case .apiToken: "API Key"
        }
    }
}
