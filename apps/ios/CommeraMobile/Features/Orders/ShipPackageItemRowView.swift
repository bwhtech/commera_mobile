import CommeraCore
import SwiftUI

/// Selectable package line item on `ShipOrderView`: tapping toggles inclusion in this shipment,
/// and multi-unit lines show a compact `− N +` stepper when selected so merchants can split a line
/// across multiple packages.
struct ShipPackageItemRowView: View {
    let item: OrderLineItem
    let remainingQuantity: Int
    let selectedQuantity: Int
    let currency: String
    let onToggle: () -> Void
    let onChangeQuantity: (Int) -> Void

    @Environment(\.dynamicTypeSize) private var typeSize

    private var isSelected: Bool {
        selectedQuantity > 0
    }

    var body: some View {
        AdaptiveRow(alignment: .center, spacing: 12) {
            Button(action: onToggle) {
                HStack(spacing: 12) {
                    checkbox
                    AuthenticatedImageView(path: item.imagePath, swatchHex: item.swatchHex, cornerRadius: 12)
                        .frame(width: 50, height: 50)
                        .opacity(isSelected ? 1 : 0.48)

                    VStack(alignment: .leading, spacing: 3) {
                        Text(item.title)
                            .font(.headline)
                            .foregroundStyle(isSelected ? CommeraTheme.Colors.ink : CommeraTheme.Colors.sub)
                            .lineLimit(typeSize.isAccessibilitySize ? 3 : 1)

                        Text(subtitle)
                            .font(.footnote)
                            .foregroundStyle(CommeraTheme.Colors.sub)
                            .lineLimit(typeSize.isAccessibilitySize ? nil : 2)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                .contentShape(.rect)
            }
            .buttonStyle(.plain)
            .accessibilityLabel(item.title)
            .accessibilityValue(isSelected ? "Selected, quantity \(selectedQuantity) of \(remainingQuantity)" : "Not selected")
            .accessibilityHint("Double tap to include or exclude from this package")

            if remainingQuantity > 1 && isSelected {
                quantityStepper
            } else {
                Text(displayAmount, format: .currency(code: currency))
                    .fixedSize()
                    .font(.body)
                    .monospacedDigit()
                    .foregroundStyle(isSelected ? CommeraTheme.Colors.ink : CommeraTheme.Colors.sub.opacity(0.7))
            }
        }
        .padding(.vertical, 10)
    }

    private var checkbox: some View {
        ZStack {
            if isSelected {
                Circle()
                    .fill(CommeraTheme.Colors.ink)
                    .frame(width: 24, height: 24)
                Image(.commeraIconCheck)
                    .resizable()
                    .scaledToFit()
                    .frame(width: 13, height: 13)
                    .foregroundStyle(CommeraTheme.Colors.paper)
            } else {
                Circle()
                    .stroke(CommeraTheme.Colors.sub.opacity(0.45), lineWidth: 1.6)
                    .frame(width: 24, height: 24)
            }
        }
        .frame(width: 28, height: 44)
        .accessibilityHidden(true)
    }

    private var quantityStepper: some View {
        HStack(spacing: 0) {
            Button {
                onChangeQuantity(selectedQuantity - 1)
            } label: {
                Image(.commeraIconMinus)
                    .resizable()
                    .scaledToFit()
                    .frame(width: 14, height: 14)
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .frame(width: 44, height: 44)
                    .contentShape(.rect)
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Decrease \(item.title) shipment quantity")

            Text("\(selectedQuantity)")
                .font(.subheadline.weight(.semibold))
                .monospacedDigit()
                .foregroundStyle(CommeraTheme.Colors.ink)
                .frame(minWidth: 22)

            Button {
                onChangeQuantity(min(remainingQuantity, selectedQuantity + 1))
            } label: {
                Image(.commeraIconPlus)
                    .resizable()
                    .scaledToFit()
                    .frame(width: 14, height: 14)
                    .foregroundStyle(selectedQuantity < remainingQuantity ? CommeraTheme.Colors.ink : CommeraTheme.Colors.sub.opacity(0.4))
                    .frame(width: 44, height: 44)
                    .contentShape(.rect)
            }
            .buttonStyle(.plain)
            .disabled(selectedQuantity >= remainingQuantity)
            .accessibilityLabel("Increase \(item.title) shipment quantity")
        }
        .background(CommeraTheme.Colors.light, in: .rect(cornerRadius: CommeraTheme.Radii.control))
    }

    private var displayAmount: Double {
        let count = isSelected ? selectedQuantity : remainingQuantity
        if item.quantity > 0, count != item.quantity {
            return item.rate * Double(count)
        }
        return item.amount
    }

    private var subtitle: String {
        let qtyText = remainingQuantity > 1
            ? (isSelected ? "\(displayAmount.formatted(.currency(code: currency))) · " : "")
                + String(localized: "\(isSelected ? selectedQuantity : 0) of \(remainingQuantity)").replacing(" ", with: "\u{00A0}")
            : String(localized: "Qty \(remainingQuantity)")
        guard let variant = item.variantLabel else { return qtyText }
        return "\(variant) · \(qtyText)"
    }
}

#Preview {
    VStack(spacing: 0) {
        ShipPackageItemRowView(
            item: OrderPreviewData.detail.items[0],
            remainingQuantity: 1,
            selectedQuantity: 1,
            currency: "USD",
            onToggle: {},
            onChangeQuantity: { _ in }
        )
        OrderHairlineDivider()
        ShipPackageItemRowView(
            item: OrderPreviewData.detail.items[1],
            remainingQuantity: 2,
            selectedQuantity: 2,
            currency: "USD",
            onToggle: {},
            onChangeQuantity: { _ in }
        )
    }
    .padding()
    .environment(AppSessionStore())
}
