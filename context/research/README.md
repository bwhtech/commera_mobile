# Shopify mobile app: research report for Commera native app

Dec 14, 2026 · @Hussain

## Summary

Shopify's merchant app is a near-complete admin in your pocket. A short native core (Home, Orders, Products, Search, an AI assistant) sits on top of a menu that reaches every admin area, and third-party apps load inside it as WebViews. Commera can copy that shape: build the five daily jobs natively, and reach the long tail through the existing Vue dashboard in a WebView.

- **What merchants open it for:** new-order alerts, today's sales, fulfilling and shipping orders, quick product edits, and barcode stock counts.
- **Navigation:** a floating bottom bar with Search, Home, Orders, Products, Menu and a separate Sidekick (AI) button. Tablets use a sidebar instead (since March 2024).
- **Native extras that matter:** push notifications by type, home-screen widgets, an Apple Watch app, a barcode scanner, Face ID lock, and a store switcher.
- **Tech:** Shopify is moving back to native Swift and Kotlin (announced Sep 10, 2026) after five years on React Native. Shop already shipped native; the admin app (300+ screens) follows later in 2026. The reason is AI coding agents, which make two native codebases cheaper to keep in step than one shared layer.
- **Risk to avoid:** the July 2026 home-screen redesign drew complaints for hiding sales history behind the AI assistant. Merchants want the number and a date picker, not a chat.

Scope: this report covers the **Shopify** admin app (iOS and Android). Shop (buyer app), Shopify POS and Shopify Inbox are separate apps and are covered only in the next section.

## Shopify's mobile app family

Shopify splits mobile by job, not by platform: one app per user type. The merchant admin app is the one Commera's dashboard maps to.

| App | User | Job | Commera equivalent |
| --- | --- | --- | --- |
| [Shopify: Sell. Run a business.](https://apps.apple.com/us/app/shopify-your-ecommerce-store/id371294472) | Merchant and staff | Run the store: orders, products, analytics, marketing, settings, Sidekick AI | Merchant dashboard (`dashboard/`) |
| Shopify Point of Sale (POS) | Store staff | In-person checkout, register, cash | None yet |
| Shop: Track, Pay, Discover | Shoppers | Order tracking, Shop Pay, discovery across stores | Storefront (`packages/storefront/`) |
| Shopify Inbox | Merchant and staff | Customer chat | None yet |

App Store facts for the admin app, as of this report: rated 4.7 from 45K ratings, #15 in Business, 297.8 MB, iOS and iPadOS 18 or later, watchOS 10 or later, Android 11 or later, English plus 44 languages. It ships about weekly (versions 11.2644 to 11.2649 between Nov 4 and early Dec 2026), with a generic "bug fixes and performance improvements" note on each release.

The admin app now also overlaps POS: **Quick Sale** and **Tap to Pay on iPhone** let a merchant take a card payment from the admin app without installing POS.

## Navigation and information architecture

The phone app has a floating bottom bar: a Search button on the left, a pill with four tabs (Home, Orders, Products, Menu), and a Sidekick AI button on the right. Menu opens Store overview, which reaches every other admin area.

![Shopify app navigation · bottom bar on phone](images/diagram-navigation.png)

Menu is the only path to customers, discounts, marketing, settings and third-party apps; the four tabs cover the jobs merchants do several times a day. The order list carries its own search and filters. Merchants with several stores log in to each; the Watch app shows an explicit store picker.

## Feature inventory by area

Shopify's help center says the menu's **Store overview** has "the same features as desktop". In practice the depth varies: daily jobs get native screens, rare jobs get a smaller or web-based screen.

| Area | What the app does | Where it lives |
| --- | --- | --- |
| Home | Greeting, metric cards (payouts due, orders to fulfill, payments to capture), sales chart with date range, "Sidekick Pulse" AI suggestions with a one-tap action | Home tab |
| Orders | List with All / Active / Draft / Archived tabs, location filter, search; Fulfilled and Paid status chips; fulfill, buy and print shipping labels, refund, return, track shipments; create orders | Orders tab |
| Products | Create and edit with photos, price and variants; collections; AI product-photo editing ("Turn snapshots into studio shots") | Products tab |
| Inventory | **Scan inventory**: assign a barcode, add one unit, or set on-hand count per location; review scanned items in a batch | Products > Scan inventory |
| Customers | Profiles, segments, direct messages | Menu > Store overview |
| Analytics | Live sales, sessions, conversion; reports; Web Performance | Home, Menu > Analytics |
| Marketing | Campaigns, ad budget tracker, channels (Shop Campaigns, Meta, Microsoft) on "autopilot" | Menu > Marketing |
| Discounts | Create and manage discounts | Menu > Discounts |
| Online store | Theme editor (settings, home template, sections, blocks), upload theme .zip under 50 MB, connect GitHub, share 2-day preview link, menus, pages, blog posts, password page | Menu > Online Store |
| Selling in person | Quick Sale and Tap to Pay on iPhone, payment link, cash | Quick Sale |
| Finance | Payments, payouts, transactions, cash flow | Menu > Finance |
| AI (Sidekick) | Chat and voice; build a store from a prompt; edit images; generate themes; research trends; run multi-step tasks and Flow automations | Bottom-bar button, Watch, lock screen |
| Settings | Staff, apps, sales channels, domains, store settings; app settings (notifications, security, language, icon) | Menu > Settings |

Staff see only what their permissions allow. For example, without **Home** permission the Home button is hidden, and opening a customer from an order needs **Customers > View** as well as **Orders > View**.

## Screenshots

Shopify's App Store set leads with AI and selling, not admin chores: three of the eight iPhone screenshots are about Sidekick, and orders appear only sixth. The images below come from the [App Store listing](https://apps.apple.com/us/app/shopify-your-ecommerce-store/id371294472) as of this report.

![Shopify app iPhone App Store screenshots 1 to 8, left to right](images/iphone-screenshots-strip.jpg)

Single screenshots: `images/iphone/` (iPhone) and `images/ipad/` (iPad).

| # | Caption | What the screen shows |
| --- | --- | --- |
| 1 | Your store is one prompt away | Store preview with a Sidekick prompt: "Make me a clothing store for an athletic streetwear brand" |
| 2 | Store not ready? Sell anyway | Quick Sale sheet: Tap to Pay on iPhone, Payment link, Cash |
| 3 | Turn snapshots into studio shots | Sidekick chat edits a product photo onto a model |
| 4 | Best-converting checkout, period | Checkout with Shop Pay, Google Pay, PayPal express buttons |
| 5 | Run ads on autopilot | Monthly ad budget ($420 spent, $1,000 remaining) and channel toggles |
| 6 | Manage and ship orders | Orders list with All / Active / Draft / Archived, status chips, a printed shipping label |
| 7 | Scan barcodes, track inventory | Camera scanner on a tag, "Review scanned items (4)" |
| 8 | Next steps to grow, based on your data | Home: live visitors, sales, orders, conversion chart, metric cards, Sidekick Pulse card, bottom bar |

The Apple Watch set shows a Today metrics view, watch-face complications (sessions, sales, orders to fulfill), a Smart Stack widget and a store picker.

![Shopify Apple Watch screenshots: Today metrics, complications, Smart Stack, store picker](images/watch-screenshots-strip.jpg)

## Mobile-native capabilities

These are the features a responsive web dashboard cannot give, and the main reason to build a native app at all.

| Capability | How Shopify does it |
| --- | --- |
| Push notifications | Store notifications by type: Critical alerts, Fulfillments, New orders, Setup tips, Timeline mentions. Separate account notifications for security and MFA. Path: Menu > Settings > App settings |
| App icon badge (iOS) | Count of open orders for one store |
| Home-screen widgets | **Insights** (2, 4 or 7 metrics by size; 12 metrics such as Total sales, Orders, Sessions, Conversion rate, Time to fulfill; Today, 7 or 30 days). **Shopify Counter** (orders for Lifetime, Today, Week, Month, Year; real-time when new-order pushes are on, else every 15 min). **Sidekick** lock-screen widget. Tap a metric to open its report |
| Apple Watch | Today view with Sessions, Total sales, Orders, Conversion rate and a date picker; store switcher; complications for Total Sales, Sessions, Unfulfilled Orders, Combined Metrics and Sidekick, refreshed every 15 min; Sidekick voice for quick answers |
| Camera | Barcode scanning for inventory; product photos straight from the camera; AI photo cleanup |
| Payments | Tap to Pay on iPhone and Quick Sale, with an option to require Face ID to leave Quick Sale |
| Security | Unlock with Face ID or fingerprint; auto-lock immediately or after 1, 2, 5 or 10 minutes |
| Multi-store | Log in to several stores and accounts; pick the store per widget and on the Watch |
| Other | Device language with in-app override (34 languages); alternate app icon (iOS); tablet sidebar layout |

Shopify's Sep 2026 engineering post also lists Siri Shortcuts for the admin app. The help center does not mention Live Activities or offline mode.

## Extensibility: third-party apps on mobile

Third-party apps open inside the Shopify app as web pages. An app built with App Bridge needs no mobile-specific code: the same API works on desktop and mobile, and the layout must be responsive.

- **Rendering:** with mobile optimization switched on in the Partner Dashboard, the app loads in a native WebView instead of an admin iframe, and App Bridge talks to the mobile app directly. Shopify's changelog claimed up to 85% faster loads for opted-in apps. (From search summaries; the original shopify.dev pages now return 404.)
- **Detection:** App Bridge exposes helpers such as `isShopifyMobile` and a POS check, so an app can branch its UI.
- **Known rough edges** reported by developers in 2026: bottom navigation overlapping the new sidebar, modal buttons hidden behind the floating toolbar, unreliable camera scanning on iOS, and `window.print()` failing.
- **Admin UI extensions** (actions, blocks, print actions; Preact and web components, 64 KB bundle limit) are documented for the admin. Their docs do not say whether they render in the mobile app.

For Commera this maps to the plugin kit: dashboard plugins (`packages/plugin-kit/`) can appear in the native app the same way, as WebView pages with a small bridge for title, toast, navigation and scanner.

## Tech stack and engineering lessons

Shopify is leaving React Native. On Sep 10, 2026 it announced that every app moves back to native Swift (iOS) and Kotlin (Android), because AI coding agents now make two native codebases cheaper to keep in step than one shared layer.

Status by app: **Shop** already shipped native. The **Shopify** admin app (300+ screens, with widgets, Watch app, complications and Siri Shortcuts) is being rebuilt and ships later in 2026. **POS** and **Inbox** follow "soon".

| Date | Event |
| --- | --- |
| Sep 10, 2026 | [Native is now the future of mobile at Shopify](https://shopify.engineering/back-to-native) (Mustafa Ali, Head of Mobile): all apps move to Swift and Kotlin. "React Native apps can be fast. Ours are." The reason is cost of parity, not speed |
| Sep 10, 2026 | [Shop app migration](https://shopify.engineering/shop-app-migration): Shop rebuilt native in 12 weeks by 6 core engineers. Cold start 23% faster on iOS and 50% faster on Android; crash-free sessions 99.5% to 99.95%; Android app 109 MB smaller; Android release builds about 75% faster |
| Jan 13, 2025 | [Five years of React Native](https://shopify.engineering/five-years-of-react-native-at-shopify): all apps on React Native; P75 screen loads under 500 ms; more than 99.9% crash-free sessions |
| Dec 27, 2022 | [Migration of Shopify Mobile](https://shopify.engineering/migrating-our-largest-mobile-app-to-react-native) to React Native: about 300 screens per platform, ported screen by screen |
| Jan 29, 2020 | [React Native is the future of mobile at Shopify](https://shopify.engineering/react-native-future-mobile-shopify): all new apps in React Native to stop building features twice |

How Shopify builds native now:

- **Greenfield rebuild with the old app as the spec.** Agents read the React Native code for each screen. Shopify warns that one-shotting features from it "doesn't work" and yields unshippable code.
- **Checkpoints, not big drops.** Their agent system (Helix) splits each screen into ordered checkpoints. Each must pass tests, a visual match against the running app, two adversarial AI code reviews and human approval before commit.
- **Logic apart from UI.** Business logic runs headless on a desktop, so agents test it through a CLI in milliseconds instead of driving simulators. A debug tool (Tardis) gives agents live events, logs, state and side-by-side screenshots of both apps.
- **Parity by process.** iOS and Android must match at all times, enforced through shared specs, tests and reviews instead of shared code.
- **Caveats from Shopify.** The cost of two platforms "has not disappeared", and "native expertise remained essential": generated code can drift or duplicate. Community commentators add that native loses over-the-air updates, so every fix goes through app review.
- **Open source fallout.** Restyle is archived after 2026, React Native Skia moves to a fork by its maintainer, and FlashList is looking for a new steward.

For Commera, which starts with no mobile code, this means starting where Shopify ended: native per platform, with agents keeping the two in step. Keep one earlier lesson: measure screen load time and crash-free rate from day one.

## What merchants say

Ratings are high (4.7 from 45K on iOS), but the loudest recent complaints are about losing at-a-glance numbers to animation and AI.

| Date | Source | What was said |
| --- | --- | --- |
| Jul 23–26, 2026 | [Community thread](https://community.shopify.com/t/anyone-else-frustrated-with-the-new-shopify-app/654393) | New home screen spins the day's sales total like a game and shows only today. "I do not want to ask the AI agent for something that should be a dropdown away." No setting turns the animation off; replies suggest widgets as a workaround |
| Jul 2, 2026 | [Developer forum](https://community.shopify.dev/t/sidebar-on-mobile-app/35730) | New bottom navigation overlaps the sidebar in embedded apps, "which makes the mobile app much less usable" |
| Apr 2026 (App Store) | [App Store review](https://apps.apple.com/us/app/shopify-your-ecommerce-store/id371294472) | Support AI "not very good"; unexpected charges and payout shortfall |
| Feb 27, 2023 (App Store) | [App Store review](https://apps.apple.com/us/app/shopify-your-ecommerce-store/id371294472) | Interface "intuitive and easy to navigate" |

Takeaways: keep a plain number with a date-range picker on Home, put AI beside the data rather than in front of it, and test embedded plugin pages against the native chrome before each release.

## Recommendations for the Commera app

Build a merchant app with a native core for the five daily jobs and a WebView for everything else, the same split Shopify uses for third-party apps.

### MVP scope

| Area | MVP (native) | Later | Reached through WebView |
| --- | --- | --- | --- |
| Home | Today's sales, orders, sessions with a date-range picker; cards for orders to fulfill and payouts | AI suggestions beside the numbers | Full analytics pages |
| Orders | List, filters, search, detail, fulfill, mark paid, refund | Shipping labels, returns, create order | Draft orders, edits |
| Products | List, search, quick edit (price, stock, status), add photos from camera | Full create with variants | Attributes, collections, pricing |
| Inventory | Barcode scan to find a product and adjust stock | Batch counts per warehouse | Adjustments |
| Notifications | New order, low stock, payout; per-type toggles | Mentions, review alerts | — |
| Platform | Login, store switcher, Face ID lock, English and Arabic with RTL | Widgets, Watch | Settings, discounts, customers, reviews, plugins |

### Technology

- **Recommended: native SwiftUI (iOS) and Jetpack Compose (Android), built with coding agents.** This is where Shopify landed in Sep 2026. Build iOS first as the reference, then port each screen to Android with agents, gated by tests, a visual match and human review.
- **Set it up the way Shopify did:** keep business logic and API calls headless and testable from a CLI, so agents get fast feedback without simulators; write a short spec per screen; check parity on every release.
- **What it needs:** at least one engineer with real native experience per platform, since Shopify found "native expertise remained essential". Every release goes through app review, with no over-the-air fixes.
- **Cheaper alternative: Capacitor around the Vue dashboard.** It reuses `dashboard/` and frappe-ui almost as is and adds native plugins for push, scanner and biometrics. Cost: it feels like a website, and every dashboard page must work well at phone width.
- **Not recommended: React Native.** Shopify's exit leaves Restyle archived and Skia and FlashList with new maintainers, and the shared JavaScript layer saves less now that agents handle parity.

### Backend work in Commera

- Mobile auth: Frappe OAuth 2 with refresh tokens, so staff permissions apply as they do in the dashboard.
- A device-token record per user and site, and push sending (APNs and FCM) on order, stock and payout events.
- One small metrics endpoint for Home, widgets and the Watch, reusing the analytics queries.
- Each Commera store is its own Frappe site, so the store switcher is a list of site logins, each with its own token.
- A small JS bridge for WebView pages (title, toast, back, scanner), so dashboard pages and plugins fit inside the native chrome.

### Phases

![Proposed roadmap · 4 phases, 3 gates](images/diagram-roadmap.png)

The MVP gate is the real test: Commera staff should be able to run a full day of orders and stock from a phone before widgets or Watch work starts. Open questions: native or Capacitor, who owns native expertise on each platform, and target dates per phase.

## Sources

- [Shopify: Sell. Run a business. — App Store listing](https://apps.apple.com/us/app/shopify-your-ecommerce-store/id371294472) (ratings, versions, screenshots)
- [Shopify app — Help Center hub](https://help.shopify.com/en/manual/shopify-admin/shopify-app)
- [Using the Shopify app](https://help.shopify.com/en/manual/shopify-admin/shopify-app/using-the-shopify-app) (permissions, notifications, language)
- [Shopify mobile widgets](https://help.shopify.com/en/manual/shopify-admin/shopify-app/using-shopify-mobile-widgets)
- [Shopify Apple Watch app](https://help.shopify.com/en/manual/shopify-admin/shopify-app/watch-app)
- [Online store on mobile](https://help.shopify.com/en/manual/shopify-admin/shopify-app/mobile-online-store)
- [Inventory scanner](https://help.shopify.com/en/manual/shopify-admin/shopify-app/inventory-scanner)
- [Biometrics](https://help.shopify.com/en/manual/shopify-admin/shopify-app/biometrics)
- [Five years of React Native at Shopify](https://shopify.engineering/five-years-of-react-native-at-shopify) (Jan 2025)
- [Migrating our largest mobile app to React Native](https://shopify.engineering/migrating-our-largest-mobile-app-to-react-native) (Dec 2022)
- [React Native is the future of mobile at Shopify](https://shopify.engineering/react-native-future-mobile-shopify) (Jan 2020)
- [Admin UI extensions](https://shopify.dev/docs/api/admin-extensions)
- [Tablet navigation changelog](https://changelog.shopify.com/posts/updated-the-shopify-app-s-navigation-experience-on-tablet) (Mar 2024)
- [Shopify Editions Winter '26](https://www.shopify.com/news/winter-26-edition-merchant) (Sidekick on mobile)
- [Merchant thread on the new app](https://community.shopify.com/t/anyone-else-frustrated-with-the-new-shopify-app/654393) (Jul 2026)
- [Developer thread on mobile sidebar](https://community.shopify.dev/t/sidebar-on-mobile-app/35730) (Jul 2026)
- [Native is now the future of mobile at Shopify](https://shopify.engineering/back-to-native) (Sep 2026)
- [Shop app migration to native](https://shopify.engineering/shop-app-migration) (Sep 2026)
- [InfoQ: Shopify drops React Native](https://www.infoq.com/news/2026/09/shopify-drops-react-native/) (Sep 2026)

Not verified first-hand: the Google Play listing (it did not load for automated reading) and the shopify.dev mobile-support pages for embedded apps (now 404; facts above come from search summaries).
