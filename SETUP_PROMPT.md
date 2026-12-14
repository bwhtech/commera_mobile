# Commera Mobile — Local MacBook Pro Bootstrap Brief

Run this prompt from inside `commera_mobile/` on macOS once `context/` is unpacked.

## Instructions

1. **Install the SwiftUI skill first:**
   ```bash
   npx skills add https://github.com/twostraws/swiftui-agent-skill --skill swiftui-pro
   ```
2. **Read the installed `swiftui-pro` skill and all project context before scaffolding:**
   - `context/docs/ARCHITECTURE.md`
   - `context/docs/API_CONTRACTS.md`
   - `context/docs/DESIGN_DIRECTION.md`
   - `context/research/README.md`
   - `context/prototype/commera-mobile.html` (reference interactive prototype)
3. **Set up the Turborepo monorepo** (designed so Android / Jetpack Compose + shared data slot in cleanly later):
   - Root `package.json` (workspaces: `apps/*`, `packages/*`) and `turbo.json` (task graph with explicit `inputs`, relative `outputs` such as `.derivedData/Build/Products/**`, and toolchain env tracking).
   - `packages/contracts/` — shared API contract schemas, Commera v2 JSON fixtures, and design tokens that both iOS (SwiftUI) and Android (Jetpack Compose) validate against (leaving a clear slot for an optional `packages/shared/` KMP module if compiled sharing is adopted later).
   - `apps/android/README.md` — placeholder noting the planned Jetpack Compose Gradle app and how it wires into `turbo.json` and `packages/contracts/`.
4. **Using `swiftui-pro`, scaffold a clean, compiling SwiftUI project in `apps/ios/`:**
   - Include a headless SwiftPM package (`CommeraCore`) for models, API client contracts, and CLI-testable business logic (`swift test`), plus the SwiftUI app target (`CommeraMobile`) with a minimal compiling placeholder view and `apps/ios/package.json` Turborepo scripts (`xcodebuild ... -derivedDataPath .derivedData`, `swift test`).
   - Initialize git (`git init`) and `.gitignore` (Xcode `.derivedData/`, `xcuserdata/`, `.turbo/`, `node_modules/`, Gradle/Android build dirs).
5. **Do NOT build the app screens or features yet** — stop once the monorepo, `swiftui-pro` skill, context files, and clean compiling SwiftUI skeleton (`swift test` + `xcodebuild` / `turbo run test`) are verified.
