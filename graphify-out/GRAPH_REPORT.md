# Graph Report - wt-prc-tasks-android  (2026-12-30)

## Corpus Check
- 204 files · ~249,861 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 33 file(s) not represented in the graph (top: .xml 16, (none) 4, .cmd 4)

## Summary
- 4278 nodes · 12950 edges · 173 communities (82 shown, 91 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 964 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `5e514b75`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- AppLockProbe
- AppLock
- TaskRollbackPanel
- SessionService
- HostBridge
- ServerServiceOptions
- app.js
- .runTaskAction
- DesktopHost
- FileListAdapter
- PhoneHostProjection
- failure
- MainWindow
- AppSettings
- .laptopActions
- .object
- makeFiles
- ReconnectPolicy
- ScreenView
- ViewerClipboard
- Transfers
- PreserveSig
- ServiceAdapter
- android.net.Uri
- .filePage
- .filePage
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- PhoneControlService
- MediaPlaybackService
- makeAuth
- WindowsDesktopDecision
- DesktopActivity
- android.view.View
- TransferProbe
- PhoneHostSettingsActivity
- RemoteDesktopSession
- DesktopActivity.java
- files.mjs
- UacPrompt
- server.test.mjs
- LibFreeRDP
- TasksApi
- .desktop
- GestureProbe
- Override
- .toast
- MainActivity
- ManagementTraceWatcher
- ProcessItem
- android.widget.SeekBar
- makeUacAlerts
- ReconnectProbe
- DesktopPower
- AudioEndpoints
- AppLockActivity
- RdpSession
- Callbacks
- SavedServerEntry
- برايفت ريموت كنترول
- UacAlertProbe
- StatsCardView
- DeviceIdentity
- system_io
- DesktopResume
- ClipboardDelivery
- Remote
- LaptopThemeTile
- DesktopPointer
- UacMonitor
- package.json
- ServerNodeProcess
- FileThumbnails
- MediaPlaybackActivity
- android.content.Context
- StreamStats
- UacAlerts
- Native
- PipeStream
- Design.java
- PrivateServer.App.csproj
- DesktopKeyboard
- DeviceAuth
- TwoFinger
- .init
- Program
- DesktopKeys
- desktop.mjs
- .poll
- IPolicyConfig
- qr.js
- PatternView
- LaptopPoll
- measure-desktop-pointer.mjs
- TaskHost
- Options
- server.mjs
- PhoneRelayClient
- Request
- Window
- WasapiLoopback
- UacPoll
- server-service-install-paths.ps1
- PointerMode
- StopBarWindow
- StubAudioClient
- HostBridge.RunViewerTransferAsync
- fixture
- ServerAdminPipe
- PhoneHostService
- android.content.Intent
- ServerService
- Contract: Task Manager + one-tap Windows theme (PRC 2.5.0)
- Override
- Override
- Override
- org.json.JSONObject
- .askFingerprint
- AppError
- makeTailnetLock
- .intent
- Override
- IntPtr
- Item
- LocalizedActivity
- PretendLaptop
- Request
- TextFocus
- PromptEvent
- android.net.Network
- Private Remote Control LocalSystem service
- WasapiLoopback.TryOpenProcessLoopback
- Corner
- DesktopHost.MapCoordinate
- fixture.mjs
- PointerWindow.SetProcessDpiAwarenessContext

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 167 edges
2. `DesktopActivity` - 152 edges
3. `MediaPlaybackActivity` - 121 edges
4. `SessionService` - 113 edges
5. `failure()` - 104 edges
6. `TaskManagerActivity` - 84 edges
7. `HostBridge` - 82 edges
8. `Native` - 77 edges
9. `makeDesktop()` - 67 edges
10. `Remote` - 62 edges

## Surprising Connections (you probably didn't know these)
- `2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code)` --references--> `protectLocalState()`  [INFERRED]
  docs/briefs/PRC-LOCALSYSTEM-SERVICE.md → config.mjs
- `Rules that apply to every endpoint` --references--> `runConsoleOperation()`  [INFERRED]
  docs/briefs/PRC-TASKS-THEME-CONTRACT.md → desktop/desktop.mjs
- `Verified Root Causes` --references--> `protectLocalState()`  [INFERRED]
  docs/briefs/PRC-LOCALSYSTEM-SERVICE.md → config.mjs
- `Restart-PrivateRemoteControl()` --calls--> `Start-ScheduledTask()`  [INFERRED]
  add-shared-folder.ps1 → test/server-service/MigrationChecks.ps1
- `Assert-ServerAccess()` --calls--> `Assert-ServerPath()`  [INFERRED]
  test/server-service/MigrationChecks.ps1 → desktop/server-service-install-paths.ps1

## Import Cycles
- None detected.

## Communities (173 total, 91 thin omitted)

### Community 1 - "AppLock"
Cohesion: 0.17
Nodes (4): AppLock, Secret, PASSWORD, PATTERN

### Community 2 - "TaskRollbackPanel"
Cohesion: 0.20
Nodes (3): TaskRollbackPanel, Countdown, Rollback

### Community 3 - "SessionService"
Cohesion: 0.06
Nodes (20): SessionService, Operation, NeedsRelay, Streaming, ActiveConsoleSession, BasicJobLimits, ConsoleUser, None (+12 more)

### Community 4 - "HostBridge"
Cohesion: 0.13
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 10 - "DesktopHost"
Cohesion: 0.06
Nodes (11): DesktopHost, ChatBanner, ShowWithoutActivation, FramedMicrophone, Indicator, CreateParams, ShowWithoutActivation, Display (+3 more)

### Community 11 - "FileListAdapter"
Cohesion: 0.09
Nodes (5): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder, Listener

### Community 12 - "PhoneHostProjection"
Cohesion: 0.10
Nodes (4): PhoneHostFrames, PhoneHostProjection, Listener, PhoneHostFramesTest

### Community 13 - "failure"
Cohesion: 0.09
Nodes (60): describeSessionEnd(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet() (+52 more)

### Community 14 - "MainWindow"
Cohesion: 0.06
Nodes (9): WebView, Window, MainWindow, AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent (+1 more)

### Community 18 - "makeFiles"
Cohesion: 0.15
Nodes (34): child(), exists(), inside(), makeFiles(), cacheGet(), cacheSet(), collectTrashDir(), deleteTrashEntry() (+26 more)

### Community 19 - "ReconnectPolicy"
Cohesion: 0.15
Nodes (10): ReconnectPolicy, Action, OPEN_FRESH_STREAM, RELOAD_SCREENS, RESUME_SESSION, STOP_MANUAL, STOP_TERMINAL, Decision (+2 more)

### Community 22 - "Transfers"
Cohesion: 0.14
Nodes (4): Transfers, Paused, Progress, Step

### Community 23 - "PreserveSig"
Cohesion: 0.17
Nodes (3): IAudioClient, IMMDevice, IMMDeviceEnumerator

### Community 24 - "ServiceAdapter"
Cohesion: 0.10
Nodes (9): TaskManagerLists, ServiceAdapter, Holder, Listener, StartupAdapter, Holder, Listener, ServiceItem (+1 more)

### Community 25 - "android.net.Uri"
Cohesion: 0.14
Nodes (3): SharedPreview, Entry, Stream

### Community 26 - ".filePage"
Cohesion: 0.11
Nodes (3): Section, RecyclerView.OnScrollListener, TextWatcher

### Community 28 - "PinnedTlsClient"
Cohesion: 0.08
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.11
Nodes (26): boundedSize(), isPhoneRelayPath(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate() (+18 more)

### Community 33 - "makeAuth"
Cohesion: 0.10
Nodes (47): constantEqual(), json(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo(), getTailscaleCached(), persistConfigMutation() (+39 more)

### Community 34 - "WindowsDesktopDecision"
Cohesion: 0.11
Nodes (3): Request, WindowsDesktopDecision, FakeTraceWatcher

### Community 41 - "RemoteDesktopSession"
Cohesion: 0.09
Nodes (13): DesktopControlEvent, DesktopProtocol, DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor (+5 more)

### Community 43 - "files.mjs"
Cohesion: 0.06
Nodes (40): execute, queryTailscaleStatus(), cleanEvents(), state, diskCatalog(), execute, readWindowsDisks(), type (+32 more)

### Community 44 - "UacPrompt"
Cohesion: 0.11
Nodes (9): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+1 more)

### Community 45 - "server.test.mjs"
Cohesion: 0.18
Nodes (20): driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing(), manage() (+12 more)

### Community 47 - "TasksApi"
Cohesion: 0.11
Nodes (10): TasksApi, BatteryInfo, CpuInfo, DiskInfo, GpuInfo, InstalledApp, MemoryInfo, NetworkInfo (+2 more)

### Community 51 - "Override"
Cohesion: 0.15
Nodes (3): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback

### Community 53 - "MainActivity"
Cohesion: 0.13
Nodes (3): FileListAdapter.Listener, Get, Use

### Community 55 - "ProcessItem"
Cohesion: 0.10
Nodes (9): ProcessListAdapter, HeaderHolder, Listener, Row, Guard, CONNECTION, CRITICAL, NONE (+1 more)

### Community 57 - "makeUacAlerts"
Cohesion: 0.08
Nodes (31): startScheduledServer(), eligiblePhone(), isPromptId(), makeUacAlerts(), announce(), answer(), auditViewer(), changed() (+23 more)

### Community 58 - "ReconnectProbe"
Cohesion: 0.17
Nodes (3): ReconnectProbe, Check, FrozenLaptop

### Community 59 - "DesktopPower"
Cohesion: 0.23
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.14
Nodes (9): AudioEndpoints, IMMDevice, IMMDeviceCollection, IMMDeviceEnumerator, IPropertyStore, MMDeviceEnumeratorCom, PolicyConfigCom, PropertyKey (+1 more)

### Community 64 - "SavedServerEntry"
Cohesion: 0.07
Nodes (25): Application, App, AppLaunchOptions, ClientStore, DirectoryPath, ClientStoreData, Preferences, Servers (+17 more)

### Community 65 - "برايفت ريموت كنترول"
Cohesion: 0.11
Nodes (16): إلغاء التثبيت, الأمان, البناء من المصدر, المتطلبات, برايفت ريموت كنترول, تثبيت السيرفر على الكمبيوتر, تثبيت واقتران جهاز جديد, دخول ويندوز من الموبايل (اختياري) (+8 more)

### Community 68 - "DeviceIdentity"
Cohesion: 0.08
Nodes (17): 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`), 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code), 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`), 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`), 5. Tests & Report, Owner's Goal (2026-12-28), PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service, Requirements (+9 more)

### Community 69 - "system_io"
Cohesion: 0.06
Nodes (15): PrivateServer.App, PrivateServer.Core, PrivateServer.Tests, SetupLauncher, KeyStoreDialog, ViewerAudio, IdentityStartup, RdpLauncher (+7 more)

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 72 - "ClipboardDelivery"
Cohesion: 0.15
Nodes (5): ClipboardDelivery, Content, Send, RdpSession.Display, ClipboardDeliveryTest

### Community 73 - "Remote"
Cohesion: 0.13
Nodes (3): Remote, ResponseReader, TimedResponse

### Community 76 - "UacMonitor"
Cohesion: 0.20
Nodes (4): UacMonitor, ConsentProcessInfo, LivePrompt, WatchersHealthy

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 78 - "ServerNodeProcess"
Cohesion: 0.15
Nodes (9): ServerNodeProcess, BasicLimits, ExitCode, JobLimits, ProcessAttributes, ProcessInfo, SecurityAttributes, StartupInfo (+1 more)

### Community 80 - "MediaPlaybackActivity"
Cohesion: 0.05
Nodes (5): MediaPlaybackActivity, SeekBar.OnSeekBarChangeListener, GestureDetector.SimpleOnGestureListener, ScaleGestureDetector.SimpleOnScaleGestureListener, View.OnTouchListener

### Community 81 - "android.content.Context"
Cohesion: 0.14
Nodes (4): PhoneHostTrust, ProcessHolder, StatsCardOptions, TaskGuardBadge

### Community 82 - "StreamStats"
Cohesion: 0.18
Nodes (12): StreamStats, Reading, Route, DIRECT, RELAY, UNKNOWN, Tone, CAUTION (+4 more)

### Community 84 - "Native"
Cohesion: 0.06
Nodes (13): InputLogBudget, Native, AttachedDesktopHandle, AttachedDesktopName, HighResolutionWaiter, Input, InputValue, KeyboardInput (+5 more)

### Community 85 - "PipeStream"
Cohesion: 0.12
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 86 - "Design.java"
Cohesion: 0.08
Nodes (8): Design, Hero, Icon, FastScrollBar, RecyclerView.OnScrollListener, Callback, MiniGraphView, Sample

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.18
Nodes (8): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 88 - "DesktopKeyboard"
Cohesion: 0.18
Nodes (4): DesktopKeyboard, Sink, DesktopKeyboardTest, Recorder

### Community 89 - "DeviceAuth"
Cohesion: 0.06
Nodes (5): DeviceAuth, Paired, ServerTls, X509ExtendedTrustManager, ServerTlsProbe

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 92 - "Program"
Cohesion: 0.10
Nodes (3): PcmHeader, BlockAlign, Program

### Community 94 - "desktop.mjs"
Cohesion: 0.06
Nodes (41): allowedButtons, allowedKeys, CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, CONSOLE_CHANGE_END_REASONS, CONSOLE_CHANGING, attachHelper(), PNG_SIGNATURE (+33 more)

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 102 - "measure-desktop-pointer.mjs"
Cohesion: 0.20
Nodes (9): adb(), csc, display, events, host, native(), run, target (+1 more)

### Community 103 - "TaskHost"
Cohesion: 0.35
Nodes (4): TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 104 - "Options"
Cohesion: 0.15
Nodes (12): Mode, ALWAYS, AUTO, OFF, Options, Size, LARGE, NORMAL (+4 more)

### Community 108 - "server.mjs"
Cohesion: 0.08
Nodes (44): createServiceAclProtector(), execute, HELD_FILE, HELD_FILE_WAITS_MS, logConsoleToFile(), makeAudit(), emit(), finishTransfer() (+36 more)

### Community 116 - "Window"
Cohesion: 0.20
Nodes (11): FoldedLine, InfoPanel, RootBorder, StatusDot, SubtitleText, TitleText, Window, Border (+3 more)

### Community 127 - "WasapiLoopback"
Cohesion: 0.19
Nodes (4): WasapiLoopback, IAudioCaptureClient, LoopbackOpener, MMDeviceEnumeratorCom

### Community 129 - "UacPoll"
Cohesion: 0.22
Nodes (6): Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll

### Community 130 - "server-service-install-paths.ps1"
Cohesion: 0.06
Nodes (58): Restart-PrivateRemoteControl(), Cidrs(), Ip(), Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerCaller(), Assert-ServerPackageSources(), Assert-ServerPath() (+50 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 132 - "StopBarWindow"
Cohesion: 0.10
Nodes (6): StopBarFold, Open, StopButton, ViewOnlyButton, StopBarWindow, Button

### Community 134 - "HostBridge.RunViewerTransferAsync"
Cohesion: 0.15
Nodes (10): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, DownloadCheckpoint, Id, Version (+2 more)

### Community 135 - "fixture"
Cohesion: 0.54
Nodes (8): fixture(), call(), decide(), frame(), open(), register(), request(), stop()

### Community 137 - "PhoneHostService"
Cohesion: 0.19
Nodes (3): PhoneHostService, Capture, PhoneHostProjection.Listener

### Community 138 - "android.content.Intent"
Cohesion: 0.18
Nodes (4): TailnetAlerts, ConfirmSign, DecisionReceiver, LaptopPoll.Callbacks

### Community 140 - "Contract: Task Manager + one-tap Windows theme (PRC 2.5.0)"
Cohesion: 0.20
Nodes (9): Android (phone) — what the user sees, Contract: Task Manager + one-tap Windows theme (PRC 2.5.0), Performance, Processes, Rules that apply to every endpoint, Safety return (rollback) for `connection` actions, Services, Startup apps (+1 more)

### Community 142 - "Override"
Cohesion: 0.09
Nodes (5): GridLayoutManager.SpanSizeLookup, FastScrollBar.Callback, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>, android.net.ConnectivityManager.NetworkCallback

### Community 147 - "AppError"
Cohesion: 0.29
Nodes (3): AppError, InvalidInput, ServerResponse

### Community 148 - "makeTailnetLock"
Cohesion: 0.39
Nodes (8): makeTailnetLock(), notifyIfChanged(), pending(), read(), refresh(), sign(), watch(), parseStatus()

### Community 149 - ".intent"
Cohesion: 0.25
Nodes (6): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK

### Community 152 - "IntPtr"
Cohesion: 0.09
Nodes (8): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps, ViewerWindowInput, HookProc, DpapiNative, DataBlob

### Community 153 - "Item"
Cohesion: 0.25
Nodes (7): Item, BITRATE, CONNECTION, FPS, LATENCY, QUALITY, SKIPPED

### Community 159 - "PromptEvent"
Cohesion: 0.33
Nodes (6): PromptEvent, at, id, phase, seq, session

### Community 161 - "Private Remote Control LocalSystem service"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

### Community 162 - "WasapiLoopback.TryOpenProcessLoopback"
Cohesion: 0.29
Nodes (4): ActivationWaiter, IActivationCallback, IAgileMarker, IAsyncActivation

### Community 164 - "Corner"
Cohesion: 0.40
Nodes (5): Corner, BOTTOM_LEFT, BOTTOM_RIGHT, TOP_LEFT, TOP_RIGHT

### Community 166 - "fixture.mjs"
Cohesion: 0.70
Nodes (4): clipFile(), PNG_SIG, readMockClip(), writeMockClip()

## Knowledge Gaps
- **153 isolated node(s):** `TOUCH`, `MOUSE`, `BOTH`, `UNDECIDED`, `PINCH` (+148 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 668 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **91 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Verified Root Causes` connect `DeviceIdentity` to `server.mjs`?**
  _High betweenness centrality (0.224) - this node is a cross-community bridge._
- **What connects `TOUCH`, `MOUSE`, `BOTH` to the rest of the system?**
  _153 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.05558143145474305 - nodes in this community are weakly interconnected._
- **Why does `protectLocalState()` connect `server.mjs` to `makeAuth`, `files.mjs`, `DeviceIdentity`?**
  _High betweenness centrality (0.223) - this node is a cross-community bridge._
- **Should `HostBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.13008989952406133 - nodes in this community are weakly interconnected._
- **Why does `DeviceIdentity` connect `DeviceIdentity` to `SavedServerEntry`, `HostBridge`, `system_io`, `MainWindow`, `IntPtr`, `PinnedTlsClient`?**
  _High betweenness centrality (0.127) - this node is a cross-community bridge._
- **Should `app.js` be split into smaller, more focused modules?**
  _Cohesion score 0.11736237144585603 - nodes in this community are weakly interconnected._