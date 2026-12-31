# Graph Report - Private Remote Control - GitHub  (2027-01-01)

## Corpus Check
- 221 files · ~273,672 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 32 file(s) not represented in the graph (top: .xml 16, .cmd 4, (none) 3)

## Summary
- 4771 nodes · 14496 edges · 178 communities (90 shown, 88 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 1066 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- SessionService
- AppLock
- Remote
- ReconnectProbe
- HostBridge
- ServerServiceOptions
- app.js
- DesktopActivity
- TaskManagerActivity.java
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
- system_io
- ServerTls.java
- android.net.Uri
- Mode
- .filePage
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- DxgiNative
- MediaPlaybackService
- makeAuth
- Transfers
- .refreshJobs
- UacAlerts.java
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
- MainActivity
- JSONObject
- android.content.Intent
- Override
- MediaPlaybackActivity
- makeUacAlerts
- PhoneHostSettingsActivity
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
- DesktopResume
- ClipboardDelivery
- Remote
- LaptopThemeTile
- StreamRegion
- UacMonitor
- package.json
- ServerTls.java
- TaskRollbackFiles
- system_diagnostics
- UacAlerts.java
- UacAlerts
- .fingerprintAccepted
- PhoneHostFramesTest
- Design.java
- PrivateServer.App.csproj
- .onPlayerError
- DeviceAuth
- PhoneControlService
- .effectivePosition
- Task
- android.content.Context
- desktop-session-host.test.mjs
- .share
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
- PhoneRelayClient
- StreamView.Crop
- WasapiLoopback
- PhoneMic
- Request
- .share
- PointerMode
- StopBarWindow
- java.security.cert.X509Certificate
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
- MainWindow.xaml.cs
- PhoneControlService.java
- .put
- Override
- ServerAdminPipe
- .showHud
- measure-desktop-pointer.mjs
- .close
- LocalizedActivity
- Requirements
- ServerTlsProbe
- security.test.mjs
- measure-desktop-pointer.mjs
- tailnet-lock.mjs
- PhoneHostTrust
- StartupManager.QueryStatus
- TextWatcher
- IntPtr
- Override
- Corner
- AppPreferences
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

## Communities (178 total, 88 thin omitted)

### Community 0 - "SessionService"
Cohesion: 0.05
Nodes (21): SessionService, Operation, NeedsRelay, Streaming, ActiveConsoleSession, BasicJobLimits, ConsoleUser, None (+13 more)

### Community 1 - "AppLock"
Cohesion: 0.11
Nodes (5): AppLock, Secret, PASSWORD, PATTERN, DesktopKeys

### Community 2 - "Remote"
Cohesion: 0.13
Nodes (4): SimpleWatcher, TaskRollbackPanel, Countdown, Rollback

### Community 3 - "ReconnectProbe"
Cohesion: 0.09
Nodes (5): AppLockProbe, Check, ReconnectProbe, Check, FrozenLaptop

### Community 4 - "HostBridge"
Cohesion: 0.11
Nodes (7): Identity, HostBridge, CanCaptureViewerKeys, Ui, ClientStoreData, Preferences, Servers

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

### Community 13 - "failure"
Cohesion: 0.11
Nodes (51): describeSessionEnd(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet() (+43 more)

### Community 14 - "MainWindow"
Cohesion: 0.05
Nodes (14): Application, App, AppLaunchOptions, WebView, Window, MainWindow, AdminChannelMeta, AdminPipeClient (+6 more)

### Community 15 - "AppSettings"
Cohesion: 0.08
Nodes (3): AppSettings, Laptop, android.net.ConnectivityManager.NetworkCallback

### Community 16 - "UacPrompt"
Cohesion: 0.13
Nodes (9): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+1 more)

### Community 17 - "DesktopActivity"
Cohesion: 0.07
Nodes (3): DesktopActivity, RemoteChoice, SessionEndEvent

### Community 18 - "makeMedia"
Cohesion: 0.33
Nodes (10): exec, findFfmpeg(), isFile(), makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode() (+2 more)

### Community 19 - "AppLock"
Cohesion: 0.11
Nodes (10): ReconnectPolicy, Action, OPEN_FRESH_STREAM, RELOAD_SCREENS, RESUME_SESSION, STOP_MANUAL, STOP_TERMINAL, Decision (+2 more)

### Community 20 - "ScreenView"
Cohesion: 0.11
Nodes (6): ScreenView, TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 21 - "Task"
Cohesion: 0.25
Nodes (3): TaskOperations, TaskOperationException, Input

### Community 22 - "makeFiles"
Cohesion: 0.12
Nodes (44): allowedKinds, child(), chunkSize, exists(), inside(), makeFiles(), cacheGet(), cacheSet() (+36 more)

### Community 23 - "system_io"
Cohesion: 0.14
Nodes (6): PrivateServer.App, PrivateServer.Core, PrivateServer.Tests, ViewerAudio, IdentityStartup, RdpLauncher

### Community 24 - "ServerTls.java"
Cohesion: 0.11
Nodes (8): TaskManagerLists, ServiceAdapter, Holder, Listener, StartupAdapter, Holder, Listener, StartupItem

### Community 25 - "android.net.Uri"
Cohesion: 0.08
Nodes (5): PhoneStorage, SharedPreview, Entry, Stream, TailscaleApp

### Community 26 - "Mode"
Cohesion: 0.33
Nodes (6): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK

### Community 28 - "PinnedTlsClient"
Cohesion: 0.08
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.16
Nodes (21): boundedSize(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate(), log() (+13 more)

### Community 31 - "DxgiNative"
Cohesion: 0.05
Nodes (18): DxgiCapture, DrawCursor, DxgiNative, Acquire, CopyResource, CreateTexture, Duplicate, Enumerate (+10 more)

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (35): protectPath(), computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode() (+27 more)

### Community 34 - "Transfers"
Cohesion: 0.11
Nodes (3): InputLogBudget, WindowsDesktopDecision, FakeTraceWatcher

### Community 36 - ".refreshJobs"
Cohesion: 0.12
Nodes (5): TaskProcesses, Entry, MemoryCounters, MemoryStatus, ProcessEntry

### Community 39 - "TransferProbe"
Cohesion: 0.09
Nodes (6): TransferProbe, Check, Condition, PretendLaptop, Bytes, Request

### Community 41 - "RemoteDesktopSession"
Cohesion: 0.07
Nodes (15): ViewerClipboard, DesktopClipboard, DesktopControlEvent, DesktopProtocol, DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled (+7 more)

### Community 43 - "desktop.mjs"
Cohesion: 0.06
Nodes (39): createServiceAclProtector(), execute, HELD_FILE, HELD_FILE_WAITS_MS, SECRET_PATTERNS, SENSITIVE_KEYS, validOwnerSid(), adminOnlyFfmpeg() (+31 more)

### Community 44 - "ServerNodeProcess"
Cohesion: 0.15
Nodes (9): ServerNodeProcess, BasicLimits, ExitCode, JobLimits, ProcessAttributes, ProcessInfo, SecurityAttributes, StartupInfo (+1 more)

### Community 45 - "server.test.mjs"
Cohesion: 0.18
Nodes (21): credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing() (+13 more)

### Community 47 - "TasksApi"
Cohesion: 0.08
Nodes (16): TasksApi, ActionResult, BatteryInfo, CpuInfo, DiskInfo, GpuInfo, Guard, CONNECTION (+8 more)

### Community 48 - "LaptopTools"
Cohesion: 0.17
Nodes (8): LaptopTools, Keys, ShellCommand, Shell, CMD, POWERSHELL, TERMINAL, OpenWindow

### Community 51 - "Override"
Cohesion: 0.11
Nodes (4): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback, RdpSession.Display

### Community 53 - "JSONObject"
Cohesion: 0.12
Nodes (4): FileListAdapter.Listener, Get, ArrayAdapter<String>, Use

### Community 54 - "android.content.Intent"
Cohesion: 0.14
Nodes (3): AnswerReceiver, ConfirmAnswer, RestartReceiver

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
Cohesion: 0.12
Nodes (3): AppLockActivity, BiometricPrompt.AuthenticationCallback, Task

### Community 64 - "SavedServerEntry"
Cohesion: 0.12
Nodes (17): SavedServerEntry, CertificateKey, DeviceId, Favorite, Host, Id, InputMode, LastConnectedAt (+9 more)

### Community 65 - "ReconnectProbe"
Cohesion: 0.11
Nodes (16): إلغاء التثبيت, الأمان, البناء من المصدر, المتطلبات, برايفت ريموت كنترول, تثبيت السيرفر على الكمبيوتر, تثبيت واقتران جهاز جديد, دخول ويندوز من الموبايل (اختياري) (+8 more)

### Community 68 - "DeviceIdentity"
Cohesion: 0.14
Nodes (7): DeviceIdentity, FingerprintHex, IsExportable, KeyName, PublicKeyPem, PublicKeySpkiDer, ShortFingerprint

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 72 - "ClipboardDelivery"
Cohesion: 0.36
Nodes (4): ClipboardDelivery, Content, Send, ClipboardDeliveryTest

### Community 73 - "Remote"
Cohesion: 0.13
Nodes (3): Remote, ResponseReader, TimedResponse

### Community 75 - "StreamRegion"
Cohesion: 0.09
Nodes (5): StreamFrame, DesktopPointer, LruCache<String, Bitmap>, StreamRegion, PointerMath

### Community 76 - "UacMonitor"
Cohesion: 0.07
Nodes (14): StopBarFold, Open, UacMonitor, ConsentProcessInfo, ITraceWatcher, LivePrompt, ManagementTraceWatcher, PromptEvent (+6 more)

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 82 - "UacAlerts.java"
Cohesion: 0.17
Nodes (12): StreamStats, Reading, Route, DIRECT, RELAY, UNKNOWN, Tone, CAUTION (+4 more)

### Community 84 - ".fingerprintAccepted"
Cohesion: 0.07
Nodes (13): Native, AttachedDesktopHandle, AttachedDesktopName, Display, HighResolutionWaiter, Input, InputValue, KeyboardInput (+5 more)

### Community 86 - "Design.java"
Cohesion: 0.07
Nodes (8): Design, Hero, Icon, FastScrollBar, RecyclerView.OnScrollListener, Callback, MiniGraphView, Sample

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.18
Nodes (8): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 88 - ".onPlayerError"
Cohesion: 0.18
Nodes (4): DesktopKeyboard, Sink, DesktopKeyboardTest, Recorder

### Community 92 - "Task"
Cohesion: 0.06
Nodes (9): PcmHeader, BlockAlign, Program, PipeStream, CanRead, CanSeek, CanWrite, Length (+1 more)

### Community 93 - "android.content.Context"
Cohesion: 0.18
Nodes (5): TaskPerformance, AdapterDescription, EnumAdapters, GetAdapterDescription, PowerStatus

### Community 94 - "desktop-session-host.test.mjs"
Cohesion: 0.15
Nodes (23): eligiblePhone(), isPromptId(), makeUacAlerts(), announce(), answer(), auditViewer(), changed(), control() (+15 more)

### Community 96 - ".showPrompt"
Cohesion: 0.19
Nodes (6): Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 103 - "InvalidInput"
Cohesion: 0.35
Nodes (4): TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 104 - "AdminPipeClient"
Cohesion: 0.14
Nodes (12): Mode, ALWAYS, AUTO, OFF, Options, Size, LARGE, NORMAL (+4 more)

### Community 108 - "server.mjs"
Cohesion: 0.11
Nodes (30): logConsoleToFile(), makeAudit(), emit(), finishTransfer(), log(), startTransfer(), transfersSnapshot(), updateTransfer() (+22 more)

### Community 127 - "WasapiLoopback"
Cohesion: 0.10
Nodes (11): WasapiLoopback, ActivationWaiter, IActivationCallback, IAgileMarker, IAsyncActivation, IAudioCaptureClient, IAudioClient, IMMDevice (+3 more)

### Community 128 - "PhoneMic"
Cohesion: 0.27
Nodes (4): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps

### Community 130 - ".share"
Cohesion: 0.06
Nodes (58): Restart-PrivateRemoteControl(), Cidrs(), Ip(), Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerCaller(), Assert-ServerPackageSources(), Assert-ServerPath() (+50 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 132 - "StopBarWindow"
Cohesion: 0.09
Nodes (15): FoldedLine, InfoPanel, RootBorder, StatusDot, StopButton, SubtitleText, TitleText, ViewOnlyButton (+7 more)

### Community 134 - "HostBridge.RunViewerTransferAsync"
Cohesion: 0.16
Nodes (10): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, DownloadCheckpoint, Id, Version (+2 more)

### Community 135 - ".effectivePosition"
Cohesion: 0.11
Nodes (8): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation

### Community 138 - "android.content.Intent"
Cohesion: 0.15
Nodes (4): TailnetAlerts, ConfirmSign, DecisionReceiver, LaptopPoll.Callbacks

### Community 140 - ".send"
Cohesion: 0.16
Nodes (17): Android (phone) — what the user sees, Contract: Task Manager + one-tap Windows theme (PRC 2.5.0), Performance, Processes, Rules that apply to every endpoint, Safety return (rollback) for `connection` actions, Services, Startup apps (+9 more)

### Community 142 - ".loadPage"
Cohesion: 0.13
Nodes (3): Section, GridLayoutManager.SpanSizeLookup, RecyclerView.OnScrollListener

### Community 146 - "PhoneControlService.java"
Cohesion: 0.24
Nodes (3): TaskRules, Service, ServiceGuards

### Community 147 - ".put"
Cohesion: 0.09
Nodes (8): AppError, InvalidInput, ServerResponse, MediaQueue, Transfers, Paused, Progress, Step

### Community 152 - "measure-desktop-pointer.mjs"
Cohesion: 0.20
Nodes (9): adb(), csc, display, events, host, native(), run, target (+1 more)

### Community 153 - ".close"
Cohesion: 0.17
Nodes (8): Metric, Item, BITRATE, CONNECTION, FPS, LATENCY, QUALITY, SKIPPED

### Community 156 - "Requirements"
Cohesion: 0.18
Nodes (10): 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`), 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code), 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`), 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`), 5. Tests & Report, Owner's Goal (2026-12-28), PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service, Requirements (+2 more)

### Community 158 - "security.test.mjs"
Cohesion: 0.29
Nodes (8): fixtureScript, freePort(), generateDevice(), loopbackTailscaleRequest(), makeTempEnv(), pair(), signAndSend(), startStrictServer()

### Community 161 - "measure-desktop-pointer.mjs"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

### Community 162 - "tailnet-lock.mjs"
Cohesion: 0.10
Nodes (28): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+20 more)

### Community 168 - "IntPtr"
Cohesion: 0.05
Nodes (14): TaskOwner, AppWindow, responding, title, ShellExecuteInfo, WindowCallback, TaskWindows, Entry (+6 more)

### Community 173 - "Corner"
Cohesion: 0.40
Nodes (5): Corner, BOTTOM_LEFT, BOTTOM_RIGHT, TOP_LEFT, TOP_RIGHT

### Community 174 - "AppPreferences"
Cohesion: 0.40
Nodes (5): AppPreferences, DefaultQuality, Language, Role, Theme

### Community 179 - "desktop.mjs"
Cohesion: 0.04
Nodes (51): startScheduledServer(), allowedButtons, allowedKeys, CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, CONSOLE_CHANGE_END_REASONS, CONSOLE_CHANGING, attachHelper() (+43 more)

### Community 180 - "DesktopCapture"
Cohesion: 0.08
Nodes (14): DesktopCapture, DrawCursor, DesktopDuplicationThread, DrawCursor, IDesktopDuplication, DrawCursor, TextFocus, CaptureUpdate (+6 more)

## Knowledge Gaps
- **180 isolated node(s):** `PASSWORD`, `PATTERN`, `ALWAYS`, `AUTO`, `OFF` (+175 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 729 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **88 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Verified Root Causes` connect `Requirements` to `desktop.mjs`, `DeviceIdentity`?**
  _High betweenness centrality (0.190) - this node is a cross-community bridge._
- **What connects `PASSWORD`, `PATTERN`, `ALWAYS` to the rest of the system?**
  _180 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.05402887750349324 - nodes in this community are weakly interconnected._
- **Why does `protectLocalState()` connect `desktop.mjs` to `server.mjs`, `makeAuth`, `Requirements`?**
  _High betweenness centrality (0.190) - this node is a cross-community bridge._
- **Should `AppLock` be split into smaller, more focused modules?**
  _Cohesion score 0.11400966183574879 - nodes in this community are weakly interconnected._
- **Why does `DeviceIdentity` connect `DeviceIdentity` to `HostBridge`, `IntPtr`, `MainWindow`, `system_io`, `PinnedTlsClient`?**
  _High betweenness centrality (0.118) - this node is a cross-community bridge._
- **Should `Remote` be split into smaller, more focused modules?**
  _Cohesion score 0.12643678160919541 - nodes in this community are weakly interconnected._