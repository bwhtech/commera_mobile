import CommeraCore
import SwiftUI

/// Rounded scanner viewfinder (prototype `.scan-view`): the scanned size's photo behind a dark scrim,
/// white corner brackets, a tilted barcode tag, a `Try another barcode` button and a sample caption.
struct ScanViewfinderView: View {
    let sku: FlatInventorySKU
    let code: String
    let onTryAnother: () -> Void

    var body: some View {
        ZStack {
            AuthenticatedImageView(path: sku.imagePath, swatchHex: sku.swatchHex, cornerRadius: 0)

            Color.black.opacity(0.3)

            ViewfinderBracketsShape()
                .stroke(.white, style: StrokeStyle(lineWidth: 4, lineCap: .round))
                .frame(width: 264, height: 170)
                .accessibilityHidden(true)

            BarcodeTagView(code: code)
                .rotationEffect(.degrees(-5))
                .id(code)
                .transition(.scale(scale: 0.92).combined(with: .opacity))
        }
        .frame(maxWidth: .infinity)
        .frame(height: 280)
        .clipShape(.rect(cornerRadius: 22))
        .overlay(alignment: .topTrailing) {
            Button(action: onTryAnother) {
                Image(.commeraIconRefreshCw)
                    .resizable()
                    .scaledToFit()
                    .frame(width: 20, height: 20)
                    .foregroundStyle(.white)
                    .frame(width: 44, height: 44)
                    .background(.black.opacity(0.55), in: .circle)
                    .contentShape(.circle)
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Try another barcode")
            .padding(CommeraTheme.Spacing.md)
        }
        .overlay(alignment: .bottom) {
            Text("Sample scan · \(code)")
                .font(.subheadline)
                .foregroundStyle(.white)
                .shadow(color: .black.opacity(0.4), radius: 4)
                .padding(.bottom, CommeraTheme.Spacing.md)
        }
        .animation(.snappy, value: code)
        .sensoryFeedback(.impact(weight: .light), trigger: code)
    }
}

#Preview {
    ScanViewfinderView(sku: DemoCatalogSeed.makeSKUs()[0], code: "8901003110") {}
        .padding()
        .environment(AppSessionStore())
}
