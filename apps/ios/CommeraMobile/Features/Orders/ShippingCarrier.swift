import Foundation

/// Couriers offered on the Ship order screen. `rawValue` is sent as the package `courier`.
enum ShippingCarrier: String, CaseIterable, Identifiable {
    case blueDart = "Blue Dart"
    case delhivery = "Delhivery"
    case dtdc = "DTDC"
    case ups = "UPS"
    case fedEx = "FedEx"
    case usps = "USPS"
    case dhl = "DHL"

    var id: String { rawValue }

    var title: String { rawValue }

    /// Indian couriers lead for rupee stores; UPS (the prototype default) everywhere else.
    static func defaultCarrier(forCurrency currency: String) -> ShippingCarrier {
        currency.uppercased() == "INR" ? .blueDart : .ups
    }
}
