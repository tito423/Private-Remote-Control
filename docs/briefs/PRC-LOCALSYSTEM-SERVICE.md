# PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service

**Workspace:** `D:\DevEnv\wt-prc-service` (branch `feat/localsystem-service`, based on `v2.3.2` `b4b0948`)
**Lead:** Gemini Neon (Orchestrator)
**Executor:** Codex (`gpt-6.2-sol` high)

## Owner's Goal (2026-12-28)
«ونفس سيستم الـ RustDesk والـ AnyDesk، عايز الـ private remote control يشتغل بيهم. مش عايز أي سيرفس تتعطل، مش عايز أي مشاكل مع الـ Avast.»

## Verified Root Causes
1. Right now `PrivateRemoteControlSessionHost` ALREADY runs as a `LocalSystem` `Auto` Windows Service (just like AnyDesk/RustDesk), **but** the Node server (`server.mjs`, port `4872`) still runs via two scheduled tasks:
   - `Private Remote Control - Before sign-in` (`S4U` as the owner, `--before-logon`)
   - `Private Remote Control - Windows companion` (`Interactive` as the owner)
2. Running the server as `S4U` causes:
   - Disconnecting the active lock-screen stream when signing in (`Session 0` -> `Session 1` handover).
   - Loading `MicrosoftAccount`'s `ntuser.dat` in Session 0 before password sign-in (correlated with `DPAPI CurrentUser` `0x8009000B` / `ERROR_ACCESS_DENIED (5)` and `CNG 0x80090010` crashes).
   - `protectLocalState` calling `icacls.exe` concurrently (`SIGTERM` observed in `server.log`).
3. `PrivateRemoteControl.exe` (Windows Desktop client) crashed with unhandled `0xE0434352` when `DeviceIdentity.OpenOrCreate()` threw `CryptographicException` (unable to create non-exportable CNG key).

## Standing Rules
- Work in 5 stages: Plan -> Organize -> Design -> Implement -> Review.
- Best practices & clean code: small focused files, minimal changes, zero dead code, zero fakes.
- **Security MUST NOT be weakened:** keep non-exportable CNG keys (`SECURITY_REQUIREMENTS.md` §2), owner-only/SYSTEM+Admin ACLs, strict auth/pairing, Tailscale tailnet-only binding, no secrets printed or logged.
- **Arabic UI strings (if any):** simple Modern Standard Arabic (الفصحى البسيطة). Code & comments in English.
- **Zero hidden PowerShell / Avast triggers:** compiled native C# service `.exe` only — no `-WindowStyle Hidden`, no obfuscation, no `conhost.exe --headless`.
- Use `graphify` first; run `graphify update .` at the end.
- **Guardrails:** Do NOT install/unregister live services on this laptop, do NOT restart Windows, do NOT touch `C:\Users\Asus\AppData\Local\Private Remote Control\`, do NOT commit, push, publish, or release. Work strictly inside `D:\DevEnv\wt-prc-service`.

## Requirements

### 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`)
- Model it cleanly on `desktop/SessionService.cs` and `desktop/install-session-service.ps1` (`LocalSystem`, `start= auto`, `failure restart/5000/restart/15000/restart/60000`, `failureflag 1`, readable `DisplayName` `"Private Remote Control - Server"` & description).
- Hosts `node.exe server.mjs --service <configPath>` directly as a child process inside a **Win32 Job Object** (`JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE`) with graceful shutdown on `OnStop` / `OnShutdown`, exponential backoff on rapid exit (1s..30s, reset after 5 min healthy run), single-instance mutex, and daily rotating log (`5 MB`, `server-service-YYYY-MM-DD.log`).
- No `S4U`, no `conhost.exe --headless`, no `powershell.exe` at runtime!
- Support `--dry-run` / unit-testable pure helpers for argument validation, backoff, config validation, and path checks (rejecting reparse points and paths outside installed roots).

### 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code)
- Inspect existing `--before-logon` and `server-handoff` code first via `graphify`.
- Add `--service` flag:
  - Runs continuously from boot through lock screen, unlock, sign-out, and sign-in **without** exiting or doing a `server-handoff` kill-and-restart!
  - Uses explicit `configPath` (e.g., `C:\ProgramData\PrivateRemoteControl\config.local.json` or existing protected `app\config.local.json` — support both cleanly via config arg!).
  - When running as `LocalSystem` (`--service`), ensure `protectLocalState` sets clean ACLs (`SYSTEM:F`, `Administrators:F`, and owner SID `Read/Modify` if configured via `config.ownerSid` — **without** racing multiple `icacls` invocations and with a clean retry/longer timeout or skip-when-already-strictly-matched helper so `icacls` never dies with `SIGTERM`!).
  - Still talks cleanly to `PrivateRemoteControlSessionHost` (`LocalSystem`) over the existing authenticated named pipe (`session-host.secret`).
  - Keep existing `--before-logon` and normal mode working backwards-compatibly (or cleanly delegated) so nothing breaks existing installs before migration!

### 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`)
- Strictly follow `session-service-install-paths.ps1` style (admin check, ACL validation, SHA-256 verification, idempotent, supports `-WhatIf`).
- Copy `node.exe`? Keep referencing the verified SHA-256 path or install dir under `C:\Program Files\PrivateRemoteControl\ServerHost\` (never writable by non-admin users — security requirement for a `LocalSystem` service!).
- Clearly disable (not delete!) the two legacy scheduled tasks (`Private Remote Control - Before sign-in` and `Private Remote Control - Windows companion`) during migration, and re-enable them cleanly in `uninstall-server-service.ps1` for instant rollback!
- **Do NOT execute the real installer on this laptop** — verify with `-WhatIf` and unit tests only.

### 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`)
- Do **NOT** weaken `DeviceIdentity.OpenOrCreate()` — keep strictly non-exportable CNG keys (`CngExportPolicies.None`)!
- In `windows-app` startup (catch `CryptographicException` from `DeviceIdentity.OpenOrCreate()`), instead of crashing with unhandled `0xE0434352`, log the HRESULT and show a clear, user-friendly dialog/message (MSA Arabic + English matching app locale) explaining that Windows' local security key store (`CNG / DPAPI`) is temporarily unavailable, with a **Retry** button and a **Close** button (never silently downgrading to exportable keys or plaintext!).

### 5. Tests & Report
- Run existing Node tests (`npm test` / `node --test`) + add unit tests for `--service` mode (no handoff exit, explicit config, `ownerSid` ACL handling, no `SIGTERM` crash on slow/retry `icacls`).
- Compile `desktop/ServerService.cs` cleanly (`csc.exe` / `dotnet`, 0 warnings / 0 errors) and run pure unit tests for its option/backoff/path validators.
- Build/test `windows-app` (`dotnet test` / `dotnet build`) proving graceful CNG error handling (if `DPAPI`/`CNG` is locked on this session, handle that honestly in test output and distinguish test-environment CNG errors from code issues!).
- Run `graphify update .` and `git diff --check`.
- Write concise report: `docs/briefs/PRC-LOCALSYSTEM-SERVICE-REPORT.md`.
