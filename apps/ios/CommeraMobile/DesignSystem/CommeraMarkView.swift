import SwiftUI

/// Renders the official Commera vector mark (`context/assets/commera-mark.svg`).
struct CommeraMarkView: View {
    var size: Double = 28

    var body: some View {
        Image(.commeraLogoMark)
            .resizable()
            .scaledToFit()
            .frame(width: size, height: size)
            .clipShape(.rect(cornerRadius: size * 0.25))
            .accessibilityHidden(true)
    }
}

#Preview {
    CommeraMarkView(size: 44)
        .padding()
}
