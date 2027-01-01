# Graph Report - Private Remote Control - GitHub  (2027-01-01)

## Corpus Check
- 222 files · ~273,986 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 32 file(s) not represented in the graph (top: .xml 16, .cmd 4, (none) 3)

## Summary
- 4773 nodes · 14500 edges · 179 communities (96 shown, 83 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 1068 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `92867047`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- SessionService
- AppLock
- Remote
- ReconnectProbe
- HostBridge
- ServerServiceOptions
- app.js
- DesktopActivity
- TaskRollbackPlan
- DesktopHost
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
- makeFiles
- RemoteDesktopSession
- ServerTls.java
- android.net.Uri
- .show
- .filePage
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- DxgiNative
- MediaPlaybackService
- makeAuth
- Transfers
- .refreshJobs
- TaskManagerActivity
- TransferProbe
- ViewerClipboard
- .beginStream
- desktop.mjs
- ServerNodeProcess
- server.test.mjs
- LibFreeRDP
- TasksApi
- LaptopTools
- GestureProbe
- Override
- MainActivity
- JSONObject
- android.content.Intent
- Override
- MediaPlaybackActivity
- makeUacAlerts
- AppLockProbe
- DesktopPower
- AudioEndpoints
- AppLockActivity
- RdpSession
- Callbacks
- SavedServerEntry
- ReconnectProbe
- GestureProbe
- .createScreen
- DeviceIdentity
- system_io
- DesktopResume
- ClipboardDelivery
- Remote
- LaptopThemeTile
- StreamRegion
- UacMonitor
- package.json
- Func
- TaskRollbackFiles
- .createScreen
- Rectangle
- UacAlerts.java
- UacAlerts
- .fingerprintAccepted
- UacMonitor.CaptureUntilReady
- Design.java
- PrivateServer.App.csproj
- .onPlayerError
- DeviceAuth
- StopBarWindow
- .effectivePosition
- Task
- android.content.Context
- desktop-session-host.test.mjs
- StubAudioClient
- .showPrompt
- MediaQueue
- qr.js
- PatternView
- AdminPipeClient
- IEnumerable
- InvalidInput
- AdminPipeClient
- server.mjs
- ThemeState
- ConsoleUser
- StreamView.Crop
- WasapiLoopback
- PhoneMic
- Request
- .share
- PointerMode
- StopBarWindow
- WindowsDesktopDecision.UacMonitorRecoversWatchersAndPollsSafetyNet
- HostBridge.RunViewerTransferAsync
- .effectivePosition
- Override
- PhoneHostService
- android.content.Intent
- android.app.Instrumentation
- .send
- .uploadJob
- .loadPage
- MediaPlaybackActivity
- StopBarFold
- PhoneControlService.java
- .put
- ManagementTraceWatcher
- ServerAdminPipe
- .showHud
- measure-desktop-pointer.mjs
- .close
- DpapiNative
- fixture
- security.test.mjs
- measure-desktop-pointer.mjs
- tailnet-lock.mjs
- TextFocus
- StartupManager.QueryStatus
- TwoFinger
- TextWatcher
- IntPtr
- Override
- Corner
- .sizeOf
- PointerWindow.SetProcessDpiAwarenessContext
- .backgroundWarning
- desktop.mjs
- DesktopCapture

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

## Communities (179 total, 83 thin omitted)

### Community 0 - "SessionService"
Cohesion: 0.06
Nodes (10): SessionService, Operation, NeedsRelay, Streaming, ActiveConsoleSession, BasicJobLimits, JobLimits, ProcessInformation (+2 more)

### Community 1 - "AppLock"
Cohesion: 0.08
Nodes (5): AppLock, Secret, PASSWORD, PATTERN, DesktopKeys

### Community 2 - "Remote"
Cohesion: 0.11
Nodes (5): SimpleWatcher, TextConsumer, TaskRollbackPanel, Countdown, Rollback

### Community 3 - "ReconnectProbe"
Cohesion: 0.17
Nodes (3): ReconnectProbe, Check, FrozenLaptop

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
Nodes (23): directOperation(), helperResult(), machineWrites, makeTaskRoutes(), run(), errors, makeTaskFixture(), makeTasks() (+15 more)

### Community 9 - "TaskRollbackPlan"
Cohesion: 0.09
Nodes (18): TaskRollback, InstallRoot, ProcessTarget, name, pid, started, Ticket, TaskRollbackPlan (+10 more)

### Community 11 - "FileListAdapter"
Cohesion: 0.07
Nodes (6): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder, Listener, FileThumbnails

### Community 12 - "PhoneHostProjection"
Cohesion: 0.09
Nodes (4): PhoneHostFrames, PhoneHostProjection, Listener, PhoneHostFramesTest

### Community 13 - "failure"
Cohesion: 0.11
Nodes (51): describeSessionEnd(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet() (+43 more)

### Community 14 - "MainWindow"
Cohesion: 0.07
Nodes (9): WebView, Window, MainWindow, AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent (+1 more)

### Community 16 - "UacPrompt"
Cohesion: 0.11
Nodes (9): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+1 more)

### Community 18 - "makeMedia"
Cohesion: 0.33
Nodes (10): exec, findFfmpeg(), isFile(), makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode() (+2 more)

### Community 19 - "AppLock"
Cohesion: 0.16
Nodes (9): ReconnectPolicy, Action, OPEN_FRESH_STREAM, RELOAD_SCREENS, RESUME_SESSION, STOP_MANUAL, STOP_TERMINAL, Decision (+1 more)

### Community 21 - "Task"
Cohesion: 0.28
Nodes (3): TaskOperations, TaskOperationException, Input

### Community 22 - "makeFiles"
Cohesion: 0.12
Nodes (44): allowedKinds, child(), chunkSize, exists(), inside(), makeFiles(), cacheGet(), cacheSet() (+36 more)

### Community 23 - "RemoteDesktopSession"
Cohesion: 0.11
Nodes (11): DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor, OwnerViewOnly, Quality (+3 more)

### Community 24 - "ServerTls.java"
Cohesion: 0.10
Nodes (8): TaskManagerLists, ServiceAdapter, Holder, Listener, StartupAdapter, Holder, Listener, StartupItem

### Community 25 - "android.net.Uri"
Cohesion: 0.07
Nodes (5): PhoneStorage, SharedPreview, Entry, Stream, TailscaleApp

### Community 26 - ".show"
Cohesion: 0.17
Nodes (7): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK, StatsCardOptions

### Community 28 - "PinnedTlsClient"
Cohesion: 0.07
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.16
Nodes (21): boundedSize(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate(), log() (+13 more)

### Community 31 - "DxgiNative"
Cohesion: 0.07
Nodes (17): DxgiCapture, DrawCursor, DxgiNative, Acquire, CopyResource, CreateTexture, Duplicate, Enumerate (+9 more)

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (35): protectPath(), computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode() (+27 more)

### Community 36 - ".refreshJobs"
Cohesion: 0.14
Nodes (5): TaskProcesses, Entry, MemoryCounters, MemoryStatus, ProcessEntry

### Community 39 - "TransferProbe"
Cohesion: 0.09
Nodes (6): TransferProbe, Check, Condition, PretendLaptop, Bytes, Request

### Community 41 - "ViewerClipboard"
Cohesion: 0.14
Nodes (3): ViewerClipboard, DesktopClipboard, DesktopProtocol

### Community 42 - ".beginStream"
Cohesion: 0.11
Nodes (3): SessionEndEvent, PhoneViewer, Failure

### Community 43 - "desktop.mjs"
Cohesion: 0.06
Nodes (39): createServiceAclProtector(), execute, HELD_FILE, HELD_FILE_WAITS_MS, SECRET_PATTERNS, SENSITIVE_KEYS, validOwnerSid(), adminOnlyFfmpeg() (+31 more)

### Community 44 - "ServerNodeProcess"
Cohesion: 0.14
Nodes (9): ServerNodeProcess, BasicLimits, ExitCode, JobLimits, ProcessAttributes, ProcessInfo, SecurityAttributes, StartupInfo (+1 more)

### Community 45 - "server.test.mjs"
Cohesion: 0.18
Nodes (21): credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing() (+13 more)

### Community 47 - "TasksApi"
Cohesion: 0.09
Nodes (16): TasksApi, ActionResult, BatteryInfo, CpuInfo, DiskInfo, GpuInfo, Guard, CONNECTION (+8 more)

### Community 48 - "LaptopTools"
Cohesion: 0.15
Nodes (9): LaptopTools, Keys, ShellCommand, Shell, CMD, POWERSHELL, TERMINAL, OpenWindow (+1 more)

### Community 51 - "Override"
Cohesion: 0.11
Nodes (4): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback, RdpSession.Display

### Community 53 - "JSONObject"
Cohesion: 0.14
Nodes (3): FileListAdapter.Listener, Get, Use

### Community 54 - "android.content.Intent"
Cohesion: 0.13
Nodes (5): ConfirmSign, DecisionReceiver, AnswerReceiver, ConfirmAnswer, RestartReceiver

### Community 55 - "Override"
Cohesion: 0.12
Nodes (7): ProcessListAdapter, HeaderHolder, Listener, ProcessHolder, Row, TaskGuardBadge, ProcessItem

### Community 57 - "makeUacAlerts"
Cohesion: 0.14
Nodes (6): TaskServices, EnumeratedService, ProcessStatus, ServiceConfig, ServiceHandle, ServiceStatus

### Community 59 - "DesktopPower"
Cohesion: 0.23
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.08
Nodes (10): AudioEndpoints, IMMDevice, IMMDeviceCollection, IMMDeviceEnumerator, IPolicyConfig, IPropertyStore, MMDeviceEnumeratorCom, PolicyConfigCom (+2 more)

### Community 61 - "AppLockActivity"
Cohesion: 0.09
Nodes (4): AppLockActivity, BiometricPrompt.AuthenticationCallback, Task, LocalizedActivity

### Community 64 - "SavedServerEntry"
Cohesion: 0.07
Nodes (25): Application, App, AppLaunchOptions, ClientStore, DirectoryPath, ClientStoreData, Preferences, Servers (+17 more)

### Community 65 - "ReconnectProbe"
Cohesion: 0.11
Nodes (16): إلغاء التثبيت, الأمان, البناء من المصدر, المتطلبات, برايفت ريموت كنترول, تثبيت السيرفر على الكمبيوتر, تثبيت واقتران جهاز جديد, دخول ويندوز من الموبايل (اختياري) (+8 more)

### Community 68 - "DeviceIdentity"
Cohesion: 0.08
Nodes (17): 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`), 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code), 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`), 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`), 5. Tests & Report, Owner's Goal (2026-12-28), PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service, Requirements (+9 more)

### Community 69 - "system_io"
Cohesion: 0.06
Nodes (13): PrivateServer.App, PrivateServer.Core, PrivateServer.Tests, SetupLauncher, KeyStoreDialog, ViewerAudio, IdentityStartup, RdpLauncher (+5 more)

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 72 - "ClipboardDelivery"
Cohesion: 0.36
Nodes (4): ClipboardDelivery, Content, Send, ClipboardDeliveryTest

### Community 73 - "Remote"
Cohesion: 0.08
Nodes (4): PhoneRelayClient, Remote, ResponseReader, TimedResponse

### Community 75 - "StreamRegion"
Cohesion: 0.14
Nodes (4): StreamFrame, DesktopPointer, StreamRegion, PointerMath

### Community 76 - "UacMonitor"
Cohesion: 0.18
Nodes (3): UacMonitor, ITraceWatcher, WatchersHealthy

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 81 - "Rectangle"
Cohesion: 0.17
Nodes (5): InputLogBudget, Display, MonitorEnumProc, MonitorInfo, NativeRect

### Community 82 - "UacAlerts.java"
Cohesion: 0.18
Nodes (12): StreamStats, Reading, Route, DIRECT, RELAY, UNKNOWN, Tone, CAUTION (+4 more)

### Community 84 - ".fingerprintAccepted"
Cohesion: 0.08
Nodes (9): Native, AttachedDesktopHandle, AttachedDesktopName, HighResolutionWaiter, Input, InputValue, KeyboardInput, MouseInput (+1 more)

### Community 85 - "UacMonitor.CaptureUntilReady"
Cohesion: 0.18
Nodes (7): LivePrompt, PromptEvent, at, id, phase, seq, session

### Community 86 - "Design.java"
Cohesion: 0.07
Nodes (7): Design, Hero, FastScrollBar, RecyclerView.OnScrollListener, Callback, MiniGraphView, Sample

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.18
Nodes (8): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 88 - ".onPlayerError"
Cohesion: 0.18
Nodes (4): DesktopKeyboard, Sink, DesktopKeyboardTest, Recorder

### Community 89 - "DeviceAuth"
Cohesion: 0.06
Nodes (5): DeviceAuth, Paired, ServerTls, X509ExtendedTrustManager, ServerTlsProbe

### Community 91 - ".effectivePosition"
Cohesion: 0.14
Nodes (3): SeekBar.OnSeekBarChangeListener, GestureDetector.SimpleOnGestureListener, ScaleGestureDetector.SimpleOnScaleGestureListener

### Community 92 - "Task"
Cohesion: 0.06
Nodes (10): DesktopControlEvent, PcmHeader, BlockAlign, Program, PipeStream, CanRead, CanSeek, CanWrite (+2 more)

### Community 93 - "android.content.Context"
Cohesion: 0.19
Nodes (4): TaskPerformance, EnumAdapters, GetAdapterDescription, PowerStatus

### Community 94 - "desktop-session-host.test.mjs"
Cohesion: 0.15
Nodes (23): eligiblePhone(), isPromptId(), makeUacAlerts(), announce(), answer(), auditViewer(), changed(), control() (+15 more)

### Community 96 - ".showPrompt"
Cohesion: 0.18
Nodes (6): Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 103 - "InvalidInput"
Cohesion: 0.27
Nodes (5): AdapterDescription, TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 104 - "AdminPipeClient"
Cohesion: 0.15
Nodes (12): Mode, ALWAYS, AUTO, OFF, Options, Size, LARGE, NORMAL (+4 more)

### Community 108 - "server.mjs"
Cohesion: 0.11
Nodes (30): logConsoleToFile(), makeAudit(), emit(), finishTransfer(), log(), startTransfer(), transfersSnapshot(), updateTransfer() (+22 more)

### Community 115 - "ConsoleUser"
Cohesion: 0.20
Nodes (10): ConsoleUser, None, Other, Owner, Unknown, RelayMode, Full, Refused (+2 more)

### Community 127 - "WasapiLoopback"
Cohesion: 0.10
Nodes (11): WasapiLoopback, ActivationWaiter, IActivationCallback, IAgileMarker, IAsyncActivation, IAudioCaptureClient, IAudioClient, IMMDevice (+3 more)

### Community 128 - "PhoneMic"
Cohesion: 0.27
Nodes (4): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps

### Community 130 - ".share"
Cohesion: 0.06
Nodes (59): Restart-PrivateRemoteControl(), Cidrs(), Ip(), Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerCaller(), Assert-ServerPackageSources(), Assert-ServerPath() (+51 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 132 - "StopBarWindow"
Cohesion: 0.13
Nodes (14): FoldedLine, InfoPanel, RootBorder, StatusDot, StopButton, SubtitleText, TitleText, ViewOnlyButton (+6 more)

### Community 134 - "HostBridge.RunViewerTransferAsync"
Cohesion: 0.16
Nodes (10): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, DownloadCheckpoint, Id, Version (+2 more)

### Community 135 - ".effectivePosition"
Cohesion: 0.11
Nodes (8): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation

### Community 137 - "PhoneHostService"
Cohesion: 0.05
Nodes (7): PhoneControlService, PhoneHostService, Capture, Link, PhoneHostProjection.Listener, PhoneHostSettingsActivity, PhoneHostTrust

### Community 140 - ".send"
Cohesion: 0.20
Nodes (9): Android (phone) — what the user sees, Contract: Task Manager + one-tap Windows theme (PRC 2.5.0), Performance, Processes, Rules that apply to every endpoint, Safety return (rollback) for `connection` actions, Services, Startup apps (+1 more)

### Community 142 - ".loadPage"
Cohesion: 0.13
Nodes (3): Section, GridLayoutManager.SpanSizeLookup, RecyclerView.OnScrollListener

### Community 146 - "PhoneControlService.java"
Cohesion: 0.23
Nodes (3): TaskRules, Service, ServiceGuards

### Community 147 - ".put"
Cohesion: 0.09
Nodes (8): AppError, InvalidInput, ServerResponse, MediaQueue, Transfers, Paused, Progress, Step

### Community 149 - "ServerAdminPipe"
Cohesion: 0.22
Nodes (3): ServerAdminPipe, SecurityAttributes, SecurityAttributes

### Community 152 - "measure-desktop-pointer.mjs"
Cohesion: 0.20
Nodes (9): adb(), csc, display, events, host, native(), run, target (+1 more)

### Community 153 - ".close"
Cohesion: 0.25
Nodes (7): Item, BITRATE, CONNECTION, FPS, LATENCY, QUALITY, SKIPPED

### Community 156 - "fixture"
Cohesion: 0.54
Nodes (8): fixture(), call(), decide(), frame(), open(), register(), request(), stop()

### Community 158 - "security.test.mjs"
Cohesion: 0.29
Nodes (8): fixtureScript, freePort(), generateDevice(), loopbackTailscaleRequest(), makeTempEnv(), pair(), signAndSend(), startStrictServer()

### Community 161 - "measure-desktop-pointer.mjs"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

### Community 162 - "tailnet-lock.mjs"
Cohesion: 0.10
Nodes (28): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+20 more)

### Community 166 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 168 - "IntPtr"
Cohesion: 0.08
Nodes (11): TaskOwner, AppWindow, responding, title, ShellExecuteInfo, WindowCallback, TaskWindows, Entry (+3 more)

### Community 172 - "Override"
Cohesion: 0.08
Nodes (4): FastScrollBar.Callback, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>, android.net.ConnectivityManager.NetworkCallback

### Community 173 - "Corner"
Cohesion: 0.40
Nodes (5): Corner, BOTTOM_LEFT, BOTTOM_RIGHT, TOP_LEFT, TOP_RIGHT

### Community 179 - "desktop.mjs"
Cohesion: 0.04
Nodes (51): startScheduledServer(), allowedButtons, allowedKeys, CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, CONSOLE_CHANGE_END_REASONS, CONSOLE_CHANGING, attachHelper() (+43 more)

### Community 180 - "DesktopCapture"
Cohesion: 0.10
Nodes (13): DesktopCapture, DrawCursor, DesktopDuplicationThread, DrawCursor, IDesktopDuplication, DrawCursor, CaptureUpdate, Pending (+5 more)

## Knowledge Gaps
- **180 isolated node(s):** `Streaming`, `PASSWORD`, `PATTERN`, `ALWAYS`, `AUTO` (+175 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 729 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **83 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Verified Root Causes` connect `DeviceIdentity` to `desktop.mjs`?**
  _High betweenness centrality (0.177) - this node is a cross-community bridge._
- **What connects `Streaming`, `PASSWORD`, `PATTERN` to the rest of the system?**
  _180 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.060835831423029445 - nodes in this community are weakly interconnected._
- **Why does `protectLocalState()` connect `desktop.mjs` to `server.mjs`, `makeAuth`, `DeviceIdentity`?**
  _High betweenness centrality (0.176) - this node is a cross-community bridge._
- **Should `AppLock` be split into smaller, more focused modules?**
  _Cohesion score 0.07966101694915254 - nodes in this community are weakly interconnected._
- **Why does `SessionService` connect `SessionService` to `system_io`, `ServerServiceOptions`, `TaskManagerActivity.java`, `DesktopHost`, `UacMonitor`, `Func`, `Task`, `UacPrompt`, `StopBarFold`, `ConsoleUser`, `UacMonitor.CaptureUntilReady`, `ServerAdminPipe`, `PinnedTlsClient`?**
  _High betweenness centrality (0.116) - this node is a cross-community bridge._
- **Should `Remote` be split into smaller, more focused modules?**
  _Cohesion score 0.11363636363636363 - nodes in this community are weakly interconnected._