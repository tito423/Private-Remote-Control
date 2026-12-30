# Graph Report - wt-prc-tasks-laptop  (2026-12-30)

## Corpus Check
- 208 files · ~249,440 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 30 file(s) not represented in the graph (top: .xml 13, (none) 4, .cmd 4)

## Summary
- 4195 nodes · 12557 edges · 163 communities (79 shown, 84 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 895 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `3d806e0c`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- IntPtr
- android.content.Context
- Remote
- TaskRollback
- Task
- ServerServiceOptions
- app.js
- DesktopActivity
- StopBarWindow
- TaskRollbackPlan
- DesktopHost
- FileListAdapter
- PhoneHostProjection
- failure
- MainWindow
- AppSettings
- .job
- makeFiles
- ReconnectPolicy
- ScreenView
- Program
- org.json.JSONObject
- ReconnectProbe
- PointerProbe.java
- android.net.Uri
- DllImport
- .filePage
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- MainActivity
- MediaPlaybackService
- makeAuth
- WindowsDesktopDecision
- .beginStream
- TaskProcesses
- MediaQueue
- TaskOperations.ChangeService
- TransferProbe
- desktop-session-host.test.mjs
- RemoteDesktopSession
- PhoneHostFramesTest
- desktop.mjs
- IntPtr
- server.test.mjs
- LibFreeRDP
- WasapiLoopback
- Request
- GestureProbe
- Override
- ViewerClipboard
- .init
- IEnumerable
- MediaPlaybackActivity
- TaskServices
- AppLockProbe
- DesktopPower
- AudioEndpoints
- AppLockActivity
- RdpSession
- Callbacks
- SavedServerEntry
- برايفت ريموت كنترول
- UacAlertProbe
- DeviceIdentity
- system_io
- DesktopResume
- ClipboardDelivery
- fixture
- tailnet-lock.mjs
- DesktopPointer
- DateTime
- package.json
- ServerNodeProcess
- .fileMenu
- Override
- DesktopActivity.java
- UacAlerts
- Native
- ManagementTraceWatcher
- android.view.View
- PrivateServer.App.csproj
- DesktopKeyboard
- DeviceAuth
- TwoFinger
- UacMonitor
- tasks.mjs
- TaskPerformance
- Override
- UacPoll
- desktop.mjs
- WindowsTaskChecks
- qr.js
- PatternView
- LaptopPoll
- UIntPtr
- server.mjs
- IPolicyConfig
- .onEvents
- Window
- PreserveSig
- server-service-install-paths.ps1
- PointerMode
- Indicator
- StubAudioClient
- HostBridge.RunViewerTransferAsync
- .prepareCurrentSource
- Response
- PhoneHostService
- android.content.Intent
- ServerTls.java
- JSONObject
- .backgroundWarning
- PromptEvent
- TaskRules
- Contract: Task Manager + one-tap Windows theme (PRC 2.5.0)
- TextWatcher
- WasapiLoopback.TryOpenEndpointLoopback
- .sizeOf
- InvalidInput
- .filePage
- LocalizedActivity
- ServerResponse
- PointerWindow.SetProcessDpiAwarenessContext
- TextFocus
- Private Remote Control LocalSystem service
- fixture.mjs

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 160 edges
2. `DesktopActivity` - 146 edges
3. `MediaPlaybackActivity` - 121 edges
4. `SessionService` - 113 edges
5. `failure()` - 106 edges
6. `HostBridge` - 82 edges
7. `Native` - 77 edges
8. `makeDesktop()` - 67 edges
9. `DesktopHost` - 54 edges
10. `Transfers` - 54 edges

## Surprising Connections (you probably didn't know these)
- `2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code)` --references--> `protectLocalState()`  [INFERRED]
  docs/briefs/PRC-LOCALSYSTEM-SERVICE.md → config.mjs
- `Rules that apply to every endpoint` --references--> `runConsoleOperation()`  [INFERRED]
  docs/briefs/PRC-TASKS-THEME-CONTRACT.md → desktop/desktop.mjs
- `Verified Root Causes` --references--> `protectLocalState()`  [INFERRED]
  docs/briefs/PRC-LOCALSYSTEM-SERVICE.md → config.mjs
- `decideApproval()` --calls--> `failure()`  [EXTRACTED]
  desktop/desktop.mjs → files.mjs
- `pingStream()` --calls--> `failure()`  [EXTRACTED]
  desktop/desktop.mjs → files.mjs

## Import Cycles
- None detected.

## Communities (163 total, 84 thin omitted)

### Community 0 - "IntPtr"
Cohesion: 0.07
Nodes (12): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps, TaskOwner, AppWindow, responding, title (+4 more)

### Community 1 - "android.content.Context"
Cohesion: 0.13
Nodes (5): AppLock, Secret, PASSWORD, PATTERN, DesktopKeys

### Community 3 - "TaskRollback"
Cohesion: 0.13
Nodes (4): TaskRollback, InstallRoot, Ticket, TaskRollbackFiles

### Community 4 - "Task"
Cohesion: 0.13
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 5 - "ServerServiceOptions"
Cohesion: 0.11
Nodes (4): ServerService, ServiceLog, ServerServiceOptions, ServerServiceChecks

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 7 - "DesktopActivity"
Cohesion: 0.08
Nodes (3): DesktopActivity, RemoteChoice, RdpSession.Display

### Community 9 - "TaskRollbackPlan"
Cohesion: 0.12
Nodes (15): ProcessTarget, name, pid, started, TaskRollbackPlan, device, HasHandoff, kill (+7 more)

### Community 10 - "DesktopHost"
Cohesion: 0.07
Nodes (4): DesktopHost, FramedMicrophone, NeedsRelay, TaskOperations

### Community 11 - "FileListAdapter"
Cohesion: 0.07
Nodes (6): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder, Listener, FileThumbnails

### Community 13 - "failure"
Cohesion: 0.10
Nodes (48): describeSessionEnd(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet() (+40 more)

### Community 14 - "MainWindow"
Cohesion: 0.07
Nodes (9): WebView, Window, MainWindow, AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent (+1 more)

### Community 15 - "AppSettings"
Cohesion: 0.08
Nodes (3): AppSettings, Laptop, android.net.ConnectivityManager.NetworkCallback

### Community 18 - "makeFiles"
Cohesion: 0.11
Nodes (52): requestApproval(), allowedKinds, child(), exists(), failure(), inside(), makeFiles(), cacheGet() (+44 more)

### Community 19 - "ReconnectPolicy"
Cohesion: 0.11
Nodes (10): ReconnectPolicy, Action, OPEN_FRESH_STREAM, RELOAD_SCREENS, RESUME_SESSION, STOP_MANUAL, STOP_TERMINAL, Decision (+2 more)

### Community 21 - "Program"
Cohesion: 0.07
Nodes (9): PcmHeader, BlockAlign, Program, PipeStream, CanRead, CanSeek, CanWrite, Length (+1 more)

### Community 22 - "org.json.JSONObject"
Cohesion: 0.12
Nodes (5): AppError, Transfers, Paused, Progress, Step

### Community 25 - "android.net.Uri"
Cohesion: 0.10
Nodes (4): PhoneStorage, SharedPreview, Entry, Stream

### Community 26 - "DllImport"
Cohesion: 0.05
Nodes (21): ServerAdminPipe, SecurityAttributes, SessionService, Operation, Streaming, ActiveConsoleSession, BasicJobLimits, ConsoleUser (+13 more)

### Community 28 - "PinnedTlsClient"
Cohesion: 0.09
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.14
Nodes (25): boundedSize(), isPhoneRelayPath(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate() (+17 more)

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (34): computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode(), ensureServerIdentity() (+26 more)

### Community 34 - "WindowsDesktopDecision"
Cohesion: 0.10
Nodes (4): InputLogBudget, Request, WindowsDesktopDecision, FakeTraceWatcher

### Community 36 - "TaskProcesses"
Cohesion: 0.16
Nodes (5): TaskProcesses, Entry, MemoryCounters, MemoryStatus, ProcessEntry

### Community 38 - "TaskOperations.ChangeService"
Cohesion: 0.24
Nodes (3): TaskOperationException, Input, TaskTheme

### Community 39 - "TransferProbe"
Cohesion: 0.09
Nodes (6): TransferProbe, Check, Condition, PretendLaptop, Bytes, Request

### Community 40 - "desktop-session-host.test.mjs"
Cohesion: 0.10
Nodes (27): eligiblePhone(), isPromptId(), makeUacAlerts(), announce(), answer(), auditViewer(), changed(), control() (+19 more)

### Community 41 - "RemoteDesktopSession"
Cohesion: 0.07
Nodes (13): DesktopControlEvent, DesktopProtocol, DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor (+5 more)

### Community 43 - "desktop.mjs"
Cohesion: 0.05
Nodes (40): cleanEvents(), CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, state, diskCatalog(), execute, readWindowsDisks(), type (+32 more)

### Community 44 - "IntPtr"
Cohesion: 0.12
Nodes (9): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+1 more)

### Community 45 - "server.test.mjs"
Cohesion: 0.18
Nodes (21): credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing() (+13 more)

### Community 47 - "WasapiLoopback"
Cohesion: 0.18
Nodes (6): WasapiLoopback, ActivationWaiter, IActivationCallback, IAgileMarker, IAsyncActivation, LoopbackOpener

### Community 51 - "Override"
Cohesion: 0.17
Nodes (3): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback

### Community 53 - ".init"
Cohesion: 0.24
Nodes (3): AnswerReceiver, ConfirmAnswer, RestartReceiver

### Community 57 - "TaskServices"
Cohesion: 0.14
Nodes (6): TaskServices, EnumeratedService, ProcessStatus, ServiceConfig, ServiceHandle, ServiceStatus

### Community 59 - "DesktopPower"
Cohesion: 0.23
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.15
Nodes (9): AudioEndpoints, IMMDevice, IMMDeviceCollection, IMMDeviceEnumerator, IPropertyStore, MMDeviceEnumeratorCom, PolicyConfigCom, PropertyKey (+1 more)

### Community 61 - "AppLockActivity"
Cohesion: 0.10
Nodes (9): AppLockActivity, BiometricPrompt.AuthenticationCallback, Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK (+1 more)

### Community 64 - "SavedServerEntry"
Cohesion: 0.08
Nodes (22): ClientStore, DirectoryPath, ClientStoreData, Preferences, Servers, SavedServerEntry, CertificateKey, DeviceId (+14 more)

### Community 65 - "برايفت ريموت كنترول"
Cohesion: 0.11
Nodes (16): إلغاء التثبيت, الأمان, البناء من المصدر, المتطلبات, برايفت ريموت كنترول, تثبيت السيرفر على الكمبيوتر, تثبيت واقتران جهاز جديد, دخول ويندوز من الموبايل (اختياري) (+8 more)

### Community 68 - "DeviceIdentity"
Cohesion: 0.07
Nodes (19): 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`), 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code), 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`), 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`), 5. Tests & Report, Owner's Goal (2026-12-28), PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service, Requirements (+11 more)

### Community 69 - "system_io"
Cohesion: 0.05
Nodes (19): PrivateServer.App, PrivateServer.Core, PrivateServer.Tests, SetupLauncher, WindowsPointerMath, Application, App, AppLaunchOptions (+11 more)

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 72 - "ClipboardDelivery"
Cohesion: 0.31
Nodes (4): ClipboardDelivery, Content, Send, ClipboardDeliveryTest

### Community 73 - "fixture"
Cohesion: 0.54
Nodes (8): fixture(), call(), decide(), frame(), open(), register(), request(), stop()

### Community 74 - "tailnet-lock.mjs"
Cohesion: 0.15
Nodes (15): DEFAULT_WAIT_MS, makeLongPoll(), wait(), waitMs(), exec, installedTailscaleBinary(), makeTailnetLock(), notifyIfChanged() (+7 more)

### Community 76 - "DateTime"
Cohesion: 0.24
Nodes (3): StopBarFold, Open, ConsentProcessInfo

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 78 - "ServerNodeProcess"
Cohesion: 0.15
Nodes (9): ServerNodeProcess, BasicLimits, ExitCode, JobLimits, ProcessAttributes, ProcessInfo, SecurityAttributes, StartupInfo (+1 more)

### Community 79 - ".fileMenu"
Cohesion: 0.11
Nodes (4): Get, ArrayAdapter<String>, Use, TailscaleApp

### Community 84 - "Native"
Cohesion: 0.06
Nodes (13): Native, AttachedDesktopHandle, AttachedDesktopName, Display, HighResolutionWaiter, Input, InputValue, KeyboardInput (+5 more)

### Community 86 - "android.view.View"
Cohesion: 0.09
Nodes (6): Design, Hero, Icon, FastScrollBar, RecyclerView.OnScrollListener, Callback

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.18
Nodes (8): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 88 - "DesktopKeyboard"
Cohesion: 0.18
Nodes (4): DesktopKeyboard, Sink, DesktopKeyboardTest, Recorder

### Community 89 - "DeviceAuth"
Cohesion: 0.07
Nodes (5): DeviceAuth, Paired, ServerTls, X509ExtendedTrustManager, ServerTlsProbe

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 91 - "UacMonitor"
Cohesion: 0.15
Nodes (3): UacMonitor, LivePrompt, WatchersHealthy

### Community 92 - "tasks.mjs"
Cohesion: 0.14
Nodes (23): directOperation(), helperResult(), machineWrites, makeTaskRoutes(), run(), errors, isTaskPath(), makeTaskFixture() (+15 more)

### Community 93 - "TaskPerformance"
Cohesion: 0.18
Nodes (5): TaskPerformance, AdapterDescription, EnumAdapters, GetAdapterDescription, PowerStatus

### Community 95 - "UacPoll"
Cohesion: 0.24
Nodes (6): Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll

### Community 96 - "desktop.mjs"
Cohesion: 0.07
Nodes (39): allowedButtons, allowedKeys, CONSOLE_CHANGE_END_REASONS, CONSOLE_CHANGING, attachHelper(), PNG_SIGNATURE, powerActions, REVOKED_END_REASONS (+31 more)

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 103 - "UIntPtr"
Cohesion: 0.35
Nodes (4): TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 108 - "server.mjs"
Cohesion: 0.06
Nodes (60): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+52 more)

### Community 116 - "Window"
Cohesion: 0.13
Nodes (14): FoldedLine, InfoPanel, RootBorder, StatusDot, StopButton, SubtitleText, TitleText, ViewOnlyButton (+6 more)

### Community 127 - "PreserveSig"
Cohesion: 0.20
Nodes (3): IAudioCaptureClient, IAudioClient, MMDeviceEnumeratorCom

### Community 130 - "server-service-install-paths.ps1"
Cohesion: 0.06
Nodes (58): Restart-PrivateRemoteControl(), Cidrs(), Ip(), Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerCaller(), Assert-ServerPackageSources(), Assert-ServerPath() (+50 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 132 - "Indicator"
Cohesion: 0.11
Nodes (8): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation

### Community 134 - "HostBridge.RunViewerTransferAsync"
Cohesion: 0.16
Nodes (10): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, DownloadCheckpoint, Id, Version (+2 more)

### Community 137 - "PhoneHostService"
Cohesion: 0.05
Nodes (7): PhoneControlService, PhoneHostService, Capture, Link, PhoneHostProjection.Listener, PhoneHostSettingsActivity, PhoneRelayClient

### Community 138 - "android.content.Intent"
Cohesion: 0.17
Nodes (4): TailnetAlerts, ConfirmSign, DecisionReceiver, LaptopPoll.Callbacks

### Community 142 - "JSONObject"
Cohesion: 0.10
Nodes (3): FastScrollBar.Callback, FileListAdapter.Listener, GestureDetector.SimpleOnGestureListener

### Community 145 - "PromptEvent"
Cohesion: 0.33
Nodes (6): PromptEvent, at, id, phase, seq, session

### Community 146 - "TaskRules"
Cohesion: 0.24
Nodes (3): TaskRules, Service, ServiceGuards

### Community 147 - "Contract: Task Manager + one-tap Windows theme (PRC 2.5.0)"
Cohesion: 0.20
Nodes (9): Android (phone) — what the user sees, Contract: Task Manager + one-tap Windows theme (PRC 2.5.0), Performance, Processes, Rules that apply to every endpoint, Safety return (rollback) for `connection` actions, Services, Startup apps (+1 more)

### Community 154 - ".filePage"
Cohesion: 0.15
Nodes (3): Section, GridLayoutManager.SpanSizeLookup, RecyclerView.OnScrollListener

### Community 161 - "Private Remote Control LocalSystem service"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

### Community 165 - "fixture.mjs"
Cohesion: 0.70
Nodes (4): clipFile(), PNG_SIG, readMockClip(), writeMockClip()

## Knowledge Gaps
- **140 isolated node(s):** `ShowWithoutActivation`, `CreateParams`, `ShowWithoutActivation`, `CreateParams`, `ShowWithoutActivation` (+135 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 663 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **84 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Verified Root Causes` connect `DeviceIdentity` to `server.mjs`?**
  _High betweenness centrality (0.200) - this node is a cross-community bridge._
- **What connects `ShowWithoutActivation`, `CreateParams`, `ShowWithoutActivation` to the rest of the system?**
  _140 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `IntPtr` be split into smaller, more focused modules?**
  _Cohesion score 0.07138535995160314 - nodes in this community are weakly interconnected._
- **Why does `protectLocalState()` connect `server.mjs` to `desktop.mjs`, `DeviceIdentity`?**
  _High betweenness centrality (0.200) - this node is a cross-community bridge._
- **Should `android.content.Context` be split into smaller, more focused modules?**
  _Cohesion score 0.12513842746400886 - nodes in this community are weakly interconnected._
- **Why does `SessionService` connect `DllImport` to `MediaPlaybackActivity.java`, `WindowsDesktopDecision`, `system_io`, `ServerServiceOptions`, `DesktopHost`, `DateTime`, `IntPtr`, `Program`, `UacMonitor`, `PinnedTlsClient`?**
  _High betweenness centrality (0.180) - this node is a cross-community bridge._
- **Should `Remote` be split into smaller, more focused modules?**
  _Cohesion score 0.11932773109243698 - nodes in this community are weakly interconnected._