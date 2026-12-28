import SwiftUI

extension View {
    /// Back button that runs `action` instead of leaving, for screens that may hold unsaved edits.
    func commeraBackButton(action: @escaping () -> Void) -> some View {
        navigationBarBackButtonHidden(true)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button("Back", systemImage: "chevron.backward", action: action)
                        .tint(CommeraTheme.Colors.ink)
                }
            }
    }
}
