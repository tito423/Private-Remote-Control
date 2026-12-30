# Graph Report - wt-prc-250  (2026-12-30)

## Corpus Check
- 211 files · ~251,677 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 30 file(s) not represented in the graph (top: .xml 13, (none) 4, .cmd 4)

## Summary
- 4278 nodes · 12803 edges · 169 communities (83 shown, 86 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 933 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `3a05461f`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- AppLockProbe
- android.content.Context
- Remote
- SessionService
- HostBridge
- ServerServiceOptions
- app.js
- DesktopActivity
- PhoneHostSettingsActivity
- TaskRollbackPlan
- DesktopHost
- FileListAdapter
- PhoneHostProjection
- failure
- MainWindow
- AppSettings
- TaskOwner
- makeFiles
- ReconnectPolicy
- ScreenView
- Task
- org.json.JSONObject
- DpapiNative
- ServerTls.java
- android.net.Uri
- .filePage
- .settings
- CancellationToken
- PointerProbe
- makePhoneRelay
- DxgiNative
- android.content.Intent
- makeAuth
- WindowsDesktopDecision
- .beginStream
- TaskProcesses
- DeviceAuth.java
- TaskProcesses.Change
- TransferProbe
- fixture
- Action
- DllImport
- desktop.mjs
- UacPrompt
- server.test.mjs
- LibFreeRDP
- WasapiLoopback
- Request
- GestureProbe
- Override
- RemoteDesktopSession
- JSONObject
- java.security.cert.X509Certificate
- MediaPlaybackActivity
- TaskServices
- ReconnectProbe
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
- DesktopPointer
- makeUacAlerts
- package.json
- ServerNodeProcess
- .menu
- Override
- DesktopActivity.java
- UacAlerts
- Native
- IntPtr
- android.view.View
- PrivateServer.App.csproj
- DesktopKeyboard
- DeviceAuth
- TwoFinger
- UacMonitor
- tasks.mjs
- TaskPerformance
- measure-desktop-pointer.mjs
- DesktopCapture
- PhoneControlService
- WindowsTaskChecks
- qr.js
- PatternView
- TaskRollbackFiles
- UIntPtr
- AdminPipeClient
- server.mjs
- IPolicyConfig
- PipeStream
- Window
- PreserveSig
- PhoneHostFramesTest
- server-service-install-paths.ps1
- PointerMode
- Indicator
- StubAudioClient
- HostBridge.RunViewerTransferAsync
- .effectivePosition
- .backgroundWarning
- PhoneHostService
- TailnetAlerts
- StopBarWindow
- admin.mjs
- MainActivity
- ServerAdminPipe
- PhoneRelayClient
- Native.TryReadDisplay
- TaskRules
- security.test.mjs
- DesktopKeys
- ServerTlsProbe
- .showControls
- LocalizedActivity
- .uploadJob
- PointerWindow.SetProcessDpiAwarenessContext
- makeMedia
- Contract: Task Manager + one-tap Windows theme (PRC 2.5.0)
- Private Remote Control LocalSystem service
- Mode
- TextFocus
- WasapiLoopback.TryOpenEndpointLoopback
- tailnet-lock.mjs
- fixture.mjs

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 160 edges
2. `DesktopActivity` - 146 edges
3. `MediaPlaybackActivity` - 121 edges
4. `SessionService` - 114 edges
5. `failure()` - 106 edges
6. `HostBridge` - 82 edges
7. `Native` - 77 edges
8. `makeDesktop()` - 67 edges
9. `DesktopHost` - 55 edges
10. `Transfers` - 54 edges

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

## Communities (169 total, 86 thin omitted)

### Community 1 - "android.content.Context"
Cohesion: 0.17
Nodes (4): AppLock, Secret, PASSWORD, PATTERN

### Community 2 - "Remote"
Cohesion: 0.09
Nodes (3): LaptopPoll, Callbacks, Remote

### Community 3 - "SessionService"
Cohesion: 0.06
Nodes (17): SessionService, Operation, NeedsRelay, Streaming, ActiveConsoleSession, ConsoleUser, None, Other (+9 more)

### Community 4 - "HostBridge"
Cohesion: 0.13
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 5 - "ServerServiceOptions"
Cohesion: 0.10
Nodes (4): ServerService, ServiceLog, ServerServiceOptions, ServerServiceChecks

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 9 - "TaskRollbackPlan"
Cohesion: 0.09
Nodes (18): TaskRollback, InstallRoot, ProcessTarget, name, pid, started, Ticket, TaskRollbackPlan (+10 more)

### Community 11 - "FileListAdapter"
Cohesion: 0.06
Nodes (7): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder, Listener, FileThumbnails, LruCache<String, Bitmap>

### Community 13 - "failure"
Cohesion: 0.11
Nodes (50): describeSessionEnd(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet() (+42 more)

### Community 14 - "MainWindow"
Cohesion: 0.07
Nodes (9): Application, App, AppLaunchOptions, WebView, Window, MainWindow, ClientStore, DirectoryPath (+1 more)

### Community 15 - "AppSettings"
Cohesion: 0.09
Nodes (3): AppSettings, Laptop, android.net.ConnectivityManager.NetworkCallback

### Community 17 - "TaskOwner"
Cohesion: 0.11
Nodes (7): TaskOwner, AppWindow, responding, title, ShellExecuteInfo, StartupItem, WindowCallback

### Community 18 - "makeFiles"
Cohesion: 0.13
Nodes (41): diskCatalog(), allowedKinds, child(), exists(), inside(), makeFiles(), cacheGet(), cacheSet() (+33 more)

### Community 19 - "ReconnectPolicy"
Cohesion: 0.15
Nodes (10): ReconnectPolicy, Action, OPEN_FRESH_STREAM, RELOAD_SCREENS, RESUME_SESSION, STOP_MANUAL, STOP_TERMINAL, Decision (+2 more)

### Community 21 - "Task"
Cohesion: 0.10
Nodes (3): PcmHeader, BlockAlign, Program

### Community 22 - "org.json.JSONObject"
Cohesion: 0.09
Nodes (8): AppError, InvalidInput, ServerResponse, MediaQueue, Transfers, Paused, Progress, Step

### Community 25 - "android.net.Uri"
Cohesion: 0.07
Nodes (5): PhoneStorage, SharedPreview, Entry, Stream, TailscaleApp

### Community 26 - ".filePage"
Cohesion: 0.10
Nodes (5): Section, GridLayoutManager.SpanSizeLookup, FastScrollBar.Callback, RecyclerView.OnScrollListener, TextWatcher

### Community 28 - "CancellationToken"
Cohesion: 0.08
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.11
Nodes (26): boundedSize(), isPhoneRelayPath(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate() (+18 more)

### Community 31 - "DxgiNative"
Cohesion: 0.07
Nodes (15): DxgiCapture, DrawCursor, DxgiNative, Acquire, CopyResource, CreateTexture, Duplicate, Enumerate (+7 more)

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (35): protectPath(), computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode() (+27 more)

### Community 36 - "TaskProcesses"
Cohesion: 0.14
Nodes (5): TaskProcesses, Entry, MemoryCounters, MemoryStatus, ProcessEntry

### Community 38 - "TaskProcesses.Change"
Cohesion: 0.29
Nodes (3): TaskOperations, TaskOperationException, Input

### Community 39 - "TransferProbe"
Cohesion: 0.09
Nodes (6): TransferProbe, Check, Condition, PretendLaptop, Bytes, Request

### Community 40 - "fixture"
Cohesion: 0.33
Nodes (7): fixture(), listen(), open(), mockReader(), line(), read(), response()

### Community 42 - "DllImport"
Cohesion: 0.17
Nodes (3): BasicJobLimits, JobLimits, StartupInfo

### Community 43 - "desktop.mjs"
Cohesion: 0.04
Nodes (62): startScheduledServer(), allowedButtons, allowedKeys, cleanEvents(), CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, CONSOLE_CHANGE_END_REASONS, CONSOLE_CHANGING (+54 more)

### Community 44 - "UacPrompt"
Cohesion: 0.12
Nodes (9): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+1 more)

### Community 45 - "server.test.mjs"
Cohesion: 0.14
Nodes (24): credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing() (+16 more)

### Community 47 - "WasapiLoopback"
Cohesion: 0.18
Nodes (6): WasapiLoopback, ActivationWaiter, IActivationCallback, IAgileMarker, IAsyncActivation, LoopbackOpener

### Community 51 - "Override"
Cohesion: 0.11
Nodes (4): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback, RdpSession.Display

### Community 52 - "RemoteDesktopSession"
Cohesion: 0.08
Nodes (13): ViewerClipboard, DesktopClipboard, DesktopProtocol, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor (+5 more)

### Community 57 - "TaskServices"
Cohesion: 0.14
Nodes (6): TaskServices, EnumeratedService, ProcessStatus, ServiceConfig, ServiceHandle, ServiceStatus

### Community 58 - "ReconnectProbe"
Cohesion: 0.17
Nodes (3): ReconnectProbe, Check, FrozenLaptop

### Community 59 - "DesktopPower"
Cohesion: 0.23
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.14
Nodes (9): AudioEndpoints, IMMDevice, IMMDeviceCollection, IMMDeviceEnumerator, IPropertyStore, MMDeviceEnumeratorCom, PolicyConfigCom, PropertyKey (+1 more)

### Community 61 - "AppLockActivity"
Cohesion: 0.12
Nodes (3): AppLockActivity, BiometricPrompt.AuthenticationCallback, Task

### Community 64 - "SavedServerEntry"
Cohesion: 0.10
Nodes (20): ClientStoreData, Preferences, Servers, SavedServerEntry, CertificateKey, DeviceId, Favorite, Host (+12 more)

### Community 65 - "برايفت ريموت كنترول"
Cohesion: 0.11
Nodes (16): إلغاء التثبيت, الأمان, البناء من المصدر, المتطلبات, برايفت ريموت كنترول, تثبيت السيرفر على الكمبيوتر, تثبيت واقتران جهاز جديد, دخول ويندوز من الموبايل (اختياري) (+8 more)

### Community 68 - "DeviceIdentity"
Cohesion: 0.08
Nodes (17): 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`), 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code), 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`), 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`), 5. Tests & Report, Owner's Goal (2026-12-28), PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service, Requirements (+9 more)

### Community 69 - "system_io"
Cohesion: 0.05
Nodes (15): PrivateServer.App, PrivateServer.Core, PrivateServer.Tests, SetupLauncher, WindowsPointerMath, ViewerAudio, IdentityStartup, RdpLauncher (+7 more)

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 72 - "ClipboardDelivery"
Cohesion: 0.36
Nodes (4): ClipboardDelivery, Content, Send, ClipboardDeliveryTest

### Community 73 - "fixture"
Cohesion: 0.54
Nodes (8): fixture(), call(), decide(), frame(), open(), register(), request(), stop()

### Community 76 - "makeUacAlerts"
Cohesion: 0.15
Nodes (23): eligiblePhone(), isPromptId(), makeUacAlerts(), announce(), answer(), auditViewer(), changed(), control() (+15 more)

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 78 - "ServerNodeProcess"
Cohesion: 0.15
Nodes (9): ServerNodeProcess, BasicLimits, ExitCode, JobLimits, ProcessAttributes, ProcessInfo, SecurityAttributes, StartupInfo (+1 more)

### Community 83 - "UacAlerts"
Cohesion: 0.07
Nodes (12): UacAlerts, AnswerReceiver, ConfirmAnswer, RestartReceiver, Stage, BUTTONS, LOCKED, OPEN_ONLY (+4 more)

### Community 84 - "Native"
Cohesion: 0.08
Nodes (10): InputLogBudget, Native, AttachedDesktopHandle, AttachedDesktopName, HighResolutionWaiter, Input, InputValue, KeyboardInput (+2 more)

### Community 85 - "IntPtr"
Cohesion: 0.10
Nodes (7): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps, ProcessInformation, ViewerWindowInput, HookProc

### Community 86 - "android.view.View"
Cohesion: 0.08
Nodes (6): Design, Hero, Icon, FastScrollBar, RecyclerView.OnScrollListener, Callback

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.18
Nodes (8): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 88 - "DesktopKeyboard"
Cohesion: 0.18
Nodes (4): DesktopKeyboard, Sink, DesktopKeyboardTest, Recorder

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 91 - "UacMonitor"
Cohesion: 0.07
Nodes (14): StopBarFold, Open, UacMonitor, ConsentProcessInfo, ITraceWatcher, LivePrompt, ManagementTraceWatcher, PromptEvent (+6 more)

### Community 92 - "tasks.mjs"
Cohesion: 0.14
Nodes (23): directOperation(), helperResult(), machineWrites, makeTaskRoutes(), run(), errors, isTaskPath(), makeTaskFixture() (+15 more)

### Community 93 - "TaskPerformance"
Cohesion: 0.19
Nodes (4): TaskPerformance, EnumAdapters, GetAdapterDescription, PowerStatus

### Community 94 - "measure-desktop-pointer.mjs"
Cohesion: 0.20
Nodes (9): adb(), csc, display, events, host, native(), run, target (+1 more)

### Community 95 - "DesktopCapture"
Cohesion: 0.11
Nodes (14): DesktopCapture, DrawCursor, DesktopDuplicationThread, DrawCursor, IDesktopDuplication, DrawCursor, CaptureUpdate, Pending (+6 more)

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 103 - "UIntPtr"
Cohesion: 0.30
Nodes (5): AdapterDescription, TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 104 - "AdminPipeClient"
Cohesion: 0.16
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 108 - "server.mjs"
Cohesion: 0.08
Nodes (42): createServiceAclProtector(), execute, HELD_FILE, HELD_FILE_WAITS_MS, logConsoleToFile(), makeAudit(), emit(), finishTransfer() (+34 more)

### Community 115 - "PipeStream"
Cohesion: 0.12
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 116 - "Window"
Cohesion: 0.13
Nodes (14): KeyStoreDialog, FoldedLine, InfoPanel, RootBorder, StatusDot, StopButton, SubtitleText, TitleText (+6 more)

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
Cohesion: 0.09
Nodes (9): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation (+1 more)

### Community 134 - "HostBridge.RunViewerTransferAsync"
Cohesion: 0.16
Nodes (10): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, DownloadCheckpoint, Id, Version (+2 more)

### Community 137 - "PhoneHostService"
Cohesion: 0.14
Nodes (4): PhoneHostService, Capture, Link, PhoneHostProjection.Listener

### Community 138 - "TailnetAlerts"
Cohesion: 0.17
Nodes (4): TailnetAlerts, ConfirmSign, DecisionReceiver, LaptopPoll.Callbacks

### Community 140 - "admin.mjs"
Cohesion: 0.26
Nodes (13): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+5 more)

### Community 145 - "Native.TryReadDisplay"
Cohesion: 0.24
Nodes (4): Display, MonitorEnumProc, MonitorInfo, NativeRect

### Community 146 - "TaskRules"
Cohesion: 0.23
Nodes (3): TaskRules, Service, ServiceGuards

### Community 147 - "security.test.mjs"
Cohesion: 0.29
Nodes (8): fixtureScript, freePort(), generateDevice(), loopbackTailscaleRequest(), makeTempEnv(), pair(), signAndSend(), startStrictServer()

### Community 159 - "makeMedia"
Cohesion: 0.52
Nodes (7): makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode(), thumbnail(), withThumbSlot()

### Community 160 - "Contract: Task Manager + one-tap Windows theme (PRC 2.5.0)"
Cohesion: 0.20
Nodes (9): Android (phone) — what the user sees, Contract: Task Manager + one-tap Windows theme (PRC 2.5.0), Performance, Processes, Rules that apply to every endpoint, Safety return (rollback) for `connection` actions, Services, Startup apps (+1 more)

### Community 161 - "Private Remote Control LocalSystem service"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

### Community 162 - "Mode"
Cohesion: 0.33
Nodes (6): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK

### Community 166 - "tailnet-lock.mjs"
Cohesion: 0.15
Nodes (15): DEFAULT_WAIT_MS, makeLongPoll(), wait(), waitMs(), exec, installedTailscaleBinary(), makeTailnetLock(), notifyIfChanged() (+7 more)

### Community 173 - "fixture.mjs"
Cohesion: 0.70
Nodes (4): clipFile(), PNG_SIG, readMockClip(), writeMockClip()

## Knowledge Gaps
- **149 isolated node(s):** `DrawCursor`, `DrawCursor`, `DrawCursor`, `ShowWithoutActivation`, `CreateParams` (+144 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 685 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **86 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Verified Root Causes` connect `DeviceIdentity` to `server.mjs`?**
  _High betweenness centrality (0.204) - this node is a cross-community bridge._
- **What connects `DrawCursor`, `DrawCursor`, `DrawCursor` to the rest of the system?**
  _149 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Remote` be split into smaller, more focused modules?**
  _Cohesion score 0.08687943262411348 - nodes in this community are weakly interconnected._
- **Why does `protectLocalState()` connect `server.mjs` to `makeAuth`, `DeviceIdentity`?**
  _High betweenness centrality (0.204) - this node is a cross-community bridge._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.05958499904816295 - nodes in this community are weakly interconnected._
- **Why does `SessionService` connect `SessionService` to `system_io`, `ServerServiceOptions`, `DllImport`, `ServerAdminPipe`, `IntPtr`, `android.view.View`, `Task`, `UacMonitor`, `CancellationToken`?**
  _High betweenness centrality (0.144) - this node is a cross-community bridge._
- **Should `HostBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.13408521303258145 - nodes in this community are weakly interconnected._