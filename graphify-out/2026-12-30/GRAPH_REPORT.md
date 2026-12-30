# Graph Report - Private Remote Control - GitHub  (2026-12-30)

## Corpus Check
- 221 files · ~271,938 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 32 file(s) not represented in the graph (top: .xml 16, .cmd 4, (none) 3)

## Summary
- 4775 nodes · 14496 edges · 180 communities (96 shown, 84 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 1070 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `a37646b7`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- SessionService
- AppLock
- Remote
- SessionService.ServeOperation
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
- makeMedia
- AppLock
- ScreenView
- Task
- AppLockProbe
- SessionService.Serve
- ServerTls.java
- android.net.Uri
- android.widget.TextView
- .filePage
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- DxgiNative
- MediaPlaybackService
- makeAuth
- Transfers
- .refreshJobs
- DeviceAuth.java
- ManagementTraceWatcher
- TransferProbe
- PhoneHostFramesTest.java
- RemoteDesktopSession
- desktop.mjs
- ServerNodeProcess
- server.test.mjs
- LibFreeRDP
- WasapiLoopback
- LaptopTools
- GestureProbe
- Override
- MainActivity
- JSONObject
- SessionService.RunUac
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
- Remote
- .object
- StreamRegion
- UacMonitor
- package.json
- ViewerClipboard
- PreserveSig
- Override
- UacAlerts.java
- UacAlerts
- .fingerprintAccepted
- PhoneRelayClient
- TextFocus
- PrivateServer.App.csproj
- .onPlayerError
- DeviceAuth
- TwoFinger
- AdminPipeClient
- Task
- android.content.Context
- desktop-session-host.test.mjs
- PointerProbe.java
- .signWithDeviceKey
- MediaQueue
- qr.js
- PatternView
- AdminPipeClient
- .effectivePosition
- InvalidInput
- AdminPipeClient
- ServerResponse
- ThemeState
- media.mjs
- StreamView.Crop
- WasapiLoopback
- PhoneRelayClient
- .share
- PointerMode
- StopBarWindow
- StubAudioClient
- HostBridge.RunViewerTransferAsync
- .effectivePosition
- PointerWindow.SetProcessDpiAwarenessContext
- PhoneHostService
- android.content.Intent
- IPolicyConfig
- .send
- UacMonitor.CaptureUntilReady
- ItemHolder
- Override
- MediaQueue
- PhoneControlService.java
- .put
- MediaPlaybackActivity
- TaskRollback
- .showHud
- ActivationWaiter
- .close
- android.content.BroadcastReceiver
- Response
- measure-desktop-pointer.mjs
- security.test.mjs
- WasapiLoopback.TryOpenEndpointLoopback
- measure-desktop-pointer.mjs
- tailnet-lock.mjs
- .beginStream
- MiniGraphView
- Corner
- TaskOwner
- Override
- PhoneMic
- StopBarFold
- .backgroundWarning
- desktop.mjs
- DesktopCapture
- fixture
- PointerWindow.SetProcessDpiAwarenessContext

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 167 edges
2. `DesktopActivity` - 159 edges
3. `MediaPlaybackActivity` - 121 edges
4. `SessionService` - 113 edges
5. `failure()` - 107 edges
6. `TaskManagerActivity` - 84 edges
7. `HostBridge` - 82 edges
8. `Native` - 79 edges
9. `makeDesktop()` - 67 edges
10. `Remote` - 64 edges

## Surprising Connections (you probably didn't know these)
- `Rules that apply to every endpoint` --references--> `runConsoleOperation()`  [INFERRED]
  docs/briefs/PRC-TASKS-THEME-CONTRACT.md → desktop/desktop.mjs
- `2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code)` --references--> `protectLocalState()`  [INFERRED]
  docs/briefs/PRC-LOCALSYSTEM-SERVICE.md → config.mjs
- `Verified Root Causes` --references--> `protectLocalState()`  [INFERRED]
  docs/briefs/PRC-LOCALSYSTEM-SERVICE.md → config.mjs
- `Restart-PrivateRemoteControl()` --calls--> `Start-ScheduledTask()`  [INFERRED]
  add-shared-folder.ps1 → test/server-service/MigrationChecks.ps1
- `Assert-ServerAccess()` --calls--> `Assert-ServerPath()`  [INFERRED]
  test/server-service/MigrationChecks.ps1 → desktop/server-service-install-paths.ps1

## Import Cycles
- None detected.

## Communities (180 total, 84 thin omitted)

### Community 0 - "SessionService"
Cohesion: 0.13
Nodes (6): SessionService, ActiveConsoleSession, BasicJobLimits, JobLimits, ProcessInformation, StartupInfo

### Community 1 - "AppLock"
Cohesion: 0.10
Nodes (6): AppLock, Secret, PASSWORD, PATTERN, DesktopKeys, PhoneHostTrust

### Community 2 - "Remote"
Cohesion: 0.17
Nodes (3): TaskRollbackPanel, Countdown, Rollback

### Community 3 - "SessionService.ServeOperation"
Cohesion: 0.13
Nodes (3): Operation, NeedsRelay, Streaming

### Community 4 - "HostBridge"
Cohesion: 0.12
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 5 - "ServerServiceOptions"
Cohesion: 0.11
Nodes (4): ServerService, ServiceLog, ServerServiceOptions, ServerServiceChecks

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 7 - "DesktopActivity"
Cohesion: 0.14
Nodes (23): directOperation(), helperResult(), machineWrites, makeTaskRoutes(), run(), errors, makeTaskFixture(), makeTasks() (+15 more)

### Community 9 - "DeviceAuth.java"
Cohesion: 0.13
Nodes (15): ProcessTarget, name, pid, started, TaskRollbackPlan, device, HasHandoff, kill (+7 more)

### Community 11 - "FileListAdapter"
Cohesion: 0.07
Nodes (7): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder, Listener, FileThumbnails, LruCache<String, Bitmap>

### Community 13 - "failure"
Cohesion: 0.07
Nodes (90): describeSessionEnd(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet() (+82 more)

### Community 14 - "MainWindow"
Cohesion: 0.09
Nodes (6): WebView, Window, MainWindow, ClientStore, DirectoryPath, WebView2

### Community 15 - "AppSettings"
Cohesion: 0.07
Nodes (3): AppSettings, Laptop, TailscaleApp

### Community 16 - "UacPrompt"
Cohesion: 0.06
Nodes (14): TaskWindows, Entry, WindowCallback, UacPrompt, LastInput, Snapshot, jpeg, program (+6 more)

### Community 17 - "DesktopActivity"
Cohesion: 0.07
Nodes (3): DesktopActivity, RemoteChoice, RdpSession.Display

### Community 18 - "makeMedia"
Cohesion: 0.52
Nodes (7): makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode(), thumbnail(), withThumbSlot()

### Community 19 - "AppLock"
Cohesion: 0.15
Nodes (10): ReconnectPolicy, Action, OPEN_FRESH_STREAM, RELOAD_SCREENS, RESUME_SESSION, STOP_MANUAL, STOP_TERMINAL, Decision (+2 more)

### Community 21 - "Task"
Cohesion: 0.26
Nodes (3): TaskOperations, TaskOperationException, Input

### Community 23 - "SessionService.Serve"
Cohesion: 0.14
Nodes (10): ConsoleUser, None, Other, Owner, Unknown, RelayMode, Full, Refused (+2 more)

### Community 24 - "ServerTls.java"
Cohesion: 0.10
Nodes (8): TaskManagerLists, ServiceAdapter, Holder, Listener, StartupAdapter, Holder, Listener, ServiceItem

### Community 25 - "android.net.Uri"
Cohesion: 0.09
Nodes (5): PhoneFiles, PhoneStorage, SharedPreview, Entry, Stream

### Community 26 - "android.widget.TextView"
Cohesion: 0.18
Nodes (7): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK, StatsCardOptions

### Community 28 - "PinnedTlsClient"
Cohesion: 0.08
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.15
Nodes (24): boundedSize(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate(), log() (+16 more)

### Community 31 - "DxgiNative"
Cohesion: 0.07
Nodes (17): DxgiCapture, DrawCursor, DxgiNative, Acquire, CopyResource, CreateTexture, Duplicate, Enumerate (+9 more)

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (35): protectPath(), computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode() (+27 more)

### Community 36 - ".refreshJobs"
Cohesion: 0.12
Nodes (5): TaskProcesses, Entry, MemoryCounters, MemoryStatus, ProcessEntry

### Community 38 - "ManagementTraceWatcher"
Cohesion: 0.21
Nodes (3): Icon, TaskGuardBadge, TaskManagerActivity

### Community 39 - "TransferProbe"
Cohesion: 0.09
Nodes (6): TransferProbe, Check, Condition, PretendLaptop, Bytes, Request

### Community 41 - "RemoteDesktopSession"
Cohesion: 0.10
Nodes (11): DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor, OwnerViewOnly, Quality (+3 more)

### Community 43 - "desktop.mjs"
Cohesion: 0.06
Nodes (32): cleanEvents(), clipFile(), PNG_SIG, readMockClip(), writeMockClip(), state, diskCatalog(), execute (+24 more)

### Community 44 - "ServerNodeProcess"
Cohesion: 0.15
Nodes (9): ServerNodeProcess, BasicLimits, ExitCode, JobLimits, ProcessAttributes, ProcessInfo, SecurityAttributes, StartupInfo (+1 more)

### Community 45 - "server.test.mjs"
Cohesion: 0.17
Nodes (20): driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing(), manage() (+12 more)

### Community 47 - "WasapiLoopback"
Cohesion: 0.11
Nodes (10): TasksApi, BatteryInfo, CpuInfo, DiskInfo, GpuInfo, InstalledApp, MemoryInfo, NetworkInfo (+2 more)

### Community 48 - "LaptopTools"
Cohesion: 0.18
Nodes (8): LaptopTools, Keys, ShellCommand, Shell, CMD, POWERSHELL, TERMINAL, OpenWindow

### Community 51 - "Override"
Cohesion: 0.15
Nodes (3): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback

### Community 53 - "JSONObject"
Cohesion: 0.16
Nodes (3): FileListAdapter.Listener, Get, Use

### Community 55 - "Override"
Cohesion: 0.11
Nodes (10): ProcessListAdapter, HeaderHolder, Listener, ProcessHolder, Row, Guard, CONNECTION, CRITICAL (+2 more)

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
Cohesion: 0.16
Nodes (9): AudioEndpoints, IMMDevice, IMMDeviceCollection, IMMDeviceEnumerator, IPropertyStore, MMDeviceEnumeratorCom, PolicyConfigCom, PropertyKey (+1 more)

### Community 61 - "Design"
Cohesion: 0.14
Nodes (3): AppLockActivity, BiometricPrompt.AuthenticationCallback, Task

### Community 64 - "SavedServerEntry"
Cohesion: 0.10
Nodes (20): ClientStoreData, Preferences, Servers, SavedServerEntry, CertificateKey, DeviceId, Favorite, Host (+12 more)

### Community 65 - "ReconnectProbe"
Cohesion: 0.11
Nodes (16): إلغاء التثبيت, الأمان, البناء من المصدر, المتطلبات, برايفت ريموت كنترول, تثبيت السيرفر على الكمبيوتر, تثبيت واقتران جهاز جديد, دخول ويندوز من الموبايل (اختياري) (+8 more)

### Community 68 - "DeviceIdentity"
Cohesion: 0.08
Nodes (17): 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`), 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code), 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`), 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`), 5. Tests & Report, Owner's Goal (2026-12-28), PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service, Requirements (+9 more)

### Community 69 - "system_io"
Cohesion: 0.05
Nodes (17): PrivateServer.App, PrivateServer.Core, PrivateServer.Tests, SetupLauncher, Application, App, AppLaunchOptions, ViewerAudio (+9 more)

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 72 - ".syncPhoneClipboardToLaptop"
Cohesion: 0.36
Nodes (4): ClipboardDelivery, Content, Send, ClipboardDeliveryTest

### Community 73 - "Remote"
Cohesion: 0.13
Nodes (3): Remote, ResponseReader, TimedResponse

### Community 75 - "StreamRegion"
Cohesion: 0.13
Nodes (4): StreamFrame, DesktopPointer, StreamRegion, PointerMath

### Community 76 - "UacMonitor"
Cohesion: 0.07
Nodes (13): UacMonitor, ConsentProcessInfo, ITraceWatcher, LivePrompt, ManagementTraceWatcher, PromptEvent, at, id (+5 more)

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 78 - "ViewerClipboard"
Cohesion: 0.15
Nodes (3): ViewerClipboard, DesktopClipboard, DesktopProtocol

### Community 79 - "PreserveSig"
Cohesion: 0.20
Nodes (3): IAudioCaptureClient, IAudioClient, MMDeviceEnumeratorCom

### Community 82 - "UacAlerts.java"
Cohesion: 0.18
Nodes (12): StreamStats, Reading, Route, DIRECT, RELAY, UNKNOWN, Tone, CAUTION (+4 more)

### Community 83 - "UacAlerts"
Cohesion: 0.08
Nodes (9): UacAlerts, Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll, LaptopPoll.Callbacks (+1 more)

### Community 84 - ".fingerprintAccepted"
Cohesion: 0.06
Nodes (14): InputLogBudget, Native, AttachedDesktopHandle, AttachedDesktopName, Display, HighResolutionWaiter, Input, InputValue (+6 more)

### Community 85 - "PhoneRelayClient"
Cohesion: 0.12
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.18
Nodes (8): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 88 - ".onPlayerError"
Cohesion: 0.18
Nodes (4): DesktopKeyboard, Sink, DesktopKeyboardTest, Recorder

### Community 89 - "DeviceAuth"
Cohesion: 0.06
Nodes (5): DeviceAuth, Paired, ServerTls, X509ExtendedTrustManager, ServerTlsProbe

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 91 - "AdminPipeClient"
Cohesion: 0.19
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 92 - "Task"
Cohesion: 0.09
Nodes (4): DesktopControlEvent, PcmHeader, BlockAlign, Program

### Community 93 - "android.content.Context"
Cohesion: 0.18
Nodes (5): TaskPerformance, AdapterDescription, EnumAdapters, GetAdapterDescription, PowerStatus

### Community 94 - "desktop-session-host.test.mjs"
Cohesion: 0.15
Nodes (23): eligiblePhone(), isPromptId(), makeUacAlerts(), announce(), answer(), auditViewer(), changed(), control() (+15 more)

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 103 - "InvalidInput"
Cohesion: 0.35
Nodes (4): TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 104 - "AdminPipeClient"
Cohesion: 0.15
Nodes (12): Mode, ALWAYS, AUTO, OFF, Options, Size, LARGE, NORMAL (+4 more)

### Community 108 - "ServerResponse"
Cohesion: 0.08
Nodes (47): createServiceAclProtector(), execute, HELD_FILE, HELD_FILE_WAITS_MS, logConsoleToFile(), makeAudit(), emit(), finishTransfer() (+39 more)

### Community 127 - "WasapiLoopback"
Cohesion: 0.19
Nodes (6): WasapiLoopback, ActivationWaiter, IActivationCallback, IAgileMarker, IAsyncActivation, LoopbackOpener

### Community 130 - ".share"
Cohesion: 0.06
Nodes (58): Restart-PrivateRemoteControl(), Cidrs(), Ip(), Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerCaller(), Assert-ServerPackageSources(), Assert-ServerPath() (+50 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 132 - "StopBarWindow"
Cohesion: 0.09
Nodes (16): KeyStoreDialog, FoldedLine, InfoPanel, RootBorder, StatusDot, StopButton, SubtitleText, TitleText (+8 more)

### Community 134 - "HostBridge.RunViewerTransferAsync"
Cohesion: 0.16
Nodes (10): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, DownloadCheckpoint, Id, Version (+2 more)

### Community 135 - ".effectivePosition"
Cohesion: 0.11
Nodes (8): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation

### Community 137 - "PhoneHostService"
Cohesion: 0.06
Nodes (6): PhoneControlService, PhoneHostService, Capture, Link, PhoneHostProjection.Listener, PhoneHostSettingsActivity

### Community 138 - "android.content.Intent"
Cohesion: 0.09
Nodes (7): TailnetAlerts, ConfirmSign, DecisionReceiver, LaptopPoll.Callbacks, AnswerReceiver, ConfirmAnswer, RestartReceiver

### Community 140 - ".send"
Cohesion: 0.20
Nodes (9): Android (phone) — what the user sees, Contract: Task Manager + one-tap Windows theme (PRC 2.5.0), Performance, Processes, Rules that apply to every endpoint, Safety return (rollback) for `connection` actions, Services, Startup apps (+1 more)

### Community 142 - "ItemHolder"
Cohesion: 0.08
Nodes (6): FastScrollBar, RecyclerView.OnScrollListener, Callback, Section, RecyclerView.OnScrollListener, TextWatcher

### Community 146 - "PhoneControlService.java"
Cohesion: 0.23
Nodes (3): TaskRules, Service, ServiceGuards

### Community 147 - ".put"
Cohesion: 0.11
Nodes (7): AppError, InvalidInput, ServerResponse, Transfers, Paused, Progress, Step

### Community 149 - "TaskRollback"
Cohesion: 0.13
Nodes (4): TaskRollback, InstallRoot, Ticket, TaskRollbackFiles

### Community 153 - ".close"
Cohesion: 0.25
Nodes (7): Item, BITRATE, CONNECTION, FPS, LATENCY, QUALITY, SKIPPED

### Community 157 - "measure-desktop-pointer.mjs"
Cohesion: 0.20
Nodes (9): adb(), csc, display, events, host, native(), run, target (+1 more)

### Community 158 - "security.test.mjs"
Cohesion: 0.29
Nodes (8): fixtureScript, freePort(), generateDevice(), loopbackTailscaleRequest(), makeTempEnv(), pair(), signAndSend(), startStrictServer()

### Community 161 - "measure-desktop-pointer.mjs"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

### Community 162 - "tailnet-lock.mjs"
Cohesion: 0.10
Nodes (28): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+20 more)

### Community 167 - "Corner"
Cohesion: 0.40
Nodes (5): Corner, BOTTOM_LEFT, BOTTOM_RIGHT, TOP_LEFT, TOP_RIGHT

### Community 168 - "TaskOwner"
Cohesion: 0.11
Nodes (7): TaskOwner, AppWindow, responding, title, ShellExecuteInfo, StartupItem, WindowCallback

### Community 172 - "Override"
Cohesion: 0.12
Nodes (4): GridLayoutManager.SpanSizeLookup, FastScrollBar.Callback, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>

### Community 174 - "PhoneMic"
Cohesion: 0.24
Nodes (4): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps

### Community 179 - "desktop.mjs"
Cohesion: 0.05
Nodes (44): startScheduledServer(), allowedButtons, allowedKeys, CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, CONSOLE_CHANGE_END_REASONS, CONSOLE_CHANGING, PNG_SIGNATURE (+36 more)

### Community 180 - "DesktopCapture"
Cohesion: 0.09
Nodes (14): DesktopCapture, DrawCursor, DesktopDuplicationThread, DrawCursor, IDesktopDuplication, DrawCursor, TextFocus, CaptureUpdate (+6 more)

### Community 190 - "fixture"
Cohesion: 0.54
Nodes (8): fixture(), call(), decide(), frame(), open(), register(), request(), stop()

## Knowledge Gaps
- **178 isolated node(s):** `TOUCH`, `MOUSE`, `BOTH`, `UNDECIDED`, `PINCH` (+173 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 732 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **84 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Verified Root Causes` connect `DeviceIdentity` to `ServerResponse`?**
  _High betweenness centrality (0.178) - this node is a cross-community bridge._
- **What connects `TOUCH`, `MOUSE`, `BOTH` to the rest of the system?**
  _178 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.12802275960170698 - nodes in this community are weakly interconnected._
- **Why does `protectLocalState()` connect `ServerResponse` to `makeAuth`, `DeviceIdentity`?**
  _High betweenness centrality (0.178) - this node is a cross-community bridge._
- **Should `AppLock` be split into smaller, more focused modules?**
  _Cohesion score 0.1003921568627451 - nodes in this community are weakly interconnected._
- **Why does `SessionService` connect `SessionService` to `Transfers`, `SessionService.ServeOperation`, `system_io`, `ServerServiceOptions`, `PointerWindow.SetProcessDpiAwarenessContext`, `MediaPlaybackActivity.java`, `UacMonitor`, `StopBarFold`, `Task`, `SessionService.RunUac`, `SessionService.Serve`, `PinnedTlsClient`?**
  _High betweenness centrality (0.144) - this node is a cross-community bridge._
- **Should `SessionService.ServeOperation` be split into smaller, more focused modules?**
  _Cohesion score 0.13170731707317074 - nodes in this community are weakly interconnected._