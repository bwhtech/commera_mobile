import SwiftUI

/// Original prototype search field (`.field`): rounded light well, search glyph, clear button and
/// a brand focus ring.
struct SearchFieldBar: View {
    @Binding var text: String
    let prompt: String
    var onSubmit: () -> Void = {}

    @FocusState private var isFocused: Bool

    var body: some View {
        HStack(spacing: 8) {
            Image(.commeraIconSearch)
                .resizable()
                .scaledToFit()
                .frame(width: 19, height: 19)
                .foregroundStyle(CommeraTheme.Colors.sub)
                .accessibilityHidden(true)

            TextField(prompt, text: $text)
                .font(.body)
                .foregroundStyle(CommeraTheme.Colors.ink)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .submitLabel(.search)
                .focused($isFocused)
                .onSubmit(onSubmit)
                .frame(minHeight: 44)

            if !text.isEmpty {
                Button("Clear search", image: .commeraIconX, action: clear)
                    .labelStyle(.iconOnly)
                    .foregroundStyle(CommeraTheme.Colors.sub)
                    .frame(width: 44, height: 44)
                    .contentShape(.rect)
                    .buttonStyle(.plain)
            }
        }
        .padding(.leading, 13)
        .padding(.trailing, text.isEmpty ? 13 : 0)
        .background(CommeraTheme.Colors.light, in: .rect(cornerRadius: 14))
        .overlay {
            RoundedRectangle(cornerRadius: 14)
                .strokeBorder(CommeraTheme.Colors.brand, lineWidth: isFocused ? 1.5 : 0)
        }
    }

    private func clear() {
        text = ""
    }
}

#Preview {
    @Previewable @State var query = "Dutch"
    SearchFieldBar(text: $query, prompt: "Search orders")
        .padding()
}
