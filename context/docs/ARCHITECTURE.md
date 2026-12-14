# Commera Mobile — Monorepo & Architecture

## Goals

- Build native **SwiftUI (iOS)** and **Jetpack Compose (Android)** merchant apps with a shared source of truth for contracts, fixtures, design tokens, and tests.
- Start with **iOS (SwiftUI)** as the reference implementation; add **Android (Jetpack Compose)** into the same monorepo without reorganizing.
- Keep business logic and API parsing headless and CLI-testable on desktop (`swift test`, `./gradlew test`) so agents verify logic in milliseconds without simulators.

## Repository Layout (Turborepo)

```text
commera_mobile/
├── turbo.json                  # Task graph, inputs, outputs, caching
├── package.json                # Root workspace scripts (pnpm/npm workspaces)
├── apps/
│   ├── ios/                    # SwiftUI app (Xcode + SwiftPM headless core)
│   │   └── package.json        # Thin script hooks for xcodebuild / swift test
│   └── android/                # Planned: Jetpack Compose app (Gradle)
├── packages/
│   ├── contracts/              # Shared API schemas (JSON/OpenAPI), fixtures, design tokens, screen specs
│   └── shared/                 # Optional future Kotlin Multiplatform (KMP) module if compiled sharing is chosen
└── context/
    ├── research/               # Shopify mobile research report & screenshots
    ├── prototype/              # Standalone interactive HTML prototype (v4)
    ├── assets/                 # Commera mark & module SVG icons
    └── docs/                   # Architecture, API contracts, design direction
```

## Using Turborepo with Native Mobile

Turborepo orchestrates non-JS tasks via thin `package.json` wrappers in each workspace:

- **iOS (`apps/ios/package.json`):** wraps `xcodebuild` with a workspace-local `-derivedDataPath .derivedData` (never global `~/Library/Developer/Xcode/DerivedData`) so Turborepo can cache relative outputs, plus `swift test` for the headless SwiftPM core package.
- **Android (`apps/android/package.json`, later):** wraps `./gradlew assembleDebug` and `./gradlew testDebugUnitTest`.
- **Toolchain cache safety:** hash `XCODE_VERSION` / `JAVA_HOME` (or a generated toolchain fingerprint file) in `turbo.json` inputs so binaries built on different Xcode/JDK versions never poison the cache.
- **Role split:** Gradle and Xcode keep handling incremental compilation; Turborepo handles cross-package ordering (`contracts` → `ios` / `android`) and CI caching.

## Data Sharing Strategy (SwiftUI + Jetpack Compose)

Two viable paths fit inside this monorepo without rework:

1. **Contract-first (default Day-1 setup in `packages/contracts/`):**
   - One source of truth for endpoint schemas, JSON fixtures (matching real `/api/v2/method/commera.api.admin.*` responses), error shapes, and design tokens.
   - Each platform owns an idiomatic, headless native package (`CommeraCore` in SwiftPM for iOS; `:core` in Kotlin/Gradle for Android) validated against the exact same JSON fixture suite.
   - Zero Kotlin/Swift bridging friction and fast CLI tests on macOS without requiring JDK/Gradle during iOS-only bootstrapping.
2. **Compiled sharing via Kotlin Multiplatform (`packages/shared/`, optional later):**
   - Move networking (`Ktor`), `kotlinx.serialization` models, repositories, and use cases into a KMP module exporting an `XCFramework` (with SKIE for idiomatic Swift `async/await` & `AsyncSequence`) to `apps/ios` and a Gradle dependency to `apps/android`.
   - Turborepo ensures `shared` builds before `apps/ios` and `apps/android`.
