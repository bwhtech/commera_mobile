import CommeraCore
import Foundation
import Testing

@Suite("Demo catalog repository")
struct DemoCatalogRepositoryTests {
    @Test("Seeds the prototype catalogue: 8 products, 16 listings, 28 sizes")
    func seedsPrototypeCatalog() async throws {
        let repository = DemoCatalogRepository()
        let listings = try await repository.fetchListings()
        let skus = try await repository.fetchInventorySKUs()

        #expect(Set(listings.map(\.productTemplate)).count == 8)
        #expect(listings.count == 16)
        #expect(skus.count == 28)

        let tomato = try #require(listings.first)
        #expect(tomato.id == "SAV-DUTCH-OVEN-TOMATO")
        #expect(tomato.fullName == "Dutch Oven · Tomato")
        #expect(tomato.swatchHex == "#c94a32")
        #expect(tomato.price == 128)
        #expect(tomato.siblingVariantIDs == ["SAV-DUTCH-OVEN-TOMATO", "SAV-DUTCH-OVEN-ONYX", "SAV-DUTCH-OVEN-CREAM"])
        #expect(tomato.sizes.map(\.chipLabel) == ["22 cm · 12", "26 cm · 3"])
        #expect(tomato.lowStockSummary == "26 cm low on stock")
        #expect(tomato.flagLabel == "26 cm low on stock")
    }

    @Test("Listing notes match the prototype")
    func listingNotes() async throws {
        let listings = try await DemoCatalogRepository().fetchListings()
        let byID = Dictionary(uniqueKeysWithValues: listings.map { ($0.id, $0) })

        #expect(byID["SAV-DUTCH-OVEN-ONYX"]?.lowStockSummary == "26 cm sold out")
        #expect(byID["SAV-DELFT-JUG"]?.lowStockSummary == "Sold out")
        #expect(byID["SAV-ENAMEL-CUP-SKY"]?.lowStockSummary == "Draft")
        #expect(byID["SAV-ENAMEL-CUP-JADE"]?.lowStockSummary == "26 in stock")
        #expect(byID["SAV-COLANDER"]?.lowStockSummary == "18 cm low on stock")
        #expect(byID["SAV-COLANDER"]?.subtitle == "3 sizes")
        #expect(byID["SAV-BUTTER-DISH"]?.subtitle == "Single item")
    }

    @Test("Product tab filters match prototype counts")
    func tabFilters() async throws {
        let listings = try await DemoCatalogRepository().fetchListings()
        #expect(listings.count { ProductTabFilter.active.matches($0) } == 13)
        #expect(listings.count { ProductTabFilter.draft.matches($0) } == 3)
        #expect(listings.count { ProductTabFilter.lowStock.matches($0) } == 7)
        #expect(listings.filter { $0.matches(query: "8901003131") }.map(\.id) == ["SAV-ENAMEL-CUP-SEAFOAM"])
    }

    @Test("Low stock SKUs are published sizes at or below 5, lowest first")
    func lowStockSKUs() async throws {
        let low = try await DemoCatalogRepository().fetchLowStockSKUs()

        #expect(low.count == 7)
        #expect(low.allSatisfy { $0.isPublished && $0.stock <= 5 })
        #expect(low.map(\.stock) == low.map(\.stock).sorted())
        #expect(low.first?.itemCode == "8901003113")
        #expect(low.first?.variantSubtitle == "Onyx · 26 cm")
    }

    @Test("Looks up a SKU by barcode")
    func barcodeLookup() async throws {
        let repository = DemoCatalogRepository()
        let sku = try #require(try await repository.lookupSKU(barcode: " 8901003120 "))
        #expect(sku.productTitle == "Coffee Pot")
        #expect(sku.variantSubtitle == "Sand · 600 ml")
        #expect(sku.stock == 3)
        #expect(try await repository.lookupSKU(barcode: "0000") == nil)
    }

    @Test("Edits price and sale price")
    func editsPrice() async throws {
        let repository = DemoCatalogRepository()
        let listing = try #require(try await repository.fetchListings().first)

        let updated = try await repository.updatePrice(listing: listing, defaultRate: 140, saleRate: 119)
        #expect(updated.defaultRate == 140)
        #expect(updated.saleRate == 119)
        #expect(updated.price == 119)
        #expect(updated.isOnSale)
        #expect(try await repository.fetchListings().first?.price == 119)

        await #expect(throws: CatalogRepositoryError.invalidPrice) {
            _ = try await repository.updatePrice(listing: listing, defaultRate: 0, saleRate: nil)
        }
    }

    @Test("Publishes and unpublishes a listing")
    func togglesPublish() async throws {
        let repository = DemoCatalogRepository()
        let sky = try #require(try await repository.fetchListings().first { $0.id == "SAV-ENAMEL-CUP-SKY" })
        #expect(!sky.isPublished)

        let published = try await repository.setPublished(listing: sky, isPublished: true)
        #expect(published.isPublished)
        #expect(try await repository.fetchListings().count { ProductTabFilter.draft.matches($0) } == 2)
    }

    @Test("Sets exact stock, adds stock, and receives stock into every size")
    func adjustsStock() async throws {
        let repository = DemoCatalogRepository()
        let sku = try #require(try await repository.lookupSKU(barcode: "8901003113"))

        let set = try await repository.adjustStock(sku: sku, mode: .setExact, quantity: 7)
        #expect(set.stock == 7)

        let added = try await repository.adjustStock(sku: set, mode: .add, quantity: 5)
        #expect(added.stock == 12)
        #expect(!added.isLowStock)

        await #expect(throws: CatalogRepositoryError.invalidQuantity) {
            _ = try await repository.adjustStock(sku: added, mode: .add, quantity: 0)
        }

        let colander = try #require(try await repository.fetchListings().first { $0.id == "SAV-COLANDER" })
        let received = try await repository.receiveStock(listing: colander, quantityPerSize: 4)
        #expect(received.sizes.map(\.stock) == [6, 15, 10])
        #expect(try await repository.fetchLowStockSKUs().contains { $0.itemCode == "8901003150" } == false)
    }
}
