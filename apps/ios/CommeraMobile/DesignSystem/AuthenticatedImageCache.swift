import SwiftUI

/// In-memory, de-duplicated image cache for store media. Decoded images are kept in an `NSCache`
/// (evicted under memory pressure) so list scrolling never re-downloads or re-decodes thumbnails.
final class AuthenticatedImageCache {
    static let shared = AuthenticatedImageCache()

    private let images = NSCache<NSString, UIImage>()
    private var inFlight: [String: Task<UIImage?, Never>] = [:]
    private let session: URLSession

    init(session: URLSession = .shared) {
        self.session = session
        images.countLimit = 300
    }

    func cachedImage(forKey key: String) -> UIImage? {
        images.object(forKey: key as NSString)
    }

    /// Returns the cached image for `key`, or loads it with `makeRequest` (once, however many views ask).
    func image(forKey key: String, makeRequest: @escaping () async -> URLRequest?) async -> UIImage? {
        if let cached = cachedImage(forKey: key) {
            return cached
        }
        if let task = inFlight[key] {
            return await task.value
        }

        let task = Task { [session] () -> UIImage? in
            guard let request = await makeRequest() else { return nil }
            do {
                let (data, response) = try await session.data(for: request)
                if let httpResponse = response as? HTTPURLResponse, !(200 ..< 300).contains(httpResponse.statusCode) {
                    return nil
                }
                return await UIImage(data: data)?.byPreparingForDisplay()
            } catch {
                return nil
            }
        }
        inFlight[key] = task
        let image = await task.value
        inFlight[key] = nil
        if let image {
            images.setObject(image, forKey: key as NSString)
        }
        return image
    }
}
