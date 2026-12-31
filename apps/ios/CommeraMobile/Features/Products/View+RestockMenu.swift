import CommeraCore
import SwiftUI

extension View {
    /// Hold menu with one `Add stock` action per size.
    func restockMenu(for listing: ProductListing, onRestock: @escaping (FlatInventorySKU) -> Void) -> some View {
        contextMenu {
            ForEach(listing.sizes) { size in
                Button(
                    listing.hasMultipleSizes ? "Add stock · \(size.sizeLabel ?? size.itemCode)" : "Add stock",
                    systemImage: "plus.square.on.square"
                ) {
                    onRestock(FlatInventorySKU(listing: listing, size: size))
                }
            }
        }
    }
}
