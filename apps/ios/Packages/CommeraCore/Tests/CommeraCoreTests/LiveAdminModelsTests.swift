import CommeraCore
import Foundation
import Testing

@Suite("Live Commera Admin v2 Models")
struct LiveAdminModelsTests {
    @Test("Decodes real commera.api.admin.home.get_home response with dictionary tasks")
    func decodesRealAdminHome() throws {
        let json = Data("""
        {
          "data": {
            "published": true,
            "can_publish": true,
            "store_name": "Local Tailscale Store",
            "store_category": "Home",
            "country": "India",
            "primary_color": "#ef6c13",
            "theme": "default",
            "cod_enabled": true,
            "preview": { "image": null, "image_dark": null },
            "tasks": { "products": true, "payments": false, "shipping": true, "brand": false }
          }
        }
        """.utf8)

        let envelope = try JSONDecoder().decode(CommeraEnvelope<AdminHomeResponse>.self, from: json)
        #expect(envelope.data.storeName == "Local Tailscale Store")
        #expect(envelope.data.published == true)
        #expect(envelope.data.country == "India")
    }

    @Test("Decodes real commera.api.admin.orders.get_overview and top_products responses")
    func decodesRealOverviewAndTopProducts() throws {
        let overviewJSON = Data("""
        {
          "data": {
            "currency": "INR",
            "window_days": 30,
            "stats": [
              { "key": "revenue", "label": "Revenue", "value": 18500.0, "format": "currency", "delta": 14.2, "note": null },
              { "key": "orders", "label": "Orders", "value": 12, "format": "number", "delta": 20.0, "note": null },
              { "key": "to_fulfil", "label": "Orders to ship", "value": 4, "format": "number", "delta": null, "note": "Oldest waiting since Dec 12" },
              { "key": "products_live", "label": "Products live", "value": 18, "format": "number", "delta": 5.0, "note": null }
            ],
            "running_low_total": 3,
            "needs_attention_total": 1
          }
        }
        """.utf8)

        let topProductsJSON = Data("""
        {
          "data": {
            "currency": "INR",
            "products": [
              { "name": "ITEM-001", "title": "Ceramic Mug", "image": null, "units": 9, "revenue": 4500.0, "stock": 14 }
            ]
          }
        }
        """.utf8)

        let overview = try JSONDecoder().decode(CommeraEnvelope<AdminOverviewResponse>.self, from: overviewJSON).data
        let topProducts = try JSONDecoder().decode(CommeraEnvelope<AdminTopProductsResponse>.self, from: topProductsJSON).data

        #expect(overview.currency == "INR")
        #expect(overview.stat(forKey: "revenue")?.value == 18500.0)
        #expect(overview.runningLowTotal == 3)
        #expect(topProducts.products.first?.title == "Ceramic Mug")
    }
}
