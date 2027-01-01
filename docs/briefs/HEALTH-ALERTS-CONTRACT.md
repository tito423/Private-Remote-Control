# Laptop Health alerts through Private Remote Control — contract

Goal: Laptop Health (separate repo `D:\My Projects\Laptop-Health`, a PowerShell service running as the
signed-in user, not elevated) sends battery/thermal/CPU alerts to the owner's phone and takes commands back
from it, through Private Remote Control (PRC) instead of the public ntfy.sh server. No new app on the phone,
no third-party server: the paired PRC phone app already long-polls the laptop over Tailscale with signed
requests.

## 1. The bridge folder (on the laptop)

`C:\ProgramData\Laptop Health\bridge\` with two sub-folders. Created by Laptop Health's elevated installer.

| Folder | Written by | Read by | ACL (inheritance off) |
|---|---|---|---|
| `alerts\` | Laptop Health (user) | PRC server (LocalSystem) | SYSTEM + Administrators Full; owner user Modify |
| `commands\` | PRC server (LocalSystem) | Laptop Health (user), which deletes each file | SYSTEM + Administrators Full; owner user Read + Delete only (cannot create) |

All writes are atomic: write `<name>.tmp`, then rename to `<name>.json`. Readers ignore `*.tmp`.

### Alert file `alerts\<id>.json` (UTF-8, at most 16 KB)
```json
{ "id": "1798771234567-a1b2c3", "time": 1798771234, "title": "البروسيسور سخن",
  "message": "line 1\nline 2", "priority": 4, "tags": ["thermometer"],
  "actions": [ { "label": "الحالة دلوقتي", "command": "status" } ] }
```
- `id`: `<unix ms, 13 digits>-<6 lowercase hex>`; ids sort by time as strings.
- `priority` 1..5 (5 = urgent). `title` ≤ 120 chars, `message` ≤ 2000 chars, at most 4 actions,
  `label` ≤ 40 chars, `command` must be in the whitelist below.
- Laptop Health deletes alert files older than 24 h and keeps at most 200.

### Command file `commands\<id>.json`
```json
{ "id": "1798771239999-0f0f0f", "command": "status", "time": 1798771239, "device": "<paired device name>" }
```
Whitelist (both sides enforce it): `status`, `stopcharge`, `restorecharge`, `shutdown`, `cancel`, `lock`.
Laptop Health ignores a command whose `time` is more than 120 s old, deletes the file before running it, and
logs it. The ntfy command key is not used on this path: the PRC device signature is the authentication.

## 2. PRC server (Node)

New module `desktop/health-alerts.mjs`, wired into `server.mjs` next to the tailnet routes.
- Bridge path: `config.healthBridge`, default `C:\ProgramData\Laptop Health\bridge` on win32, none elsewhere
  (tests pass a temp dir). No folder → the feature is off and the routes answer `{ "enabled": false }`.
- `GET /api/health/alerts?after=<id>&wait=<ms>` — long poll exactly like `/api/tailnet/pending`
  (signed, `isLongPollRoute`, same `waitMs`). Reply `{ enabled, cursor, alerts: [...] }`: valid alerts with
  `id > after`, oldest first, at most 20, only from the last 30 min. With no `after`, reply only the current
  `cursor` (newest id) and no alerts, so a fresh phone is not flooded. Invalid files are skipped (log once).
  Watch the folder with `fs.watch` plus a 2 s poll fallback to wake waiting requests.
- `POST /api/health/command` body `{ "command": "<name>" }` — signed, requires a full-control paired device
  (refuse view-only and anything the existing auth marks as not allowed to control), whitelist check,
  rate limit 10 per minute per device, writes the command file atomically, audit entry
  (`health-command`, device, command). Reply `{ ok: true }` or the usual `failure(...)` error.
- Tests in `test/health-alerts.test.mjs`: cursor behaviour, filtering of invalid/old/oversize files,
  long-poll wake on a new file, command whitelist, unsigned/view-only refusal, atomic command file.

## 3. PRC Android app

New `HealthAlerts.java`, modelled on `TailnetAlerts.java` (own `LaptopPoll` on `/api/health/alerts`,
`Remote`, notification channel, action receiver), wired into `UacAlerts` like the `tailnet` map, so it runs
for every laptop that has trusted notifications on. No new setting.
- Channel `laptop-health`, IMPORTANCE_HIGH, name «تنبيهات صحة الحاسوب» (Modern Standard Arabic, all
  string resources the app ships). Priority 5 alerts use the alarm-ish defaults the channel allows.
- One notification per alert (stable id from the alert id, grouped per laptop), title/message from the
  alert, BigTextStyle. The laptop name prefixes the title when more than one laptop is paired.
- Each action becomes a notification button → broadcast → signed `POST /api/health/command`. `shutdown`
  requires the phone to be unlocked (KeyguardManager, same pattern as TailnetAlerts' sign action). A toast
  says sent/failed (MSA). Tapping the notification opens the app on that laptop.
- Keep the poll cursor per laptop in memory; on restart start from the server's cursor (no replay).
- Pure Java, no new dependencies, no Firebase or any third party.
