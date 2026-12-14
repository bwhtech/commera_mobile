# Commera Mobile — Android (Planned)

This directory is reserved for the native **Jetpack Compose (Kotlin + Gradle)** merchant app.

## Planned Structure

```text
apps/android/
├── package.json              # Thin Turborepo wrapper scripts (assembleDebug, testDebugUnitTest)
├── settings.gradle.kts
├── build.gradle.kts
├── core/                     # Headless Kotlin module validated against packages/contracts/fixtures/
└── app/                      # Jetpack Compose Android app target
```

## Wiring Into Turborepo & Shared Contracts

1. **Package manifest (`apps/android/package.json`):**
   Add thin scripts so root `turbo run test` and `turbo run build` orchestrate Android alongside iOS:
   - `"test"`: `"./gradlew :core:test testDebugUnitTest"`
   - `"build"`: `"./gradlew assembleDebug"`
   - Declare `"@commera/contracts": "workspace:*"` in `devDependencies` so Turborepo runs `packages/contracts` validation before Android tasks (`dependsOn: ["^test"]`).
2. **Outputs & toolchain cache safety (`turbo.json`):**
   - `turbo.json` already tracks `JAVA_HOME`, `ANDROID_HOME`, and `ANDROID_SDK_ROOT`, and includes `app/build/outputs/**` in `build.outputs`.
   - Extend `turbo.json` `inputs` with Android Gradle/Kotlin globs (`**/*.kt`, `**/*.kts`, `gradle/**`) when bootstrapping Gradle.
3. **Contract parity (`packages/contracts/`):**
   - Deserialize the exact same Commera v2 JSON fixtures in `packages/contracts/fixtures/` inside `:core` unit tests (`./gradlew :core:test`).
   - Consume the same visual direction tokens from `packages/contracts/tokens/design-tokens.json`.
   - If compiled sharing is adopted later, consume the Gradle module in `packages/shared/`.
