import CommeraCore
import SwiftUI

/// One size in the editor's Sizes card (prototype `sizeRowHtml`): size label, barcode or a
/// `Low stock` / `Sold out` note, and a compact stock stepper. Highlighted when opened focused on it.
struct EditSizeRowView: View {
    let size: ProductSizeSKU
    @Binding var quantity: Int
    var isFocused = false

    var body: some View {
        HStack(spacing: CommeraTheme.Spacing.md) {
            VStack(alignment: .leading, spacing: 3) {
                Text(size.sizeLabel ?? "In stock")
                    .font(.body.weight(.medium))
                    .foregroundStyle(CommeraTheme.Colors.ink)

                Text(note)
                    .font(.subheadline)
                    .foregroundStyle(tone.textColor)
                    .monospacedDigit()
                    .lineLimit(1)
            }
            .frame(maxWidth: .infinity, alignment: .leading)

            StockStepperView(value: $quantity, decreaseFloor: size.stock, label: "\(size.sizeLabel ?? "In stock") stock")
        }
        .padding(.vertical, 10)
        .padding(.horizontal, isFocused ? 10 : 0)
        .background {
            if isFocused {
                RoundedRectangle(cornerRadius: 14)
                    .fill(CommeraTheme.Colors.tint)
            }
        }
        .padding(.horizontal, isFocused ? -10 : 0)
    }

    private var tone: ProductStockTone {
        ProductStockTone.forStock(size.stock, lowStockLevel: size.lowStockLevel)
    }

    private var note: String {
        switch tone {
        case .critical: "Sold out"
        case .warning: "Low stock"
        case .normal, .draft: size.barcode ?? size.itemCode
        }
    }
}

#Preview {
    @Previewable @State var first = 12
    @Previewable @State var second = 3
    VStack {
        EditSizeRowView(size: ProductSizeSKU(itemCode: "DO-T-22", sizeLabel: "22 cm", barcode: "8901003110", stock: 12), quantity: $first)
        Divider()
        EditSizeRowView(size: ProductSizeSKU(itemCode: "DO-T-26", sizeLabel: "26 cm", stock: 3), quantity: $second, isFocused: true)
    }
    .padding()
}
