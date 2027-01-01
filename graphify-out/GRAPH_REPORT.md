# Graph Report - Private Remote Control - GitHub  (2027-01-01)

## Corpus Check
- 225 files · ~280,948 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 32 file(s) not represented in the graph (top: .xml 16, .cmd 4, (none) 3)

## Summary
- 4860 nodes · 14767 edges · 184 communities (95 shown, 89 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 1080 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `458cf879`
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
- InvalidInput
- AppLock
- ScreenView
- Task
- makeFiles
- RemoteDesktopSession
- ServerTls.java
- android.net.Uri
- DeviceAuth
- .filePage
- PointerProbe
- makePhoneRelay
- DxgiNative
- MediaPlaybackService
- makeAuth
- Transfers
- .refreshJobs
- TaskManagerActivity
- TransferProbe
- PipeStream
- SavedServerEntry
- desktop.mjs
- ServerNodeProcess
- link-drive.mjs
- LibFreeRDP
- TasksApi
- LaptopTools
- GestureProbe
- Override
- ProcessItem
- .localizedContext
- Override
- session-host.mjs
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
- .fileMenu
- Design.java
- PrivateServer.App.csproj
- .onPlayerError
- DeviceAuth
- ViewerWindowInput
- Task
- android.content.Context
- desktop-session-host.test.mjs
- .connect
- PhoneMic
- MediaQueue
- qr.js
- PatternView
- AdminPipeClient
- StubAudioClient
- InvalidInput
- AdminPipeClient
- measure-desktop-pointer.mjs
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
- PinnedTlsClient
- .effectivePosition
- media.mjs
- PhoneHostService
- android.content.Intent
- security.test.mjs
- .send
- android.content.Context
- .loadPage
- MediaPlaybackActivity
- StopBarFold
- PhoneControlService.java
- .put
- ManagementTraceWatcher
- ServerAdminPipe
- .showHud
- android.widget.SeekBar
- .close
- DpapiNative
- fixture
- .enterPip
- TextWatcher
- measure-desktop-pointer.mjs
- server.mjs
- PointerWindow.SetProcessDpiAwarenessContext
- TwoFinger
- IntPtr
- Override
- Corner
- .sizeOf
- LocalizedActivity
- desktop.mjs
- DesktopCapture
- Laptop Health alerts through Private Remote Control — contract
- Override
- MediaQueue
- Mode
- makeFolderWatcher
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
- `Rules that apply to every endpoint` --references--> `runConsoleOperation()`  [INFERRED]
  docs/briefs/PRC-TASKS-THEME-CONTRACT.md → desktop/desktop.mjs
- `2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code)` --references--> `protectLocalState()`  [INFERRED]
  docs/briefs/PRC-LOCALSYSTEM-SERVICE.md → config.mjs
- `2. PRC server (Node)` --references--> `waitMs()`  [INFERRED]
  docs/briefs/HEALTH-ALERTS-CONTRACT.md → long-poll.mjs
- `Verified Root Causes` --references--> `protectLocalState()`  [INFERRED]
  docs/briefs/PRC-LOCALSYSTEM-SERVICE.md → config.mjs

## Import Cycles
- None detected.

## Communities (184 total, 89 thin omitted)

### Community 0 - "SessionService"
Cohesion: 0.06
Nodes (10): SessionService, Operation, Streaming, ActiveConsoleSession, BasicJobLimits, JobLimits, ProcessInformation, Request (+2 more)

### Community 1 - "AppLock"
Cohesion: 0.15
Nodes (4): AppLock, Secret, PASSWORD, PATTERN

### Community 2 - "Remote"
Cohesion: 0.20
Nodes (3): TaskRollbackPanel, Countdown, Rollback

### Community 3 - "ReconnectProbe"
Cohesion: 0.17
Nodes (3): ReconnectProbe, Check, FrozenLaptop

### Community 4 - "HostBridge"
Cohesion: 0.14
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 5 - "ServerServiceOptions"
Cohesion: 0.11
Nodes (4): ServerService, ServiceLog, ServerServiceOptions, ServerServiceChecks

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 7 - "DesktopActivity"
Cohesion: 0.12
Nodes (26): directOperation(), helperResult(), machineWrites, makeTaskRoutes(), run(), errors, isTaskPath(), makeTaskFixture() (+18 more)

### Community 9 - "TaskRollbackPlan"
Cohesion: 0.09
Nodes (18): TaskRollback, InstallRoot, ProcessTarget, name, pid, started, Ticket, TaskRollbackPlan (+10 more)

### Community 10 - "DesktopHost"
Cohesion: 0.07
Nodes (5): DesktopHost, FramedMicrophone, TextFocus, NeedsRelay, TaskOperations

### Community 11 - "FileListAdapter"
Cohesion: 0.09
Nodes (5): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder, Listener

### Community 13 - "failure"
Cohesion: 0.11
Nodes (51): describeSessionEnd(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet() (+43 more)

### Community 15 - "AppSettings"
Cohesion: 0.07
Nodes (3): AppSettings, Laptop, BackgroundAccess

### Community 16 - "UacPrompt"
Cohesion: 0.11
Nodes (9): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+1 more)

### Community 19 - "AppLock"
Cohesion: 0.11
Nodes (10): ReconnectPolicy, Action, OPEN_FRESH_STREAM, RELOAD_SCREENS, RESUME_SESSION, STOP_MANUAL, STOP_TERMINAL, Decision (+2 more)

### Community 22 - "makeFiles"
Cohesion: 0.12
Nodes (44): allowedKinds, child(), chunkSize, exists(), inside(), makeFiles(), cacheGet(), cacheSet() (+36 more)

### Community 23 - "RemoteDesktopSession"
Cohesion: 0.07
Nodes (14): ViewerClipboard, DesktopClipboard, DesktopProtocol, DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken (+6 more)

### Community 24 - "ServerTls.java"
Cohesion: 0.09
Nodes (8): TaskManagerLists, ServiceAdapter, Holder, Listener, StartupAdapter, Holder, Listener, StartupItem

### Community 25 - "android.net.Uri"
Cohesion: 0.08
Nodes (8): ConfirmCommand, PhoneStorage, SharedPreview, Entry, Stream, ConfirmSign, TailscaleApp, ConfirmAnswer

### Community 30 - "makePhoneRelay"
Cohesion: 0.20
Nodes (22): boundedSize(), isPhoneRelayPath(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate() (+14 more)

### Community 31 - "DxgiNative"
Cohesion: 0.07
Nodes (17): DxgiCapture, DrawCursor, DxgiNative, Acquire, CopyResource, CreateTexture, Duplicate, Enumerate (+9 more)

### Community 33 - "makeAuth"
Cohesion: 0.09
Nodes (50): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+42 more)

### Community 36 - ".refreshJobs"
Cohesion: 0.14
Nodes (5): TaskProcesses, Entry, MemoryCounters, MemoryStatus, ProcessEntry

### Community 39 - "TransferProbe"
Cohesion: 0.09
Nodes (6): TransferProbe, Check, Condition, PretendLaptop, Bytes, Request

### Community 41 - "PipeStream"
Cohesion: 0.12
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 42 - "SavedServerEntry"
Cohesion: 0.10
Nodes (20): ClientStoreData, Preferences, Servers, SavedServerEntry, CertificateKey, DeviceId, Favorite, Host (+12 more)

### Community 43 - "desktop.mjs"
Cohesion: 0.04
Nodes (51): startScheduledServer(), allowedButtons, allowedKeys, cleanEvents(), CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, CONSOLE_CHANGE_END_REASONS, CONSOLE_CHANGING (+43 more)

### Community 44 - "ServerNodeProcess"
Cohesion: 0.15
Nodes (9): ServerNodeProcess, BasicLimits, ExitCode, JobLimits, ProcessAttributes, ProcessInfo, SecurityAttributes, StartupInfo (+1 more)

### Community 45 - "link-drive.mjs"
Cohesion: 0.17
Nodes (21): credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing() (+13 more)

### Community 47 - "TasksApi"
Cohesion: 0.09
Nodes (15): TasksApi, BatteryInfo, CpuInfo, DiskInfo, GpuInfo, Guard, CONNECTION, CRITICAL (+7 more)

### Community 48 - "LaptopTools"
Cohesion: 0.17
Nodes (8): LaptopTools, Keys, ShellCommand, Shell, CMD, POWERSHELL, TERMINAL, OpenWindow

### Community 51 - "Override"
Cohesion: 0.13
Nodes (4): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback, RdpSession.Display

### Community 53 - "ProcessItem"
Cohesion: 0.23
Nodes (3): Row, ActionResult, ProcessItem

### Community 55 - "Override"
Cohesion: 0.18
Nodes (4): ProcessListAdapter, HeaderHolder, Listener, ProcessHolder

### Community 56 - "session-host.mjs"
Cohesion: 0.23
Nodes (14): attachHelper(), answerUacPrompt(), captureLockTransition(), connectSessionHost(), desktopPackets(), empty, makeReader(), openSessionOperation() (+6 more)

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
Cohesion: 0.05
Nodes (14): Application, App, AppLaunchOptions, WebView, Window, MainWindow, AdminChannelMeta, AdminPipeClient (+6 more)

### Community 65 - "ReconnectProbe"
Cohesion: 0.11
Nodes (16): إلغاء التثبيت, الأمان, البناء من المصدر, المتطلبات, برايفت ريموت كنترول, تثبيت السيرفر على الكمبيوتر, تثبيت واقتران جهاز جديد, دخول ويندوز من الموبايل (اختياري) (+8 more)

### Community 68 - "DeviceIdentity"
Cohesion: 0.09
Nodes (17): 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`), 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code), 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`), 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`), 5. Tests & Report, Owner's Goal (2026-12-28), PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service, Requirements (+9 more)

### Community 69 - "system_io"
Cohesion: 0.06
Nodes (15): PrivateServer.App, PrivateServer.Core, PrivateServer.Tests, SetupLauncher, KeyStoreDialog, ViewerAudio, IdentityStartup, RdpLauncher (+7 more)

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 72 - "ClipboardDelivery"
Cohesion: 0.36
Nodes (4): ClipboardDelivery, Content, Send, ClipboardDeliveryTest

### Community 73 - "Remote"
Cohesion: 0.17
Nodes (3): Remote, ResponseReader, TimedResponse

### Community 75 - "StreamRegion"
Cohesion: 0.07
Nodes (6): SessionEndEvent, StreamFrame, DesktopPointer, PhoneViewer, StreamRegion, PointerMath

### Community 76 - "UacMonitor"
Cohesion: 0.11
Nodes (10): UacMonitor, ConsentProcessInfo, LivePrompt, PromptEvent, at, id, phase, seq (+2 more)

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 78 - "Func"
Cohesion: 0.14
Nodes (26): check(), COMMAND_BODY_KEYS, DISABLED, idTime(), InvalidAlert, isBridgeSubdirectory(), isPlainObject(), isText() (+18 more)

### Community 81 - "Rectangle"
Cohesion: 0.21
Nodes (3): AppError, Progress, Step

### Community 82 - "UacAlerts.java"
Cohesion: 0.17
Nodes (12): StreamStats, Reading, Route, DIRECT, RELAY, UNKNOWN, Tone, CAUTION (+4 more)

### Community 83 - "UacAlerts"
Cohesion: 0.09
Nodes (9): UacAlerts, Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll, LaptopPoll.Callbacks (+1 more)

### Community 84 - ".fingerprintAccepted"
Cohesion: 0.07
Nodes (14): InputLogBudget, Native, AttachedDesktopHandle, AttachedDesktopName, Display, HighResolutionWaiter, Input, InputValue (+6 more)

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
Cohesion: 0.10
Nodes (3): ServerTls, X509ExtendedTrustManager, ServerTlsProbe

### Community 92 - "Task"
Cohesion: 0.08
Nodes (4): DesktopControlEvent, PcmHeader, BlockAlign, Program

### Community 93 - "android.content.Context"
Cohesion: 0.18
Nodes (5): TaskPerformance, AdapterDescription, EnumAdapters, GetAdapterDescription, PowerStatus

### Community 94 - "desktop-session-host.test.mjs"
Cohesion: 0.09
Nodes (34): eligiblePhone(), isPromptId(), makeUacAlerts(), announce(), answer(), auditViewer(), changed(), control() (+26 more)

### Community 96 - "PhoneMic"
Cohesion: 0.27
Nodes (4): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 103 - "InvalidInput"
Cohesion: 0.30
Nodes (4): TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 104 - "AdminPipeClient"
Cohesion: 0.15
Nodes (12): Mode, ALWAYS, AUTO, OFF, Options, Size, LARGE, NORMAL (+4 more)

### Community 108 - "measure-desktop-pointer.mjs"
Cohesion: 0.20
Nodes (9): adb(), csc, display, events, host, native(), run, target (+1 more)

### Community 115 - "ConsoleUser"
Cohesion: 0.14
Nodes (10): ConsoleUser, None, Other, Owner, Unknown, RelayMode, Full, Refused (+2 more)

### Community 127 - "WasapiLoopback"
Cohesion: 0.10
Nodes (11): WasapiLoopback, ActivationWaiter, IActivationCallback, IAgileMarker, IAsyncActivation, IAudioCaptureClient, IAudioClient, IMMDevice (+3 more)

### Community 130 - ".share"
Cohesion: 0.06
Nodes (59): Restart-PrivateRemoteControl(), Cidrs(), Ip(), Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerCaller(), Assert-ServerPackageSources(), Assert-ServerPath() (+51 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 132 - "StopBarWindow"
Cohesion: 0.09
Nodes (15): FoldedLine, InfoPanel, RootBorder, StatusDot, StopButton, SubtitleText, TitleText, ViewOnlyButton (+7 more)

### Community 134 - "PinnedTlsClient"
Cohesion: 0.06
Nodes (19): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, DownloadCheckpoint, Id, Version (+11 more)

### Community 135 - ".effectivePosition"
Cohesion: 0.11
Nodes (8): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation

### Community 136 - "media.mjs"
Cohesion: 0.33
Nodes (10): exec, findFfmpeg(), isFile(), makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode() (+2 more)

### Community 137 - "PhoneHostService"
Cohesion: 0.05
Nodes (7): PhoneControlService, PhoneHostService, Capture, Link, PhoneHostProjection.Listener, PhoneHostSettingsActivity, PhoneRelayClient

### Community 138 - "android.content.Intent"
Cohesion: 0.16
Nodes (3): TailnetAlerts, DecisionReceiver, LaptopPoll.Callbacks

### Community 139 - "security.test.mjs"
Cohesion: 0.29
Nodes (8): fixtureScript, freePort(), generateDevice(), loopbackTailscaleRequest(), makeTempEnv(), pair(), signAndSend(), startStrictServer()

### Community 140 - ".send"
Cohesion: 0.20
Nodes (9): Android (phone) — what the user sees, Contract: Task Manager + one-tap Windows theme (PRC 2.5.0), Performance, Processes, Rules that apply to every endpoint, Safety return (rollback) for `connection` actions, Services, Startup apps (+1 more)

### Community 141 - "android.content.Context"
Cohesion: 0.09
Nodes (7): DesktopKeys, ActionReceiver, PhoneFiles, PhoneHostTrust, StatsCardOptions, AnswerReceiver, RestartReceiver

### Community 142 - ".loadPage"
Cohesion: 0.10
Nodes (3): Section, MainActivity, RecyclerView.OnScrollListener

### Community 146 - "PhoneControlService.java"
Cohesion: 0.23
Nodes (3): TaskRules, Service, ServiceGuards

### Community 153 - ".close"
Cohesion: 0.17
Nodes (8): Metric, Item, BITRATE, CONNECTION, FPS, LATENCY, QUALITY, SKIPPED

### Community 156 - "fixture"
Cohesion: 0.54
Nodes (8): fixture(), call(), decide(), frame(), open(), register(), request(), stop()

### Community 161 - "measure-desktop-pointer.mjs"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

### Community 162 - "server.mjs"
Cohesion: 0.06
Nodes (52): createServiceAclProtector(), HELD_FILE, HELD_FILE_WAITS_MS, logConsoleToFile(), makeAudit(), emit(), finishTransfer(), log() (+44 more)

### Community 166 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 168 - "IntPtr"
Cohesion: 0.07
Nodes (10): TaskOwner, AppWindow, responding, title, ShellExecuteInfo, StartupItem, WindowCallback, TaskWindows (+2 more)

### Community 172 - "Override"
Cohesion: 0.11
Nodes (5): GridLayoutManager.SpanSizeLookup, FastScrollBar.Callback, FileListAdapter.Listener, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>

### Community 173 - "Corner"
Cohesion: 0.40
Nodes (5): Corner, BOTTOM_LEFT, BOTTOM_RIGHT, TOP_LEFT, TOP_RIGHT

### Community 179 - "desktop.mjs"
Cohesion: 0.33
Nodes (7): fixture(), listen(), open(), mockReader(), line(), read(), response()

### Community 180 - "DesktopCapture"
Cohesion: 0.09
Nodes (13): DesktopCapture, DrawCursor, DesktopDuplicationThread, DrawCursor, IDesktopDuplication, DrawCursor, CaptureUpdate, Pending (+5 more)

### Community 182 - "Laptop Health alerts through Private Remote Control — contract"
Cohesion: 0.29
Nodes (6): 1. The bridge folder (on the laptop), 2. PRC server (Node), 3. PRC Android app, Alert file `alerts\<id>.json` (UTF-8, at most 16 KB), Command file `commands\<id>.json`, Laptop Health alerts through Private Remote Control — contract

### Community 185 - "Mode"
Cohesion: 0.33
Nodes (6): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK

### Community 186 - "makeFolderWatcher"
Cohesion: 0.70
Nodes (5): makeFolderWatcher(), closeWatch(), refresh(), start(), stop()

### Community 190 - "fixture.mjs"
Cohesion: 0.70
Nodes (4): clipFile(), PNG_SIG, readMockClip(), writeMockClip()

## Knowledge Gaps
- **180 isolated node(s):** `net10.0-windows`, `Microsoft.Web.WebView2 (1.0.3124.44)`, `NAudio.WinMM ([2.2.1])`, `Microsoft.NET.Sdk`, `net10.0-windows` (+175 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 740 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **89 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `UacAlerts` connect `UacAlerts` to `PhoneMic`, `MediaPlaybackService`, `DesktopActivity.java`, `android.content.Intent`, `android.content.Context`, `AppSettings`, `.localizedContext`, `Laptop Health alerts through Private Remote Control — contract`, `android.net.Uri`, `java.net.HttpURLConnection`?**
  _High betweenness centrality (0.125) - this node is a cross-community bridge._
- **What connects `net10.0-windows`, `Microsoft.Web.WebView2 (1.0.3124.44)`, `NAudio.WinMM ([2.2.1])` to the rest of the system?**
  _180 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.05878355419639823 - nodes in this community are weakly interconnected._
- **Why does `Verified Root Causes` connect `DeviceIdentity` to `server.mjs`?**
  _High betweenness centrality (0.113) - this node is a cross-community bridge._
- **Should `HostBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.1367231638418079 - nodes in this community are weakly interconnected._
- **Why does `protectLocalState()` connect `server.mjs` to `makeAuth`, `DeviceIdentity`?**
  _High betweenness centrality (0.112) - this node is a cross-community bridge._
- **Should `ServerServiceOptions` be split into smaller, more focused modules?**
  _Cohesion score 0.11428571428571428 - nodes in this community are weakly interconnected._