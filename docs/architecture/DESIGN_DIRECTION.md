# Commera Mobile — Product & Design Direction

## Core Philosophy

- **Native for the 5 daily merchant jobs, WebView for the long tail** (mirroring Shopify's mobile architecture):
  1. **Home:** Plain, scannable sales/orders/sessions/conversion numbers with a date-range picker (`Today`, `Yesterday`, `7d`, `30d`), interactive chart, and actionable attention queue (`Orders to ship`, `Unpaid`, `Low stock`). Never hide numbers behind AI chat.
  2. **Orders:** Fast queue with `All / To ship / Unpaid / Shipped / Closed` tabs, search, sort, payment filter, order details with exact variant line items, mark paid, and ship order (carrier + tracking).
  3. **Products (Flat Storefront Listings):** Flat grid/list of `Style Attribute Variant` listings (one card per color/listing — unique photo, exact price, exact Live/Draft status, specific size alerts like `26 cm out` / `26 cm low`, and inline size stock chips in list view).
     - **1 tap deep to edit:** Tapping any listing goes directly to a single **Edit product** screen with a sibling color switcher rail at the top (`Tomato` · `Onyx` · `Cream`), Price, Published toggle, and inline Size stock steppers + **Add to all**.
     - Heavy catalog setup (option matrices, bulk multi-color repricing, descriptions, SEO, collections) stays on desktop.
  4. **Low Stock & Barcode Scanner (Flat by Sellable SKU):** Both the **Low stock** tab and **Scan inventory** operate directly on individual sellable SKUs (`Color Size Item`) with quick `Set exact` and additive `Add (+)` stock adjustment modes and live preview.
  5. **Notifications & Platform:** Per-type push toggles (New orders, Low stock, Payouts), Face ID / biometric lock, multi-store switcher, and full **English + Arabic RTL** support.

## Interactive Prototype (`prototype/commera-mobile.html`)

Open `context/prototype/commera-mobile.html` offline in any browser (supports Canvas, Prototype, iOS/Android toggle, Light/Dark mode, and Compare all four). It includes four visual directions for comparison before locking final styling:

1. **Original** — Clean iOS/Android grouped surfaces, warm Commera orange accent, balanced sales + tasks.
2. **Studio** — Warm editorial storefront aesthetic (serif display, pine green, large illustrated & photo cards).
3. **Pulse** — Analytics-first dark hero header on Home, vivid chart bars, dense scannable lists with stock bars.
4. **Dispatch** — Operations-first cobalt theme, "Orders to ship" hero card, flat SKU `Inventory` tab with one-tap stock buttons, stock prioritized above price on edit screens.

## Current Stage

- **Setup only — do not build app features/screens yet.**
- Set up the monorepo, `swiftui-pro` skill, context files, and a clean empty SwiftUI project skeleton first, then confirm visual direction and start phase-by-phase implementation.
