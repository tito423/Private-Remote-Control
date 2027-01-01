# Graph Report - wt-prc-health  (2027-01-01)

## Corpus Check
- 235 files · ~280,948 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 33 file(s) not represented in the graph (top: .xml 16, (none) 4, .cmd 4)

## Summary
- 4869 nodes · 14790 edges · 193 communities (94 shown, 99 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 1104 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `3a15a2e5`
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
- TaskManagerActivity.java
- TaskRollbackPlan
- DesktopHost
- FileListAdapter
- PhoneHostProjection
- makeDesktop
- DeviceAuth.java
- AppSettings
- UacPrompt
- DesktopActivity
- DesktopActivity.java
- ReconnectPolicy
- ScreenView
- TaskOperationException
- failure
- PinnedTlsClient
- ServiceAdapter
- android.net.Uri
- Mode
- .filePage
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- DxgiNative
- MediaPlaybackService
- makeAuth
- WindowsDesktopDecision
- TaskProcesses
- TransferProbe
- Task
- desktop.mjs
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
- android.content.Intent
- ProcessItem
- SessionService.Serve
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
- .put
- StreamStats
- UacAlerts
- Native
- .pad
- android.graphics.Canvas
- PrivateServer.App.csproj
- DesktopKeyboard
- DeviceAuth
- PhoneControlService
- .onBindViewHolder
- Program
- TaskPerformance
- desktop-session-host.test.mjs
- Request
- Override
- WindowsTaskChecks
- qr.js
- PatternView
- LaptopPoll
- IEnumerable
- UIntPtr
- AppSettings.java
- health-alerts.test.mjs
- .desktop
- PhoneRelayClient
- StreamView.Crop
- WasapiLoopback
- HealthAlerts
- Request
- server-service-install-paths.ps1
- PointerMode
- Window
- PhoneHostFramesTest.java
- HostBridge.RunViewerTransferAsync
- Indicator
- PhoneHostService
- PhoneHostSettingsActivity
- android.content.Intent
- StopBarWindow
- Contract: Task Manager + one-tap Windows theme (PRC 2.5.0)
- android.content.Context
- .explain
- MediaPlaybackActivity
- StubAudioClient
- TaskRules
- Transfers
- FastScrollBar
- ServerService
- Override
- android.graphics.Bitmap
- Item
- TaskManagerActivity
- SessionService.ServeOperation
- PreserveSig
- Override
- PhoneControlService
- FastScrollBar
- Private Remote Control LocalSystem service
- audit.mjs
- StartupManager.QueryStatus
- Request
- .stopHosting
- IntPtr
- Override
- MiniGraphView
- FileThumbnails
- PhoneRelayClient
- LocalizedActivity
- WindowsDesktopDecision.SessionGuardsAndNullInputs
- .backgroundWarning
- fixture
- DesktopCapture
- MiniGraphView
- Laptop Health alerts through Private Remote Control — contract
- Override
- org.json.JSONObject
- Mode
- makeFolderWatcher
- PhoneHostTrust
- .check
- Response
- fixture.mjs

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

## Communities (193 total, 99 thin omitted)

### Community 0 - "SessionService"
Cohesion: 0.11
Nodes (6): SessionService, ActiveConsoleSession, BasicJobLimits, JobLimits, ProcessInformation, StartupInfo

### Community 1 - "AppLock"
Cohesion: 0.16
Nodes (4): AppLock, Secret, PASSWORD, PATTERN

### Community 2 - "TaskRollbackPanel"
Cohesion: 0.20
Nodes (3): TaskRollbackPanel, Countdown, Rollback

### Community 3 - "ReconnectProbe"
Cohesion: 0.17
Nodes (3): ReconnectProbe, Check, FrozenLaptop

### Community 4 - "HostBridge"
Cohesion: 0.14
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 5 - "ServerServiceOptions"
Cohesion: 0.12
Nodes (4): ServerService, ServiceLog, ServerServiceOptions, ServerServiceChecks

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 7 - "tasks.mjs"
Cohesion: 0.08
Nodes (42): watchWindowsSignInPower(), defaultHealthBridge(), directOperation(), helperResult(), machineWrites, makeTaskRoutes(), run(), errors (+34 more)

### Community 9 - "TaskRollbackPlan"
Cohesion: 0.09
Nodes (18): TaskRollback, InstallRoot, ProcessTarget, name, pid, started, Ticket, TaskRollbackPlan (+10 more)

### Community 10 - "DesktopHost"
Cohesion: 0.09
Nodes (3): DesktopHost, FramedMicrophone, InputLogBudget

### Community 11 - "FileListAdapter"
Cohesion: 0.08
Nodes (5): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder, Listener

### Community 13 - "makeDesktop"
Cohesion: 0.07
Nodes (64): describeSessionEnd(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet() (+56 more)

### Community 14 - "DeviceAuth.java"
Cohesion: 0.07
Nodes (6): ShellCommand, Shell, CMD, POWERSHELL, TERMINAL, ShellCommandCheck

### Community 16 - "UacPrompt"
Cohesion: 0.12
Nodes (9): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+1 more)

### Community 17 - "DesktopActivity"
Cohesion: 0.07
Nodes (4): DesktopActivity, RemoteChoice, SessionEndEvent, RdpSession.Display

### Community 18 - "DesktopActivity.java"
Cohesion: 0.07
Nodes (3): AppError, InvalidInput, ServerResponse

### Community 19 - "ReconnectPolicy"
Cohesion: 0.15
Nodes (10): ReconnectPolicy, Action, OPEN_FRESH_STREAM, RELOAD_SCREENS, RESUME_SESSION, STOP_MANUAL, STOP_TERMINAL, Decision (+2 more)

### Community 21 - "TaskOperationException"
Cohesion: 0.26
Nodes (4): NeedsRelay, TaskOperations, TaskOperationException, Input

### Community 22 - "failure"
Cohesion: 0.09
Nodes (66): credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing() (+58 more)

### Community 23 - "PinnedTlsClient"
Cohesion: 0.10
Nodes (11): ViewerClipboard, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor, OwnerViewOnly, Quality (+3 more)

### Community 24 - "ServiceAdapter"
Cohesion: 0.10
Nodes (9): TaskManagerLists, ServiceAdapter, Holder, Listener, StartupAdapter, Holder, Listener, ServiceItem (+1 more)

### Community 25 - "android.net.Uri"
Cohesion: 0.07
Nodes (4): PhoneStorage, SharedPreview, Entry, Stream

### Community 28 - "PinnedTlsClient"
Cohesion: 0.08
Nodes (13): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent, PinnedTlsClient, BaseUri, DeviceId (+5 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.22
Nodes (21): boundedSize(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate(), log() (+13 more)

### Community 31 - "DxgiNative"
Cohesion: 0.05
Nodes (18): DxgiCapture, DrawCursor, DxgiNative, Acquire, CopyResource, CreateTexture, Duplicate, Enumerate (+10 more)

### Community 33 - "makeAuth"
Cohesion: 0.17
Nodes (31): computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode(), ensureServerIdentity() (+23 more)

### Community 36 - "TaskProcesses"
Cohesion: 0.13
Nodes (5): TaskProcesses, Entry, MemoryCounters, MemoryStatus, ProcessEntry

### Community 39 - "TransferProbe"
Cohesion: 0.24
Nodes (3): TransferProbe, Condition, PretendLaptop

### Community 41 - "Task"
Cohesion: 0.10
Nodes (3): DesktopControlEvent, PairingResult, DesktopFrameEvent

### Community 43 - "desktop.mjs"
Cohesion: 0.03
Nodes (71): makePairingCode(), startScheduledServer(), allowedButtons, allowedKeys, cleanEvents(), CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, CONSOLE_CHANGE_END_REASONS (+63 more)

### Community 44 - "ServerNodeProcess"
Cohesion: 0.15
Nodes (9): ServerNodeProcess, BasicLimits, ExitCode, JobLimits, ProcessAttributes, ProcessInfo, SecurityAttributes, StartupInfo (+1 more)

### Community 45 - "link-drive.mjs"
Cohesion: 0.22
Nodes (7): authorize, browser, challenge, destination, server, state, verifier

### Community 47 - "TasksApi"
Cohesion: 0.11
Nodes (11): TasksApi, ActionResult, BatteryInfo, CpuInfo, DiskInfo, GpuInfo, InstalledApp, MemoryInfo (+3 more)

### Community 48 - "LaptopTools"
Cohesion: 0.27
Nodes (3): LaptopTools, Keys, OpenWindow

### Community 52 - "MainActivity"
Cohesion: 0.10
Nodes (3): MainActivity, Get, android.net.ConnectivityManager.NetworkCallback

### Community 54 - "android.content.Intent"
Cohesion: 0.15
Nodes (5): ActionReceiver, ConfirmCommand, AnswerReceiver, ConfirmAnswer, RestartReceiver

### Community 55 - "ProcessItem"
Cohesion: 0.11
Nodes (10): ProcessListAdapter, HeaderHolder, Listener, ProcessHolder, Row, Guard, CONNECTION, CRITICAL (+2 more)

### Community 57 - "TaskServices"
Cohesion: 0.14
Nodes (6): TaskServices, EnumeratedService, ProcessStatus, ServiceConfig, ServiceHandle, ServiceStatus

### Community 59 - "DesktopPower"
Cohesion: 0.23
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.08
Nodes (10): AudioEndpoints, IMMDevice, IMMDeviceCollection, IMMDeviceEnumerator, IPolicyConfig, IPropertyStore, MMDeviceEnumeratorCom, PolicyConfigCom (+2 more)

### Community 61 - "AppLockActivity"
Cohesion: 0.14
Nodes (3): AppLockActivity, BiometricPrompt.AuthenticationCallback, Task

### Community 64 - ".toast"
Cohesion: 0.04
Nodes (29): Application, App, AppLaunchOptions, WebView, Window, MainWindow, ClientStore, DirectoryPath (+21 more)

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

### Community 73 - "Remote"
Cohesion: 0.09
Nodes (3): Remote, ResponseReader, TimedResponse

### Community 75 - "StreamRegion"
Cohesion: 0.13
Nodes (4): StreamFrame, DesktopPointer, StreamRegion, PointerMath

### Community 76 - "UacMonitor"
Cohesion: 0.09
Nodes (11): UacMonitor, ConsentProcessInfo, LivePrompt, PromptEvent, at, id, phase, seq (+3 more)

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 78 - "health-alerts.mjs"
Cohesion: 0.14
Nodes (26): check(), COMMAND_BODY_KEYS, DISABLED, idTime(), InvalidAlert, isBridgeSubdirectory(), isPlainObject(), isText() (+18 more)

### Community 82 - "StreamStats"
Cohesion: 0.18
Nodes (12): StreamStats, Reading, Route, DIRECT, RELAY, UNKNOWN, Tone, CAUTION (+4 more)

### Community 83 - "UacAlerts"
Cohesion: 0.12
Nodes (3): ConnectivityManager.NetworkCallback, UacAlerts, ConnectivityManager.NetworkCallback

### Community 84 - "Native"
Cohesion: 0.08
Nodes (13): Native, AttachedDesktopHandle, AttachedDesktopName, Display, HighResolutionWaiter, Input, InputValue, KeyboardInput (+5 more)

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
Cohesion: 0.05
Nodes (5): DeviceAuth, Paired, ServerTls, X509ExtendedTrustManager, ServerTlsProbe

### Community 91 - ".onBindViewHolder"
Cohesion: 0.10
Nodes (4): SeekBar.OnSeekBarChangeListener, GestureDetector.SimpleOnGestureListener, View.OnTouchListener, SeekBar.OnSeekBarChangeListener

### Community 92 - "Program"
Cohesion: 0.05
Nodes (13): DesktopClipboard, DesktopProtocol, PcmHeader, BlockAlign, IdentityStartup, RdpLauncher, Program, PipeStream (+5 more)

### Community 93 - "TaskPerformance"
Cohesion: 0.18
Nodes (5): TaskPerformance, AdapterDescription, EnumAdapters, GetAdapterDescription, PowerStatus

### Community 94 - "desktop-session-host.test.mjs"
Cohesion: 0.11
Nodes (26): eligiblePhone(), isPromptId(), makeUacAlerts(), announce(), answer(), auditViewer(), changed(), control() (+18 more)

### Community 96 - "Override"
Cohesion: 0.14
Nodes (7): Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll, LaptopPoll.Callbacks

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 103 - "UIntPtr"
Cohesion: 0.35
Nodes (4): TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 104 - "AppSettings.java"
Cohesion: 0.15
Nodes (12): Mode, ALWAYS, AUTO, OFF, Options, Size, LARGE, NORMAL (+4 more)

### Community 108 - "health-alerts.test.mjs"
Cohesion: 0.15
Nodes (16): makeAudit(), emit(), finishTransfer(), startTransfer(), transfersSnapshot(), updateTransfer(), HEALTH_COMMANDS, adminRequest() (+8 more)

### Community 115 - "PhoneRelayClient"
Cohesion: 0.20
Nodes (10): ConsoleUser, None, Other, Owner, Unknown, RelayMode, Full, Refused (+2 more)

### Community 127 - "WasapiLoopback"
Cohesion: 0.09
Nodes (11): WasapiLoopback, ActivationWaiter, IActivationCallback, IAgileMarker, IAsyncActivation, IAudioCaptureClient, IAudioClient, IMMDevice (+3 more)

### Community 130 - "server-service-install-paths.ps1"
Cohesion: 0.06
Nodes (59): Restart-PrivateRemoteControl(), Cidrs(), Ip(), Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerCaller(), Assert-ServerPackageSources(), Assert-ServerPath() (+51 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 132 - "Window"
Cohesion: 0.12
Nodes (15): KeyStoreDialog, FoldedLine, InfoPanel, RootBorder, StatusDot, StopButton, SubtitleText, TitleText (+7 more)

### Community 134 - "HostBridge.RunViewerTransferAsync"
Cohesion: 0.16
Nodes (10): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, DownloadCheckpoint, Id, Version (+2 more)

### Community 135 - "Indicator"
Cohesion: 0.11
Nodes (8): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation

### Community 138 - "android.content.Intent"
Cohesion: 0.17
Nodes (4): TailnetAlerts, ConfirmSign, DecisionReceiver, LaptopPoll.Callbacks

### Community 140 - "Contract: Task Manager + one-tap Windows theme (PRC 2.5.0)"
Cohesion: 0.20
Nodes (9): Android (phone) — what the user sees, Contract: Task Manager + one-tap Windows theme (PRC 2.5.0), Performance, Processes, Rules that apply to every endpoint, Safety return (rollback) for `connection` actions, Services, Startup apps (+1 more)

### Community 142 - ".explain"
Cohesion: 0.11
Nodes (3): Section, RecyclerView.OnScrollListener, TextWatcher

### Community 146 - "TaskRules"
Cohesion: 0.25
Nodes (3): TaskRules, Service, ServiceGuards

### Community 153 - "Item"
Cohesion: 0.25
Nodes (7): Item, BITRATE, CONNECTION, FPS, LATENCY, QUALITY, SKIPPED

### Community 156 - "PreserveSig"
Cohesion: 0.54
Nodes (8): fixture(), call(), decide(), frame(), open(), register(), request(), stop()

### Community 159 - "FastScrollBar"
Cohesion: 0.23
Nodes (3): FastScrollBar, RecyclerView.OnScrollListener, Callback

### Community 161 - "Private Remote Control LocalSystem service"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

### Community 162 - "audit.mjs"
Cohesion: 0.07
Nodes (48): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+40 more)

### Community 166 - "Request"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 168 - "IntPtr"
Cohesion: 0.05
Nodes (18): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps, TaskOwner, AppWindow, responding, title (+10 more)

### Community 172 - "Override"
Cohesion: 0.12
Nodes (4): GridLayoutManager.SpanSizeLookup, FastScrollBar.Callback, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>

### Community 173 - "MiniGraphView"
Cohesion: 0.40
Nodes (5): Corner, BOTTOM_LEFT, BOTTOM_RIGHT, TOP_LEFT, TOP_RIGHT

### Community 179 - "fixture"
Cohesion: 0.33
Nodes (7): fixture(), listen(), open(), mockReader(), line(), read(), response()

### Community 180 - "DesktopCapture"
Cohesion: 0.10
Nodes (13): DesktopCapture, DrawCursor, DesktopDuplicationThread, DrawCursor, IDesktopDuplication, DrawCursor, TextFocus, CaptureUpdate (+5 more)

### Community 182 - "Laptop Health alerts through Private Remote Control — contract"
Cohesion: 0.29
Nodes (6): 1. The bridge folder (on the laptop), 2. PRC server (Node), 3. PRC Android app, Alert file `alerts\<id>.json` (UTF-8, at most 16 KB), Command file `commands\<id>.json`, Laptop Health alerts through Private Remote Control — contract

### Community 185 - "Mode"
Cohesion: 0.25
Nodes (6): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK

### Community 186 - "makeFolderWatcher"
Cohesion: 0.70
Nodes (5): makeFolderWatcher(), closeWatch(), refresh(), start(), stop()

### Community 190 - "fixture.mjs"
Cohesion: 0.70
Nodes (4): clipFile(), PNG_SIG, readMockClip(), writeMockClip()

## Knowledge Gaps
- **180 isolated node(s):** `LOCKED`, `OPEN_ONLY`, `BUTTONS`, `PICTURE`, `net10.0-windows` (+175 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 742 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **99 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `UacAlerts` connect `UacAlerts` to `HealthAlerts`, `Override`, `UacAlerts.java`, `android.content.Intent`, `AppSettings`, `android.content.Intent`, `Laptop Health alerts through Private Remote Control — contract`?**
  _High betweenness centrality (0.134) - this node is a cross-community bridge._
- **What connects `LOCKED`, `OPEN_ONLY`, `BUTTONS` to the rest of the system?**
  _180 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.11207729468599034 - nodes in this community are weakly interconnected._
- **Why does `waitMs()` connect `desktop-session-host.test.mjs` to `Laptop Health alerts through Private Remote Control — contract`, `tasks.mjs`?**
  _High betweenness centrality (0.127) - this node is a cross-community bridge._
- **Should `HostBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.13636363636363635 - nodes in this community are weakly interconnected._
- **Should `ServerServiceOptions` be split into smaller, more focused modules?**
  _Cohesion score 0.11942959001782531 - nodes in this community are weakly interconnected._
- **Should `app.js` be split into smaller, more focused modules?**
  _Cohesion score 0.11736237144585603 - nodes in this community are weakly interconnected._