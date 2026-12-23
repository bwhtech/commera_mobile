# Commera Mobile — Android

Native **Jetpack Compose (Kotlin + Gradle)** merchant companion app for Commera Admin v2 on Frappe.

## Structure

```text
apps/android/
├── package.json                      # @commera/android workspace scripts wired into Turborepo
├── settings.gradle.kts               # :core and :app modules
├── build.gradle.kts                  # AGP / Kotlin / Compose / Serialization / Roborazzi plugins
├── gradle.properties                 # Gradle JVM & Roborazzi defaults
├── gradle/libs.versions.toml         # Version catalog (AGP 8.10.1, Kotlin 2.1.21, Compose BOM 2025.05.00)
├── core/                             # Headless JVM Kotlin module (:core)
│   └── src/main/kotlin/com/commera/mobile/core/
│       ├── auth/                     # OAuth 2 PKCE, site discovery, origin-scoped credential stores
│       ├── catalog/                  # Catalog & inventory repositories (live + Demo Store)
│       ├── metrics/                  # Store pulse, timeseries, top products, needs attention
│       ├── models/                   # Contract & Frappe Admin v2 models / serializers
│       ├── networking/               # OkHttp API client ({ data } / { errors } envelopes)
│       ├── notifications/            # Merchant notifications & payout summaries
│       ├── orders/                   # Orders, grouped packages, multi-shipment fulfilment
│       ├── push/                     # Notification preferences & channel metadata
│       ├── settings/                 # Store settings, profile, and warehouse locations
│       ├── stores/                   # Multi-store account persistence model
│       ├── support/                  # Date parser, currency formatter (incl. INR 2,2,3 grouping), media URL resolver
│       └── webbridge/                # Native WebView JS bridge protocol + origin-scoped auth helpers
└── app/                              # Jetpack Compose Android app (:app)
    ├── src/main/res/xml/network_security_config.xml    # Release builds require HTTPS
    ├── src/debug/res/xml/network_security_config.xml   # Debug builds allow HTTP to 127.0.0.1 / 10.0.2.2 / localhost
    ├── src/main/kotlin/com/commera/mobile/             # Theme tokens, navigation, screens, ViewModels, CameraX scanner, WebView
    └── src/test/kotlin/com/commera/mobile/ui/          # Robolectric workflow tests & Roborazzi visual screenshots
```

## Requirements

- **JDK 21** (set `JAVA_HOME`; Gradle toolchain targets Java 21)
- **Android SDK** (`platforms;android-35`, `build-tools;35.0.0`, `platform-tools`; set `ANDROID_HOME` / `ANDROID_SDK_ROOT`)
- Optional cache/temp overrides (recommended when `/` or `/tmp` has tight disk limits):

```bash
export JAVA_HOME=/path/to/jdk-21
export ANDROID_HOME=/path/to/android-sdk
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export ANDROID_AVD_HOME=/path/to/android-avd
export ANDROID_USER_HOME=/path/to/cache/android
export GRADLE_USER_HOME=/path/to/cache/gradle
export TMPDIR=/path/to/cache/tmp
export MAVEN_REPO_LOCAL=/path/to/cache/m2
export GRADLE_OPTS="-Djava.io.tmpdir=$TMPDIR"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
```

`:core` and `:app` test tasks automatically forward `TMPDIR` -> `java.io.tmpdir` and `MAVEN_REPO_LOCAL` -> `maven.repo.local` when set. Root `turbo.json` passes these environment variables through via `globalPassThroughEnv`.

## Build & Test Commands

From the repository root:

```bash
pnpm validate:contracts   # Validate shared JSON fixtures and design tokens
pnpm test:android         # Runs :core:test and :app:testDebugUnitTest via Turborepo
pnpm build:android        # Runs :app:assembleDebug via Turborepo
```

From `apps/android/`:

```bash
./gradlew :core:test
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

### Visual Screenshot Tests (Roborazzi)

Roborazzi renders Compose screens at `w412dp-h915dp-xxhdpi` under Robolectric native graphics (`roborazzi.output.dir` -> `apps/android/app/build/outputs/roborazzi/`):

```bash
cd apps/android
./gradlew :app:recordRoborazziDebug   # Generate baseline PNGs under app/build/outputs/roborazzi/
./gradlew :app:verifyRoborazziDebug   # Compare rendered UI against recorded baselines
```

## Live Frappe / Commera Verification

### 1. Headless `:core` Integration Test

`LiveBackendIntegrationTest` is skipped in standard offline test runs and activates when `COMMERA_LIVE_*` environment variables are provided (never commit credentials):

```bash
cd apps/android
COMMERA_LIVE_BASE_URL=http://127.0.0.1:8100 \
COMMERA_LIVE_API_KEY="<api_key>" \
COMMERA_LIVE_API_SECRET="<api_secret>" \
./gradlew :core:test --tests "*LiveBackendIntegrationTest*" --rerun-tasks
```

This exercises `home`, `settings`, `metrics`, `orders`, `catalog`, `inventory`, and `erpnext.stock.utils.scan_barcode` against the live backend.

### 2. Local Bench Setup Notes

- When running Pilot `dev` bench locally (`commera.localhost` behind Caddy on `127.0.0.1:8100`):
  - Emulators reach host `127.0.0.1:8100` either via `adb reverse tcp:8100 tcp:8100` (enter `http://127.0.0.1:8100`) or `http://10.0.2.2:8100`.
  - Release builds disallow cleartext HTTP; only `debug` permits cleartext traffic to `127.0.0.1`, `10.0.2.2`, and `localhost`.
  - OAuth 2 + PKCE uses custom scheme redirect `commera.mobile://oauth` via Chrome Custom Tabs and origin-scoped credential storage (`EncryptedSharedPreferences` / Android Keystore).

## Headless Android Emulator & ADB Workflow

Create and boot an API 34 x86_64 emulator (on hosts without `/dev/kvm`, set `ANDROID_I_WANT_MY_TCG=yes` with `-accel off`):

```bash
echo "no" | avdmanager create avd --force -n commera_api34 -k "system-images;android-34;default;x86_64" -d pixel_6

ANDROID_I_WANT_MY_TCG=yes emulator -avd commera_api34 \
  -no-window -no-audio -no-boot-anim -accel off -gpu swiftshader_indirect \
  -memory 2048 -no-snapshot-save
```

Once `adb shell getprop sys.boot_completed` returns `1`:

```bash
adb reverse tcp:8100 tcp:8100
adb install -r apps/android/app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n app.commera.mobile/com.commera.mobile.MainActivity

# Inspect UI hierarchy or capture real screenshots
adb shell uiautomator dump /sdcard/ui.xml && adb exec-out cat /sdcard/ui.xml
adb exec-out screencap -p > screen.png

# Shut down cleanly when finished
adb emu kill
```

### WebView & Flow on No-KVM Hosts

On x86_64 Linux hosts without `/dev/kvm`, Android Emulator 37.3.10 software emulation (`-accel off` / QEMU TCG) hits an x86 `phaddd %xmm, %xmm` `dst == src` register-aliasing bug that corrupts Chromium's `adler32_simd_` verification of V8's `snapshot_blob_64.bin` (`SIGTRAP` in `CrRendererMain` on both API 34 Chromium 113 and API 35 Chromium 124).

`DashboardWebScreen` catches `onRenderProcessGone` cleanly and shows an inline `"Try Again"` recovery state instead of crashing the app. To test live Flow (`/flow`) and dashboard WebView rendering interactively, connect a physical Android device over USB (`adb reverse tcp:8100 tcp:8100`) or use an emulator host with KVM / Apple Silicon virtualization.
