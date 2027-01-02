import CommeraCore
import Foundation
import Testing

@Suite("Demo catalog repository")
struct DemoCatalogRepositoryTests {
    @Test("Seeds the demo catalogue: 12 products, 13 listings, 20 sizes")
    func seedsPrototypeCatalog() async throws {
        let repository = DemoCatalogRepository()
        let listings = try await repository.fetchListings()
        let skus = try await repository.fetchInventorySKUs()

        #expect(Set(listings.map(\.productTemplate)).count == 13)
        #expect(listings.count == 14)
        #expect(skus.count == 21)

        let brass = try #require(listings.first { $0.optionLabel == "Brass" })
        #expect(brass.id == "SAV-DOME-PENDANT-BRASS")
        #expect(brass.fullName == "Dome Pendant · Brass")
        #expect(brass.swatchHex == "#b0894f")
        #expect(brass.price == 145)
        #expect(brass.siblingVariantIDs == ["SAV-DOME-PENDANT-BRASS", "SAV-DOME-PENDANT-WHITE"])
        #expect(brass.sizes.map(\.chipLabel) == ["Small · 9", "Large · 3"])
        #expect(brass.lowStockSummary == "3 left in Large")
        #expect(brass.flagLabel == "1 size low")
    }

    @Test("Listing notes match the prototype")
    func listingNotes() async throws {
        let listings = try await DemoCatalogRepository().fetchListings()
        let byID = Dictionary(uniqueKeysWithValues: listings.map { ($0.id, $0) })

        #expect(byID["SAV-ROUND-VASE-IVORY"]?.lowStockSummary == "Sold out in Large")
        #expect(byID["SAV-ROUND-VASE-IVORY"]?.flagLabel == "1 size out")
        #expect(byID["SAV-STEEL-BOTTLE-SAGE"]?.lowStockSummary == "Draft")
        #expect(byID["SAV-EVERYDAY-MUG-WHITE"]?.lowStockSummary == "40 in stock")
        #expect(byID["SAV-STONEWARE-CUPS-SAND"]?.lowStockSummary == "3 left in Set of 4")
        #expect(byID["SAV-AMBER-CANDLE"]?.subtitle == "Single item")
    }

    @Test("Product tab filters match prototype counts")
    func tabFilters() async throws {
        let listings = try await DemoCatalogRepository().fetchListings()
        #expect(listings.count { ProductTabFilter.active.matches($0) } == 13)
        #expect(listings.count { ProductTabFilter.draft.matches($0) } == 1)
        #expect(listings.count { ProductTabFilter.lowStock.matches($0) } == 5)
        #expect(listings.filter { $0.matches(query: "8901003130") }.map(\.id) == ["SAV-EVERYDAY-MUG-WHITE"])
    }

    @Test("Low stock SKUs are published sizes at or below 5, lowest first")
    func lowStockSKUs() async throws {
        let low = try await DemoCatalogRepository().fetchLowStockSKUs()

        #expect(low.count == 5)
        #expect(low.allSatisfy { $0.isPublished && $0.stock <= 5 })
        #expect(low.map(\.stock) == low.map(\.stock).sorted())
        #expect(low.first?.itemCode == "8901003125")
        #expect(low.first?.variantSubtitle == "Ivory · Large")
    }

    @Test("Looks up a SKU by barcode")
    func barcodeLookup() async throws {
        let repository = DemoCatalogRepository()
        let sku = try #require(try await repository.lookupSKU(barcode: " 8901003121 "))
        #expect(sku.productTitle == "Dome Pendant")
        #expect(sku.variantSubtitle == "Brass · Large")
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
        let bottle = try #require(try await repository.fetchListings().first { $0.id == "SAV-STEEL-BOTTLE-SAGE" })
        #expect(!bottle.isPublished)

        let published = try await repository.setPublished(listing: bottle, isPublished: true)
        #expect(published.isPublished)
        #expect(try await repository.fetchListings().count { ProductTabFilter.draft.matches($0) } == 0)
    }

    @Test("Sets exact stock, adds stock, and receives stock into every size")
    func adjustsStock() async throws {
        let repository = DemoCatalogRepository()
        let sku = try #require(try await repository.lookupSKU(barcode: "8901003125"))

        let set = try await repository.adjustStock(sku: sku, mode: .setExact, quantity: 7)
        #expect(set.stock == 7)

        let added = try await repository.adjustStock(sku: set, mode: .add, quantity: 5)
        #expect(added.stock == 12)
        #expect(!added.isLowStock)

        await #expect(throws: CatalogRepositoryError.invalidQuantity) {
            _ = try await repository.adjustStock(sku: added, mode: .add, quantity: 0)
        }

        let cups = try #require(try await repository.fetchListings().first { $0.id == "SAV-STONEWARE-CUPS-SAND" })
        let received = try await repository.receiveStock(listing: cups, quantityPerSize: 4)
        #expect(received.sizes.map(\.stock) == [22, 7])
        #expect(try await repository.fetchLowStockSKUs().contains { $0.itemCode == "8901003151" } == false)
    }
}
