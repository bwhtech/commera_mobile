import Foundation

/// Realistic `commera.api.admin.*` responses, shaped exactly as the Commera backend serialises them
/// (`frappe.utils.response.json_handler`: dates as `YYYY-MM-DD`, datetimes as `YYYY-MM-DD HH:MM:SS.ffffff`).
enum LiveAdminJSON {
    static let getOrders = Data("""
    {
      "data": {
        "orders": [
          {
            "name": "SAL-ORD-2026-00012",
            "customer": "Aisha Khan",
            "placed_on": "2026-12-14",
            "status": "To Deliver and Bill",
            "state": { "key": "to_fulfil", "label": "To ship" },
            "payment_state": { "key": "paid", "label": "Paid" },
            "total": 2499.0,
            "currency": "INR",
            "item_count": 2.0,
            "payment_mode": "Razorpay",
            "payment_method": "Razorpay",
            "deliveries": []
          },
          {
            "name": "SAL-ORD-2026-00011",
            "customer": "Rohan Mehta",
            "placed_on": "2026-12-13",
            "status": "To Deliver and Bill",
            "state": { "key": "awaiting_payment", "label": "On hold" },
            "payment_state": { "key": "pending", "label": "Payment pending" },
            "total": 1299.5,
            "currency": "INR",
            "item_count": 1.0,
            "payment_mode": null,
            "payment_method": null,
            "deliveries": []
          },
          {
            "name": 1041,
            "customer": "Priya Nair",
            "placed_on": "2026-12-01",
            "status": "Completed",
            "state": { "key": "delivered", "label": "Delivered" },
            "payment_state": { "key": "cod", "label": "Cash on delivery" },
            "total": 799.0,
            "currency": "INR",
            "item_count": 3.0,
            "payment_mode": "COD",
            "payment_method": "Cash on delivery",
            "deliveries": ["MAT-DN-2026-00004"]
          }
        ],
        "total": 9,
        "tab_counts": { "to_ship": 4, "unpaid": 3, "shipped": 1, "closed": 1 }
      }
    }
    """.utf8)

    static let getOrder = Data("""
    {
      "data": {
        "name": "SAL-ORD-2026-00011",
        "customer": "Rohan Mehta",
        "customer_id": "Rohan Mehta",
        "email": "rohan@example.com",
        "phone": "+91 98200 00000",
        "placed_on": "2026-12-13",
        "placed_at": "2026-12-13 18:42:07.512345",
        "status": "To Deliver and Bill",
        "state": { "key": "awaiting_payment", "label": "On hold" },
        "progress": [],
        "currency": "INR",
        "total": 1199.5,
        "net_total": 1199.5,
        "shipping": 100.0,
        "order_discounts": [],
        "shipping_discounts": [],
        "delivery_option": null,
        "cod_charge": 0.0,
        "plugin_fees": [],
        "tax": 0.0,
        "total_taxes_and_charges": 100.0,
        "grand_total": 1299.5,
        "is_cod": false,
        "payment_mode": null,
        "payment_method": null,
        "payment_state": { "key": "pending", "label": "Payment pending" },
        "paid_amount": 0,
        "can_record_payment": true,
        "payments": [],
        "refunded_amount": 0.0,
        "refunded_on": null,
        "refunds": [],
        "shipping_address": "Rohan Mehta\\n12 Carter Road\\nBandra West\\nMumbai, Maharashtra 400050\\nIndia",
        "company_name": "Forma Home",
        "company_address": null,
        "customer_summary": { "orders": 2, "spent": 2100.0, "refunded_orders": 0, "currency": "INR" },
        "tags": [],
        "can_fulfil": true,
        "items": [
          {
            "so_detail": "a1b2c3d4e5",
            "item_code": "DUTCH-OVEN-TOMATO-26",
            "title": "Dutch Oven",
            "item_name": "Dutch Oven-Tomato-26 cm",
            "option": "Tomato",
            "size": "26 cm",
            "qty": 1.0,
            "delivered_qty": 0.0,
            "delivered_by_supplier": 0,
            "rate": 999.5,
            "amount": 999.5,
            "image": "/files/dutch-oven-tomato.jpg",
            "discounts": []
          },
          {
            "so_detail": "f6g7h8i9j0",
            "item_code": "ENAMEL-CUP",
            "title": null,
            "item_name": "Enamel Cup",
            "option": "Standard",
            "size": "One Size",
            "qty": 2.0,
            "delivered_qty": 0.0,
            "delivered_by_supplier": 0,
            "rate": 100.0,
            "amount": 200.0,
            "image": null,
            "discounts": []
          }
        ],
        "packages": [
          {
            "id": "MAT-DN-2026-00009",
            "no": 1,
            "status": "fulfilled",
            "held": null,
            "lines": [],
            "created_at": "2026-12-13 19:00:00",
            "fulfilled_at": "2026-12-13 19:00:00",
            "delivered_at": null,
            "label_printed_at": null,
            "tracking": { "courier": "Delhivery", "number": "DLV123456", "url": "https://track.example.com/DLV123456" },
            "shipment": null,
            "label_url": null,
            "booked_cod_amount": null,
            "carrier_label_mismatch": null,
            "revision": "abc"
          }
        ],
        "unfulfilled_lines": [],
        "fulfilment_events": [],
        "deliveries": ["MAT-DN-2026-00009"],
        "invoices": [],
        "invoice_print_format": null,
        "plugin_failures": [],
        "latest_comment": null
      }
    }
    """.utf8)

    static let getPricingRows = Data("""
    {
      "data": {
        "rows": [
          { "name": "SAV-0002", "title": "Dutch Oven", "subtitle": "Onyx", "sku": "DUTCH-OVEN-ONYX-22", "image": "/files/onyx.jpg", "default_rate": 1499.0, "sale_rate": 1299.0, "size_count": 2 },
          { "name": "SAV-0001", "title": "Dutch Oven", "subtitle": "Tomato", "sku": "DUTCH-OVEN-TOMATO-22", "image": null, "default_rate": 1399.0, "sale_rate": null, "size_count": 2 },
          { "name": "SAV-0003", "title": "Enamel Cup", "subtitle": "Standard", "sku": "ENAMEL-CUP", "image": null, "default_rate": null, "sale_rate": null, "size_count": 1 }
        ],
        "total": 3,
        "currency": "INR"
      }
    }
    """.utf8)

    static let getInventory = Data("""
    {
      "data": {
        "rows": [
          { "item_code": "DUTCH-OVEN-TOMATO-22", "product": "Dutch Oven", "product_name": "ITEM-0001", "option": "Tomato", "variant": "SAV-0001", "size": "22 cm", "image": "/files/tomato.jpg", "stock": 12.0, "committed": 1.0, "is_published": true, "low_stock_level": 5, "availability": "In stock" },
          { "item_code": "DUTCH-OVEN-TOMATO-26", "product": "Dutch Oven", "product_name": "ITEM-0001", "option": "Tomato", "variant": "SAV-0001", "size": "26 cm", "image": "/files/tomato.jpg", "stock": 3.0, "committed": 0.0, "is_published": true, "low_stock_level": 5, "availability": "Low" },
          { "item_code": "DUTCH-OVEN-ONYX-22", "product": "Dutch Oven", "product_name": "ITEM-0001", "option": "Onyx", "variant": "SAV-0002", "size": "22 cm", "image": null, "stock": 0.0, "committed": 0.0, "is_published": true, "low_stock_level": 5, "availability": "Out of stock" },
          { "item_code": "ENAMEL-CUP", "product": "Enamel Cup", "product_name": "ITEM-0002", "option": "Standard", "variant": "SAV-0003", "size": "One Size", "image": null, "stock": 26.0, "committed": 0.0, "is_published": false, "low_stock_level": 8, "availability": "In stock" }
        ],
        "total": 4,
        "low_stock_threshold": 5
      }
    }
    """.utf8)

    static let getProduct = Data("""
    {
      "data": {
        "name": "ITEM-0001",
        "title": "Dutch Oven",
        "image": "/files/dutch-oven.jpg",
        "category": "Cookware",
        "collections": [],
        "description": "<p>Cast iron.</p>",
        "disabled": false,
        "updated": "2026-12-12 10:11:12.000000",
        "restock_level": 4,
        "option_attribute": "Colour",
        "options": [{ "attribute": "Colour", "values": ["Tomato", "Onyx"] }],
        "can_edit_options": true,
        "size_order": ["22 cm", "26 cm"],
        "variants": [
          {
            "name": "SAV-0001",
            "option": "Tomato",
            "is_published": true,
            "route": "dutch-oven-tomato",
            "storefront_url": "/products/dutch-oven-tomato",
            "sizes": [
              { "size": "22 cm", "item_code": "DUTCH-OVEN-TOMATO-22", "values": ["Tomato"], "default_rate": 1399.0, "sale_rate": null, "stock": 12.0, "committed": 1.0, "weight": 2.5, "length": null, "width": null, "height": null },
              { "size": "26 cm", "item_code": "DUTCH-OVEN-TOMATO-26", "values": ["Tomato"], "default_rate": 1599.0, "sale_rate": 1499.0, "stock": 3.0, "committed": 0.0, "weight": 3.1, "length": null, "width": null, "height": null }
            ],
            "images": ["/files/tomato.jpg", "/files/tomato-2.jpg"],
            "blockers": []
          },
          {
            "name": "SAV-0002",
            "option": "Onyx",
            "is_published": false,
            "route": null,
            "storefront_url": null,
            "sizes": [
              { "size": "22 cm", "item_code": "DUTCH-OVEN-ONYX-22", "values": ["Onyx"], "default_rate": null, "sale_rate": null, "stock": 0, "committed": 0, "weight": null, "length": null, "width": null, "height": null }
            ],
            "images": [],
            "blockers": ["Add a photo", "Set a price"]
          }
        ],
        "recent_sales": { "units": 4, "revenue": 5600.0 }
      }
    }
    """.utf8)

    static let getRevenueReport = Data("""
    {
      "data": {
        "currency": "INR",
        "months": [
          { "month": "2026-09", "label": "Sep", "revenue": 0.0, "orders": 0, "aov": 0.0, "discounts": 0.0, "refunds": 0.0 },
          { "month": "2026-10", "label": "Oct", "revenue": 4200.0, "orders": 3, "aov": 1400.0, "discounts": 0.0, "refunds": 0.0 },
          { "month": "2026-11", "label": "Nov", "revenue": 9800.0, "orders": 7, "aov": 1400.0, "discounts": 0.0, "refunds": 0.0 },
          { "month": "2026-12", "label": "Dec", "revenue": 6100.0, "orders": 5, "aov": 1220.0, "discounts": 0.0, "refunds": 0.0 }
        ],
        "stats": {
          "revenue": { "value": 20100.0, "previous": 10050.0 },
          "orders": { "value": 15, "previous": 10 },
          "aov": { "value": 1340.0, "previous": 1005.0 },
          "refunds": { "value": 0.0, "previous": 0.0 }
        },
        "discounts": {}
      }
    }
    """.utf8)
}
