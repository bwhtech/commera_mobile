import SwiftUI

/// 1-tap Appearance switcher card (`System` / `Light` / `Dark`) in Menu.
struct AppearanceCardView: View {
    @AppStorage(AppAppearance.storageKey) private var appearanceRawValue = AppAppearance.system.rawValue

    private var selection: Binding<AppAppearance> {
        Binding(
            get: { AppAppearance(rawValue: appearanceRawValue) ?? .system },
            set: { appearanceRawValue = $0.rawValue }
        )
    }

    var body: some View {
        VStack(alignment: .leading, spacing: CommeraTheme.Spacing.md) {
            HStack(spacing: CommeraTheme.Spacing.md) {
                Image(systemName: iconName)
                    .font(.system(size: 17, weight: .semibold))
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .frame(width: 34, height: 34)
                    .background(CommeraTheme.Colors.light, in: .rect(cornerRadius: CommeraTheme.Radii.badge))
                    .accessibilityHidden(true)

                Text("Appearance")
                    .font(.body.weight(.medium))
                    .foregroundStyle(CommeraTheme.Colors.ink)

                Spacer(minLength: 0)
            }

            Picker("Appearance", selection: selection) {
                ForEach(AppAppearance.allCases) { mode in
                    Text(mode.title).tag(mode)
                }
            }
            .pickerStyle(.segmented)
        }
        .padding(.horizontal, CommeraTheme.Spacing.lg)
        .padding(.vertical, 14)
        .merchantCard()
        .sensoryFeedback(.selection, trigger: appearanceRawValue)
    }

    private var iconName: String {
        switch AppAppearance(rawValue: appearanceRawValue) ?? .system {
        case .system: "circle.lefthalf.filled"
        case .light: "sun.max.fill"
        case .dark: "moon.fill"
        }
    }
}

#Preview {
    AppearanceCardView()
        .padding()
        .background(CommeraTheme.Colors.surface)
}
