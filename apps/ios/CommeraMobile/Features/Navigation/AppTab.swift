import SwiftUI

/// Root tabs matching Commera's four daily merchant areas and custom prototype icon set.
enum AppTab: Hashable, CaseIterable, Identifiable {
    case home
    case orders
    case products
    case menu

    var id: Self { self }

    var title: String {
        switch self {
        case .home: "Home"
        case .orders: "Orders"
        case .products: "Products"
        case .menu: "Menu"
        }
    }

    var iconResource: ImageResource {
        switch self {
        case .home: .commeraIconHome
        case .orders: .commeraIconOrders
        case .products: .commeraIconProducts
        case .menu: .commeraIconMenu
        }
    }
}
