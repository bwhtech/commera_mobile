import CommeraCore
import Foundation
import Testing

@Suite("Inventory scanner")
struct InventoryScannerTests {
    private let method = "erpnext.stock.utils.scan_barcode"

    @Test func resolvesBarcodeToSellableSize() async throws {
        let client = RecordingAPIClient(responses: [
            method: Data(#"{"data":{"barcode":"00+A&B","item_code":"DUTCH-OVEN-TOMATO-26","record_type":"Item Barcode"}}"#.utf8),
            "inventory.get_inventory": LiveAdminJSON.getInventory
        ])
        let repository = LiveCatalogRepository(client: client, currency: "INR")
        let sku = try #require(try await repository.lookupSKU(barcode: " 00+A&B "))
        #expect(sku.itemCode == "DUTCH-OVEN-TOMATO-26")
        #expect(sku.barcode == "00+A&B")
        #expect(sku.stock == 3)
        #expect(sku.variantName == "SAV-0001")
        #expect(sku.variantSubtitle == "Tomato · 26 cm")
        let requests = await client.requests
        let base = try #require(URL(string: "https://store.example:8444"))
        #expect(requests.first?.url(relativeTo: base)?.absoluteString ==
            "https://store.example:8444/api/v2/method/erpnext.stock.utils.scan_barcode?search_value=00%2BA%26B")
        #expect(requests.last?.queryItems.contains(URLQueryItem(name: "search", value: sku.itemCode)) == true)
        #expect(await client.posts.isEmpty)
    }

    @Test func receivesOnlyTheScannedVariant() async throws {
        let client = RecordingAPIClient(responses: [
            method: Data(#"{"data":{"barcode":"00012","item_code":"DUTCH-OVEN-TOMATO-26"}}"#.utf8),
            "inventory.get_inventory": LiveAdminJSON.getInventory,
            "inventory.receive_stock": Data(#"{"data":{"stock_entries":["ENTRY-1"]}}"#.utf8),
            "catalog.get_product": LiveAdminJSON.getProduct
        ])
        let repository = LiveCatalogRepository(client: client, currency: "INR")
        let sku = try #require(try await repository.lookupSKU(barcode: "00012"))
        _ = try await repository.adjustStock(sku: sku, mode: .add, quantity: 2)
        let posts = await client.posts
        #expect(posts.count == 1)
        #expect(posts.first?.methodPath == "inventory.receive_stock")
        #expect(posts.first?.body["received_quantities"] == ["DUTCH-OVEN-TOMATO-26": 2])
    }

    @Test func matchesOnlyExactItemCodes() async throws {
        let client = RecordingAPIClient(responses: [
            method: Data(#"{"data":{}}"#.utf8),
            "inventory.get_inventory": LiveAdminJSON.getInventory
        ])
        let repository = LiveCatalogRepository(client: client, currency: "INR")
        #expect(try await repository.lookupSKU(barcode: "  ") == nil)
        #expect(await client.requests.isEmpty)
        #expect(try await repository.lookupSKU(barcode: "dutch-oven") == nil)
        let sku = try #require(try await repository.lookupSKU(barcode: " enamel-cup "))
        #expect(sku.itemCode == "ENAMEL-CUP")
        #expect(sku.barcode == nil)
        #expect(await client.posts.isEmpty)
    }

    @Test func ignoresSerialNumbersAndHandlesUPCA() async throws {
        let client = RecordingAPIClient(responses: [
            method: Data(#"{"data":{"candidates":[{"item_code":"ENAMEL-CUP","serial_no":"123456789012"},{"item_code":"DUTCH-OVEN-ONYX-22","barcode":"123456789012"}]}}"#.utf8),
            "inventory.get_inventory": LiveAdminJSON.getInventory
        ])
        let repository = LiveCatalogRepository(client: client, currency: "INR")
        let sku = try #require(try await repository.lookupSKU(barcode: "0123456789012"))
        #expect(sku.itemCode == "DUTCH-OVEN-ONYX-22")
        #expect(sku.barcode == "123456789012")
        #expect(sku.stock == 0)
    }

    @Test func refusesAmbiguousBarcode() async throws {
        let client = RecordingAPIClient(responses: [
            method: Data(#"{"data":{"candidates":[{"barcode":"123","item_code":"A"},{"barcode":"123","item_code":"B"}]}}"#.utf8)
        ])
        let repository = LiveCatalogRepository(client: client, currency: "INR")
        await #expect(throws: CatalogRepositoryError.ambiguousBarcode) {
            _ = try await repository.lookupSKU(barcode: "123")
        }
        #expect(await client.posts.isEmpty)
    }

    @Test func canUseItemCodeWithoutERPNextScanner() async throws {
        let client = RecordingAPIClient(responses: ["inventory.get_inventory": LiveAdminJSON.getInventory])
        let repository = LiveCatalogRepository(client: client, currency: "INR")
        #expect(try await repository.lookupSKU(barcode: "ENAMEL-CUP")?.stock == 26)
    }
}
