# Shared Compiled Module Slot (Optional Future KMP)

By default, Commera Mobile follows the **contract-first** strategy in `packages/contracts/`:
- `apps/ios/Packages/CommeraCore` (SwiftPM) and the planned `apps/android/core` (Kotlin/Gradle) each implement idiomatic native models and API clients validated against the exact same JSON fixtures and schemas.

If compiled sharing is adopted later, this directory (`packages/shared/`) is the reserved slot for a **Kotlin Multiplatform (KMP)** module (`Ktor` + `kotlinx.serialization` + SKIE) exporting:
- An `XCFramework` consumed by `apps/ios`
- A Gradle dependency consumed by `apps/android`

Turborepo will order `packages/shared` ahead of both `apps/ios` and `apps/android` via `dependsOn: ["^build"]`.
