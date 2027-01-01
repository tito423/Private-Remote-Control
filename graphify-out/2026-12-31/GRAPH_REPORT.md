# Graph Report - Private Remote Control - GitHub  (2026-12-31)

## Corpus Check
- 221 files · ~273,516 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 32 file(s) not represented in the graph (top: .xml 16, .cmd 4, (none) 3)

## Summary
- 4771 nodes · 14490 edges · 186 communities (94 shown, 92 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 1064 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `70569f26`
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
- ReconnectProbe
- ConsoleUser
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
- TaskManagerActivity
- TransferProbe
- RemoteDesktopSession
- DesktopActivity.java
- desktop.mjs
- ServerNodeProcess
- server.test.mjs
- LibFreeRDP
- TasksApi
- LaptopTools
- GestureProbe
- Override
- JSONObject
- Override
- MediaPlaybackActivity
- makeUacAlerts
- ViewerWindowInput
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
- java.net.HttpURLConnection
- .object
- StreamRegion
- UacMonitor
- package.json
- ViewerClipboard
- TaskRollbackFiles
- android.content.Intent
- UacAlerts.java
- UacAlerts
- .fingerprintAccepted
- PhoneHostSettingsActivity
- TextFocus
- PrivateServer.App.csproj
- .onPlayerError
- DeviceAuth
- TwoFinger
- .effectivePosition
- Task
- android.content.Context
- desktop-session-host.test.mjs
- Remote
- android.os.Bundle
- MediaQueue
- qr.js
- PatternView
- AdminPipeClient
- IEnumerable
- InvalidInput
- AdminPipeClient
- ServerResponse
- ThemeState
- StreamView.Crop
- WasapiLoopback
- PhoneMic
- Shell
- .share
- PointerMode
- StopBarWindow
- PreserveSig
- HostBridge.RunViewerTransferAsync
- .effectivePosition
- PhoneHostService
- android.content.Intent
- ServerTls.java
- .send
- .uploadJob
- MainActivity
- MediaPlaybackActivity
- MediaQueue
- PhoneControlService.java
- .put
- .attachPlayer
- .getPerformance
- .showHud
- ActivationWaiter
- .close
- AdminPipeClient
- StubAudioClient
- Request
- security.test.mjs
- java.security.cert.X509Certificate
- measure-desktop-pointer.mjs
- measure-desktop-pointer.mjs
- tailnet-lock.mjs
- ServerTlsProbe
- android.content.BroadcastReceiver
- PhoneStorage
- IntPtr
- Override
- WasapiLoopback.TryOpenEndpointLoopback
- StopBarFold
- FileThumbnails
- TextWatcher
- .backgroundWarning
- desktop.mjs
- DesktopCapture
- Map
- OutputDescription
- fixture
- PointerWindow.SetProcessDpiAwarenessContext

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 167 edges
2. `DesktopActivity` - 159 edges
3. `MediaPlaybackActivity` - 121 edges
4. `failure()` - 107 edges
5. `SessionService` - 92 edges
6. `TaskManagerActivity` - 84 edges
7. `HostBridge` - 82 edges
8. `Native` - 79 edges
9. `makeDesktop()` - 67 edges
10. `Remote` - 64 edges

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

## Communities (186 total, 92 thin omitted)

### Community 0 - "SessionService"
Cohesion: 0.06
Nodes (8): SessionService, ActiveConsoleSession, BasicJobLimits, JobLimits, ProcessInformation, Request, SecurityAttributes, StartupInfo

### Community 1 - "AppLock"
Cohesion: 0.10
Nodes (6): AppLock, Secret, PASSWORD, PATTERN, DesktopKeys, TailscaleApp

### Community 2 - "Remote"
Cohesion: 0.23
Nodes (3): TaskRollbackPanel, Countdown, Rollback

### Community 3 - "SessionService.ServeOperation"
Cohesion: 0.20
Nodes (5): ServerAdminPipe, SecurityAttributes, SessionService, Operation, Streaming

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

### Community 10 - "DesktopHost"
Cohesion: 0.14
Nodes (4): DesktopHost, FramedMicrophone, NeedsRelay, TaskOperations

### Community 11 - "FileListAdapter"
Cohesion: 0.10
Nodes (5): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder, Listener

### Community 12 - "PhoneHostProjection"
Cohesion: 0.10
Nodes (4): PhoneHostFrames, PhoneHostProjection, Listener, PhoneHostFramesTest

### Community 13 - "failure"
Cohesion: 0.07
Nodes (90): describeSessionEnd(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet() (+82 more)

### Community 14 - "MainWindow"
Cohesion: 0.07
Nodes (9): Application, App, AppLaunchOptions, WebView, Window, MainWindow, ClientStore, DirectoryPath (+1 more)

### Community 16 - "UacPrompt"
Cohesion: 0.11
Nodes (9): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+1 more)

### Community 18 - "makeMedia"
Cohesion: 0.52
Nodes (7): makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode(), thumbnail(), withThumbSlot()

### Community 19 - "AppLock"
Cohesion: 0.12
Nodes (10): ReconnectPolicy, Action, OPEN_FRESH_STREAM, RELOAD_SCREENS, RESUME_SESSION, STOP_MANUAL, STOP_TERMINAL, Decision (+2 more)

### Community 22 - "ReconnectProbe"
Cohesion: 0.18
Nodes (3): ReconnectProbe, Check, FrozenLaptop

### Community 23 - "ConsoleUser"
Cohesion: 0.20
Nodes (10): ConsoleUser, None, Other, Owner, Unknown, RelayMode, Full, Refused (+2 more)

### Community 24 - "ServerTls.java"
Cohesion: 0.10
Nodes (8): TaskManagerLists, ServiceAdapter, Holder, Listener, StartupAdapter, Holder, Listener, StartupItem

### Community 25 - "android.net.Uri"
Cohesion: 0.16
Nodes (3): SharedPreview, Entry, Stream

### Community 26 - "android.widget.TextView"
Cohesion: 0.16
Nodes (7): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK, StatsCardOptions

### Community 28 - "PinnedTlsClient"
Cohesion: 0.06
Nodes (11): PcmHeader, BlockAlign, PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader (+3 more)

### Community 29 - "PointerProbe"
Cohesion: 0.10
Nodes (3): PhoneControlService, RdpProbe, PointerProbe

### Community 30 - "makePhoneRelay"
Cohesion: 0.15
Nodes (24): boundedSize(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate(), log() (+16 more)

### Community 31 - "DxgiNative"
Cohesion: 0.08
Nodes (14): DxgiCapture, DrawCursor, DxgiNative, Acquire, CopyResource, CreateTexture, Duplicate, Enumerate (+6 more)

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (35): protectPath(), computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode() (+27 more)

### Community 34 - "Transfers"
Cohesion: 0.13
Nodes (3): InputLogBudget, WindowsDesktopDecision, FakeTraceWatcher

### Community 36 - ".refreshJobs"
Cohesion: 0.14
Nodes (5): TaskProcesses, Entry, MemoryCounters, MemoryStatus, ProcessEntry

### Community 38 - "TaskManagerActivity"
Cohesion: 0.08
Nodes (9): Row, TaskManagerActivity, Guard, CONNECTION, CRITICAL, NONE, ProcessItem, ProcessSnapshot (+1 more)

### Community 39 - "TransferProbe"
Cohesion: 0.06
Nodes (8): AppLockProbe, Check, TransferProbe, Check, Condition, PretendLaptop, Bytes, Request

### Community 41 - "RemoteDesktopSession"
Cohesion: 0.08
Nodes (13): DesktopControlEvent, DesktopProtocol, DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor (+5 more)

### Community 43 - "desktop.mjs"
Cohesion: 0.06
Nodes (32): cleanEvents(), clipFile(), PNG_SIG, readMockClip(), writeMockClip(), state, diskCatalog(), execute (+24 more)

### Community 44 - "ServerNodeProcess"
Cohesion: 0.15
Nodes (9): ServerNodeProcess, BasicLimits, ExitCode, JobLimits, ProcessAttributes, ProcessInfo, SecurityAttributes, StartupInfo (+1 more)

### Community 45 - "server.test.mjs"
Cohesion: 0.17
Nodes (20): driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing(), manage() (+12 more)

### Community 47 - "TasksApi"
Cohesion: 0.19
Nodes (4): TimedResponse, TasksApi, ActionResult, InstalledApp

### Community 48 - "LaptopTools"
Cohesion: 0.27
Nodes (3): LaptopTools, Keys, OpenWindow

### Community 51 - "Override"
Cohesion: 0.12
Nodes (4): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback, RdpSession.Display

### Community 53 - "JSONObject"
Cohesion: 0.13
Nodes (3): FileListAdapter.Listener, Get, Use

### Community 55 - "Override"
Cohesion: 0.15
Nodes (5): ProcessListAdapter, HeaderHolder, Listener, ProcessHolder, TaskGuardBadge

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
Cohesion: 0.10
Nodes (20): ClientStoreData, Preferences, Servers, SavedServerEntry, CertificateKey, DeviceId, Favorite, Host (+12 more)

### Community 65 - "ReconnectProbe"
Cohesion: 0.11
Nodes (16): إلغاء التثبيت, الأمان, البناء من المصدر, المتطلبات, برايفت ريموت كنترول, تثبيت السيرفر على الكمبيوتر, تثبيت واقتران جهاز جديد, دخول ويندوز من الموبايل (اختياري) (+8 more)

### Community 68 - "DeviceIdentity"
Cohesion: 0.08
Nodes (17): 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`), 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code), 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`), 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`), 5. Tests & Report, Owner's Goal (2026-12-28), PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service, Requirements (+9 more)

### Community 69 - "system_io"
Cohesion: 0.06
Nodes (14): PrivateServer.App, PrivateServer.Core, PrivateServer.Tests, SetupLauncher, ViewerAudio, IdentityStartup, RdpLauncher, AppPreferences (+6 more)

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 72 - "ClipboardDelivery"
Cohesion: 0.36
Nodes (4): ClipboardDelivery, Content, Send, ClipboardDeliveryTest

### Community 75 - "StreamRegion"
Cohesion: 0.08
Nodes (5): SessionEndEvent, StreamFrame, DesktopPointer, StreamRegion, PointerMath

### Community 76 - "UacMonitor"
Cohesion: 0.08
Nodes (12): UacMonitor, ConsentProcessInfo, ITraceWatcher, LivePrompt, ManagementTraceWatcher, PromptEvent, at, id (+4 more)

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 82 - "UacAlerts.java"
Cohesion: 0.18
Nodes (12): StreamStats, Reading, Route, DIRECT, RELAY, UNKNOWN, Tone, CAUTION (+4 more)

### Community 83 - "UacAlerts"
Cohesion: 0.09
Nodes (9): UacAlerts, Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll, LaptopPoll.Callbacks (+1 more)

### Community 84 - ".fingerprintAccepted"
Cohesion: 0.10
Nodes (13): Native, AttachedDesktopHandle, AttachedDesktopName, Display, HighResolutionWaiter, Input, InputValue, KeyboardInput (+5 more)

### Community 86 - "TextFocus"
Cohesion: 0.09
Nodes (8): Design, Hero, Icon, FastScrollBar, RecyclerView.OnScrollListener, Callback, MiniGraphView, Sample

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.18
Nodes (8): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 88 - ".onPlayerError"
Cohesion: 0.18
Nodes (4): DesktopKeyboard, Sink, DesktopKeyboardTest, Recorder

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 92 - "Task"
Cohesion: 0.06
Nodes (7): Program, PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 93 - "android.content.Context"
Cohesion: 0.19
Nodes (5): TaskPerformance, AdapterDescription, EnumAdapters, GetAdapterDescription, PowerStatus

### Community 94 - "desktop-session-host.test.mjs"
Cohesion: 0.15
Nodes (23): eligiblePhone(), isPromptId(), makeUacAlerts(), announce(), answer(), auditViewer(), changed(), control() (+15 more)

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 103 - "InvalidInput"
Cohesion: 0.30
Nodes (4): TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 104 - "AdminPipeClient"
Cohesion: 0.11
Nodes (17): Corner, BOTTOM_LEFT, BOTTOM_RIGHT, TOP_LEFT, TOP_RIGHT, Mode, ALWAYS, AUTO (+9 more)

### Community 108 - "ServerResponse"
Cohesion: 0.08
Nodes (47): createServiceAclProtector(), execute, HELD_FILE, HELD_FILE_WAITS_MS, logConsoleToFile(), makeAudit(), emit(), finishTransfer() (+39 more)

### Community 127 - "WasapiLoopback"
Cohesion: 0.19
Nodes (6): WasapiLoopback, ActivationWaiter, IActivationCallback, IAgileMarker, IAsyncActivation, LoopbackOpener

### Community 128 - "PhoneMic"
Cohesion: 0.25
Nodes (4): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps

### Community 129 - "Shell"
Cohesion: 0.32
Nodes (5): ShellCommand, Shell, CMD, POWERSHELL, TERMINAL

### Community 130 - ".share"
Cohesion: 0.06
Nodes (58): Restart-PrivateRemoteControl(), Cidrs(), Ip(), Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerCaller(), Assert-ServerPackageSources(), Assert-ServerPath() (+50 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 133 - "PreserveSig"
Cohesion: 0.20
Nodes (3): IAudioCaptureClient, IAudioClient, MMDeviceEnumeratorCom

### Community 134 - "HostBridge.RunViewerTransferAsync"
Cohesion: 0.16
Nodes (10): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, DownloadCheckpoint, Id, Version (+2 more)

### Community 135 - ".effectivePosition"
Cohesion: 0.06
Nodes (22): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation (+14 more)

### Community 137 - "PhoneHostService"
Cohesion: 0.13
Nodes (4): PhoneHostService, Capture, Link, PhoneHostProjection.Listener

### Community 138 - "android.content.Intent"
Cohesion: 0.16
Nodes (4): TailnetAlerts, ConfirmSign, DecisionReceiver, LaptopPoll.Callbacks

### Community 140 - ".send"
Cohesion: 0.20
Nodes (9): Android (phone) — what the user sees, Contract: Task Manager + one-tap Windows theme (PRC 2.5.0), Performance, Processes, Rules that apply to every endpoint, Safety return (rollback) for `connection` actions, Services, Startup apps (+1 more)

### Community 142 - "MainActivity"
Cohesion: 0.07
Nodes (3): Section, MainActivity, GridLayoutManager.SpanSizeLookup

### Community 146 - "PhoneControlService.java"
Cohesion: 0.23
Nodes (3): TaskRules, Service, ServiceGuards

### Community 147 - ".put"
Cohesion: 0.15
Nodes (7): AppError, InvalidInput, ServerResponse, Transfers, Paused, Progress, Step

### Community 149 - ".getPerformance"
Cohesion: 0.21
Nodes (7): BatteryInfo, CpuInfo, DiskInfo, GpuInfo, MemoryInfo, NetworkInfo, PerformanceSnapshot

### Community 153 - ".close"
Cohesion: 0.17
Nodes (8): Metric, Item, BITRATE, CONNECTION, FPS, LATENCY, QUALITY, SKIPPED

### Community 155 - "AdminPipeClient"
Cohesion: 0.21
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 158 - "security.test.mjs"
Cohesion: 0.29
Nodes (8): fixtureScript, freePort(), generateDevice(), loopbackTailscaleRequest(), makeTempEnv(), pair(), signAndSend(), startStrictServer()

### Community 160 - "measure-desktop-pointer.mjs"
Cohesion: 0.20
Nodes (9): adb(), csc, display, events, host, native(), run, target (+1 more)

### Community 161 - "measure-desktop-pointer.mjs"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

### Community 162 - "tailnet-lock.mjs"
Cohesion: 0.10
Nodes (28): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+20 more)

### Community 166 - "android.content.BroadcastReceiver"
Cohesion: 0.29
Nodes (3): PhoneHostTrust, AnswerReceiver, RestartReceiver

### Community 168 - "IntPtr"
Cohesion: 0.08
Nodes (9): TaskOwner, AppWindow, responding, title, ShellExecuteInfo, WindowCallback, TaskWindows, Entry (+1 more)

### Community 172 - "Override"
Cohesion: 0.09
Nodes (5): FastScrollBar.Callback, RecyclerView.OnScrollListener, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>, android.net.ConnectivityManager.NetworkCallback

### Community 179 - "desktop.mjs"
Cohesion: 0.05
Nodes (44): startScheduledServer(), allowedButtons, allowedKeys, CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, CONSOLE_CHANGE_END_REASONS, CONSOLE_CHANGING, PNG_SIGNATURE (+36 more)

### Community 180 - "DesktopCapture"
Cohesion: 0.09
Nodes (14): DesktopCapture, DrawCursor, DesktopDuplicationThread, DrawCursor, IDesktopDuplication, DrawCursor, TextFocus, CaptureUpdate (+6 more)

### Community 190 - "fixture"
Cohesion: 0.24
Nodes (9): fixture(), call(), decide(), frame(), open(), register(), request(), stop() (+1 more)

## Knowledge Gaps
- **180 isolated node(s):** `Unknown`, `None`, `Owner`, `Other`, `Refused` (+175 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 729 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **92 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Verified Root Causes` connect `DeviceIdentity` to `ServerResponse`?**
  _High betweenness centrality (0.205) - this node is a cross-community bridge._
- **What connects `Unknown`, `None`, `Owner` to the rest of the system?**
  _180 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.05733482642777156 - nodes in this community are weakly interconnected._
- **Why does `protectLocalState()` connect `ServerResponse` to `makeAuth`, `DeviceIdentity`?**
  _High betweenness centrality (0.198) - this node is a cross-community bridge._
- **Should `AppLock` be split into smaller, more focused modules?**
  _Cohesion score 0.10040816326530612 - nodes in this community are weakly interconnected._
- **Why does `DeviceIdentity` connect `DeviceIdentity` to `SessionService.ServeOperation`, `HostBridge`, `system_io`, `MainWindow`, `ActivationWaiter`, `PinnedTlsClient`?**
  _High betweenness centrality (0.126) - this node is a cross-community bridge._
- **Should `HostBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.1295442908346134 - nodes in this community are weakly interconnected._