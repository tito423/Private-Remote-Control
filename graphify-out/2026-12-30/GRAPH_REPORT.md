# Graph Report - wt-prc-250  (2026-12-30)

## Corpus Check
- 222 files · ~266,365 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 33 file(s) not represented in the graph (top: .xml 16, (none) 4, .cmd 4)

## Summary
- 4671 nodes · 14221 edges · 183 communities (88 shown, 95 thin omitted)
- Extraction: 92% EXTRACTED · 8% INFERRED · 0% AMBIGUOUS · INFERRED: 1077 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `25b5d8f3`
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
- tasks.mjs
- PhoneHostSettingsActivity
- TaskRollbackPlan
- DesktopHost
- FileListAdapter
- PhoneHostProjection
- failure
- MainWindow
- AppSettings
- .askLaptop
- .object
- makeFiles
- ReconnectPolicy
- ScreenView
- TaskProcesses.Change
- org.json.JSONObject
- DpapiNative
- ServerTls.java
- android.net.Uri
- TextWatcher
- .settings
- CancellationToken
- PointerProbe
- makePhoneRelay
- DxgiNative
- android.content.Intent
- makeAuth
- WindowsDesktopDecision
- DesktopActivity
- TaskProcesses
- TaskProcesses.Change
- TransferProbe
- fixture
- Action
- DllImport
- desktop.mjs
- IntPtr
- server.test.mjs
- LibFreeRDP
- WasapiLoopback
- Request
- GestureProbe
- Override
- MainActivity
- JSONObject
- ManagementTraceWatcher
- java.security.cert.X509Certificate
- android.widget.SeekBar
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
- .createScreen
- DeviceIdentity
- system_io
- DesktopResume
- ClipboardDelivery
- fixture
- .object
- DesktopPointer
- makeUacAlerts
- package.json
- ServerNodeProcess
- .sizeOf
- .showHud
- .renderPerformance
- DesktopActivity.java
- UacAlerts
- Native
- IntPtr
- android.view.View
- PrivateServer.App.csproj
- DesktopKeyboard
- DeviceAuth
- TwoFinger
- .localizedContext
- Task
- TaskPerformance
- session-host.mjs
- PhoneControlService
- PhoneControlService
- WindowsTaskChecks
- qr.js
- PatternView
- TaskRollbackFiles
- measure-desktop-pointer.mjs
- UIntPtr
- AdminPipeClient
- server.mjs
- IPolicyConfig
- PipeStream
- Window
- WasapiLoopback
- PhoneHostFramesTest
- server-service-install-paths.ps1
- PointerMode
- StopBarWindow
- StubAudioClient
- HostBridge.RunViewerTransferAsync
- Indicator
- .backgroundWarning
- PhoneHostService
- TailnetAlerts
- makeUacAlerts
- admin.mjs
- .send
- MainActivity
- MediaPlaybackActivity
- Native.TryReadDisplay
- TaskRules
- security.test.mjs
- .createScreen
- TaskRollbackFiles
- .showHud
- DpapiNative
- .close
- LocalizedActivity
- AdminPipeClient
- Override
- UacMonitor.CaptureUntilReady
- Contract: Task Manager + one-tap Windows theme (PRC 2.5.0)
- Private Remote Control LocalSystem service
- admin.mjs
- .beginStream
- IPolicyConfig
- WindowsDesktopDecision.UacMonitorRecoversWatchersAndPollsSafetyNet
- IEnumerable
- PhoneStorage
- security.test.mjs
- MiniGraphView
- DateTime
- WasapiLoopback.TryOpenEndpointLoopback
- Override
- .backgroundWarning
- fixture
- StartupManager.QueryStatus
- Mode

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 167 edges
2. `DesktopActivity` - 152 edges
3. `MediaPlaybackActivity` - 121 edges
4. `SessionService` - 114 edges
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

## Communities (183 total, 95 thin omitted)

### Community 1 - "android.content.Context"
Cohesion: 0.08
Nodes (7): AppLock, Secret, PASSWORD, PATTERN, DesktopKeys, PhoneFiles, PhoneHostTrust

### Community 2 - "Remote"
Cohesion: 0.22
Nodes (3): TaskRollbackPanel, Countdown, Rollback

### Community 3 - "SessionService"
Cohesion: 0.05
Nodes (21): SessionService, Operation, NeedsRelay, Streaming, ActiveConsoleSession, BasicJobLimits, ConsoleUser, None (+13 more)

### Community 4 - "HostBridge"
Cohesion: 0.13
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 5 - "ServerServiceOptions"
Cohesion: 0.11
Nodes (4): ServerService, ServiceLog, ServerServiceOptions, ServerServiceChecks

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 7 - "tasks.mjs"
Cohesion: 0.12
Nodes (25): directOperation(), helperResult(), machineWrites, makeTaskRoutes(), run(), errors, isTaskPath(), makeTaskFixture() (+17 more)

### Community 9 - "TaskRollbackPlan"
Cohesion: 0.09
Nodes (18): TaskRollback, InstallRoot, ProcessTarget, name, pid, started, Ticket, TaskRollbackPlan (+10 more)

### Community 11 - "FileListAdapter"
Cohesion: 0.07
Nodes (6): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder, Listener, FileThumbnails

### Community 12 - "PhoneHostProjection"
Cohesion: 0.07
Nodes (4): PhoneHostFrames, PhoneHostProjection, Listener, PhoneHostFramesTest

### Community 13 - "failure"
Cohesion: 0.11
Nodes (50): describeSessionEnd(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet() (+42 more)

### Community 14 - "MainWindow"
Cohesion: 0.07
Nodes (9): Application, App, AppLaunchOptions, WebView, Window, MainWindow, ClientStore, DirectoryPath (+1 more)

### Community 18 - "makeFiles"
Cohesion: 0.09
Nodes (48): diskCatalog(), execute, readWindowsDisks(), type, allowedKinds, child(), chunkSize, exists() (+40 more)

### Community 19 - "ReconnectPolicy"
Cohesion: 0.15
Nodes (10): ReconnectPolicy, Action, OPEN_FRESH_STREAM, RELOAD_SCREENS, RESUME_SESSION, STOP_MANUAL, STOP_TERMINAL, Decision (+2 more)

### Community 21 - "TaskProcesses.Change"
Cohesion: 0.25
Nodes (3): TaskOperations, TaskOperationException, Input

### Community 22 - "org.json.JSONObject"
Cohesion: 0.12
Nodes (4): Transfers, Paused, Progress, Step

### Community 23 - "DpapiNative"
Cohesion: 0.20
Nodes (3): IAudioCaptureClient, IAudioClient, MMDeviceEnumeratorCom

### Community 24 - "ServerTls.java"
Cohesion: 0.12
Nodes (7): Listener, TaskManagerLists, ServiceAdapter, Holder, Listener, Holder, ServiceItem

### Community 25 - "android.net.Uri"
Cohesion: 0.14
Nodes (3): SharedPreview, Entry, Stream

### Community 28 - "CancellationToken"
Cohesion: 0.07
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.09
Nodes (34): boundedSize(), isPhoneRelayPath(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate() (+26 more)

### Community 31 - "DxgiNative"
Cohesion: 0.04
Nodes (30): DesktopCapture, DrawCursor, DesktopDuplicationThread, DrawCursor, IDesktopDuplication, DrawCursor, TextFocus, CaptureUpdate (+22 more)

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (35): protectPath(), computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode() (+27 more)

### Community 36 - "TaskProcesses"
Cohesion: 0.13
Nodes (5): TaskProcesses, Entry, MemoryCounters, MemoryStatus, ProcessEntry

### Community 39 - "TransferProbe"
Cohesion: 0.09
Nodes (6): TransferProbe, Check, Condition, PretendLaptop, Bytes, Request

### Community 41 - "Action"
Cohesion: 0.11
Nodes (11): DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor, OwnerViewOnly, Quality (+3 more)

### Community 43 - "desktop.mjs"
Cohesion: 0.05
Nodes (43): startScheduledServer(), allowedButtons, allowedKeys, cleanEvents(), CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, CONSOLE_CHANGE_END_REASONS, CONSOLE_CHANGING (+35 more)

### Community 44 - "IntPtr"
Cohesion: 0.05
Nodes (22): VisitWindow, PhoneMic, WaveFormat, WaveHeader, WaveOutCaps, TaskOwner, AppWindow, responding (+14 more)

### Community 45 - "server.test.mjs"
Cohesion: 0.17
Nodes (21): credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing() (+13 more)

### Community 47 - "WasapiLoopback"
Cohesion: 0.14
Nodes (10): TasksApi, BatteryInfo, CpuInfo, DiskInfo, GpuInfo, InstalledApp, MemoryInfo, NetworkInfo (+2 more)

### Community 51 - "Override"
Cohesion: 0.18
Nodes (3): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback

### Community 52 - "MainActivity"
Cohesion: 0.10
Nodes (4): MainActivity, Get, Use, android.net.ConnectivityManager.NetworkCallback

### Community 55 - "java.security.cert.X509Certificate"
Cohesion: 0.10
Nodes (10): ProcessListAdapter, HeaderHolder, ProcessHolder, Row, TaskGuardBadge, Guard, CONNECTION, CRITICAL (+2 more)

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
Cohesion: 0.15
Nodes (9): AudioEndpoints, IMMDevice, IMMDeviceCollection, IMMDeviceEnumerator, IPropertyStore, MMDeviceEnumeratorCom, PolicyConfigCom, PropertyKey (+1 more)

### Community 61 - "AppLockActivity"
Cohesion: 0.10
Nodes (9): AppLockActivity, BiometricPrompt.AuthenticationCallback, Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK (+1 more)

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
Cohesion: 0.06
Nodes (13): PrivateServer.App, PrivateServer.Core, PrivateServer.Tests, SetupLauncher, WindowsPointerMath, ViewerAudio, IdentityStartup, RdpLauncher (+5 more)

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 72 - "ClipboardDelivery"
Cohesion: 0.31
Nodes (4): ClipboardDelivery, Content, Send, ClipboardDeliveryTest

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 78 - "ServerNodeProcess"
Cohesion: 0.15
Nodes (9): ServerNodeProcess, BasicLimits, ExitCode, JobLimits, ProcessAttributes, ProcessInfo, SecurityAttributes, StartupInfo (+1 more)

### Community 82 - "DesktopActivity.java"
Cohesion: 0.18
Nodes (12): StreamStats, Reading, Route, DIRECT, RELAY, UNKNOWN, Tone, CAUTION (+4 more)

### Community 84 - "Native"
Cohesion: 0.07
Nodes (13): InputLogBudget, Native, AttachedDesktopHandle, AttachedDesktopName, Display, HighResolutionWaiter, Input, InputValue (+5 more)

### Community 85 - "IntPtr"
Cohesion: 0.09
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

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
Cohesion: 0.05
Nodes (5): DeviceAuth, Paired, ServerTls, X509ExtendedTrustManager, ServerTlsProbe

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 91 - ".localizedContext"
Cohesion: 0.16
Nodes (3): AnswerReceiver, ConfirmAnswer, RestartReceiver

### Community 92 - "Task"
Cohesion: 0.07
Nodes (7): ViewerClipboard, DesktopClipboard, DesktopControlEvent, DesktopProtocol, PcmHeader, BlockAlign, Program

### Community 93 - "TaskPerformance"
Cohesion: 0.19
Nodes (4): TaskPerformance, EnumAdapters, GetAdapterDescription, PowerStatus

### Community 94 - "session-host.mjs"
Cohesion: 0.09
Nodes (30): attachHelper(), openLockScreen(), answerUacPrompt(), captureLockTransition(), connectSessionHost(), desktopPackets(), empty, makeReader() (+22 more)

### Community 96 - "PhoneControlService"
Cohesion: 0.13
Nodes (3): StartupAdapter, Listener, StartupItem

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 102 - "measure-desktop-pointer.mjs"
Cohesion: 0.12
Nodes (19): exec, findFfmpeg(), isFile(), makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode() (+11 more)

### Community 103 - "UIntPtr"
Cohesion: 0.30
Nodes (5): AdapterDescription, TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 104 - "AdminPipeClient"
Cohesion: 0.14
Nodes (13): Corner, BOTTOM_LEFT, BOTTOM_RIGHT, TOP_LEFT, TOP_RIGHT, Options, Size, LARGE (+5 more)

### Community 108 - "server.mjs"
Cohesion: 0.09
Nodes (42): createServiceAclProtector(), execute, HELD_FILE, HELD_FILE_WAITS_MS, logConsoleToFile(), makeAudit(), emit(), finishTransfer() (+34 more)

### Community 116 - "Window"
Cohesion: 0.13
Nodes (15): KeyStoreDialog, FoldedLine, InfoPanel, RootBorder, StatusDot, StopButton, SubtitleText, TitleText (+7 more)

### Community 127 - "WasapiLoopback"
Cohesion: 0.18
Nodes (6): WasapiLoopback, ActivationWaiter, IActivationCallback, IAgileMarker, IAsyncActivation, LoopbackOpener

### Community 129 - "PhoneHostFramesTest"
Cohesion: 0.15
Nodes (7): Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll, LaptopPoll.Callbacks

### Community 130 - "server-service-install-paths.ps1"
Cohesion: 0.06
Nodes (58): Restart-PrivateRemoteControl(), Cidrs(), Ip(), Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerCaller(), Assert-ServerPackageSources(), Assert-ServerPath() (+50 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 134 - "HostBridge.RunViewerTransferAsync"
Cohesion: 0.16
Nodes (10): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, DownloadCheckpoint, Id, Version (+2 more)

### Community 135 - "Indicator"
Cohesion: 0.10
Nodes (8): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation

### Community 137 - "PhoneHostService"
Cohesion: 0.19
Nodes (3): PhoneHostService, Capture, Link

### Community 138 - "TailnetAlerts"
Cohesion: 0.15
Nodes (4): TailnetAlerts, ConfirmSign, DecisionReceiver, LaptopPoll.Callbacks

### Community 139 - "makeUacAlerts"
Cohesion: 0.16
Nodes (22): eligiblePhone(), isPromptId(), makeUacAlerts(), announce(), answer(), auditViewer(), changed(), control() (+14 more)

### Community 140 - "admin.mjs"
Cohesion: 0.20
Nodes (9): Android (phone) — what the user sees, Contract: Task Manager + one-tap Windows theme (PRC 2.5.0), Performance, Processes, Rules that apply to every endpoint, Safety return (rollback) for `connection` actions, Services, Startup apps (+1 more)

### Community 142 - "MainActivity"
Cohesion: 0.07
Nodes (6): Section, GridLayoutManager.SpanSizeLookup, FastScrollBar.Callback, RecyclerView.OnScrollListener, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>

### Community 146 - "TaskRules"
Cohesion: 0.24
Nodes (3): TaskRules, Service, ServiceGuards

### Community 147 - "security.test.mjs"
Cohesion: 0.29
Nodes (3): AppError, InvalidInput, ServerResponse

### Community 152 - "DpapiNative"
Cohesion: 0.29
Nodes (3): PointerWindow, DpapiNative, DataBlob

### Community 153 - ".close"
Cohesion: 0.25
Nodes (7): Item, BITRATE, CONNECTION, FPS, LATENCY, QUALITY, SKIPPED

### Community 157 - "AdminPipeClient"
Cohesion: 0.21
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 159 - "UacMonitor.CaptureUntilReady"
Cohesion: 0.22
Nodes (7): LivePrompt, PromptEvent, at, id, phase, seq, session

### Community 161 - "Private Remote Control LocalSystem service"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

### Community 162 - "admin.mjs"
Cohesion: 0.26
Nodes (13): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+5 more)

### Community 173 - "security.test.mjs"
Cohesion: 0.29
Nodes (8): fixtureScript, freePort(), generateDevice(), loopbackTailscaleRequest(), makeTempEnv(), pair(), signAndSend(), startStrictServer()

### Community 175 - "DateTime"
Cohesion: 0.29
Nodes (3): StopBarFold, Open, ConsentProcessInfo

### Community 179 - "fixture"
Cohesion: 0.33
Nodes (7): fixture(), listen(), open(), mockReader(), line(), read(), response()

### Community 182 - "Mode"
Cohesion: 0.50
Nodes (4): Mode, ALWAYS, AUTO, OFF

## Knowledge Gaps
- **177 isolated node(s):** `PASSWORD`, `PATTERN`, `TOUCH`, `MOUSE`, `BOTH` (+172 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 725 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **95 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Verified Root Causes` connect `DeviceIdentity` to `server.mjs`?**
  _High betweenness centrality (0.188) - this node is a cross-community bridge._
- **What connects `PASSWORD`, `PATTERN`, `TOUCH` to the rest of the system?**
  _177 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `android.content.Context` be split into smaller, more focused modules?**
  _Cohesion score 0.0847457627118644 - nodes in this community are weakly interconnected._
- **Why does `protectLocalState()` connect `server.mjs` to `makeAuth`, `DeviceIdentity`?**
  _High betweenness centrality (0.187) - this node is a cross-community bridge._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.046379828822576914 - nodes in this community are weakly interconnected._
- **Why does `DeviceIdentity` connect `DeviceIdentity` to `HostBridge`, `system_io`, `MainWindow`, `DpapiNative`, `CancellationToken`?**
  _High betweenness centrality (0.104) - this node is a cross-community bridge._
- **Should `HostBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.13008989952406133 - nodes in this community are weakly interconnected._