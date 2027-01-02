/// What each step of an order is called, for orders sent out and orders collected at a store.
public enum OrderWording: Sendable, Equatable, Hashable {
    case delivery
    case pickup

    public var verb: String { self == .pickup ? "Prepare" : "Ship" }
    public var toShip: String { self == .pickup ? "To prepare" : "To ship" }
    public var markShipped: String { self == .pickup ? "Mark as ready" : "Mark as shipped" }
    public var shipped: String { self == .pickup ? "Ready for pickup" : "Shipped" }
    public var toDeliver: String { self == .pickup ? "To pick up" : "To deliver" }
    public var delivered: String { self == .pickup ? "Picked up" : "Delivered" }
    public var markDelivered: String { self == .pickup ? "Mark as picked up" : "Mark as delivered" }
    public var address: String { self == .pickup ? "Pick up from" : "Ship to" }
}
