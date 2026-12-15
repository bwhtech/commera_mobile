> [!CAUTION]
> **Highly Experimental — Do Not Use in Production**
>
> Commera Mobile is in early active development and changes very rapidly. APIs, screens, storage schemas, and architecture may change or break without notice. **Please do not use this app for production store operations.**

<div align="center">
  <img src="docs/assets/commera-mark.svg" alt="Commera" width="64" height="64" />
  <h1>Commera Mobile</h1>
  <p>
    <strong>Native mobile merchant app for <a href="https://github.com/bwhtech/commera">Commera</a></strong><br />
    Built with SwiftUI for iOS (with Jetpack Compose Android planned) — run your store, ship multi-package orders, edit prices, and restock by barcode right from your pocket.
  </p>
  <p>
    <img src="https://img.shields.io/badge/Status-Highly%20Experimental-DC2626" alt="Status: Highly Experimental" />
    <img src="https://img.shields.io/badge/iOS-18%2B-000000?logo=apple&logoColor=white" alt="iOS 18+" />
    <img src="https://img.shields.io/badge/SwiftUI-Swift%206-F57519?logo=swift&logoColor=white" alt="SwiftUI Swift 6" />
    <img src="https://img.shields.io/badge/Auth-Frappe%20OAuth%202%20%2B%20PKCE-111111" alt="Frappe OAuth 2 + PKCE" />
    <img src="https://img.shields.io/badge/Monorepo-pnpm%20%2B%20Turborepo-EF4444?logo=turborepo&logoColor=white" alt="Turborepo" />
  </p>
</div>

<p align="center">
  <img src="docs/screenshots/hero-showcase.png" alt="Commera Mobile iOS Showcase — Home, Grouped Order Details, Multi-Shipment Ship Order, and Products" width="100%" />
</p>

---

## Highlights

- **Merchant Home Pulse** — Revenue curve with prior-period dashed comparison, tappable secondary KPI columns, **Needs attention** action queue (orders to ship, unpaid orders, low stock), and **Top products**.
- **Multi-Package Order Fulfillment** — Filterable Orders queue (`All`, `To ship`, `Unpaid`, `Shipped`, `Closed`), sort & payment filters, **desktop-parity Order Details** grouping remaining items (`To ship`) separately from shipped packages (`Package 1`, `Package 2`, … with status pills & carrier tracking), plus **multi-shipment item & quantity selection** wired to `fulfilment.fulfil_items`.
- **1-Tap Product Editing & Low-Stock Queue** — Switch between Grid, List, and flat Low-stock SKU queue; edit price (shared across sizes), toggle publish state, adjust per-size stock, or bulk-receive with **Add to all**.
- **Barcode Stock Scanner** — Scan product barcodes (or enter manually) to switch between **Set exact** and **Add (+)** stock modes with a live on-hand preview and 1-tap link to the product editor.
- **Multi-Store Frappe OAuth 2 + PKCE** — Connect one or more Frappe/Commera sites via ephemeral `ASWebAuthenticationSession` with per-origin Keychain token storage, proactive token refresh, and API Key/Secret fallback.
- **Hybrid WebView Bridge** — Native speed for daily merchant workflows, seamless authenticated WebView handoff for long-tail dashboard pages (Customers, Discounts, Full Analytics, Store Settings).

---

## Screenshots

### Home, Notifications & Menu

<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/screenshots/home.png" alt="Home dashboard" width="240" /><br />
      <sub><strong>Home Dashboard</strong><br />Sales chart, Needs attention &amp; floating tab bar</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/notifications.png" alt="Notifications bottom sheet" width="240" /><br />
      <sub><strong>Notifications Sheet</strong><br />New orders, low-stock alerts &amp; payouts</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/menu.png" alt="Menu hub" width="240" /><br />
      <sub><strong>Menu Hub</strong><br />Store switcher, scanner, payouts &amp; dashboard links</sub>
    </td>
  </tr>
</table>

### Orders & Multi-Shipment Fulfillment

<table>
  <tr>
    <td align="center" width="25%">
      <img src="docs/screenshots/orders.png" alt="Orders queue" width="210" /><br />
      <sub><strong>Orders Queue</strong><br />Day-grouped orders &amp; status pills</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/order-detail-grouped.png" alt="Partly shipped order details" width="210" /><br />
      <sub><strong>Grouped Packages</strong><br />To ship + Package 1 status</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/ship-order.png" alt="Multi-shipment item selection" width="210" /><br />
      <sub><strong>Ship Order</strong><br />Item checkboxes &amp; qty steppers</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/order-detail-shipped.png" alt="Shipped order with tracking" width="210" /><br />
      <sub><strong>Shipped &amp; Tracking</strong><br />Carrier, AWB &amp; track link</sub>
    </td>
  </tr>
</table>

### Catalog, 1-Tap Product Editor & Barcode Scanner

<table>
  <tr>
    <td align="center" width="25%">
      <img src="docs/screenshots/products-grid.png" alt="Products grid" width="210" /><br />
      <sub><strong>Products Grid</strong><br />Sale compare-at prices &amp; swatches</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/products-lowstock.png" alt="Low stock SKU queue" width="210" /><br />
      <sub><strong>Low Stock Queue</strong><br />1-tap restock pills by SKU</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/edit-product.png" alt="1-tap product editor" width="210" /><br />
      <sub><strong>1-Tap Editor</strong><br />Sibling colors, price &amp; size stock</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/scan-inventory.png" alt="Barcode inventory scanner" width="210" /><br />
      <sub><strong>Scan Inventory</strong><br />Barcode lookup &amp; stock adjust</sub>
    </td>
  </tr>
</table>

---

## Architecture & Workspace Layout

```text
commera_mobile/
├── turbo.json                        # Task graph, cache inputs, toolchain env tracking
├── package.json                      # Root workspace scripts (pnpm + Turborepo)
├── pnpm-workspace.yaml
├── apps/
│   ├── ios/
│   │   ├── CommeraMobile/            # Native SwiftUI app (iOS 18+, Swift 6)
│   │   │   ├── App/                  # App entry point
│   │   │   ├── DesignSystem/         # Tokens, cards, pills, animated box loader, icons
│   │   │   ├── Features/             # Home, Orders, Products, Scanner, Menu, Auth, Search
│   │   │   └── State/                # @Observable AppSessionStore & PushNotificationManager
│   │   ├── Packages/CommeraCore/     # Headless SwiftPM core (OAuth 2 PKCE, API v2, Repos, Tests)
│   │   └── CommeraMobileUITests/     # Live OAuth & screen-capture XCUITests
│   └── android/                      # Planned: Jetpack Compose Gradle app
├── packages/
│   ├── contracts/                    # Commera v2 JSON schemas, fixtures & design tokens
│   └── shared/                       # Optional Kotlin Multiplatform (KMP) slot
├── docs/
│   ├── architecture/                 # Architecture, design direction & API contract docs
│   ├── assets/                       # Brand mark vector SVG
│   └── screenshots/                  # Framed iOS Simulator showcase screenshots
```

### Core Design Choices

- **Contract-first shared boundary** (`packages/contracts/`): Every Commera Admin v2 envelope (`{ data }` / `{ errors }`), OAuth 2 token shape, and design token set is validated with automated contract tests before touching platform code.
- **Headless `CommeraCore` Swift package**: All networking, Frappe OAuth 2 + PKCE lifecycle, per-origin Keychain persistence, live Frappe repositories (`orders.*`, `fulfilment.*`, `catalog.*`, `inventory.*`, `home.*`), and offline demo repositories run cleanly under `swift test` with zero Xcode simulator overhead.
- **Origin-scoped security**: Access tokens and Bearer headers are strictly bound to `(scheme, host, port)` so multi-store sessions never leak across Frappe sites.

---

## Quick Start

### Prerequisites

- **macOS** with **Xcode 16+** (iOS 18+ Simulator runtime)
- **Node.js 20+** and **pnpm**

### Install, Test & Build

```bash
# 1. Install workspace tools (Turborepo)
pnpm install

# 2. Run contract tests + headless CommeraCore Swift tests (71 tests)
pnpm test

# 3. Build the iOS SwiftUI app for iOS Simulator
pnpm build:ios
```

To open and run directly in Xcode:

```bash
open apps/ios/CommeraMobile.xcodeproj
```

Select the **CommeraMobile** scheme and any **iOS 18+ Simulator** (e.g., iPhone 16 Pro), then press **Run (`⌘R`)**.

### Connecting a Live Commera / Frappe Store

1. In your Frappe site's **OAuth Client** list, create a public PKCE client:
   - **App Name:** `Commera Mobile`
   - **Grant Type:** `Authorization Code` · **Response Type:** `Code`
   - **Token Endpoint Auth Method:** `None` (public PKCE)
   - **Redirect URI:** `commera.mobile://oauth`
   - **Scopes:** `all openid`
   - **Allowed Roles:** `Commera Admin`, `System Manager`
2. On first launch, the app opens **Sign in**. To add another site, use the store switcher on **Home** or **Menu → Connect Frappe store**.
3. Enter your store URL (`https://your-store.example.com`) and the OAuth **Client ID** (or switch to **API Key** mode for local development).

---

## Commands Reference

| Command | Description |
| :--- | :--- |
| `pnpm test` | Runs `@commera/contracts` Node tests + `CommeraCore` Swift Testing suites |
| `pnpm build:ios` | Builds `CommeraMobile` for iOS Simulator into `apps/ios/.derivedData` |
| `pnpm validate:contracts` | Validates shared Commera v2 schemas, fixtures, and design tokens |

> **Toolchain cache safety:** `XCODE_VERSION` is tracked in `turbo.json` so Turborepo never reuses `.derivedData` build outputs across different Xcode versions.
