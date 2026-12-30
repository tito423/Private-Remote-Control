# Graph Report - wt-prc-tasks-android  (2026-12-30)

## Corpus Check
- 201 files · ~246,903 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 33 file(s) not represented in the graph (top: .xml 16, (none) 4, .cmd 4)

## Summary
- 4171 nodes · 12663 edges · 165 communities (79 shown, 86 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 948 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `3d806e0c`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- AppLockProbe
- AppLock
- TaskRollbackPanel
- SessionService
- HostBridge
- ServerServiceOptions
- app.js
- DesktopActivity
- TaskManagerActivity.java
- .runTaskAction
- DesktopHost
- FileListAdapter
- PhoneHostProjection
- failure
- MainWindow
- AppSettings
- ServerTls.java
- .object
- makeFiles
- ReconnectPolicy
- ScreenView
- ViewerClipboard
- Transfers
- PreserveSig
- ServiceAdapter
- android.net.Uri
- .filePage
- .filePage
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- PhoneControlService
- MediaPlaybackService
- makeAuth
- WindowsDesktopDecision
- .explain
- .read
- android.view.View
- TransferProbe
- PhoneHostSettingsActivity
- RemoteDesktopSession
- DesktopActivity.java
- desktop.mjs
- IntPtr
- server.test.mjs
- LibFreeRDP
- TasksApi
- .desktop
- GestureProbe
- Override
- .toast
- MainActivity
- ProcessItem
- .showHud
- makeUacAlerts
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
- Remote
- LaptopThemeTile
- DesktopPointer
- UacMonitor
- package.json
- ServerNodeProcess
- .sizeOf
- MediaPlaybackActivity
- Override
- UacAlerts
- Native
- PipeStream
- Design.java
- PrivateServer.App.csproj
- DesktopKeyboard
- DeviceAuth
- TwoFinger
- android.content.Intent
- Program
- android.content.Context
- session-host.mjs
- PointerProbe.java
- .refreshCurrentTab
- IPolicyConfig
- qr.js
- PatternView
- LaptopPoll
- measure-desktop-pointer.mjs
- TaskHost
- Guard
- server.mjs
- PhoneRelayClient
- Request
- Window
- WasapiLoopback
- PhoneHostFramesTest
- server-service-install-paths.ps1
- PointerMode
- StopBarWindow
- StubAudioClient
- HostBridge.RunViewerTransferAsync
- fixture
- ServerAdminPipe
- PhoneHostService
- android.content.Intent
- Override
- Contract: Task Manager + one-tap Windows theme (PRC 2.5.0)
- java.security.cert.X509Certificate
- Override
- FastScrollBar
- media.mjs
- org.json.JSONObject
- AppError
- security.test.mjs
- ServerTls
- DpapiNative
- Override
- LocalizedActivity
- fixture
- Response
- TextWatcher
- Private Remote Control LocalSystem service
- IAsyncActivation

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 167 edges
2. `DesktopActivity` - 151 edges
3. `MediaPlaybackActivity` - 121 edges
4. `SessionService` - 113 edges
5. `failure()` - 104 edges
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

## Communities (165 total, 86 thin omitted)

### Community 1 - "AppLock"
Cohesion: 0.17
Nodes (4): AppLock, Secret, PASSWORD, PATTERN

### Community 2 - "TaskRollbackPanel"
Cohesion: 0.15
Nodes (4): TimedResponse, TaskRollbackPanel, Countdown, Rollback

### Community 3 - "SessionService"
Cohesion: 0.05
Nodes (15): SessionService, Operation, NeedsRelay, Streaming, ActiveConsoleSession, BasicJobLimits, ConsoleUser, None (+7 more)

### Community 4 - "HostBridge"
Cohesion: 0.13
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 5 - "ServerServiceOptions"
Cohesion: 0.12
Nodes (4): ServerService, ServiceLog, ServerServiceOptions, ServerServiceChecks

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 10 - "DesktopHost"
Cohesion: 0.07
Nodes (3): DesktopHost, FramedMicrophone, TextFocus

### Community 11 - "FileListAdapter"
Cohesion: 0.11
Nodes (5): FileListAdapter, FooterHolder, ItemHolder, Listener, FileThumbnails

### Community 13 - "failure"
Cohesion: 0.11
Nodes (50): describeSessionEnd(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet() (+42 more)

### Community 14 - "MainWindow"
Cohesion: 0.07
Nodes (9): WebView, Window, MainWindow, AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent (+1 more)

### Community 15 - "AppSettings"
Cohesion: 0.08
Nodes (3): AppSettings, Laptop, BackgroundAccess

### Community 18 - "makeFiles"
Cohesion: 0.13
Nodes (41): allowedKinds, child(), exists(), inside(), makeFiles(), cacheGet(), cacheSet(), collectTrashDir() (+33 more)

### Community 19 - "ReconnectPolicy"
Cohesion: 0.14
Nodes (10): ReconnectPolicy, Action, OPEN_FRESH_STREAM, RELOAD_SCREENS, RESUME_SESSION, STOP_MANUAL, STOP_TERMINAL, Decision (+2 more)

### Community 22 - "Transfers"
Cohesion: 0.17
Nodes (3): Paused, Progress, Step

### Community 23 - "PreserveSig"
Cohesion: 0.18
Nodes (3): IAudioClient, IMMDevice, IMMDeviceEnumerator

### Community 24 - "ServiceAdapter"
Cohesion: 0.12
Nodes (6): ServiceAdapter, Holder, StartupAdapter, Holder, Listener, StartupItem

### Community 25 - "android.net.Uri"
Cohesion: 0.10
Nodes (4): PhoneStorage, SharedPreview, Entry, Stream

### Community 26 - ".filePage"
Cohesion: 0.13
Nodes (3): Section, GridLayoutManager.SpanSizeLookup, RecyclerView.OnScrollListener

### Community 28 - "PinnedTlsClient"
Cohesion: 0.07
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.20
Nodes (22): boundedSize(), isPhoneRelayPath(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate() (+14 more)

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (34): computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode(), ensureServerIdentity() (+26 more)

### Community 34 - "WindowsDesktopDecision"
Cohesion: 0.09
Nodes (8): RelayMode, Full, Refused, Secure, SignIn, Request, WindowsDesktopDecision, FakeTraceWatcher

### Community 39 - "TransferProbe"
Cohesion: 0.09
Nodes (6): TransferProbe, Check, Condition, PretendLaptop, Bytes, Request

### Community 41 - "RemoteDesktopSession"
Cohesion: 0.09
Nodes (13): DesktopControlEvent, DesktopProtocol, DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor (+5 more)

### Community 43 - "desktop.mjs"
Cohesion: 0.05
Nodes (46): startScheduledServer(), allowedButtons, allowedKeys, cleanEvents(), CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, CONSOLE_CHANGE_END_REASONS, CONSOLE_CHANGING (+38 more)

### Community 44 - "IntPtr"
Cohesion: 0.07
Nodes (16): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps, UacPrompt, LastInput, Snapshot, jpeg (+8 more)

### Community 45 - "server.test.mjs"
Cohesion: 0.13
Nodes (24): credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing() (+16 more)

### Community 47 - "TasksApi"
Cohesion: 0.12
Nodes (10): TasksApi, BatteryInfo, CpuInfo, DiskInfo, GpuInfo, InstalledApp, MemoryInfo, NetworkInfo (+2 more)

### Community 51 - "Override"
Cohesion: 0.14
Nodes (3): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback

### Community 53 - "MainActivity"
Cohesion: 0.08
Nodes (4): MainActivity, FileListAdapter.Listener, Get, Use

### Community 55 - "ProcessItem"
Cohesion: 0.14
Nodes (6): ProcessListAdapter, HeaderHolder, Listener, ProcessHolder, Row, ProcessItem

### Community 56 - ".showHud"
Cohesion: 0.13
Nodes (3): SeekBar.OnSeekBarChangeListener, GestureDetector.SimpleOnGestureListener, View.OnTouchListener

### Community 57 - "makeUacAlerts"
Cohesion: 0.16
Nodes (22): eligiblePhone(), isPromptId(), makeUacAlerts(), announce(), answer(), auditViewer(), changed(), control() (+14 more)

### Community 58 - "ReconnectProbe"
Cohesion: 0.18
Nodes (3): ReconnectProbe, Check, FrozenLaptop

### Community 59 - "DesktopPower"
Cohesion: 0.23
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.14
Nodes (9): AudioEndpoints, IMMDevice, IMMDeviceCollection, IMMDeviceEnumerator, IPropertyStore, MMDeviceEnumeratorCom, PolicyConfigCom, PropertyKey (+1 more)

### Community 61 - "AppLockActivity"
Cohesion: 0.13
Nodes (3): AppLockActivity, BiometricPrompt.AuthenticationCallback, Task

### Community 64 - "SavedServerEntry"
Cohesion: 0.07
Nodes (25): Application, App, AppLaunchOptions, ClientStore, DirectoryPath, ClientStoreData, Preferences, Servers (+17 more)

### Community 65 - "برايفت ريموت كنترول"
Cohesion: 0.11
Nodes (16): إلغاء التثبيت, الأمان, البناء من المصدر, المتطلبات, برايفت ريموت كنترول, تثبيت السيرفر على الكمبيوتر, تثبيت واقتران جهاز جديد, دخول ويندوز من الموبايل (اختياري) (+8 more)

### Community 68 - "DeviceIdentity"
Cohesion: 0.08
Nodes (17): 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`), 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code), 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`), 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`), 5. Tests & Report, Owner's Goal (2026-12-28), PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service, Requirements (+9 more)

### Community 69 - "system_io"
Cohesion: 0.05
Nodes (16): PrivateServer.App, PrivateServer.Core, PrivateServer.Tests, SetupLauncher, WindowsPointerMath, KeyStoreDialog, ViewerAudio, IdentityStartup (+8 more)

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 72 - "ClipboardDelivery"
Cohesion: 0.31
Nodes (4): ClipboardDelivery, Content, Send, ClipboardDeliveryTest

### Community 76 - "UacMonitor"
Cohesion: 0.09
Nodes (12): UacMonitor, ConsentProcessInfo, ITraceWatcher, LivePrompt, ManagementTraceWatcher, PromptEvent, at, id (+4 more)

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 78 - "ServerNodeProcess"
Cohesion: 0.15
Nodes (9): ServerNodeProcess, BasicLimits, ExitCode, JobLimits, ProcessAttributes, ProcessInfo, SecurityAttributes, StartupInfo (+1 more)

### Community 83 - "UacAlerts"
Cohesion: 0.09
Nodes (11): UacAlerts, AnswerReceiver, RestartReceiver, Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE (+3 more)

### Community 84 - "Native"
Cohesion: 0.06
Nodes (14): InputLogBudget, Native, AttachedDesktopHandle, AttachedDesktopName, Display, HighResolutionWaiter, Input, InputValue (+6 more)

### Community 85 - "PipeStream"
Cohesion: 0.11
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 86 - "Design.java"
Cohesion: 0.10
Nodes (5): Design, Hero, Icon, MiniGraphView, Sample

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.18
Nodes (8): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 88 - "DesktopKeyboard"
Cohesion: 0.18
Nodes (4): DesktopKeyboard, Sink, DesktopKeyboardTest, Recorder

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 92 - "Program"
Cohesion: 0.11
Nodes (3): PcmHeader, BlockAlign, Program

### Community 93 - "android.content.Context"
Cohesion: 0.14
Nodes (3): DesktopKeys, PhoneHostTrust, TailscaleApp

### Community 94 - "session-host.mjs"
Cohesion: 0.09
Nodes (29): attachHelper(), answerUacPrompt(), captureLockTransition(), connectSessionHost(), desktopPackets(), empty, makeReader(), openSessionOperation() (+21 more)

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 102 - "measure-desktop-pointer.mjs"
Cohesion: 0.13
Nodes (13): diskCatalog(), execute, readWindowsDisks(), type, adb(), csc, display, events (+5 more)

### Community 103 - "TaskHost"
Cohesion: 0.35
Nodes (4): TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 104 - "Guard"
Cohesion: 0.14
Nodes (7): TaskManagerLists, Listener, Guard, CONNECTION, CRITICAL, NONE, ServiceItem

### Community 108 - "server.mjs"
Cohesion: 0.07
Nodes (57): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+49 more)

### Community 116 - "Window"
Cohesion: 0.20
Nodes (11): FoldedLine, InfoPanel, RootBorder, StatusDot, SubtitleText, TitleText, Window, Border (+3 more)

### Community 127 - "WasapiLoopback"
Cohesion: 0.16
Nodes (7): WasapiLoopback, ActivationWaiter, IActivationCallback, IAgileMarker, IAudioCaptureClient, LoopbackOpener, MMDeviceEnumeratorCom

### Community 130 - "server-service-install-paths.ps1"
Cohesion: 0.06
Nodes (58): Restart-PrivateRemoteControl(), Cidrs(), Ip(), Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerCaller(), Assert-ServerPackageSources(), Assert-ServerPath() (+50 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 132 - "StopBarWindow"
Cohesion: 0.05
Nodes (14): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation (+6 more)

### Community 134 - "HostBridge.RunViewerTransferAsync"
Cohesion: 0.16
Nodes (10): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, DownloadCheckpoint, Id, Version (+2 more)

### Community 135 - "fixture"
Cohesion: 0.54
Nodes (8): fixture(), call(), decide(), frame(), open(), register(), request(), stop()

### Community 137 - "PhoneHostService"
Cohesion: 0.19
Nodes (3): PhoneHostService, Capture, Link

### Community 138 - "android.content.Intent"
Cohesion: 0.14
Nodes (4): TailnetAlerts, ConfirmSign, DecisionReceiver, LaptopPoll.Callbacks

### Community 140 - "Contract: Task Manager + one-tap Windows theme (PRC 2.5.0)"
Cohesion: 0.20
Nodes (9): Android (phone) — what the user sees, Contract: Task Manager + one-tap Windows theme (PRC 2.5.0), Performance, Processes, Rules that apply to every endpoint, Safety return (rollback) for `connection` actions, Services, Startup apps (+1 more)

### Community 142 - "Override"
Cohesion: 0.09
Nodes (4): FastScrollBar.Callback, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>, android.net.ConnectivityManager.NetworkCallback

### Community 143 - "FastScrollBar"
Cohesion: 0.26
Nodes (3): FastScrollBar, RecyclerView.OnScrollListener, Callback

### Community 144 - "media.mjs"
Cohesion: 0.33
Nodes (10): exec, findFfmpeg(), isFile(), makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode() (+2 more)

### Community 147 - "AppError"
Cohesion: 0.29
Nodes (3): AppError, InvalidInput, ServerResponse

### Community 148 - "security.test.mjs"
Cohesion: 0.29
Nodes (8): fixtureScript, freePort(), generateDevice(), loopbackTailscaleRequest(), makeTempEnv(), pair(), signAndSend(), startStrictServer()

### Community 155 - "LocalizedActivity"
Cohesion: 0.15
Nodes (7): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK, LocalizedActivity

### Community 156 - "fixture"
Cohesion: 0.33
Nodes (7): fixture(), listen(), open(), mockReader(), line(), read(), response()

### Community 161 - "Private Remote Control LocalSystem service"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

## Knowledge Gaps
- **128 isolated node(s):** `NONE`, `CONNECTION`, `CRITICAL`, `PASSWORD`, `PATTERN` (+123 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 632 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **86 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Verified Root Causes` connect `DeviceIdentity` to `server.mjs`?**
  _High betweenness centrality (0.206) - this node is a cross-community bridge._
- **What connects `NONE`, `CONNECTION`, `CRITICAL` to the rest of the system?**
  _128 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `TaskRollbackPanel` be split into smaller, more focused modules?**
  _Cohesion score 0.1452991452991453 - nodes in this community are weakly interconnected._
- **Why does `protectLocalState()` connect `server.mjs` to `DeviceIdentity`?**
  _High betweenness centrality (0.205) - this node is a cross-community bridge._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.05292353823088456 - nodes in this community are weakly interconnected._
- **Why does `SessionService` connect `SessionService` to `WindowsDesktopDecision`, `StopBarWindow`, `system_io`, `ServerServiceOptions`, `ServerAdminPipe`, `TaskManagerActivity.java`, `DesktopHost`, `UacMonitor`, `Program`, `PinnedTlsClient`?**
  _High betweenness centrality (0.176) - this node is a cross-community bridge._
- **Should `HostBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.13114754098360656 - nodes in this community are weakly interconnected._