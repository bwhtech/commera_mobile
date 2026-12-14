# Frappe OAuth 2 + PKCE Auth Contract (Multi-Store Mobile)

Reference implementation pattern: `frappe/raven` (`apps/native` + `apps/web/src/native/auth.ts` + `raven/patches/v3_0/add_native_oauth_redirect.py`).

## Why OAuth 2 + PKCE (Public Client)

- Each Commera store is its own Frappe site (`https://<store-host>`).
- Native mobile signs in through the site's built-in Frappe OAuth 2 endpoints with **PKCE (`S256`)** and a **public OAuth Client** (no client secret embedded in mobile binaries).
- Existing Frappe staff roles (`Commera Admin`, `System Manager`, DocType permissions) apply automatically to Bearer-authenticated `/api/v2/method/commera.api.admin.*` requests.

## Endpoints

| Step | Method & Path | Notes |
| --- | --- | --- |
| Discover client | `GET /api/v2/method/commera.api.admin.mobile.get_client_id` *(planned backend addition)* | Guest-accessible; returns public `client_id` and minimum version info for the store site. |
| Authorize | `GET /api/method/frappe.integrations.oauth2.authorize` | Query params: `client_id`, `response_type=code`, `scope=all openid`, `redirect_uri=<scheme>://oauth`, `state`, `code_challenge`, `code_challenge_method=S256`. |
| Exchange / Refresh | `POST /api/method/frappe.integrations.oauth2.get_token` | `application/x-www-form-urlencoded`. Auth code: `grant_type=authorization_code`, `code`, `client_id`, `redirect_uri`, `code_verifier`. Refresh: `grant_type=refresh_token`, `refresh_token`, `client_id`. |
| Revoke | `POST /api/method/frappe.integrations.oauth2.revoke_token` | `application/x-www-form-urlencoded`. `token`, `token_type_hint` (`refresh_token` / `access_token`). |

## Critical Frappe & Platform Rules

1. **Redirect URI must include a host segment (`<scheme>://oauth`):**
   - Example: `commera.mobile://oauth`
   - Apple's `Foundation.URL` parses `scheme:?code=...` with a `nil` query component; always include the `//oauth` host.
2. **Ephemeral system browser session:**
   - iOS uses `ASWebAuthenticationSession` with `prefersEphemeralWebBrowserSession = true` so Safari cookies do not silently re-login the previous user when adding or switching stores.
   - Android uses Custom Tabs / dedicated `AuthorizeSession` activity.
3. **Frappe deny callback quirk:**
   - When the user denies consent, Frappe's redirect may omit `state`. If `error` is present and `state` is `nil` or matches our request `state`, surface the OAuth error; if `code` is present, `state` **must** match our request `state`.
4. **Token lifecycle & failure classification:**
   - Refresh proactively at **80% of token lifetime** and retry **once** on HTTP `401`.
   - Preserve the existing `refresh_token` if a refresh response omits a rotated refresh token.
   - **5xx or network error:** transient outage/maintenance — keep stored tokens and retry later.
   - **4xx (`invalid_grant`, revoked client) or missing refresh token:** rejected exchange — clear local tokens and prompt re-authentication for that site.
5. **Storage & origin scoping:**
   - Store tokens per site origin in **iOS Keychain** (`kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`) / **Android Keystore-backed encrypted storage** (`allowBackup="false"`). Never store tokens in `@AppStorage` / `UserDefaults` / `SharedPreferences`.
   - Attach `Authorization: Bearer <access_token>` **only** to requests matching the active site's exact origin (`scheme` + `host` + `port`).
6. **Sign-out / store removal:**
   - Wipe local Keychain tokens and site-scoped caches **first and synchronously**, then call `revoke_token` best-effort in the background so an unreachable site never blocks sign-out.
