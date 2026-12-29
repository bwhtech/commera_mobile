import SwiftUI

/// Appearance row in Menu that opens a `System` / `Light` / `Dark` menu.
struct AppearanceView: View {
    @AppStorage(AppAppearance.storageKey) private var appearanceRawValue = AppAppearance.system.rawValue

    private var selection: Binding<AppAppearance> {
        Binding(
            get: { AppAppearance(rawValue: appearanceRawValue) ?? .system },
            set: { appearanceRawValue = $0.rawValue }
        )
    }

    var body: some View {
        Menu {
            Picker("Appearance", selection: selection) {
                ForEach(AppAppearance.allCases) { mode in
                    Text(mode.title).tag(mode)
                }
            }
        } label: {
            HStack(spacing: CommeraTheme.Spacing.md) {
                Image(systemName: iconName)
                    .font(.body.weight(.semibold))
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .frame(width: 34)
                    .accessibilityHidden(true)

                Text("Appearance")
                    .font(.body.weight(.medium))
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .frame(maxWidth: .infinity, alignment: .leading)

                Text(selection.wrappedValue.title)
                    .foregroundStyle(CommeraTheme.Colors.sub)

                Image(systemName: "chevron.up.chevron.down")
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(CommeraTheme.Colors.sub)
                    .accessibilityHidden(true)
            }
            .padding(.vertical, 11)
            .frame(minHeight: 48)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .sensoryFeedback(.selection, trigger: appearanceRawValue)
    }

    private var iconName: String {
        switch selection.wrappedValue {
        case .system: "circle.lefthalf.filled"
        case .light: "sun.max.fill"
        case .dark: "moon.fill"
        }
    }
}

#Preview {
    AppearanceView()
        .padding()
        .background(CommeraTheme.Colors.paper)
}
