import SwiftUI

/// Prototype sheet header (`.sheet-head`): bold title with a round white `×` close button.
struct MerchantSheetHeaderView: View {
    let title: String
    let onClose: () -> Void

    var body: some View {
        HStack {
            Text(title)
                .font(.title2.bold())
                .foregroundStyle(CommeraTheme.Colors.ink)
                .accessibilityAddTraits(.isHeader)

            Spacer()

            IconCircleButton(
                title: "Close",
                icon: .commeraIconX,
                isOnGroupedBackground: true,
                action: onClose
            )
        }
    }
}

#Preview {
    MerchantSheetHeaderView(title: "Notifications") {}
        .padding()
}
