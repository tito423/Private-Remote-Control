# Private Remote Control LocalSystem service

Worktree `feat/localsystem-service` at `b4b0948`, reviewed on 2026-12-28. The service and opt-in migration are implemented in this worktree. Live migration and full feature parity remain unverified.

## Plan, organize and design

Used `graphify` before reading project sources. Traced the scheduled-task handoff, the Session Host relay and the Windows client startup. Read §2 from the owner's existing `SECURITY_REQUIREMENTS.md` under `D:\My Projects\Private Server\notes`. Its SHA-256 was identical before and after the work. The Windows client test suite, including DPAPI, was run against the starting code.

## Implement

- `PrivateRemoteControlServer.exe` starts Node directly in a kill-on-close Windows Job Object. It requests graceful shutdown over private stdin, backs off from one to 30 seconds, resets the delay after five healthy minutes, uses a global mutex and rotates 5 MB daily logs. The service path starts neither PowerShell nor a console host.
- `--service` accepts an explicit protected ProgramData or installed-app config, bypasses scheduled handoff and keeps the production loopback, Tailscale and device-signature checks. ACL updates are serialized with a 30-second timeout and bounded retries. The owner can read configuration and channel metadata. Executables and pairing state restrict writes to SYSTEM and Administrators. The authenticated Session Host pipe remains in use. Both legacy startup modes remain available.
- The migration scripts verify SHA-256 and the Node publisher, stage a protected runtime, disable the original tasks, and restore their prior enablement on rollback. Rollback copies the latest device database to avoid reviving revoked devices. The normal installer remains on its legacy path unless the separate migration is run.
- The Windows startup dialog offers Retry and Close in Arabic and English and logs the original provider HRESULT when available. The existing CNG provider order, non-exportable policy, pairing and DPAPI encryption are preserved.

## Review

| Check | Result |
| --- | --- |
| `npm test` | 81 passed, 0 failed. Includes the service handoff bypass, explicit config, named-pipe secret, and simulated slow ACL retries. |
| Native C# | Service and existing desktop helper compiled with warnings treated as errors. The native harness passed config, path, junction, backoff and real Node checks, including stdin shutdown and termination of a live descendant. |
| Windows app | Build succeeded with 0 warnings and 0 errors. Tests returned 19 passed and 1 failed. CurrentUser DPAPI returned `0x00000005` (access denied), the same test that failed before the changes. The non-exportable CNG signing test and both startup recovery tests passed. |
| Dialog | Opened and visually checked both actual WPF dialogs with a simulated provider error. Retry, Close and the HRESULT log were verified. [Arabic](../../runtime/qa/2026-12-28-prc-keystore-ar.png) · [English](../../runtime/qa/2026-12-28-prc-keystore-en.png) |
| Migration | PowerShell parsing, both config locations in installer `-WhatIf`, uninstall `-WhatIf`, and rollback/hash helper tests passed. |
| Repository | `graphify update .` and `git diff --check` completed. The branch head remains `b4b0948`. |

## Remaining verification

Service mode disables file and disk sharing, Drive and FFmpeg, and declines view-only or untrusted desktop sessions. These features rely on an owner-session or least-privileged helper to preserve their access boundaries under LocalSystem. They remain available through the legacy startup paths.

Actual Windows service registration, the cross-account pipe on a live installation, sign-in/sign-out stream continuity, and Avast behavior were outside this run. The installed application directory was untouched. No live installation, service restart, Windows restart, commit, push or publish took place.

Platform references [Windows Job Objects](https://learn.microsoft.com/en-us/windows/win32/procthread/job-objects) and [named pipe security](https://learn.microsoft.com/en-us/windows/win32/ipc/named-pipe-security-and-access-rights).
