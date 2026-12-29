import SwiftUI

/// Product/media image that loads Frappe `/files/...` paths or absolute URLs from the active store,
/// sending the store's Keychain `Authorization` header only to that store's own origin. Shows
/// `ImagePlaceholderView` while loading, without a path, or when offline. Size it with `frame`.
struct AuthenticatedImageView: View {
    let path: String?
    var swatchHex: String?
    var cornerRadius: Double = CommeraTheme.Radii.control
    var contentMode: ContentMode = .fill

    @Environment(AppSessionStore.self) private var sessionStore
    @Environment(\.displayScale) private var displayScale
    @State private var image: UIImage?
    @State private var width = 0.0
    @State private var attempt = 0

    var body: some View {
        Color.clear
            .overlay {
                if let image {
                    Image(uiImage: image)
                        .resizable()
                        .aspectRatio(contentMode: contentMode)
                        .transition(.opacity)
                } else {
                    ImagePlaceholderView(swatchHex: swatchHex)
                }
            }
            .clipShape(.rect(cornerRadius: cornerRadius))
            .onGeometryChange(for: Double.self, of: { $0.size.width }) { width = $0 }
            .task(id: ImageLoad(key: cacheKey, attempt: attempt)) {
                await loadImage()
            }
            .onChange(of: sessionStore.reconnects) {
                if image == nil { attempt += 1 }
            }
    }

    private var cacheKey: String? {
        guard let path, !path.isEmpty, width > 0 else { return nil }
        return "\(sessionStore.activeStore?.siteOrigin ?? "")|\(path)|\(Int(width))"
    }

    private func loadImage() async {
        guard let cacheKey, let path else {
            image = nil
            return
        }
        let cache = AuthenticatedImageCache.shared
        if let cached = cache.cachedImage(forKey: cacheKey) {
            image = cached
            return
        }
        image = nil
        let pixels = width * displayScale
        let loaded = await cache.image(forKey: cacheKey) { [sessionStore] in
            await sessionStore.resizedImageData(for: path, width: pixels)
        } makeRequest: { [sessionStore] in
            await sessionStore.makeAuthorizedImageURLRequest(for: path)
        }
        guard !Task.isCancelled else { return }
        withAnimation(.easeOut(duration: 0.2)) { image = loaded }
    }
}

private struct ImageLoad: Hashable {
    let key: String?
    let attempt: Int
}

#Preview {
    HStack {
        AuthenticatedImageView(path: nil, swatchHex: "#4f8a74")
            .frame(width: 52, height: 52)
        AuthenticatedImageView(path: "/files/missing.jpg")
            .frame(width: 52, height: 52)
    }
    .environment(AppSessionStore())
}
