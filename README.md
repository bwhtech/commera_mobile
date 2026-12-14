# Commera Mobile

Native merchant mobile monorepo for Commera (**SwiftUI** for iOS, planned **Jetpack Compose** for Android), orchestrated with Turborepo and backed by contract-first schemas, fixtures, and design tokens.

## Workspace Layout

```text
commera_mobile/
├── turbo.json                  # Task graph, inputs, relative outputs, toolchain env tracking
├── package.json                # Root workspace scripts (pnpm + Turborepo)
├── pnpm-workspace.yaml
├── apps/
│   ├── ios/                    # SwiftUI app (CommeraMobile) + headless SwiftPM core (CommeraCore)
│   └── android/                # Planned: Jetpack Compose Gradle app
├── packages/
│   ├── contracts/              # Shared Commera v2 schemas, JSON fixtures, and design tokens
│   └── shared/                 # Optional slot for Kotlin Multiplatform (KMP) if adopted later
├── .agents/skills/swiftui-pro/ # Installed SwiftUI Pro review & architecture skill
└── context/                    # Research report, interactive HTML prototype, docs, SVG assets
```

## Common Commands

```bash
# Install root workspace dependencies (Turborepo)
pnpm install

# Validate shared contracts and run headless iOS Core unit tests (fast CLI loop)
pnpm test

# Build the iOS SwiftUI app into apps/ios/.derivedData
pnpm build:ios

# Run only contract validation
pnpm validate:contracts
```

## Toolchain Cache Safety

Set `XCODE_VERSION` (or let `apps/ios/package.json` resolve it) when caching builds across machines so Turborepo never reuses `.derivedData/Build/Products/**` produced by a different Xcode version.
