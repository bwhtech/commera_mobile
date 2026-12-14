import CommeraCore
import SwiftUI

/// Inline size stock chip (`22 cm · 12`) in the products list, tinted amber when low and red when sold out.
struct SizeStockChipView: View {
    let size: ProductSizeSKU

    var body: some View {
        Text(size.chipLabel)
            .font(.caption.weight(.medium))
            .monospacedDigit()
            .lineLimit(1)
            .foregroundStyle(tone.foreground)
            .padding(.horizontal, 7)
            .padding(.vertical, 3)
            .background(tone.background, in: .rect(cornerRadius: 7))
            .fixedSize()
    }

    private var tone: StatusPillTone {
        ProductStockTone.forStock(size.stock, lowStockLevel: size.lowStockLevel).pillTone
    }
}

#Preview {
    HStack {
        SizeStockChipView(size: ProductSizeSKU(itemCode: "A", sizeLabel: "22 cm", stock: 12))
        SizeStockChipView(size: ProductSizeSKU(itemCode: "B", sizeLabel: "26 cm", stock: 3))
        SizeStockChipView(size: ProductSizeSKU(itemCode: "C", sizeLabel: "30 cm", stock: 0))
    }
    .padding()
}
