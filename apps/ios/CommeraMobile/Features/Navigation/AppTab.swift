import SwiftUI

/// Root tabs matching Commera's main merchant areas and custom prototype icon set.
enum AppTab: Hashable, CaseIterable, Identifiable {
    case home
    case orders
    case products
    case flow
    case menu

    var id: Self { self }

    var title: String {
        switch self {
        case .home: "Home"
        case .orders: "Orders"
        case .products: "Products"
        case .flow: "Flow"
        case .menu: "Menu"
        }
    }

    var iconResource: ImageResource {
        switch self {
        case .home: .commeraIconHome
        case .orders: .commeraIconOrders
        case .products: .commeraIconProducts
        case .flow: .commeraIconFlow
        case .menu: .commeraIconMenu
        }
    }
}
