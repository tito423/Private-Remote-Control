# Graph Report - Private Remote Control - GitHub  (2026-12-30)

## Corpus Check
- 214 files · ~266,365 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 32 file(s) not represented in the graph (top: .xml 16, .cmd 4, (none) 3)

## Summary
- 4662 nodes · 14158 edges · 195 communities (93 shown, 102 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 1044 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `0f66ed9f`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- Native
- AppLock
- Remote
- SessionService
- HostBridge
- ServerServiceOptions
- app.js
- DesktopActivity
- DeviceAuth.java
- Native
- FileListAdapter
- PhoneHostProjection
- failure
- MainWindow
- AppSettings
- UacPrompt
- DesktopActivity
- makeFiles
- AppLock
- ScreenView
- Task
- Transfers
- AppLockProbe
- ServerTls.java
- android.net.Uri
- android.content.Context
- .filePage
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- DxgiNative
- MediaPlaybackService
- makeAuth
- Transfers
- .refreshJobs
- ManagementTraceWatcher
- TransferProbe
- server.mjs
- RemoteDesktopSession
- DesktopActivity.java
- desktop.mjs
- DllImport
- server.test.mjs
- LibFreeRDP
- WasapiLoopback
- LaptopPoll
- GestureProbe
- Override
- MainActivity
- JSONObject
- ManagementTraceWatcher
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
- .createScreen
- DeviceIdentity
- system_io
- DesktopResume
- .syncPhoneClipboardToLaptop
- ServerNodeProcess
- .object
- DesktopPointer
- UacMonitor
- package.json
- ViewerClipboard
- FileThumbnails
- Override
- UacAlerts.java
- UacAlerts
- .fingerprintAccepted
- PhoneRelayClient
- TextFocus
- PrivateServer.App.csproj
- .onPlayerError
- Transfers
- TwoFinger
- UacMonitor
- Task
- android.content.Context
- measure-desktop-pointer.mjs
- .localizedContext
- .signWithDeviceKey
- MediaQueue
- qr.js
- PatternView
- AdminPipeClient
- measure-desktop-pointer.mjs
- InvalidInput
- AdminPipeClient
- ServerResponse
- DesktopKeys
- media.mjs
- Window
- PreserveSig
- PhoneHostFramesTest.java
- .share
- PointerMode
- StopBarWindow
- StubAudioClient
- HostBridge.RunViewerTransferAsync
- .effectivePosition
- PointerWindow.SetProcessDpiAwarenessContext
- PhoneHostService
- ServerTlsProbe
- Request
- .send
- UacMonitor.CaptureUntilReady
- ItemHolder
- MediaPlaybackActivity
- org.json.JSONObject
- PhoneControlService.java
- .put
- .effectivePosition
- UacAlerts
- .showHud
- ActivationWaiter
- .close
- android.content.BroadcastReceiver
- PointerWindow.SetProcessDpiAwarenessContext
- .attachPlayer
- PhoneHostFramesTest.java
- android.net.Network
- measure-desktop-pointer.mjs
- admin.mjs
- .beginStream
- IPolicyConfig
- IEnumerable
- Override
- security.test.mjs
- PhoneMic
- StopBarFold
- WasapiLoopback.TryOpenEndpointLoopback
- .sendLatest
- .backgroundWarning
- fixture
- Bitmap
- DxgiCapture
- Mode
- DesktopKeys
- media.mjs
- .askFingerprint
- Mode
- DesktopCapture
- fixture
- DesktopDuplicationThread
- fixture.mjs
- PointerWindow.SetProcessDpiAwarenessContext

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 167 edges
2. `DesktopActivity` - 152 edges
3. `MediaPlaybackActivity` - 121 edges
4. `SessionService` - 113 edges
5. `failure()` - 106 edges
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

## Communities (195 total, 102 thin omitted)

### Community 1 - "AppLock"
Cohesion: 0.16
Nodes (4): AppLock, Secret, PASSWORD, PATTERN

### Community 2 - "Remote"
Cohesion: 0.22
Nodes (3): TaskRollbackPanel, Countdown, Rollback

### Community 3 - "SessionService"
Cohesion: 0.06
Nodes (12): SessionService, Operation, NeedsRelay, Streaming, ActiveConsoleSession, ConsoleUser, None, Other (+4 more)

### Community 4 - "HostBridge"
Cohesion: 0.13
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 5 - "ServerServiceOptions"
Cohesion: 0.11
Nodes (4): ServerService, ServiceLog, ServerServiceOptions, ServerServiceChecks

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 7 - "DesktopActivity"
Cohesion: 0.14
Nodes (23): directOperation(), helperResult(), machineWrites, makeTaskRoutes(), run(), errors, isTaskPath(), makeTaskFixture() (+15 more)

### Community 9 - "DeviceAuth.java"
Cohesion: 0.09
Nodes (18): TaskRollback, InstallRoot, ProcessTarget, name, pid, started, Ticket, TaskRollbackPlan (+10 more)

### Community 10 - "Native"
Cohesion: 0.07
Nodes (3): DesktopHost, FramedMicrophone, TextFocus

### Community 11 - "FileListAdapter"
Cohesion: 0.09
Nodes (5): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder, Listener

### Community 13 - "failure"
Cohesion: 0.11
Nodes (51): describeSessionEnd(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet() (+43 more)

### Community 14 - "MainWindow"
Cohesion: 0.07
Nodes (9): Application, App, AppLaunchOptions, WebView, Window, MainWindow, ClientStore, DirectoryPath (+1 more)

### Community 16 - "UacPrompt"
Cohesion: 0.12
Nodes (9): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+1 more)

### Community 17 - "DesktopActivity"
Cohesion: 0.07
Nodes (3): DesktopActivity, RemoteChoice, SessionEndEvent

### Community 18 - "makeFiles"
Cohesion: 0.13
Nodes (41): allowedKinds, child(), exists(), inside(), makeFiles(), cacheGet(), cacheSet(), collectTrashDir() (+33 more)

### Community 19 - "AppLock"
Cohesion: 0.16
Nodes (9): ReconnectPolicy, Action, OPEN_FRESH_STREAM, RELOAD_SCREENS, RESUME_SESSION, STOP_MANUAL, STOP_TERMINAL, Decision (+1 more)

### Community 21 - "Task"
Cohesion: 0.28
Nodes (3): TaskOperations, TaskOperationException, Input

### Community 23 - "AppLockProbe"
Cohesion: 0.20
Nodes (3): IAudioCaptureClient, IAudioClient, MMDeviceEnumeratorCom

### Community 24 - "ServerTls.java"
Cohesion: 0.11
Nodes (8): TaskManagerLists, ServiceAdapter, Holder, Listener, StartupAdapter, Holder, Listener, ServiceItem

### Community 25 - "android.net.Uri"
Cohesion: 0.07
Nodes (5): PhoneStorage, SharedPreview, Entry, Stream, TailscaleApp

### Community 26 - "android.content.Context"
Cohesion: 0.13
Nodes (3): PhoneFiles, PhoneHostTrust, StatsCardOptions

### Community 28 - "PinnedTlsClient"
Cohesion: 0.09
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.11
Nodes (26): boundedSize(), isPhoneRelayPath(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate() (+18 more)

### Community 31 - "DxgiNative"
Cohesion: 0.09
Nodes (13): DxgiNative, Acquire, CopyResource, CreateTexture, Duplicate, Enumerate, FrameInfo, GetOutputDesc (+5 more)

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (35): protectPath(), computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode() (+27 more)

### Community 34 - "Transfers"
Cohesion: 0.11
Nodes (7): RelayMode, Full, Refused, Secure, SignIn, WindowsDesktopDecision, FakeTraceWatcher

### Community 36 - ".refreshJobs"
Cohesion: 0.13
Nodes (5): TaskProcesses, Entry, MemoryCounters, MemoryStatus, ProcessEntry

### Community 39 - "TransferProbe"
Cohesion: 0.20
Nodes (4): TransferProbe, Check, Condition, PretendLaptop

### Community 41 - "RemoteDesktopSession"
Cohesion: 0.09
Nodes (13): DesktopControlEvent, DesktopProtocol, DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor (+5 more)

### Community 43 - "desktop.mjs"
Cohesion: 0.05
Nodes (43): startScheduledServer(), allowedButtons, allowedKeys, cleanEvents(), CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, CONSOLE_CHANGE_END_REASONS, CONSOLE_CHANGING (+35 more)

### Community 44 - "DllImport"
Cohesion: 0.05
Nodes (21): ServerNodeProcess, BasicLimits, ExitCode, JobLimits, ProcessAttributes, ProcessInfo, SecurityAttributes, StartupInfo (+13 more)

### Community 45 - "server.test.mjs"
Cohesion: 0.12
Nodes (25): diskCatalog(), credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession() (+17 more)

### Community 47 - "WasapiLoopback"
Cohesion: 0.12
Nodes (10): TasksApi, BatteryInfo, CpuInfo, DiskInfo, GpuInfo, InstalledApp, MemoryInfo, NetworkInfo (+2 more)

### Community 51 - "Override"
Cohesion: 0.12
Nodes (4): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback, RdpSession.Display

### Community 53 - "JSONObject"
Cohesion: 0.11
Nodes (4): FileListAdapter.Listener, Get, ArrayAdapter<String>, Use

### Community 55 - "Override"
Cohesion: 0.09
Nodes (12): Icon, ProcessListAdapter, HeaderHolder, Listener, ProcessHolder, Row, TaskGuardBadge, Guard (+4 more)

### Community 57 - "makeUacAlerts"
Cohesion: 0.14
Nodes (6): TaskServices, EnumeratedService, ProcessStatus, ServiceConfig, ServiceHandle, ServiceStatus

### Community 58 - "ReconnectProbe"
Cohesion: 0.17
Nodes (3): ReconnectProbe, Check, FrozenLaptop

### Community 59 - "DesktopPower"
Cohesion: 0.23
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.15
Nodes (9): AudioEndpoints, IMMDevice, IMMDeviceCollection, IMMDeviceEnumerator, IPropertyStore, MMDeviceEnumeratorCom, PolicyConfigCom, PropertyKey (+1 more)

### Community 64 - "SavedServerEntry"
Cohesion: 0.08
Nodes (25): AppPreferences, DefaultQuality, Language, Role, Theme, ClientStoreData, Preferences, Servers (+17 more)

### Community 65 - "ReconnectProbe"
Cohesion: 0.11
Nodes (16): إلغاء التثبيت, الأمان, البناء من المصدر, المتطلبات, برايفت ريموت كنترول, تثبيت السيرفر على الكمبيوتر, تثبيت واقتران جهاز جديد, دخول ويندوز من الموبايل (اختياري) (+8 more)

### Community 68 - "DeviceIdentity"
Cohesion: 0.09
Nodes (17): 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`), 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code), 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`), 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`), 5. Tests & Report, Owner's Goal (2026-12-28), PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service, Requirements (+9 more)

### Community 69 - "system_io"
Cohesion: 0.06
Nodes (11): PrivateServer.App, PrivateServer.Core, PrivateServer.Tests, SetupLauncher, WindowsPointerMath, KeyStoreDialog, ViewerAudio, IdentityStartup (+3 more)

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 72 - ".syncPhoneClipboardToLaptop"
Cohesion: 0.31
Nodes (4): ClipboardDelivery, Content, Send, ClipboardDeliveryTest

### Community 73 - "ServerNodeProcess"
Cohesion: 0.15
Nodes (3): Remote, ResponseReader, TimedResponse

### Community 76 - "UacMonitor"
Cohesion: 0.13
Nodes (10): UacMonitor, ConsentProcessInfo, LivePrompt, PromptEvent, at, id, phase, seq (+2 more)

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 82 - "UacAlerts.java"
Cohesion: 0.18
Nodes (12): StreamStats, Reading, Route, DIRECT, RELAY, UNKNOWN, Tone, CAUTION (+4 more)

### Community 84 - ".fingerprintAccepted"
Cohesion: 0.07
Nodes (16): InputLogBudget, Native, AttachedDesktopHandle, AttachedDesktopName, Display, HighResolutionWaiter, Input, InputValue (+8 more)

### Community 85 - "PhoneRelayClient"
Cohesion: 0.11
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 86 - "TextFocus"
Cohesion: 0.08
Nodes (7): Design, Hero, FastScrollBar, RecyclerView.OnScrollListener, Callback, MiniGraphView, Sample

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.18
Nodes (8): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 88 - ".onPlayerError"
Cohesion: 0.18
Nodes (4): DesktopKeyboard, Sink, DesktopKeyboardTest, Recorder

### Community 89 - "Transfers"
Cohesion: 0.07
Nodes (5): DeviceAuth, Paired, ServerTls, X509ExtendedTrustManager, ServerTlsProbe

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 91 - "UacMonitor"
Cohesion: 0.18
Nodes (4): AnswerReceiver, ConfirmAnswer, RestartReceiver, LaptopPoll.Callbacks

### Community 92 - "Task"
Cohesion: 0.10
Nodes (3): PcmHeader, BlockAlign, Program

### Community 93 - "android.content.Context"
Cohesion: 0.18
Nodes (5): TaskPerformance, AdapterDescription, EnumAdapters, GetAdapterDescription, PowerStatus

### Community 94 - "measure-desktop-pointer.mjs"
Cohesion: 0.07
Nodes (41): attachHelper(), answerUacPrompt(), captureLockTransition(), connectSessionHost(), desktopPackets(), empty, makeReader(), openSessionOperation() (+33 more)

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 102 - "measure-desktop-pointer.mjs"
Cohesion: 0.20
Nodes (9): adb(), csc, display, events, host, native(), run, target (+1 more)

### Community 103 - "InvalidInput"
Cohesion: 0.35
Nodes (4): TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 104 - "AdminPipeClient"
Cohesion: 0.14
Nodes (13): Corner, BOTTOM_LEFT, BOTTOM_RIGHT, TOP_LEFT, TOP_RIGHT, Options, Size, LARGE (+5 more)

### Community 108 - "ServerResponse"
Cohesion: 0.08
Nodes (42): createServiceAclProtector(), execute, HELD_FILE, HELD_FILE_WAITS_MS, logConsoleToFile(), makeAudit(), emit(), finishTransfer() (+34 more)

### Community 116 - "Window"
Cohesion: 0.13
Nodes (14): FoldedLine, InfoPanel, RootBorder, StatusDot, StopButton, SubtitleText, TitleText, ViewOnlyButton (+6 more)

### Community 127 - "PreserveSig"
Cohesion: 0.19
Nodes (6): WasapiLoopback, ActivationWaiter, IActivationCallback, IAgileMarker, IAsyncActivation, LoopbackOpener

### Community 129 - "PhoneHostFramesTest.java"
Cohesion: 0.24
Nodes (6): Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll

### Community 130 - ".share"
Cohesion: 0.06
Nodes (58): Restart-PrivateRemoteControl(), Cidrs(), Ip(), Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerCaller(), Assert-ServerPackageSources(), Assert-ServerPath() (+50 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 134 - "HostBridge.RunViewerTransferAsync"
Cohesion: 0.16
Nodes (10): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, DownloadCheckpoint, Id, Version (+2 more)

### Community 135 - ".effectivePosition"
Cohesion: 0.11
Nodes (8): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation

### Community 137 - "PhoneHostService"
Cohesion: 0.15
Nodes (3): PhoneHostService, Capture, Link

### Community 138 - "ServerTlsProbe"
Cohesion: 0.16
Nodes (4): TailnetAlerts, ConfirmSign, DecisionReceiver, LaptopPoll.Callbacks

### Community 140 - ".send"
Cohesion: 0.20
Nodes (9): Android (phone) — what the user sees, Contract: Task Manager + one-tap Windows theme (PRC 2.5.0), Performance, Processes, Rules that apply to every endpoint, Safety return (rollback) for `connection` actions, Services, Startup apps (+1 more)

### Community 142 - "ItemHolder"
Cohesion: 0.10
Nodes (4): Section, GridLayoutManager.SpanSizeLookup, RecyclerView.OnScrollListener, TextWatcher

### Community 146 - "PhoneControlService.java"
Cohesion: 0.26
Nodes (3): TaskRules, Service, ServiceGuards

### Community 147 - ".put"
Cohesion: 0.15
Nodes (5): AppError, InvalidInput, ServerResponse, Progress, Step

### Community 153 - ".close"
Cohesion: 0.25
Nodes (7): Item, BITRATE, CONNECTION, FPS, LATENCY, QUALITY, SKIPPED

### Community 157 - "PointerWindow.SetProcessDpiAwarenessContext"
Cohesion: 0.16
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 161 - "measure-desktop-pointer.mjs"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

### Community 162 - "admin.mjs"
Cohesion: 0.14
Nodes (24): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+16 more)

### Community 172 - "Override"
Cohesion: 0.12
Nodes (3): FastScrollBar.Callback, GestureDetector.SimpleOnGestureListener, android.net.ConnectivityManager.NetworkCallback

### Community 173 - "security.test.mjs"
Cohesion: 0.29
Nodes (8): fixtureScript, freePort(), generateDevice(), loopbackTailscaleRequest(), makeTempEnv(), pair(), signAndSend(), startStrictServer()

### Community 174 - "PhoneMic"
Cohesion: 0.25
Nodes (4): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps

### Community 179 - "fixture"
Cohesion: 0.33
Nodes (7): fixture(), listen(), open(), mockReader(), line(), read(), response()

### Community 180 - "Bitmap"
Cohesion: 0.23
Nodes (8): IDesktopDuplication, DrawCursor, CaptureUpdate, Pending, Unchanged, Updated, TestDuplication, DrawCursor

### Community 182 - "Mode"
Cohesion: 0.50
Nodes (4): Mode, ALWAYS, AUTO, OFF

### Community 185 - "media.mjs"
Cohesion: 0.33
Nodes (10): exec, findFfmpeg(), isFile(), makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode() (+2 more)

### Community 188 - "Mode"
Cohesion: 0.25
Nodes (6): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK

### Community 190 - "fixture"
Cohesion: 0.54
Nodes (8): fixture(), call(), decide(), frame(), open(), register(), request(), stop()

### Community 192 - "fixture.mjs"
Cohesion: 0.70
Nodes (4): clipFile(), PNG_SIG, readMockClip(), writeMockClip()

## Knowledge Gaps
- **177 isolated node(s):** `PASSWORD`, `PATTERN`, `UNLOCK`, `CONFIRM`, `NEW_PASSWORD` (+172 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 724 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **102 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Verified Root Causes` connect `DeviceIdentity` to `ServerResponse`?**
  _High betweenness centrality (0.231) - this node is a cross-community bridge._
- **What connects `PASSWORD`, `PATTERN`, `UNLOCK` to the rest of the system?**
  _177 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.06287363430220573 - nodes in this community are weakly interconnected._
- **Why does `protectLocalState()` connect `ServerResponse` to `makeAuth`, `desktop.mjs`, `DeviceIdentity`?**
  _High betweenness centrality (0.231) - this node is a cross-community bridge._
- **Should `HostBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.13333333333333333 - nodes in this community are weakly interconnected._
- **Why does `SessionService` connect `SessionService` to `Transfers`, `system_io`, `ServerServiceOptions`, `MediaPlaybackActivity.java`, `Native`, `DllImport`, `UacMonitor`, `StopBarFold`, `Task`, `PinnedTlsClient`?**
  _High betweenness centrality (0.145) - this node is a cross-community bridge._
- **Should `ServerServiceOptions` be split into smaller, more focused modules?**
  _Cohesion score 0.11428571428571428 - nodes in this community are weakly interconnected._