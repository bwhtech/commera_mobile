# `@commera/contracts`

Contract-first shared source of truth for **Commera Mobile** across iOS (`apps/ios/Packages/CommeraCore`) and Android (planned `apps/android/core`).

## Contents

- `docs/FRAPPE_OAUTH_CONTRACT.md` — Frappe OAuth 2 + PKCE authentication, token refresh, revocation, and multi-store security contract (informed by Frappe Raven's native auth flow).
- `schemas/` — JSON Schema definitions for Commera `/api/v2/method/commera.api.admin.*` envelopes and Frappe OAuth 2 token responses.
- `fixtures/` — Real-shape JSON fixtures that both Swift (`swift test`) and Kotlin (`./gradlew test`) decode and validate against.
- `tokens/design-tokens.json` — Color, semantic status, spacing, and typography tokens for all four prototype directions (`original`, `studio`, `pulse`, `dispatch`) in light and dark modes.
- `scripts/validate.test.mjs` — Zero-dependency Node test suite run by Turborepo (`pnpm validate:contracts` / `pnpm test`).
