import CommeraCore
import SwiftUI

/// Desktop-parity shipment package card on `OrderDetailView`: displays `Package N (units)`,
/// its shipment status pill (`Shipped`, `Delivered`, `Packing`, `On hold`), courier & tracking
/// details, and the exact items included in this package.
struct OrderPackageCard: View {
    let package: OrderPackage
    let orderItems: [OrderLineItem]
    let currency: String
    var fallbackToAllItems = false
    var isMarkingDelivered = false
    var onMarkDelivered: (() -> Void)? = nil

    var body: some View {
        let resolvedItems = packageItems
        let unitCount = resolvedItems.reduce(0) { $0 + $1.quantity }

        OrderPanel(spacing: 6) {
            HStack(alignment: .center, spacing: CommeraTheme.Spacing.sm) {
                Text(unitCount > 0 ? "Package \(package.packageNumber) (\(unitCount))" : "Package \(package.packageNumber)")
                    .font(.headline)
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .accessibilityAddTraits(.isHeader)

                Spacer(minLength: CommeraTheme.Spacing.sm)

                StatusPillView(text: package.statusLabel, tone: statusTone)
            }

            if let metaLine = trackingSummary {
                HStack(alignment: .center, spacing: 8) {
                    Image(.commeraIconTruck)
                        .resizable()
                        .scaledToFit()
                        .frame(width: 15, height: 15)
                        .foregroundStyle(CommeraTheme.Colors.sub)
                        .accessibilityHidden(true)

                    Text(metaLine)
                        .font(.subheadline)
                        .foregroundStyle(CommeraTheme.Colors.sub)
                        .textSelection(.enabled)
                        .lineLimit(1)

                    Spacer(minLength: CommeraTheme.Spacing.xs)

                    if let link = trackingLink {
                        Link("Track", destination: link)
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(CommeraTheme.Colors.brand)
                            .frame(minHeight: 44)
                    }
                    if let tracking = package.trackingNumber, !tracking.isEmpty {
                        CopyButton(title: "Copy tracking number", text: tracking)
                    }
                }
                .padding(.top, 2)
                .padding(.bottom, 4)
            }

            if !resolvedItems.isEmpty {
                OrderHairlineDivider()

                ForEach(resolvedItems) { item in
                    if item.id != resolvedItems.first?.id {
                        OrderHairlineDivider()
                    }
                    OrderLineItemRowView(item: item, currency: currency)
                }
            }

            if package.canMarkDelivered, let onMarkDelivered {
                OrderHairlineDivider()

                Button(action: onMarkDelivered) {
                    HStack(spacing: 8) {
                        if isMarkingDelivered {
                            ProgressView()
                                .controlSize(.small)
                                .tint(CommeraTheme.Colors.brand)
                        } else {
                            Image(.commeraIconPackageCheck)
                                .resizable()
                                .scaledToFit()
                                .frame(width: 17, height: 17)
                                .accessibilityHidden(true)
                        }
                        Text("Mark as delivered")
                            .font(.subheadline.weight(.semibold))
                    }
                    .foregroundStyle(CommeraTheme.Colors.brand)
                    .frame(maxWidth: .infinity, minHeight: 44)
                    .contentShape(.rect)
                }
                .buttonStyle(.plain)
                .disabled(isMarkingDelivered)
                .padding(.top, 2)
            }
        }
    }

    private var statusTone: StatusPillTone {
        if package.isHeld { return .red }
        switch package.status {
        case "delivered": return .green
        case "in_progress": return .gold
        default: return .blue
        }
    }

    private var packageItems: [OrderLineItem] {
        guard !package.lines.isEmpty else {
            return fallbackToAllItems ? orderItems : []
        }
        let itemsByID = Dictionary(orderItems.map { ($0.id, $0) }) { first, _ in first }
        let itemsByCode = Dictionary(orderItems.map { ($0.itemCode, $0) }) { first, _ in first }

        return package.lines.map { line in
            let matched = (line.soDetail.flatMap { itemsByID[$0] }) ?? itemsByCode[line.itemCode]
            let resolvedRate = line.rate > 0 ? line.rate : (matched?.rate ?? 0)
            let resolvedAmount = line.amount > 0 ? line.amount : resolvedRate * Double(line.quantity)
            return OrderLineItem(
                id: line.id,
                itemCode: line.itemCode,
                title: matched?.title ?? line.itemCode,
                variantLabel: matched?.variantLabel,
                imagePath: matched?.imagePath,
                swatchHex: matched?.swatchHex,
                quantity: line.quantity,
                deliveredQuantity: line.quantity,
                rate: resolvedRate,
                amount: resolvedAmount
            )
        }
    }

    private var trackingSummary: String? {
        var parts: [String] = []
        if let courier = package.courier, !courier.isEmpty {
            parts.append(courier)
        }
        if let tracking = package.trackingNumber, !tracking.isEmpty {
            parts.append(tracking)
        }
        if parts.isEmpty {
            if let deliveredAt = package.deliveredAt {
                return String(localized: "Delivered \(deliveredAt.formatted(date: .abbreviated, time: .shortened))")
            }
            if let fulfilledAt = package.fulfilledAt {
                return String(localized: "Shipped \(fulfilledAt.formatted(date: .abbreviated, time: .shortened))")
            }
            return nil
        }
        return parts.joined(separator: " · ")
    }

    private var trackingLink: URL? {
        guard let raw = package.trackingURL,
              let url = URL(string: raw),
              url.scheme?.hasPrefix("http") == true else {
            return nil
        }
        return url
    }
}

#Preview {
    OrderPackageCard(
        package: OrderPackage(
            deliveryNote: "DN-1048-1",
            packageNumber: 1,
            status: "fulfilled",
            lines: [
                OrderPackageLine(
                    id: "DN-ITEM-1",
                    soDetail: OrderPreviewData.detail.items[0].id,
                    itemCode: OrderPreviewData.detail.items[0].itemCode,
                    quantity: 1,
                    rate: 128,
                    amount: 128
                )
            ],
            courier: "Blue Dart",
            trackingNumber: "BD8473091046"
        ),
        orderItems: OrderPreviewData.detail.items,
        currency: "USD"
    )
    .padding()
    .background(CommeraTheme.Colors.surface)
    .environment(AppSessionStore())
}
