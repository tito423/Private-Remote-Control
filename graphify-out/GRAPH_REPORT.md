# Graph Report - Private Remote Control - GitHub  (2026-12-29)

## Corpus Check
- 176 files · ~217,393 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 29 file(s) not represented in the graph (top: .xml 13, .cmd 4, (none) 3)

## Summary
- 3599 nodes · 10554 edges · 146 communities (68 shown, 78 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 707 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `a836a3e8`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- AppLockProbe
- .showHud
- DeviceAuth
- SessionService
- HostBridge
- ServerServiceOptions
- app.js
- Indicator
- .sizeOf
- Native
- FileListAdapter
- PhoneHostProjection
- failure
- MainWindow
- AppSettings
- admin.mjs
- makeFiles
- AppLock
- ScreenView
- Task
- desktop.mjs
- DpapiNative
- AppLockActivity
- SharedPreview.java
- .loadPage
- .filePage
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- MainActivity
- MediaPlaybackService
- makeAuth
- Transfers
- .beginStream
- JSONObject
- measure-desktop-pointer.mjs
- UacMonitor
- TransferProbe
- server.mjs
- ViewerClipboard
- system_io
- server.test.mjs
- IntPtr
- link-drive.mjs
- LibFreeRDP
- IAudioClient
- Remote
- GestureProbe
- Override
- DesktopHost
- Override
- Override
- MediaPlaybackActivity
- makeUacAlerts
- ReconnectProbe
- DesktopPower
- AudioEndpoints
- Design
- RdpSession
- Callbacks
- SavedServerEntry
- ReconnectProbe
- GestureProbe
- DeviceIdentity
- DesktopResume
- Override
- fixture
- DllImport
- DesktopPointer
- DeviceAuth.java
- package.json
- .showPrompt
- session-service-install-paths.ps1
- .effectivePosition
- DesktopActivity.java
- TailnetAlerts
- DesktopActivity.java
- IntPtr
- TextFocus
- PrivateServer.App.csproj
- Response
- DesktopKeys
- TwoFinger
- MainActivity
- MediaQueue
- enable-windows-sign-in.ps1
- fixture.mjs
- DesktopHost.MapCoordinate
- DpapiNative
- qr.js
- PatternView
- AdminPipeClient
- InvalidInput
- admin.mjs
- ServerResponse
- android.widget.LinearLayout
- .share
- PointerMode
- StopBarWindow
- java.security.cert.X509Certificate
- PointerWindow.SetProcessDpiAwarenessContext
- PhoneHostService
- inputstream
- .retrying
- Request
- MediaQueue
- makeMedia
- UacAlerts
- android.content.BroadcastReceiver
- ServerTls
- measure-desktop-pointer.mjs
- TextWatcher

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 160 edges
2. `DesktopActivity` - 140 edges
3. `MediaPlaybackActivity` - 121 edges
4. `failure()` - 101 edges
5. `SessionService` - 86 edges
6. `HostBridge` - 82 edges
7. `Transfers` - 54 edges
8. `makeDesktop()` - 54 edges
9. `Remote` - 53 edges
10. `ScreenView` - 51 edges

## Surprising Connections (you probably didn't know these)
- `2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code)` --references--> `protectLocalState()`  [INFERRED]
  docs/briefs/PRC-LOCALSYSTEM-SERVICE.md → config.mjs
- `Verified Root Causes` --references--> `protectLocalState()`  [INFERRED]
  docs/briefs/PRC-LOCALSYSTEM-SERVICE.md → config.mjs
- `Restart-PrivateRemoteControl()` --calls--> `Start-ScheduledTask()`  [INFERRED]
  add-shared-folder.ps1 → test/server-service/MigrationChecks.ps1
- `Assert-ServerAccess()` --calls--> `Assert-ServerPath()`  [INFERRED]
  test/server-service/MigrationChecks.ps1 → desktop/server-service-install-paths.ps1
- `StopBarWindow` --references--> `StopBarFold`  [EXTRACTED]
  windows-app/PrivateServer.App/StopBarWindow.xaml.cs → desktop/StopBarFold.cs

## Import Cycles
- None detected.

## Communities (146 total, 78 thin omitted)

### Community 1 - ".showHud"
Cohesion: 0.15
Nodes (4): AppLock, Secret, PASSWORD, PATTERN

### Community 3 - "SessionService"
Cohesion: 0.06
Nodes (14): SessionService, ActiveConsoleSession, ConsoleUser, None, Other, Owner, Unknown, RelayMode (+6 more)

### Community 4 - "HostBridge"
Cohesion: 0.12
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 5 - "ServerServiceOptions"
Cohesion: 0.11
Nodes (4): ServerService, ServiceLog, ServerServiceOptions, ServerServiceChecks

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 10 - "Native"
Cohesion: 0.10
Nodes (6): Native, Input, InputValue, KeyboardInput, MouseInput, VisitWindow

### Community 11 - "FileListAdapter"
Cohesion: 0.07
Nodes (6): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder, Listener, FileThumbnails

### Community 13 - "failure"
Cohesion: 0.12
Nodes (42): cleanEvents(), describeSessionEnd(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet() (+34 more)

### Community 14 - "MainWindow"
Cohesion: 0.06
Nodes (13): Application, App, AppLaunchOptions, KeyStoreDialog, WebView, Window, MainWindow, ClientStore (+5 more)

### Community 15 - "AppSettings"
Cohesion: 0.10
Nodes (4): AppSettings, Laptop, android.net.ConnectivityManager.NetworkCallback, TailscaleApp

### Community 17 - "admin.mjs"
Cohesion: 0.09
Nodes (42): createServiceAclProtector(), HELD_FILE, HELD_FILE_WAITS_MS, logConsoleToFile(), makeAudit(), emit(), finishTransfer(), log() (+34 more)

### Community 18 - "makeFiles"
Cohesion: 0.13
Nodes (41): allowedKinds, child(), exists(), inside(), makeFiles(), cacheGet(), cacheSet(), collectTrashDir() (+33 more)

### Community 19 - "AppLock"
Cohesion: 0.14
Nodes (10): ReconnectPolicy, Action, OPEN_FRESH_STREAM, RELOAD_SCREENS, RESUME_SESSION, STOP_MANUAL, STOP_TERMINAL, Decision (+2 more)

### Community 21 - "Task"
Cohesion: 0.06
Nodes (10): DesktopControlEvent, PcmHeader, BlockAlign, Program, PipeStream, CanRead, CanSeek, CanWrite (+2 more)

### Community 22 - "desktop.mjs"
Cohesion: 0.14
Nodes (22): allowedButtons, allowedKeys, CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, CONSOLE_CHANGE_END_REASONS, CONSOLE_CHANGING, attachHelper(), openLockScreen() (+14 more)

### Community 23 - "DpapiNative"
Cohesion: 0.26
Nodes (3): PointerWindow, DpapiNative, DataBlob

### Community 24 - "AppLockActivity"
Cohesion: 0.12
Nodes (3): AppLockActivity, BiometricPrompt.AuthenticationCallback, Task

### Community 25 - "SharedPreview.java"
Cohesion: 0.07
Nodes (4): PhoneStorage, SharedPreview, Entry, Stream

### Community 26 - ".loadPage"
Cohesion: 0.14
Nodes (3): Section, GridLayoutManager.SpanSizeLookup, RecyclerView.OnScrollListener

### Community 28 - "PinnedTlsClient"
Cohesion: 0.05
Nodes (19): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, DownloadCheckpoint, Id, Version (+11 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.14
Nodes (25): boundedSize(), isPhoneRelayPath(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate() (+17 more)

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (36): execute, protectPath(), computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest() (+28 more)

### Community 34 - "Transfers"
Cohesion: 0.11
Nodes (5): AppError, Transfers, Paused, Progress, Step

### Community 37 - "measure-desktop-pointer.mjs"
Cohesion: 0.20
Nodes (9): adb(), csc, display, events, host, native(), run, target (+1 more)

### Community 38 - "UacMonitor"
Cohesion: 0.09
Nodes (11): StopBarFold, Open, UacMonitor, LivePrompt, PromptEvent, at, id, phase (+3 more)

### Community 39 - "TransferProbe"
Cohesion: 0.09
Nodes (6): TransferProbe, Check, Condition, PretendLaptop, Bytes, Request

### Community 40 - "server.mjs"
Cohesion: 0.15
Nodes (14): DEFAULT_WAIT_MS, makeLongPoll(), wait(), waitMs(), exec, makeTailnetLock(), notifyIfChanged(), pending() (+6 more)

### Community 41 - "ViewerClipboard"
Cohesion: 0.07
Nodes (14): ViewerClipboard, DesktopClipboard, DesktopProtocol, DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken (+6 more)

### Community 42 - "system_io"
Cohesion: 0.05
Nodes (14): PrivateServer.App, PrivateServer.Core, PrivateServer.Tests, SetupLauncher, ViewerAudio, IdentityStartup, RdpLauncher, AppPreferences (+6 more)

### Community 43 - "server.test.mjs"
Cohesion: 0.05
Nodes (33): watchWindowsSignInPower(), state, diskCatalog(), execute, readWindowsDisks(), type, chunkSize, powershell (+25 more)

### Community 44 - "IntPtr"
Cohesion: 0.12
Nodes (9): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+1 more)

### Community 45 - "link-drive.mjs"
Cohesion: 0.18
Nodes (21): credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing() (+13 more)

### Community 47 - "IAudioClient"
Cohesion: 0.12
Nodes (6): WasapiLoopback, IAudioCaptureClient, IAudioClient, IMMDevice, IMMDeviceEnumerator, MMDeviceEnumeratorCom

### Community 51 - "Override"
Cohesion: 0.12
Nodes (4): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback, RdpSession.Display

### Community 52 - "DesktopHost"
Cohesion: 0.08
Nodes (9): DesktopHost, ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams (+1 more)

### Community 53 - "Override"
Cohesion: 0.11
Nodes (3): FastScrollBar.Callback, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>

### Community 57 - "makeUacAlerts"
Cohesion: 0.10
Nodes (26): eligiblePhone(), isPromptId(), makeUacAlerts(), announce(), answer(), auditViewer(), changed(), control() (+18 more)

### Community 58 - "ReconnectProbe"
Cohesion: 0.17
Nodes (3): ReconnectProbe, Check, FrozenLaptop

### Community 59 - "DesktopPower"
Cohesion: 0.28
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.08
Nodes (10): AudioEndpoints, IMMDevice, IMMDeviceCollection, IMMDeviceEnumerator, IPolicyConfig, IPropertyStore, MMDeviceEnumeratorCom, PolicyConfigCom (+2 more)

### Community 64 - "SavedServerEntry"
Cohesion: 0.12
Nodes (17): SavedServerEntry, CertificateKey, DeviceId, Favorite, Host, Id, InputMode, LastConnectedAt (+9 more)

### Community 65 - "ReconnectProbe"
Cohesion: 0.11
Nodes (16): إلغاء التثبيت, الأمان, البناء من المصدر, المتطلبات, برايفت ريموت كنترول, تثبيت السيرفر على الكمبيوتر, تثبيت واقتران جهاز جديد, دخول ويندوز من الموبايل (اختياري) (+8 more)

### Community 68 - "DeviceIdentity"
Cohesion: 0.11
Nodes (9): ServerAdminPipe, SecurityAttributes, DeviceIdentity, FingerprintHex, IsExportable, KeyName, PublicKeyPem, PublicKeySpkiDer (+1 more)

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 73 - "fixture"
Cohesion: 0.54
Nodes (8): fixture(), call(), decide(), frame(), open(), register(), request(), stop()

### Community 74 - "DllImport"
Cohesion: 0.35
Nodes (4): TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 78 - ".showPrompt"
Cohesion: 0.10
Nodes (12): ServerNodeProcess, BasicLimits, ExitCode, JobLimits, ProcessAttributes, ProcessInfo, SecurityAttributes, StartupInfo (+4 more)

### Community 79 - "session-service-install-paths.ps1"
Cohesion: 0.31
Nodes (10): Assert-InstalledService(), Assert-SessionDirectory(), Assert-SessionExecutable(), Copy-SessionPackageToStage(), Initialize-SessionDirectory(), Invoke-SessionServiceControl(), Set-SessionServiceLabel(), Start-SessionAndWait() (+2 more)

### Community 81 - ".effectivePosition"
Cohesion: 0.12
Nodes (3): SeekBar.OnSeekBarChangeListener, GestureDetector.SimpleOnGestureListener, View.OnTouchListener

### Community 83 - "TailnetAlerts"
Cohesion: 0.11
Nodes (6): TailnetAlerts, ConfirmSign, DecisionReceiver, LaptopPoll.Callbacks, AnswerReceiver, RestartReceiver

### Community 85 - "IntPtr"
Cohesion: 0.12
Nodes (7): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps, ProcessInformation, ViewerWindowInput, HookProc

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.18
Nodes (8): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 94 - "fixture.mjs"
Cohesion: 0.70
Nodes (4): clipFile(), PNG_SIG, readMockClip(), writeMockClip()

### Community 96 - "DpapiNative"
Cohesion: 0.14
Nodes (7): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK, LocalizedActivity

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 101 - "AdminPipeClient"
Cohesion: 0.21
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 104 - "admin.mjs"
Cohesion: 0.26
Nodes (13): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+5 more)

### Community 128 - "android.widget.LinearLayout"
Cohesion: 0.11
Nodes (5): Hero, Icon, FastScrollBar, RecyclerView.OnScrollListener, Callback

### Community 130 - ".share"
Cohesion: 0.10
Nodes (40): Restart-PrivateRemoteControl(), Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerPackageSources(), Assert-ServerPath(), Copy-VerifiedServerFile(), Get-ChangedServerFiles(), Get-LegacyTask() (+32 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 132 - "StopBarWindow"
Cohesion: 0.08
Nodes (15): FoldedLine, InfoPanel, RootBorder, StatusDot, StopButton, SubtitleText, TitleText, ViewOnlyButton (+7 more)

### Community 137 - "PhoneHostService"
Cohesion: 0.06
Nodes (6): PhoneControlService, PhoneHostService, Capture, Link, PhoneHostProjection.Listener, PhoneHostSettingsActivity

### Community 141 - ".retrying"
Cohesion: 0.18
Nodes (10): 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`), 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code), 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`), 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`), 5. Tests & Report, Owner's Goal (2026-12-28), PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service, Requirements (+2 more)

### Community 148 - "makeMedia"
Cohesion: 0.33
Nodes (10): exec, findFfmpeg(), isFile(), makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode() (+2 more)

### Community 149 - "UacAlerts"
Cohesion: 0.08
Nodes (10): UacAlerts, ConfirmAnswer, Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll (+2 more)

### Community 161 - "measure-desktop-pointer.mjs"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

## Knowledge Gaps
- **120 isolated node(s):** `PASSWORD`, `PATTERN`, `ActiveChannelFile`, `IsConnected`, `BOTH` (+115 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 592 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **78 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Verified Root Causes` connect `.retrying` to `admin.mjs`, `DeviceIdentity`?**
  _High betweenness centrality (0.197) - this node is a cross-community bridge._
- **What connects `PASSWORD`, `PATTERN`, `ActiveChannelFile` to the rest of the system?**
  _120 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.060527825588066554 - nodes in this community are weakly interconnected._
- **Why does `protectLocalState()` connect `admin.mjs` to `makeAuth`, `.retrying`?**
  _High betweenness centrality (0.197) - this node is a cross-community bridge._
- **Should `HostBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.12307692307692308 - nodes in this community are weakly interconnected._
- **Why does `PinnedTlsClient` connect `PinnedTlsClient` to `HostBridge`, `AdminPipeClient`, `DeviceIdentity`, `ViewerClipboard`, `system_io`, `inputstream`, `MainWindow`, `Task`?**
  _High betweenness centrality (0.161) - this node is a cross-community bridge._
- **Should `ServerServiceOptions` be split into smaller, more focused modules?**
  _Cohesion score 0.1111111111111111 - nodes in this community are weakly interconnected._