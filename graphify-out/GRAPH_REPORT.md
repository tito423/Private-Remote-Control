# Graph Report - wt-prc-health  (2027-01-01)

## Corpus Check
- 234 files · ~280,634 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 33 file(s) not represented in the graph (top: .xml 16, (none) 4, .cmd 4)

## Summary
- 4867 nodes · 14786 edges · 191 communities (94 shown, 97 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 1102 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `c26f0b3a`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- SessionService
- AppLock
- TaskRollbackPanel
- ReconnectProbe
- HostBridge
- ServerServiceOptions
- app.js
- tasks.mjs
- TaskRollbackPlan
- DesktopHost
- FileListAdapter
- PhoneHostProjection
- makeDesktop
- MainWindow
- AppSettings
- UacPrompt
- DesktopActivity
- SessionService.ServeOperation
- ReconnectPolicy
- ScreenView
- TaskOperationException
- failure
- PinnedTlsClient
- ServiceAdapter
- android.net.Uri
- Mode
- .filePage
- Task
- PointerProbe
- makePhoneRelay
- DxgiNative
- MediaPlaybackService
- makeAuth
- WindowsDesktopDecision
- TaskProcesses
- DesktopActivity.java
- TaskManagerActivity
- TransferProbe
- RemoteDesktopSession
- DeviceAuth.java
- ref_node_path
- ServerNodeProcess
- link-drive.mjs
- LibFreeRDP
- TasksApi
- LaptopTools
- MainActivity.java
- GestureProbe
- Override
- MainActivity
- JSONObject
- HealthAlerts
- ProcessItem
- android.widget.SeekBar
- TaskServices
- PhoneHostSettingsActivity
- DesktopPower
- AudioEndpoints
- AppLockActivity
- RdpSession
- Callbacks
- .toast
- برايفت ريموت كنترول
- UacAlertProbe
- StatsCardView
- DeviceIdentity
- system_io
- DesktopResume
- ClipboardDelivery
- Remote
- .localizedContext
- StreamRegion
- UacMonitor
- package.json
- health-alerts.mjs
- TaskRollbackFiles
- Override
- AppLockProbe
- StreamStats
- UacAlerts
- Native
- PhoneHostFramesTest
- android.graphics.Canvas
- PrivateServer.App.csproj
- DesktopKeyboard
- DeviceAuth
- PhoneControlService
- .onBindViewHolder
- Program
- TaskPerformance
- desktop-session-host.test.mjs
- .stopHosting
- Override
- WindowsTaskChecks
- qr.js
- PatternView
- LaptopPoll
- IEnumerable
- UIntPtr
- AppSettings.java
- server.mjs
- .desktop
- PhoneRelayClient
- StreamView.Crop
- WasapiLoopback
- PhoneMic
- Request
- server-service-install-paths.ps1
- PointerMode
- Window
- .put
- HostBridge.RunViewerTransferAsync
- Indicator
- SessionService.OnStart
- PhoneHostService
- android.content.Intent
- StopBarWindow
- Contract: Task Manager + one-tap Windows theme (PRC 2.5.0)
- android.content.Context
- MediaPlaybackActivity
- StubAudioClient
- TaskRules
- Transfers
- FastScrollBar
- ServerService
- Override
- .runTaskAction
- Item
- LocalizedActivity
- PreserveSig
- .show
- security.test.mjs
- org.json.JSONObject
- IPolicyConfig
- Private Remote Control LocalSystem service
- tailnet-lock.mjs
- PhoneHostTrust
- StartupManager.QueryStatus
- Request
- TextWatcher
- IntPtr
- Override
- MiniGraphView
- WasapiLoopback.TryOpenProcessLoopback
- StopBarFold
- WasapiLoopback.TryOpenEndpointLoopback
- fixture
- .backgroundWarning
- desktop.mjs
- DesktopCapture
- AppError
- Laptop Health alerts through Private Remote Control — contract
- .check
- TwoFinger
- .retrying
- makeFolderWatcher
- RelayMode
- PointerWindow.SetProcessDpiAwarenessContext

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 168 edges
2. `DesktopActivity` - 159 edges
3. `MediaPlaybackActivity` - 121 edges
4. `SessionService` - 113 edges
5. `failure()` - 113 edges
6. `TaskManagerActivity` - 84 edges
7. `HostBridge` - 82 edges
8. `Native` - 79 edges
9. `makeDesktop()` - 67 edges
10. `Remote` - 65 edges

## Surprising Connections (you probably didn't know these)
- `3. PRC Android app` --references--> `UacAlerts`  [INFERRED]
  docs/briefs/HEALTH-ALERTS-CONTRACT.md → android/src/app/privateserver/mobile/UacAlerts.java
- `2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code)` --references--> `protectLocalState()`  [INFERRED]
  docs/briefs/PRC-LOCALSYSTEM-SERVICE.md → config.mjs
- `2. PRC server (Node)` --references--> `waitMs()`  [INFERRED]
  docs/briefs/HEALTH-ALERTS-CONTRACT.md → long-poll.mjs
- `Rules that apply to every endpoint` --references--> `runConsoleOperation()`  [INFERRED]
  docs/briefs/PRC-TASKS-THEME-CONTRACT.md → desktop/desktop.mjs
- `Verified Root Causes` --references--> `protectLocalState()`  [INFERRED]
  docs/briefs/PRC-LOCALSYSTEM-SERVICE.md → config.mjs

## Import Cycles
- None detected.

## Communities (191 total, 97 thin omitted)

### Community 0 - "SessionService"
Cohesion: 0.11
Nodes (11): SessionService, ActiveConsoleSession, BasicJobLimits, ConsoleUser, None, Other, Owner, Unknown (+3 more)

### Community 1 - "AppLock"
Cohesion: 0.16
Nodes (4): AppLock, Secret, PASSWORD, PATTERN

### Community 2 - "TaskRollbackPanel"
Cohesion: 0.18
Nodes (4): TimedResponse, TaskRollbackPanel, Countdown, Rollback

### Community 3 - "ReconnectProbe"
Cohesion: 0.17
Nodes (3): ReconnectProbe, Check, FrozenLaptop

### Community 4 - "HostBridge"
Cohesion: 0.14
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 7 - "tasks.mjs"
Cohesion: 0.12
Nodes (26): directOperation(), helperResult(), machineWrites, makeTaskRoutes(), run(), errors, isTaskPath(), makeTaskFixture() (+18 more)

### Community 9 - "TaskRollbackPlan"
Cohesion: 0.09
Nodes (18): TaskRollback, InstallRoot, ProcessTarget, name, pid, started, Ticket, TaskRollbackPlan (+10 more)

### Community 11 - "FileListAdapter"
Cohesion: 0.11
Nodes (4): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder

### Community 13 - "makeDesktop"
Cohesion: 0.10
Nodes (48): describeSessionEnd(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet() (+40 more)

### Community 14 - "MainWindow"
Cohesion: 0.04
Nodes (29): Application, App, AppLaunchOptions, WebView, Window, MainWindow, ClientStore, DirectoryPath (+21 more)

### Community 16 - "UacPrompt"
Cohesion: 0.12
Nodes (9): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+1 more)

### Community 17 - "DesktopActivity"
Cohesion: 0.07
Nodes (4): DesktopActivity, RemoteChoice, SessionEndEvent, RdpSession.Display

### Community 18 - "SessionService.ServeOperation"
Cohesion: 0.14
Nodes (3): Operation, NeedsRelay, Streaming

### Community 19 - "ReconnectPolicy"
Cohesion: 0.15
Nodes (10): ReconnectPolicy, Action, OPEN_FRESH_STREAM, RELOAD_SCREENS, RESUME_SESSION, STOP_MANUAL, STOP_TERMINAL, Decision (+2 more)

### Community 21 - "TaskOperationException"
Cohesion: 0.28
Nodes (3): TaskOperations, TaskOperationException, Input

### Community 22 - "failure"
Cohesion: 0.10
Nodes (55): requestApproval(), allowedKinds, child(), exists(), failure(), inside(), makeFiles(), cacheGet() (+47 more)

### Community 23 - "PinnedTlsClient"
Cohesion: 0.08
Nodes (13): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent, PinnedTlsClient, BaseUri, DeviceId (+5 more)

### Community 24 - "ServiceAdapter"
Cohesion: 0.09
Nodes (8): TaskManagerLists, ServiceAdapter, Holder, Listener, StartupAdapter, Holder, Listener, StartupItem

### Community 25 - "android.net.Uri"
Cohesion: 0.06
Nodes (5): PhoneStorage, SharedPreview, Entry, Stream, TailscaleApp

### Community 26 - "Mode"
Cohesion: 0.25
Nodes (6): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK

### Community 28 - "Task"
Cohesion: 0.10
Nodes (3): DesktopControlEvent, PairingResult, DesktopFrameEvent

### Community 30 - "makePhoneRelay"
Cohesion: 0.11
Nodes (26): boundedSize(), isPhoneRelayPath(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate() (+18 more)

### Community 31 - "DxgiNative"
Cohesion: 0.07
Nodes (15): DxgiCapture, DrawCursor, DxgiNative, Acquire, CopyResource, CreateTexture, Duplicate, Enumerate (+7 more)

### Community 33 - "makeAuth"
Cohesion: 0.09
Nodes (50): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+42 more)

### Community 34 - "WindowsDesktopDecision"
Cohesion: 0.12
Nodes (3): Request, WindowsDesktopDecision, FakeTraceWatcher

### Community 36 - "TaskProcesses"
Cohesion: 0.14
Nodes (5): TaskProcesses, Entry, MemoryCounters, MemoryStatus, ProcessEntry

### Community 39 - "TransferProbe"
Cohesion: 0.24
Nodes (3): TransferProbe, Condition, PretendLaptop

### Community 41 - "RemoteDesktopSession"
Cohesion: 0.10
Nodes (11): ViewerClipboard, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor, OwnerViewOnly, Quality (+3 more)

### Community 43 - "ref_node_path"
Cohesion: 0.04
Nodes (45): cleanEvents(), watchWindowsSignInPower(), clipFile(), PNG_SIG, readMockClip(), writeMockClip(), diskCatalog(), execute (+37 more)

### Community 44 - "ServerNodeProcess"
Cohesion: 0.14
Nodes (9): ServerNodeProcess, BasicLimits, ExitCode, JobLimits, ProcessAttributes, ProcessInfo, SecurityAttributes, StartupInfo (+1 more)

### Community 45 - "link-drive.mjs"
Cohesion: 0.18
Nodes (21): credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing() (+13 more)

### Community 47 - "TasksApi"
Cohesion: 0.10
Nodes (11): TasksApi, BatteryInfo, CpuInfo, DiskInfo, GpuInfo, InstalledApp, MemoryInfo, NetworkInfo (+3 more)

### Community 48 - "LaptopTools"
Cohesion: 0.17
Nodes (8): LaptopTools, Keys, ShellCommand, Shell, CMD, POWERSHELL, TERMINAL, OpenWindow

### Community 51 - "Override"
Cohesion: 0.17
Nodes (3): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback

### Community 52 - "MainActivity"
Cohesion: 0.08
Nodes (4): Section, MainActivity, GridLayoutManager.SpanSizeLookup, RecyclerView.OnScrollListener

### Community 54 - "HealthAlerts"
Cohesion: 0.14
Nodes (3): HealthAlerts, ConfirmCommand, LaptopPoll.Callbacks

### Community 55 - "ProcessItem"
Cohesion: 0.10
Nodes (11): ProcessListAdapter, HeaderHolder, Listener, ProcessHolder, Row, TaskGuardBadge, Guard, CONNECTION (+3 more)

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
Cohesion: 0.14
Nodes (3): AppLockActivity, BiometricPrompt.AuthenticationCallback, Task

### Community 65 - "برايفت ريموت كنترول"
Cohesion: 0.11
Nodes (16): إلغاء التثبيت, الأمان, البناء من المصدر, المتطلبات, برايفت ريموت كنترول, تثبيت السيرفر على الكمبيوتر, تثبيت واقتران جهاز جديد, دخول ويندوز من الموبايل (اختياري) (+8 more)

### Community 68 - "DeviceIdentity"
Cohesion: 0.07
Nodes (17): 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`), 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code), 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`), 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`), 5. Tests & Report, Owner's Goal (2026-12-28), PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service, Requirements (+9 more)

### Community 69 - "system_io"
Cohesion: 0.06
Nodes (10): PrivateServer.App, PrivateServer.Core, PrivateServer.Tests, SetupLauncher, ViewerAudio, AppPreferences, DefaultQuality, Language (+2 more)

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 72 - "ClipboardDelivery"
Cohesion: 0.36
Nodes (4): ClipboardDelivery, Content, Send, ClipboardDeliveryTest

### Community 75 - "StreamRegion"
Cohesion: 0.11
Nodes (4): StreamFrame, DesktopPointer, StreamRegion, PointerMath

### Community 76 - "UacMonitor"
Cohesion: 0.07
Nodes (12): UacMonitor, ConsentProcessInfo, ITraceWatcher, LivePrompt, ManagementTraceWatcher, PromptEvent, at, id (+4 more)

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 78 - "health-alerts.mjs"
Cohesion: 0.13
Nodes (27): check(), COMMAND_BODY_KEYS, DISABLED, HEALTH_COMMANDS, idTime(), InvalidAlert, isBridgeSubdirectory(), isPlainObject() (+19 more)

### Community 80 - "Override"
Cohesion: 0.09
Nodes (4): FastScrollBar.Callback, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>, android.net.ConnectivityManager.NetworkCallback

### Community 82 - "StreamStats"
Cohesion: 0.17
Nodes (12): StreamStats, Reading, Route, DIRECT, RELAY, UNKNOWN, Tone, CAUTION (+4 more)

### Community 84 - "Native"
Cohesion: 0.06
Nodes (16): InputLogBudget, Native, AttachedDesktopHandle, AttachedDesktopName, Display, HighResolutionWaiter, Input, InputValue (+8 more)

### Community 86 - "android.graphics.Canvas"
Cohesion: 0.17
Nodes (3): Design, Hero, Icon

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.18
Nodes (8): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 88 - "DesktopKeyboard"
Cohesion: 0.18
Nodes (4): DesktopKeyboard, Sink, DesktopKeyboardTest, Recorder

### Community 89 - "DeviceAuth"
Cohesion: 0.06
Nodes (5): DeviceAuth, Paired, ServerTls, X509ExtendedTrustManager, ServerTlsProbe

### Community 91 - ".onBindViewHolder"
Cohesion: 0.12
Nodes (3): Listener, FileThumbnails, LruCache<String, Bitmap>

### Community 92 - "Program"
Cohesion: 0.05
Nodes (13): DesktopClipboard, DesktopProtocol, PcmHeader, BlockAlign, IdentityStartup, RdpLauncher, Program, PipeStream (+5 more)

### Community 93 - "TaskPerformance"
Cohesion: 0.17
Nodes (5): TaskPerformance, AdapterDescription, EnumAdapters, GetAdapterDescription, PowerStatus

### Community 94 - "desktop-session-host.test.mjs"
Cohesion: 0.10
Nodes (26): eligiblePhone(), isPromptId(), makeUacAlerts(), announce(), answer(), auditViewer(), changed(), control() (+18 more)

### Community 96 - "Override"
Cohesion: 0.16
Nodes (7): Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll, LaptopPoll.Callbacks

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 103 - "UIntPtr"
Cohesion: 0.35
Nodes (4): TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 104 - "AppSettings.java"
Cohesion: 0.11
Nodes (17): Corner, BOTTOM_LEFT, BOTTOM_RIGHT, TOP_LEFT, TOP_RIGHT, Mode, ALWAYS, AUTO (+9 more)

### Community 108 - "server.mjs"
Cohesion: 0.06
Nodes (56): createServiceAclProtector(), HELD_FILE, HELD_FILE_WAITS_MS, logConsoleToFile(), makeAudit(), emit(), finishTransfer(), log() (+48 more)

### Community 127 - "WasapiLoopback"
Cohesion: 0.20
Nodes (4): WasapiLoopback, IAudioCaptureClient, LoopbackOpener, MMDeviceEnumeratorCom

### Community 128 - "PhoneMic"
Cohesion: 0.25
Nodes (4): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps

### Community 130 - "server-service-install-paths.ps1"
Cohesion: 0.06
Nodes (58): Restart-PrivateRemoteControl(), Cidrs(), Ip(), Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerCaller(), Assert-ServerPackageSources(), Assert-ServerPath() (+50 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 132 - "Window"
Cohesion: 0.13
Nodes (15): KeyStoreDialog, FoldedLine, InfoPanel, RootBorder, StatusDot, StopButton, SubtitleText, TitleText (+7 more)

### Community 134 - "HostBridge.RunViewerTransferAsync"
Cohesion: 0.16
Nodes (10): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, DownloadCheckpoint, Id, Version (+2 more)

### Community 135 - "Indicator"
Cohesion: 0.11
Nodes (8): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation

### Community 138 - "android.content.Intent"
Cohesion: 0.12
Nodes (7): ActionReceiver, TailnetAlerts, ConfirmSign, DecisionReceiver, LaptopPoll.Callbacks, AnswerReceiver, RestartReceiver

### Community 140 - "Contract: Task Manager + one-tap Windows theme (PRC 2.5.0)"
Cohesion: 0.20
Nodes (9): Android (phone) — what the user sees, Contract: Task Manager + one-tap Windows theme (PRC 2.5.0), Performance, Processes, Rules that apply to every endpoint, Safety return (rollback) for `connection` actions, Services, Startup apps (+1 more)

### Community 143 - "MediaPlaybackActivity"
Cohesion: 0.05
Nodes (4): MediaPlaybackActivity, GestureDetector.SimpleOnGestureListener, ScaleGestureDetector.SimpleOnScaleGestureListener, View.OnTouchListener

### Community 146 - "TaskRules"
Cohesion: 0.27
Nodes (3): TaskRules, Service, ServiceGuards

### Community 148 - "FastScrollBar"
Cohesion: 0.23
Nodes (3): FastScrollBar, RecyclerView.OnScrollListener, Callback

### Community 149 - "ServerService"
Cohesion: 0.13
Nodes (4): ServerAdminPipe, SecurityAttributes, ServerService, ServiceLog

### Community 153 - "Item"
Cohesion: 0.17
Nodes (8): Metric, Item, BITRATE, CONNECTION, FPS, LATENCY, QUALITY, SKIPPED

### Community 158 - "security.test.mjs"
Cohesion: 0.29
Nodes (8): fixtureScript, freePort(), generateDevice(), loopbackTailscaleRequest(), makeTempEnv(), pair(), signAndSend(), startStrictServer()

### Community 161 - "Private Remote Control LocalSystem service"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

### Community 162 - "tailnet-lock.mjs"
Cohesion: 0.16
Nodes (15): DEFAULT_WAIT_MS, makeLongPoll(), wait(), waitMs(), exec, installedTailscaleBinary(), makeTailnetLock(), notifyIfChanged() (+7 more)

### Community 168 - "IntPtr"
Cohesion: 0.07
Nodes (13): TaskOwner, AppWindow, responding, title, ShellExecuteInfo, WindowCallback, TaskWindows, Entry (+5 more)

### Community 174 - "WasapiLoopback.TryOpenProcessLoopback"
Cohesion: 0.33
Nodes (4): ActivationWaiter, IActivationCallback, IAgileMarker, IAsyncActivation

### Community 177 - "fixture"
Cohesion: 0.54
Nodes (8): fixture(), call(), decide(), frame(), open(), register(), request(), stop()

### Community 179 - "desktop.mjs"
Cohesion: 0.10
Nodes (27): allowedButtons, allowedKeys, CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, CONSOLE_CHANGE_END_REASONS, CONSOLE_CHANGING, attachHelper(), PNG_SIGNATURE (+19 more)

### Community 180 - "DesktopCapture"
Cohesion: 0.11
Nodes (13): DesktopCapture, DrawCursor, DesktopDuplicationThread, DrawCursor, IDesktopDuplication, DrawCursor, TextFocus, CaptureUpdate (+5 more)

### Community 181 - "AppError"
Cohesion: 0.29
Nodes (3): AppError, InvalidInput, ServerResponse

### Community 182 - "Laptop Health alerts through Private Remote Control — contract"
Cohesion: 0.29
Nodes (6): 1. The bridge folder (on the laptop), 2. PRC server (Node), 3. PRC Android app, Alert file `alerts\<id>.json` (UTF-8, at most 16 KB), Command file `commands\<id>.json`, Laptop Health alerts through Private Remote Control — contract

### Community 184 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 186 - "makeFolderWatcher"
Cohesion: 0.70
Nodes (5): makeFolderWatcher(), closeWatch(), refresh(), start(), stop()

### Community 187 - "RelayMode"
Cohesion: 0.40
Nodes (5): RelayMode, Full, Refused, Secure, SignIn

## Knowledge Gaps
- **180 isolated node(s):** `LOCKED`, `OPEN_ONLY`, `BUTTONS`, `PICTURE`, `TOUCH` (+175 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 742 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **97 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `SessionService` connect `SessionService` to `WindowsDesktopDecision`, `system_io`, `ServerServiceOptions`, `SessionService.OnStart`, `IntPtr`, `DesktopHost`, `TaskManagerActivity.java`, `UacMonitor`, `StopBarFold`, `SessionService.ServeOperation`, `Native`, `ServerService`, `PinnedTlsClient`, `RelayMode`, `Task`?**
  _High betweenness centrality (0.106) - this node is a cross-community bridge._
- **What connects `LOCKED`, `OPEN_ONLY`, `BUTTONS` to the rest of the system?**
  _180 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.10530612244897959 - nodes in this community are weakly interconnected._
- **Why does `Verified Root Causes` connect `DeviceIdentity` to `server.mjs`?**
  _High betweenness centrality (0.094) - this node is a cross-community bridge._
- **Should `HostBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.13636363636363635 - nodes in this community are weakly interconnected._
- **Why does `protectLocalState()` connect `server.mjs` to `makeAuth`, `DeviceIdentity`?**
  _High betweenness centrality (0.093) - this node is a cross-community bridge._
- **Should `app.js` be split into smaller, more focused modules?**
  _Cohesion score 0.11736237144585603 - nodes in this community are weakly interconnected._