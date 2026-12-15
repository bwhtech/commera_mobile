# Commera Admin API Contracts (Mobile Reference)

All merchant dashboard endpoints live on the store's Frappe site under `/api/v2/method/commera.api.admin.<module>.<fn>`.

## Wire Convention

- **Base URL:** `https://<store-host>/api/v2/method/commera.api.admin.<path>`
- **Response envelope (v2):** `{ "data": <payload> }`
- **Error envelope (v2):** `{ "errors": [{ "type": "...", "message": "..." }] }`
- **Multi-store:** Each Commera store is its own Frappe site (`baseUrl` + site credentials/token).
- **Auth:** Desktop uses session cookies. Native mobile will use **Frappe OAuth 2 with refresh tokens** (or API key/secret during initial local dev) so existing Frappe staff permissions (`Commera Admin`, `System Manager`, DocType perms) apply automatically.

## Core Domain Hierarchy

1. **Product (`Item` template)** — title, category, collections, description (heavy catalog setup stays on desktop).
2. **Listing / Option Group (`Style Attribute Variant`)** — one storefront listing card (e.g., `Dutch Oven · Onyx`). Owns **photos**, **price** (`default_rate` / `sale_rate`, shared across all its sizes), and **`is_published`**.
3. **Sellable Unit (`Color Size Item` → variant `Item`)** — individual SKU (`item_code`), size label (`22 cm`), barcode, and warehouse **`Bin`** stock (`actual_qty`, `reserved_qty`, `safety_stock`).
   - Single-item products use placeholder option `"Standard"` and size `"One Size"`.
   - Sizes-only products use placeholder option `"Standard"` with real sizes (`18 cm`, `22 cm`, `26 cm`).

## Existing Endpoints (from `commera/api/admin/`)

### Home & Store
- `GET home.get_home` → `{ published, can_publish, store_name, store_category, country, primary_color, theme, cod_enabled, preview, tasks }`
- `GET orders.get_overview(order_status?)` → Home overview KPIs + recent orders
- `GET analytics.get_revenue_report(months?)` → Revenue/orders/discounts/refunds series + vs-previous comparison
- `GET analytics.get_storefront_report(months?)` → Sessions/conversion funnel
- `GET catalog.get_top_products(limit?)` → Bestsellers

### Orders & Fulfillment
- `GET orders.get_orders(status?, search?, start?, page_length?, sort_by?, sort_order?, conditions?)`
  - Payment states: `paid | cod | pending | partially_paid | not_charged | refunded | partially_refunded`
  - Fulfilment stages: `to_fulfil | awaiting_payment | processing | shipped | delivered | closed | cancelled | returned`
- `GET orders.get_order(sales_order)` → Full order detail, line items (resolved with `Style Attribute Variant` option + `Color Size Item` size), packages, shipping address, customer summary, timeline
- `POST orders.confirm_order(sales_order)`
- `POST orders.fulfil_order(sales_order)`
- `POST fulfilment.fulfil_items(sales_order, items?)` → Creates submitted Delivery Note package
- `POST fulfilment.set_package_tracking(sales_order, delivery_note, courier, number, url?, notify?)`
- `POST fulfilment.record_payment(sales_order, amount, method?)` → Records COD / bank / cash payment
- `POST fulfilment.mark_package_delivered(sales_order, delivery_note, collected?, amount?)`

### Catalog (Listings & Variants)
- `GET catalog.get_products(search?, collection?, disabled?, published?, start?, page_length?, sort_by?, sort_order?, conditions?)`
- `GET catalog.get_pricing_rows(search?, collection?, start?, page_length?)` → Flat rows at `Style Attribute Variant` grain (`name, title, subtitle, sku, image, default_rate, sale_rate, size_count`)
- `GET catalog.get_product(item_template)` → Full product with `variants[]` (`Style Attribute Variant`) and nested `sizes[]` (`Color Size Item`: `size, item_code, default_rate, sale_rate, stock, committed`)
- `POST catalog.set_variant_price(style_attribute_variant, default_rate?, sale_rate?)` → Price must be `> 0`; `sale_rate` is what shoppers pay, `default_rate` is struck-through compare-at when `> sale_rate` (set equal when no sale)
- `POST catalog.set_variant_published(style_attribute_variant, publish)` → `0 | 1`
- `POST catalog.add_product_images(style_attribute_variant, file_urls)` / `remove_product_image` / `move_product_image`
- `POST catalog.receive_product_stock(style_attribute_variant, received_quantities, valuation_rates?)`

### Inventory
- The scanner calls `GET /api/v2/method/erpnext.stock.utils.scan_barcode?search_value=…` on the signed-in store. It resolves an Item Barcode or falls back to an exact item code, then checks the sellable size against `inventory.get_inventory`. Serial numbers, batches and warehouses do not supply barcode matches.
- Both scanner modes use positive receipts. For **Set exact**, the app rechecks the current count before submitting the difference. A lower count requires stock reconciliation.
- `GET inventory.get_inventory(availability?, search?, start?, page_length?, include_images?, sort?)`
  - `availability`: `low | out | None`; returns flat `Color Size Item` rows (`item_code, product, product_name, option, variant, size, image, stock, committed, is_published, low_stock_level, availability`) sorted lowest stock first
- `POST inventory.receive_stock(received_quantities, valuation_rates?)` → Additive Material Receipt (`{ "<item_code>": qty }`) into single ecommerce warehouse (`Commera Settings.ecommerce_warehouse`)
- `GET inventory.get_stock_movements(start?, page_length?)`

### Settings & Profile
- `GET settings.get_store_settings` / `GET settings.get_profile` / `GET settings.get_locations`

### Flow
The Flow tab opens the active store’s `/flow` page. Menu and search switch to the same tab. Its web view shares the dashboard’s authenticated request bridge for same-origin `/api/` calls. Frappe controls Flow permissions and provider setup. The web page manages its own realtime connection.

## Planned Mobile Backend Additions (in `commera`)

1. **OAuth 2 mobile client + refresh token flow** (multi-store login).
2. **Device token DocType + push dispatch (APNs / FCM)** for new orders, low stock, and payouts.
3. **Compact Home metrics endpoint** with date-range selector (`today | yesterday | 7d | 30d`) for Home, widgets, and Watch.
4. **Flat mobile listings endpoint** (or extending `get_pricing_rows` with `is_published`, `swatch`, and per-size stock array).
5. **Exact stock count endpoint** (Stock Reconciliation) if mobile ships both `Set exact` and additive `Add (+)` modes.
6. **WebView JS bridge** (`title`, `toast`, `back`, `scanner`) for long-tail `/commera/` pages and plugins (`packages/plugin-kit/`).
