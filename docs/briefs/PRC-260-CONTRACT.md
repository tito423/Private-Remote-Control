# PRC 2.6.0 contract: owner-only security layers and app themes

Owner request (2026-12-29): «حطله طبقات امان محدش يتحكم فيه غيري او اللي افوضه بموثوقية… سواء ع اللاب او الموبايل» and «ضيف ثيمات للبرايفيت». Approved plan: row PRC-260-SECURITY-THEMES in `D:\My Projects\AGENTS-TODO.md`.

This file is the single source of truth for the three 2.6.0 briefs (server, Android security, themes). A brief may add detail; it may not change a rule here.

## What exists today (do not break it)

- Pairing needs a 10-digit code made on the laptop (`auth.mjs` `createAdminPairingCode`, 5 wrong tries burn the code plus a cooldown).
- Every request is signed by the phone's Keystore key, with a single-use server nonce (`verifySignedRequest`).
- Per device: `trusted` (set on the laptop), `until` (180 days), revoke from the laptop, and view-only sessions.
- Task manager, theme and terminal routes need `trustedController` (trusted, not legacy, not view-only).
- Android has an app lock (`AppLock.java`: password or pattern).
- Old records in `devices.json` have none of the new fields. A device with no new fields must behave exactly as in 2.5.1.

## 1. Roles and permissions (server: `auth.mjs`)

New optional fields on a device record. `sanitizeDeviceForAdmin` returns them; it never returns keys.

| Field | Type | Meaning |
|---|---|---|
| `owner` | boolean | The owner's device. At most one. Must be trusted, not legacy, platform `android`. |
| `permissions` | string[] | Subset of `view`, `control`, `files`, `tasks`. Ignored for the owner, who has all of them. |
| `expiresAt` | number (ms) | 0 = no expiry. After it passes, the device is treated exactly like a revoked one (requests 403, sessions ended, `onDeviceInvalidated(id, 'expired')`). |
| `approval` | boolean | Live approval: the device's remote session needs the owner's yes on the owner's phone (section 4). |
| `stepUpKey` | string (SPKI PEM) | Public half of the phone's fingerprint key (section 3). Admin views show only `stepUp: true/false`. |

Effective permissions, in one function `effectivePermissions(device)`:
- Owner → all four.
- `permissions` present → exactly that list.
- Missing (2.5.1 record) → trusted: all four. Untrusted: `view`, `control`. This matches 2.5.1.

Enforcement (server.mjs, task-routes.mjs, phone relay untouched):
- `view`: screen stream, screenshot, audio, sessions list.
- `control`: `/api/desktop/input`, `/api/desktop/control`, clipboard, mic.
- `files`: every file route (`/api/list`, `/api/file`, `/api/text`, `/api/thumb`, `/api/transcode`, upload, mutations, trash, drive). Keep the existing trusted rules too.
- `tasks`: `/api/desktop/tasks/*` and `/api/desktop/theme`. Keep `trustedController`.
- A missing permission → 403 with `{ category: 'permission' }` and a clear Arabic + English message.

## 2. Owner on the laptop (admin channel: `admin.mjs` + Windows app `wwwroot`)

- `POST /admin/devices/:id/owner {owner}`: sets or clears the owner flag. Setting it clears it on every other device. Refuse with 409 when the device is not trusted, legacy, or not Android.
- `POST /admin/devices/:id/permissions {permissions, expiresAt, approval}`
- `POST /admin/devices/:id/step-up-reset`: removes `stepUpKey`, for a lost or reset phone.
- `GET /admin/security` → `{ lockdown, alerts, stateCheck }`.
- `POST /admin/lockdown {active}`
- Windows app devices list:
  - an owner badge and a «اجعله جهاز المالك» button;
  - a per-device permissions editor (checkboxes, expiry date, approval toggle);
  - «إعادة ضبط البصمة»;
  - a «اقفل الكل» / «افتح القفل» switch;
  - the latest security alerts.
- All UI copy is Modern Standard Arabic.

## 3. Fingerprint step-up (server checks it; the phone signs it)

- Android key alias `private-server-step-up`: EC P-256, `setUserAuthenticationRequired(true)`.
  - API 30+: `setUserAuthenticationParameters(0, AUTH_BIOMETRIC_STRONG | AUTH_DEVICE_CREDENTIAL)`, a fresh check for every use.
  - API 26–29: biometric `CryptoObject` when the phone has a strong biometric. Otherwise a 15-second validity window, unlocked with `KeyguardManager.createConfirmDeviceCredentialIntent`.
  - Use `androidx.biometric:biometric:1.1.0`.
- Register with `POST /api/security/step-up-key {publicKey}` (a signed request):
  - accepted when the device has no `stepUpKey`;
  - when it has one, the request must also carry a valid step-up signature made with the OLD key.
  - Otherwise 409; only the laptop's step-up reset clears it.
  - Audit-log every registration.
- A step-up request carries the normal signed headers plus `X-Step-Up-Signature`: base64url of ECDSA-SHA256 over
  `step-up\n<METHOD>\n<path+query>\n<timestamp>\n<nonce>\n<deviceId>`, using the same timestamp and nonce as the request signature. The nonce is single-use, so each fingerprint approves exactly one request.
- Dangerous actions:
  - every POST under `/api/desktop/tasks/` (kill, priority, services, startup, task-start = terminal, rollback);
  - `POST /api/desktop/theme`;
  - `POST /api/trash`, plus `rename` and `move` mutations;
  - every mutating `/api/owner/*` route except locking.
- Policy:
  - a device with a `stepUpKey` must send a valid step-up signature for every dangerous action, otherwise 403 `{ category: 'step-up' }`;
  - a device without one (an old app) keeps 2.5.1 behaviour, except the owner, whose owner routes always need step-up;
  - the 2.6.0 app registers its key on first start after pairing or update.

## 4. Owner phone routes (signed, owner device only, 403 for anyone else)

| Route | Step-up | Does |
|---|---|---|
| `GET /api/owner/state` | no | Devices (sanitized + permissions, expiry, approval, stepUp, lastSeen), lockdown, last 50 alerts, pending approvals. |
| `POST /api/owner/devices/:id` `{permissions, expiresAt, approval}` | yes | Edit a delegate. Cannot target the owner itself. |
| `POST /api/owner/devices/:id/revoke` | yes | Lost-phone revoke of another device. |
| `POST /api/owner/pair-code` `{deviceName?, permissions, expiresAt, approval}` | yes | Makes a one-time 10-digit code (5-minute TTL, same burn rules). The device that pairs with it gets those permissions, `trusted: true`, never `owner`. |
| `POST /api/owner/lockdown` `{active}` | locking: no. Unlocking: yes. | Lock all / unlock. |
| `POST /api/owner/approvals/:id` `{allow, minutes}` | yes when allowing | Answer a live-approval request. A grant lasts `minutes` (1–240, default 60). |

**Live approval.** When a device with `approval: true` opens `/api/desktop/stream` or calls a `control` or `tasks` route without a valid grant:
- the server creates (or reuses) a pending approval and returns 403 `{ category: 'approval-pending', approvalId }`;
- the owner phone shows it as a notification with Allow / Deny;
- pending approvals expire after 2 minutes;
- every grant and denial is audit-logged.

## 5. Lockdown and lockouts

- `state/lockdown.json` `{active, since, by}` (saved with `saveJsonFile`, so it is protected the same way).
  - While active, every authenticated request from a non-owner device gets 403 `{ category: 'locked-down' }`.
  - Turning it on purges their session tokens and calls `onDeviceInvalidated(id, 'locked-down')` for each, which ends live sessions.
  - The owner device and the laptop admin keep working.
- Signature failures per deviceId: 5 within 10 minutes → that device is blocked for 15 minutes. While blocked, its requests get 429 `{ category: 'blocked' }` and the server does not even verify them.
- Requests naming an unknown deviceId: 20 within 10 minutes → one alert. The 10-minute window is the same as above.
- Alerts: an in-memory ring of the last 50 plus `audit.log('security', …)`.
  - Kinds: `pair-failed`, `pair-burned`, `device-paired`, `signature-failed`, `device-blocked`, `unknown-device`, `lockdown-on`, `lockdown-off`, `step-up-failed`, `step-up-registered`, `approval-requested`, `device-revoked`, `device-expired`.
  - Each alert: `{id, kind, at, deviceId?, deviceName?, detail}` with no secrets.
- The owner phone gets alerts as Android notifications through the app's existing background poll. Find it (`LaptopPoll`/`PhoneControlService`) and reuse it; poll `/api/owner/state` at most every 30 s while the app holds owner status.

## 6. Laptop state check

`stateCheck` in `/admin/security` reads the ACL of the state folder (`icacls`, no change) and reports `{ ok, path, unexpected: [principals] }`. It is `ok` when only SYSTEM, Administrators and the installing owner account have access. Shown in the Windows app. Read-only: it changes nothing, and `protectPath` stays as it is.

## 7. Themes (Android app + Windows app)

- Modes: «حسب النظام» (default), «فاتح», «داكن», «أسود AMOLED».
- Accents: the current accent stays the default, plus four more, five in all.
- Android:
  - stored in `AppSettings`, applied by `Design.java` to every screen;
  - changing the theme recreates open activities;
  - status and navigation bar colours follow the theme;
  - the remote desktop canvas keeps its black background.
- Windows app (`windows-app/PrivateServer.App/wwwroot`):
  - CSS variables for the same modes and accents, with a picker in its settings;
  - saved and applied before first paint, with no white flash;
  - «حسب النظام» follows `prefers-color-scheme`.
- Contrast: body text at least 4.5:1 in every mode and accent.

## 8. Done for every brief

- Clean, small functions; no dead code; Arabic UI copy in Modern Standard Arabic.
- `npm test` passes, with new tests for every rule in sections 1–5 (owner, permissions, expiry, lockdown, blocking, step-up valid/invalid/replayed, owner routes, approvals).
- `dotnet build`/tests pass for windows-app changes; `android\build.ps1` builds.
- No secrets read or printed: `devices.json`, `server-identity.json`, `config.local.json`, `session-host.secret`, keystores, `.env`.
- No commit, push or publish by an executor; the lead reviews and commits.
