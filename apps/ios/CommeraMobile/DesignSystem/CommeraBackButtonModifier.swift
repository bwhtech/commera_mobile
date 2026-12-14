import SwiftUI

/// Replaces the default text-tinted navigation back button with the prototype's white circular
/// chevron button (`IconCircleButton`) on grouped surface screens.
struct CommeraBackButtonModifier: ViewModifier {
    @Environment(\.dismiss) private var dismiss

    func body(content: Content) -> some View {
        content
            .navigationBarBackButtonHidden(true)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    IconCircleButton(
                        title: "Back",
                        icon: .commeraIconChevronLeft,
                        isOnGroupedBackground: true
                    ) {
                        dismiss()
                    }
                }
            }
    }
}

extension View {
    func commeraBackButton() -> some View {
        modifier(CommeraBackButtonModifier())
    }
}
