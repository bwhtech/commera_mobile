import SwiftUI

/// Replaces the default text-tinted navigation back button with the prototype's white circular
/// chevron button (`IconCircleButton`) on grouped surface screens.
struct CommeraBackButtonModifier: ViewModifier {
    var action: (() -> Void)?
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
                        if let action { action() } else { dismiss() }
                    }
                }
            }
    }
}

extension View {
    func commeraBackButton(action: (() -> Void)? = nil) -> some View {
        modifier(CommeraBackButtonModifier(action: action))
    }
}
