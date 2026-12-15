import Foundation

/// ERPNext can also return warehouses, serial numbers or batches. Only product labels identify a SKU.
struct BarcodeMatch: Decodable, Sendable {
    let barcode: String?
    let itemCode: String?
    let candidates: [BarcodeMatch]?

    enum CodingKeys: String, CodingKey {
        case barcode, candidates
        case itemCode = "item_code"
    }

    func item(for code: String) throws -> String? {
        let items = Set((candidates ?? [self]).filter { $0.barcode == code }.compactMap(\.itemCode))
        guard items.count <= 1 else { throw CatalogRepositoryError.ambiguousBarcode }
        return items.first
    }
}
