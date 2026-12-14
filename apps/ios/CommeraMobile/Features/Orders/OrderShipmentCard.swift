import CommeraCore
import SwiftUI

/// `Shipment` card for shipped or delivered orders: one `Carrier · Tracking` line per package.
struct OrderShipmentCard: View {
    let packages: [OrderPackage]

    var body: some View {
        OrderPanel(spacing: 6) {
            Text("Shipment")
                .font(.headline)
                .foregroundStyle(CommeraTheme.Colors.ink)
                .accessibilityAddTraits(.isHeader)

            ForEach(packages) { package in
                if package.id != packages.first?.id {
                    OrderHairlineDivider()
                }
                HStack(alignment: .firstTextBaseline) {
                    VStack(alignment: .leading, spacing: 3) {
                        Text(summary(for: package))
                            .font(.body)
                            .foregroundStyle(CommeraTheme.Colors.ink)
                            .textSelection(.enabled)

                        if let link = trackingLink(for: package) {
                            Link("Track package", destination: link)
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(CommeraTheme.Colors.hot)
                        }
                    }

                    Spacer(minLength: CommeraTheme.Spacing.sm)

                    if packages.count > 1 {
                        Text("Package \(package.packageNumber)")
                            .font(.subheadline)
                            .foregroundStyle(CommeraTheme.Colors.sub)
                    }
                }
                .padding(.vertical, 4)
            }
        }
    }

    private func summary(for package: OrderPackage) -> String {
        let carrier = package.courier ?? String(localized: "Carrier not set")
        guard let tracking = package.trackingNumber else { return carrier }
        return "\(carrier) · \(tracking)"
    }

    private func trackingLink(for package: OrderPackage) -> URL? {
        guard let raw = package.trackingURL, let url = URL(string: raw), url.scheme?.hasPrefix("http") == true else {
            return nil
        }
        return url
    }
}

#Preview {
    OrderShipmentCard(packages: [
        OrderPackage(deliveryNote: "DN-1", packageNumber: 1, status: "fulfilled", courier: "UPS", trackingNumber: "1Z8473091046")
    ])
    .padding()
    .background(CommeraTheme.Colors.surface)
}
