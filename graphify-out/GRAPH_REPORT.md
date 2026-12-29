# Graph Report - wt-prc-nre  (2026-12-29)

## Corpus Check
- 176 files · ~209,959 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 30 file(s) not represented in the graph (top: .xml 13, (none) 4, .cmd 4)

## Summary
- 3495 nodes · 10283 edges · 173 communities (72 shown, 101 thin omitted)
- Extraction: 94% EXTRACTED · 6% INFERRED · 0% AMBIGUOUS · INFERRED: 651 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `ab10461d`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- SetupLauncher.cs
- DeviceAuth
- SessionService
- HostBridge
- ServerServiceOptions
- app.js
- DesktopActivity
- Window
- Native
- FileListAdapter
- PhoneHostProjection
- failure
- MainWindow
- AppSettings
- admin.mjs
- makeFiles
- ScreenView
- Task
- desktop.mjs
- IntPtr
- AppLockActivity
- Remote
- MediaPlaybackActivity
- .home
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- .filePage
- MediaPlaybackService
- makeAuth
- Transfers
- JSONObject
- PhoneHostService
- UacMonitor
- TransferProbe
- tailnet-lock.mjs
- ViewerClipboard
- PrivateServer.Core
- server.mjs
- UacPrompt
- makeDrive
- LibFreeRDP
- WasapiLoopback.StreamToStdout
- org.json.JSONObject
- GestureProbe
- Override
- StopBarWindow
- Override
- AppLock
- LaptopPoll
- desktop-session-host.test.mjs
- AppLockProbe
- DesktopPower
- AudioEndpoints
- ServerTls.java
- Display
- Callbacks
- SavedServerEntry
- WindowsDesktopDecision.SessionGuardsAndNullInputs
- UacAlertProbe
- DeviceIdentity
- Override
- DesktopResume
- Override
- TaskHost
- DesktopPointer
- package.json
- ServerNodeProcess
- session-service-install-paths.ps1
- android.app.Activity
- .effectivePosition
- TailnetAlerts
- DesktopActivity.java
- system_io
- HostBridge.Viewer.cs
- PhoneControlService
- android.content.Context
- TwoFinger
- MainActivity
- java.net.HttpURLConnection
- enable-windows-sign-in.ps1
- fixture.mjs
- PhoneHostSettingsActivity
- .job
- RdpSession
- qr.js
- PatternView
- LocalizedActivity
- ViewerTransfer
- android.view.View
- StartupManager.QueryStatus
- server-service-install-paths.ps1
- PointerMode
- AdminPipeClient
- WindowsPointerMath
- IPolicyConfig
- .backgroundWarning
- PhoneHostFramesTest.java
- DownloadCheckpoint
- AppPreferences
- Requirements
- RemoteDesktopSession
- android.content.Intent
- fixture
- MediaQueue
- media.mjs
- UacAlerts
- serve
- PipeStream
- IMMDevice
- FastScrollBar
- PhoneHostTrust
- ServerAdminPipe
- .stopHosting
- java.security.cert.X509Certificate
- Request
- measure-desktop-pointer.mjs
- IAudioClient
- ServerTlsProbe
- android.app.Instrumentation
- Private Remote Control LocalSystem service
- Response
- android.net.Network
- .sizeOf

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 160 edges
2. `DesktopActivity` - 134 edges
3. `MediaPlaybackActivity` - 121 edges
4. `failure()` - 101 edges
5. `SessionService` - 86 edges
6. `HostBridge` - 80 edges
7. `Transfers` - 54 edges
8. `Remote` - 53 edges
9. `makeDesktop()` - 51 edges
10. `ScreenView` - 51 edges

## Surprising Connections (you probably didn't know these)
- `2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code)` --references--> `protectLocalState()`  [INFERRED]
  docs/briefs/PRC-LOCALSYSTEM-SERVICE.md → config.mjs
- `Verified Root Causes` --references--> `protectLocalState()`  [INFERRED]
  docs/briefs/PRC-LOCALSYSTEM-SERVICE.md → config.mjs
- `Assert-ServerAccess()` --calls--> `Assert-ServerPath()`  [INFERRED]
  test/server-service/MigrationChecks.ps1 → desktop/server-service-install-paths.ps1
- `Restore-LegacyTasks()` --calls--> `Enable-ScheduledTask()`  [INFERRED]
  desktop/server-service-install-paths.ps1 → test/server-service/MigrationChecks.ps1
- `Restore-LegacyTasks()` --calls--> `Start-ScheduledTask()`  [INFERRED]
  desktop/server-service-install-paths.ps1 → test/server-service/MigrationChecks.ps1

## Import Cycles
- None detected.

## Communities (173 total, 101 thin omitted)

### Community 3 - "SessionService"
Cohesion: 0.07
Nodes (7): SessionService, ActiveConsoleSession, BasicJobLimits, JobLimits, ProcessInformation, SecurityAttributes, StartupInfo

### Community 4 - "HostBridge"
Cohesion: 0.11
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 5 - "ServerServiceOptions"
Cohesion: 0.11
Nodes (4): ServerService, ServiceLog, ServerServiceOptions, ServerServiceChecks

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 9 - "Window"
Cohesion: 0.20
Nodes (11): FoldedLine, InfoPanel, RootBorder, StatusDot, SubtitleText, TitleText, Window, Border (+3 more)

### Community 10 - "Native"
Cohesion: 0.06
Nodes (8): DesktopHost, Native, Input, InputValue, KeyboardInput, MouseInput, VisitWindow, TextFocus

### Community 11 - "FileListAdapter"
Cohesion: 0.07
Nodes (6): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder, Listener, FileThumbnails

### Community 13 - "failure"
Cohesion: 0.12
Nodes (40): cleanEvents(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet() (+32 more)

### Community 14 - "MainWindow"
Cohesion: 0.06
Nodes (12): Application, App, AppLaunchOptions, WebView, Window, MainWindow, ClientStore, DirectoryPath (+4 more)

### Community 15 - "AppSettings"
Cohesion: 0.09
Nodes (3): AppSettings, Laptop, Use

### Community 17 - "admin.mjs"
Cohesion: 0.26
Nodes (13): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+5 more)

### Community 18 - "makeFiles"
Cohesion: 0.13
Nodes (41): allowedKinds, child(), exists(), inside(), makeFiles(), cacheGet(), cacheSet(), collectTrashDir() (+33 more)

### Community 21 - "Task"
Cohesion: 0.09
Nodes (3): PcmHeader, BlockAlign, Program

### Community 22 - "desktop.mjs"
Cohesion: 0.10
Nodes (23): allowedButtons, allowedKeys, CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, CONSOLE_CHANGING, attachHelper(), openLockScreen(), PNG_SIGNATURE (+15 more)

### Community 23 - "IntPtr"
Cohesion: 0.10
Nodes (9): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps, PointerWindow, ViewerWindowInput, HookProc, DpapiNative (+1 more)

### Community 24 - "AppLockActivity"
Cohesion: 0.12
Nodes (3): AppLockActivity, BiometricPrompt.AuthenticationCallback, Task

### Community 25 - "Remote"
Cohesion: 0.09
Nodes (5): PhoneViewer, Remote, SharedPreview, Entry, Stream

### Community 28 - "PinnedTlsClient"
Cohesion: 0.08
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.20
Nodes (22): boundedSize(), isPhoneRelayPath(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate() (+14 more)

### Community 31 - ".filePage"
Cohesion: 0.11
Nodes (3): Section, RecyclerView.OnScrollListener, TextWatcher

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (34): computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode(), ensureServerIdentity() (+26 more)

### Community 38 - "UacMonitor"
Cohesion: 0.11
Nodes (10): StopBarFold, Open, UacMonitor, LivePrompt, PromptEvent, at, id, phase (+2 more)

### Community 39 - "TransferProbe"
Cohesion: 0.06
Nodes (9): ReconnectProbe, Check, FrozenLaptop, TransferProbe, Check, Condition, PretendLaptop, Bytes (+1 more)

### Community 40 - "tailnet-lock.mjs"
Cohesion: 0.15
Nodes (14): DEFAULT_WAIT_MS, makeLongPoll(), wait(), waitMs(), exec, makeTailnetLock(), notifyIfChanged(), pending() (+6 more)

### Community 42 - "PrivateServer.Core"
Cohesion: 0.17
Nodes (4): PrivateServer.Core, PrivateServer.Tests, IdentityStartup, RdpLauncher

### Community 43 - "server.mjs"
Cohesion: 0.06
Nodes (45): createServiceAclProtector(), execute, HELD_FILE, HELD_FILE_WAITS_MS, logConsoleToFile(), protectPath(), scrubValue(), SECRET_PATTERNS (+37 more)

### Community 44 - "UacPrompt"
Cohesion: 0.12
Nodes (9): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+1 more)

### Community 45 - "makeDrive"
Cohesion: 0.45
Nodes (12): driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing(), manage() (+4 more)

### Community 47 - "WasapiLoopback.StreamToStdout"
Cohesion: 0.21
Nodes (5): WasapiLoopback, IAudioCaptureClient, IMMDevice, IMMDeviceEnumerator, MMDeviceEnumeratorCom

### Community 51 - "Override"
Cohesion: 0.11
Nodes (4): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback, RdpSession.Display

### Community 52 - "StopBarWindow"
Cohesion: 0.06
Nodes (12): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation (+4 more)

### Community 53 - "Override"
Cohesion: 0.10
Nodes (5): GridLayoutManager.SpanSizeLookup, FastScrollBar.Callback, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>, android.net.ConnectivityManager.NetworkCallback

### Community 54 - "AppLock"
Cohesion: 0.17
Nodes (4): AppLock, Secret, PASSWORD, PATTERN

### Community 57 - "desktop-session-host.test.mjs"
Cohesion: 0.10
Nodes (26): eligiblePhone(), isPromptId(), makeUacAlerts(), announce(), answer(), auditViewer(), changed(), control() (+18 more)

### Community 59 - "DesktopPower"
Cohesion: 0.28
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.18
Nodes (5): AudioEndpoints, IMMDeviceCollection, IMMDeviceEnumerator, MMDeviceEnumeratorCom, PolicyConfigCom

### Community 64 - "SavedServerEntry"
Cohesion: 0.12
Nodes (17): SavedServerEntry, CertificateKey, DeviceId, Favorite, Host, Id, InputMode, LastConnectedAt (+9 more)

### Community 65 - "WindowsDesktopDecision.SessionGuardsAndNullInputs"
Cohesion: 0.11
Nodes (12): ConsoleUser, None, Other, Owner, Unknown, RelayMode, Full, Refused (+4 more)

### Community 68 - "DeviceIdentity"
Cohesion: 0.16
Nodes (7): DeviceIdentity, FingerprintHex, IsExportable, KeyName, PublicKeyPem, PublicKeySpkiDer, ShortFingerprint

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 73 - "Override"
Cohesion: 0.16
Nodes (7): Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll, LaptopPoll.Callbacks

### Community 74 - "TaskHost"
Cohesion: 0.38
Nodes (4): TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 78 - "ServerNodeProcess"
Cohesion: 0.13
Nodes (9): ServerNodeProcess, BasicLimits, ExitCode, JobLimits, ProcessAttributes, ProcessInfo, SecurityAttributes, StartupInfo (+1 more)

### Community 79 - "session-service-install-paths.ps1"
Cohesion: 0.40
Nodes (5): Assert-InstalledService(), Assert-SessionDirectory(), Initialize-SessionDirectory(), Invoke-SessionServiceControl(), Set-SessionServiceLabel()

### Community 81 - ".effectivePosition"
Cohesion: 0.13
Nodes (3): SeekBar.OnSeekBarChangeListener, GestureDetector.SimpleOnGestureListener, View.OnTouchListener

### Community 83 - "TailnetAlerts"
Cohesion: 0.18
Nodes (3): TailnetAlerts, ConfirmSign, LaptopPoll.Callbacks

### Community 84 - "DesktopActivity.java"
Cohesion: 0.05
Nodes (3): AppError, InvalidInput, ServerResponse

### Community 86 - "system_io"
Cohesion: 0.15
Nodes (3): PrivateServer.App, KeyStoreDialog, ViewerAudio

### Community 87 - "HostBridge.Viewer.cs"
Cohesion: 0.15
Nodes (8): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 94 - "fixture.mjs"
Cohesion: 0.70
Nodes (4): clipFile(), PNG_SIG, readMockClip(), writeMockClip()

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 103 - "LocalizedActivity"
Cohesion: 0.15
Nodes (7): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK, LocalizedActivity

### Community 104 - "ViewerTransfer"
Cohesion: 0.14
Nodes (7): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, FileTransferClient, LocalFsEntry

### Community 128 - "android.view.View"
Cohesion: 0.12
Nodes (3): Design, Hero, Icon

### Community 130 - "server-service-install-paths.ps1"
Cohesion: 0.25
Nodes (18): Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerPath(), Copy-VerifiedServerFile(), Get-LegacyTask(), Get-ServerImage(), Initialize-ServerDirectory(), Invoke-ServerControl() (+10 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 132 - "AdminPipeClient"
Cohesion: 0.13
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 139 - "DownloadCheckpoint"
Cohesion: 0.40
Nodes (3): DownloadCheckpoint, Id, Version

### Community 140 - "AppPreferences"
Cohesion: 0.40
Nodes (5): AppPreferences, DefaultQuality, Language, Role, Theme

### Community 141 - "Requirements"
Cohesion: 0.18
Nodes (10): 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`), 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code), 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`), 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`), 5. Tests & Report, Owner's Goal (2026-12-28), PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service, Requirements (+2 more)

### Community 144 - "RemoteDesktopSession"
Cohesion: 0.09
Nodes (13): DesktopControlEvent, DesktopProtocol, DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor (+5 more)

### Community 145 - "android.content.Intent"
Cohesion: 0.22
Nodes (4): DecisionReceiver, AnswerReceiver, ConfirmAnswer, RestartReceiver

### Community 146 - "fixture"
Cohesion: 0.54
Nodes (8): fixture(), call(), decide(), frame(), open(), register(), request(), stop()

### Community 148 - "media.mjs"
Cohesion: 0.33
Nodes (10): exec, findFfmpeg(), isFile(), makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode() (+2 more)

### Community 150 - "serve"
Cohesion: 0.10
Nodes (26): makeAudit(), emit(), finishTransfer(), log(), startTransfer(), transfersSnapshot(), updateTransfer(), watchUacAlerts() (+18 more)

### Community 152 - "PipeStream"
Cohesion: 0.12
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 153 - "IMMDevice"
Cohesion: 0.33
Nodes (4): IMMDevice, IPropertyStore, PropertyKey, PropVariant

### Community 154 - "FastScrollBar"
Cohesion: 0.23
Nodes (3): FastScrollBar, RecyclerView.OnScrollListener, Callback

### Community 161 - "measure-desktop-pointer.mjs"
Cohesion: 0.20
Nodes (9): adb(), csc, display, events, host, native(), run, target (+1 more)

### Community 167 - "Private Remote Control LocalSystem service"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

## Knowledge Gaps
- **115 isolated node(s):** `RFC-3279`, `ShowWithoutActivation`, `CreateParams`, `ShowWithoutActivation`, `CreateParams` (+110 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 564 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **101 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Verified Root Causes` connect `Requirements` to `server.mjs`, `Task`?**
  _High betweenness centrality (0.150) - this node is a cross-community bridge._
- **What connects `RFC-3279`, `ShowWithoutActivation`, `CreateParams` to the rest of the system?**
  _115 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.06540447504302926 - nodes in this community are weakly interconnected._
- **Why does `protectLocalState()` connect `server.mjs` to `Requirements`?**
  _High betweenness centrality (0.149) - this node is a cross-community bridge._
- **Should `HostBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.11055900621118013 - nodes in this community are weakly interconnected._
- **Why does `PinnedTlsClient` connect `PinnedTlsClient` to `AdminPipeClient`, `HostBridge`, `DeviceIdentity`, `ViewerTransfer`, `PrivateServer.Core`, `MainWindow`, `RemoteDesktopSession`, `DeviceAuth.java`, `Task`?**
  _High betweenness centrality (0.134) - this node is a cross-community bridge._
- **Should `ServerServiceOptions` be split into smaller, more focused modules?**
  _Cohesion score 0.11428571428571428 - nodes in this community are weakly interconnected._