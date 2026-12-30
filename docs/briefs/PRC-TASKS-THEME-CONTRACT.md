# Contract: Task Manager + one-tap Windows theme (PRC 2.5.0)

Owner, 2026-12-30: «ضيفلي فيه باحترافية تاسك مانجر بتاع الويندوز اقدر اقفل منه عمليات وافتح عمليات وغيره فول
كنترول… ومهمه اوي اقدر اغير ثيم الجهاز بضغطة وحدة مباشرة من التطبيق».

Both sides build against THIS file. A change to the contract is made here first, by the lead.

## Rules that apply to every endpoint
- Routes live under `/api/desktop/` so the existing signature, nonce and private-network checks apply.
- Allowed only for a paired device with `trusted === true`, not legacy, and not view-only
  (`isViewOnly(device.id)`), the same eligibility the UAC answer uses (`desktop/uac-alerts.mjs`).
  Others get 403 with an Arabic/English message.
- **No screen session needed.** The phone can use these without starting the stream.
- Every write (kill, start, priority, startup toggle, service action, theme) is written to the audit log with the
  device name, the target and the result.
- Works in both modes: the LocalSystem service (`systemService`) and the plain app. Anything that touches the
  owner's desktop, HKCU or must start as the owner (start process, theme, HKCU startup items, window titles) runs in
  the owner's console session through the existing session-operation path (`SessionOperations.cs` /
  `runConsoleOperation`), never as SYSTEM. Listing and killing may run in the service (it sees and can end elevated
  processes).
- `testMode` (`config.desktop.test`): return deterministic fixture data and simulate writes, like the power
  actions, so tests and the emulator work without touching the laptop.
- Errors: JSON `{ error, category }` with HTTP 400/403/404/409, Arabic first then English, like the rest.
- Request bodies limited to 4 KiB.

## Processes
`GET /api/desktop/tasks/processes`
```json
{ "time": 1798630000000, "cpuCount": 16,
  "totals": { "cpuPercent": 12.5, "memoryUsedBytes": 0, "memoryTotalBytes": 0 },
  "processes": [
    { "pid": 1234, "parentPid": 900, "name": "chrome.exe", "title": "Window title or empty",
      "path": "C:\\...\\chrome.exe or empty", "kind": "app|background|windows",
      "cpuPercent": 3.2, "memoryBytes": 123456789, "sessionId": 1, "user": "Asus or empty",
      "elevated": false, "responding": true, "protected": false, "self": false }
  ] }
```
- `cpuPercent` is measured between two samples (~500 ms apart on the first call, or since the previous call
  within 10 s), normalised to 0-100 for the whole machine like Task Manager.
- `kind`: `app` = has a visible top-level window in the owner's session (Task Manager's «Apps»); `windows` =
  Windows processes (session 0 system processes, `C:\Windows\` binaries); `background` = the rest.
- `protected: true` for processes that must never be ended: System, Idle, Registry, smss, csrss, wininit,
  winlogon, services, lsass, lsaiso, fontdrvhost, dwm, MsMpEng, and any process Windows marks critical.
  `self: true` for Private Remote Control's own processes (server, node, helper, session host).

`POST /api/desktop/tasks/kill` body `{ "pid": 1234, "name": "chrome.exe", "tree": false, "confirm": true }`
- `name` must match the live process (guards against a reused PID) → else 409.
- Refuse `protected` and `self` with 403. `confirm !== true` → 400.
- `tree: true` ends the process and all its children (deepest first).
- Reply `{ ok: true, ended: [pids] }`.

`POST /api/desktop/tasks/priority` body `{ "pid", "name", "priority": "idle|below|normal|above|high" }`
(no `realtime`). Same guards.

`POST /api/desktop/tasks/start` body `{ "command": "notepad" | "C:\\path\\app.exe" | "https://…" | "ms-settings:",
"arguments": "", "admin": false }`
- Runs like Win+R (ShellExecute) in the owner's session as the owner. `admin: true` uses the `runas` verb, so the
  UAC prompt appears and the phone's existing UAC alert answers it.
- Command length ≤ 1024, arguments ≤ 2048; no newlines.
- Reply `{ ok: true, pid: 5678 | null }`.

`GET /api/desktop/tasks/apps` — installed apps from the owner's Start menu (shortcut name + target), for a quick
picker: `{ apps: [ { "name": "Notepad", "command": "C:\\…\\Notepad.lnk" } ] }`, sorted by name, ≤ 500.

## Performance
`GET /api/desktop/tasks/performance`
```json
{ "cpu": { "percent": 12, "name": "AMD Ryzen 9 5900HS", "cores": 8, "threads": 16, "speedMHz": 3300 },
  "memory": { "usedBytes": 0, "totalBytes": 0, "committedBytes": 0 },
  "disks": [ { "name": "C:", "activePercent": 3, "readBps": 0, "writeBps": 0, "freeBytes": 0, "totalBytes": 0 } ],
  "network": [ { "name": "Wi-Fi", "sendBps": 0, "receiveBps": 0 } ],
  "gpu": [ { "name": "NVIDIA …", "percent": 4 } ],
  "battery": { "percent": 80, "charging": true } | null,
  "uptimeSeconds": 0 }
```
Fields that Windows cannot give are `null`, never invented.

## Startup apps
`GET /api/desktop/tasks/startup` → `{ items: [ { "id": "opaque-stable-id", "name", "command", "location":
"HKCU Run|HKLM Run|Startup folder (user)|Startup folder (all users)", "enabled": true } ] }`
`POST /api/desktop/tasks/startup` body `{ "id", "enabled": false }` — toggles the same way Task Manager does
(`…\Explorer\StartupApproved\Run|StartupFolder` binary value), never deletes the entry.

## Services
`GET /api/desktop/tasks/services` → `{ services: [ { "name", "displayName", "status":
"running|stopped|starting|stopping|paused", "startType": "auto|manual|disabled|delayed", "canStop": true } ] }`
`POST /api/desktop/tasks/services` body `{ "name", "action": "start|stop|restart", "confirm": true }`
- Refuse stop/restart with 403 for the **protected service set**, computed at request time as the union of:
  1. Fixed core list: PRC's own services (`PrivateRemoteControlServer`, `PrivateRemoteControlSessionHost`, and any
     service whose binary path is under the PRC install folder), `TaskCenterGuard`, `Tailscale`, RpcSs, RpcEptMapper,
     DcomLaunch, LSM, BrokerInfrastructure, SamSs, EventLog, PlugPlay, Power, Winmgmt, CryptSvc, ProfSvc,
     UserManager, gpsvc, SystemEventsBroker, CoreMessagingRegistrar, Schedule, TermService, SessionEnv,
     UmRdpService, Appinfo (UAC prompts), Audiosrv, AudioEndpointBuilder.
  2. Fixed network list (the link the phone uses): WlanSvc, WwanSvc, dot3svc, Dhcp, Dnscache, NlaSvc, nsi, netprofm,
     Netman, Wcmsvc, BFE, mpssvc, iphlpsvc, WinHttpAutoProxySvc, EapHost, NcbService, LanmanWorkstation.
  3. The transitive dependency closure (`QueryServiceConfig` → `lpDependencies`, recursively, groups expanded) of
     every service in lists 1 and 2.
  4. Any service sharing a process (same svchost PID) with a service in 1-3 — stopping it can take the shared host
     down.
  `start` is always allowed. The reply for a refused service says why («محمية: الاتصال/النظام»).
- Processes: a process is `protected` if it is in the process list above, OR hosts any service in the protected
  service set (svchost etc., matched by PID via `EnumServicesStatusEx`), OR is `tailscaled.exe` /
  `tailscale-ipn.exe` / `tailscale.exe`. Tests cover each rule with fixture data; the live check only reads them.
- Changing the start type is out of scope for 2.5.0.

## Windows theme (one tap)
`GET /api/desktop/theme` → `{ "apps": "dark|light", "system": "dark|light" }`
`POST /api/desktop/theme` body `{ "mode": "dark|light|toggle" }` → `{ ok: true, "apps": "…", "system": "…" }`
- Writes `AppsUseLightTheme` and `SystemUsesLightTheme` under the OWNER's
  `HKCU\Software\Microsoft\Windows\CurrentVersion\Themes\Personalize`, then broadcasts `WM_SETTINGCHANGE` with
  `"ImmersiveColorSet"` from the owner's session so Explorer, the taskbar and open apps switch at once, no sign-out.
- `toggle` decides from the current `apps` value and sets both.
- If nobody is signed in → 409 «مفيش حد مسجّل دخول على اللابتوب.».

## Android (phone) — what the user sees
- Laptop screen (MainActivity, the paired laptop card): two new buttons, «مدير المهام» and a theme button whose
  icon and label show the current state («الوضع الداكن» / «الوضع الفاتح»). ONE tap on the theme button toggles; the
  label updates from the reply. Shown only for a trusted device.
- Same two entries in the in-session menu of DesktopActivity.
- A Quick Settings tile «ثيم اللابتوب» that toggles the current laptop's theme with one tap from the notification
  shade (TileService; requires the app to be unlocked recently per AppLock rules; if locked, open the app).
- TaskManagerActivity, Material, Arabic RTL + English, dark/light like the app (`Design.java`), with tabs:
  1. العمليات: groups التطبيقات / عمليات الخلفية / عمليات ويندوز; search box; sort by CPU, memory, name; each row
     shows icon letter, name, title, CPU %, memory; auto refresh every 2 s while visible (pause when hidden).
     Tap → bottom sheet: إنهاء المهمة، إنهاء شجرة العمليات، الأولوية، تفاصيل (pid, path, user). Protected/self rows
     show a lock and no end action. Every end asks for confirmation naming the process.
     FAB «تشغيل مهمة جديدة»: command field, «تشغيل كمسؤول» switch, list of installed apps with search.
  2. الأداء: CPU, memory, each disk, network, GPU, battery, uptime; small live graphs of the last 60 s for CPU and
     memory.
  3. بدء التشغيل: list with a switch per item.
  4. الخدمات: search; tap → start / stop / restart with confirmation.
- Errors shown as clear Arabic/English messages; no crash on a 403/409; works on Android 8 (API 26) and up.
