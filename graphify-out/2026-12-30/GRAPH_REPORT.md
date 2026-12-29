# Graph Report - Private Remote Control - GitHub  (2026-12-30)

## Corpus Check
- 182 files · ~230,714 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 29 file(s) not represented in the graph (top: .xml 13, .cmd 4, (none) 3)

## Summary
- 3808 nodes · 11298 edges · 159 communities (69 shown, 90 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 777 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- Native
- .showHud
- Remote
- SessionService
- HostBridge
- ServerServiceOptions
- app.js
- Indicator
- MediaPlaybackActivity.java
- Native
- FileListAdapter
- PhoneHostProjection
- failure
- MainWindow
- AppSettings
- makeFiles
- AppLock
- ScreenView
- Task
- desktop.mjs
- AppLockProbe
- ServerTls.java
- SharedPreview.java
- .loadPage
- .filePage
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- MainActivity
- MediaPlaybackService
- makeAuth
- Transfers
- .beginStream
- measure-desktop-pointer.mjs
- DeviceAuth
- TransferProbe
- server.mjs
- RemoteDesktopSession
- PhoneHostFramesTest.java
- desktop.mjs
- IntPtr
- makeDrive
- LibFreeRDP
- WasapiLoopback
- LaptopPoll
- GestureProbe
- Override
- DesktopHost
- JSONObject
- Override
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
- Override
- ServerNodeProcess
- PhoneControlService
- DesktopPointer
- DeviceAuth.java
- package.json
- PhoneHostSettingsActivity
- .menu
- .enterPip
- Override
- UacAlerts.java
- TailnetAlerts
- PhoneRelayClient
- TextFocus
- PrivateServer.App.csproj
- Transfers
- TwoFinger
- UacMonitor
- MediaQueue
- FileThumbnails
- fixture.mjs
- PromptEvent
- MediaQueue
- qr.js
- PatternView
- AdminPipeClient
- InvalidInput
- admin.mjs
- ServerResponse
- DesktopKeys
- media.mjs
- Window
- FastScrollBar
- android.graphics.Canvas
- WindowsDesktopDecision.UacMonitorRecoversWatchersAndPollsSafetyNet
- .share
- PointerMode
- StopBarWindow
- Request
- HostBridge.RunViewerTransferAsync
- .effectivePosition
- PointerWindow.SetProcessDpiAwarenessContext
- PhoneHostService
- ServerTlsProbe
- security.test.mjs
- UacMonitor.CaptureUntilReady
- ItemHolder
- Request
- TextWatcher
- fixture
- DpapiNative
- fixture
- UacAlerts
- Mode
- DesktopHost.MapCoordinate
- android.content.BroadcastReceiver
- measure-desktop-pointer.mjs

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 160 edges
2. `DesktopActivity` - 145 edges
3. `MediaPlaybackActivity` - 121 edges
4. `SessionService` - 112 edges
5. `failure()` - 104 edges
6. `HostBridge` - 82 edges
7. `makeDesktop()` - 67 edges
8. `Native` - 66 edges
9. `Transfers` - 54 edges
10. `DesktopHost` - 53 edges

## Surprising Connections (you probably didn't know these)
- `2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code)` --references--> `protectLocalState()`  [INFERRED]
  docs/briefs/PRC-LOCALSYSTEM-SERVICE.md → config.mjs
- `Verified Root Causes` --references--> `protectLocalState()`  [INFERRED]
  docs/briefs/PRC-LOCALSYSTEM-SERVICE.md → config.mjs
- `Restart-PrivateRemoteControl()` --calls--> `Start-ScheduledTask()`  [INFERRED]
  add-shared-folder.ps1 → test/server-service/MigrationChecks.ps1
- `Assert-ServerAccess()` --calls--> `Assert-ServerPath()`  [INFERRED]
  test/server-service/MigrationChecks.ps1 → desktop/server-service-install-paths.ps1
- `StopBarWindow` --references--> `StopBarFold`  [EXTRACTED]
  windows-app/PrivateServer.App/StopBarWindow.xaml.cs → desktop/StopBarFold.cs

## Import Cycles
- None detected.

## Communities (159 total, 90 thin omitted)

### Community 0 - "Native"
Cohesion: 0.07
Nodes (14): InputLogBudget, Native, AttachedDesktopHandle, AttachedDesktopName, Display, Input, InputValue, KeyboardInput (+6 more)

### Community 1 - ".showHud"
Cohesion: 0.10
Nodes (6): AppLock, Secret, PASSWORD, PATTERN, PhoneFiles, PhoneHostTrust

### Community 3 - "SessionService"
Cohesion: 0.05
Nodes (21): SessionService, Operation, NeedsRelay, Streaming, ActiveConsoleSession, BasicJobLimits, ConsoleUser, None (+13 more)

### Community 4 - "HostBridge"
Cohesion: 0.14
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 5 - "ServerServiceOptions"
Cohesion: 0.11
Nodes (4): ServerService, ServiceLog, ServerServiceOptions, ServerServiceChecks

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 11 - "FileListAdapter"
Cohesion: 0.09
Nodes (4): FileListAdapter, DiffUtil.Callback, FooterHolder, Listener

### Community 13 - "failure"
Cohesion: 0.10
Nodes (52): cleanEvents(), describeSessionEnd(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet() (+44 more)

### Community 14 - "MainWindow"
Cohesion: 0.07
Nodes (10): Application, App, AppLaunchOptions, KeyStoreDialog, WebView, Window, MainWindow, ClientStore (+2 more)

### Community 18 - "makeFiles"
Cohesion: 0.15
Nodes (37): child(), exists(), inside(), makeFiles(), cacheGet(), cacheSet(), collectTrashDir(), deleteTrashEntry() (+29 more)

### Community 19 - "AppLock"
Cohesion: 0.15
Nodes (10): ReconnectPolicy, Action, OPEN_FRESH_STREAM, RELOAD_SCREENS, RESUME_SESSION, STOP_MANUAL, STOP_TERMINAL, Decision (+2 more)

### Community 21 - "Task"
Cohesion: 0.08
Nodes (6): DesktopControlEvent, PcmHeader, BlockAlign, IdentityStartup, RdpLauncher, Program

### Community 22 - "desktop.mjs"
Cohesion: 0.17
Nodes (5): AppError, InvalidInput, ServerResponse, Progress, Step

### Community 25 - "SharedPreview.java"
Cohesion: 0.08
Nodes (6): PhoneStorage, SharedPreview, Entry, Stream, ConfirmSign, TailscaleApp

### Community 26 - ".loadPage"
Cohesion: 0.13
Nodes (3): Section, GridLayoutManager.SpanSizeLookup, RecyclerView.OnScrollListener

### Community 28 - "PinnedTlsClient"
Cohesion: 0.08
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.11
Nodes (26): boundedSize(), isPhoneRelayPath(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate() (+18 more)

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (35): protectPath(), computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode() (+27 more)

### Community 37 - "measure-desktop-pointer.mjs"
Cohesion: 0.20
Nodes (9): adb(), csc, display, events, host, native(), run, target (+1 more)

### Community 39 - "TransferProbe"
Cohesion: 0.09
Nodes (6): TransferProbe, Check, Condition, PretendLaptop, Bytes, Request

### Community 40 - "server.mjs"
Cohesion: 0.15
Nodes (15): DEFAULT_WAIT_MS, makeLongPoll(), wait(), waitMs(), exec, installedTailscaleBinary(), makeTailnetLock(), notifyIfChanged() (+7 more)

### Community 41 - "RemoteDesktopSession"
Cohesion: 0.10
Nodes (11): DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor, OwnerViewOnly, Quality (+3 more)

### Community 43 - "desktop.mjs"
Cohesion: 0.04
Nodes (59): startScheduledServer(), allowedButtons, allowedKeys, CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, CONSOLE_CHANGE_END_REASONS, CONSOLE_CHANGING, PNG_SIGNATURE (+51 more)

### Community 44 - "IntPtr"
Cohesion: 0.06
Nodes (16): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps, UacPrompt, LastInput, Snapshot, jpeg (+8 more)

### Community 45 - "makeDrive"
Cohesion: 0.45
Nodes (12): driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing(), manage() (+4 more)

### Community 47 - "WasapiLoopback"
Cohesion: 0.07
Nodes (12): WasapiLoopback, ActivationWaiter, IActivationCallback, IAgileMarker, IAsyncActivation, IAudioCaptureClient, IAudioClient, IMMDevice (+4 more)

### Community 51 - "Override"
Cohesion: 0.11
Nodes (4): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback, RdpSession.Display

### Community 52 - "DesktopHost"
Cohesion: 0.16
Nodes (3): ViewerClipboard, DesktopClipboard, DesktopProtocol

### Community 57 - "makeUacAlerts"
Cohesion: 0.10
Nodes (36): attachHelper(), answerUacPrompt(), captureLockTransition(), connectSessionHost(), desktopPackets(), empty, makeReader(), openSessionOperation() (+28 more)

### Community 58 - "ReconnectProbe"
Cohesion: 0.16
Nodes (3): ReconnectProbe, Check, FrozenLaptop

### Community 59 - "DesktopPower"
Cohesion: 0.23
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.08
Nodes (10): AudioEndpoints, IMMDevice, IMMDeviceCollection, IMMDeviceEnumerator, IPolicyConfig, IPropertyStore, MMDeviceEnumeratorCom, PolicyConfigCom (+2 more)

### Community 61 - "Design"
Cohesion: 0.17
Nodes (3): AppLockActivity, BiometricPrompt.AuthenticationCallback, Task

### Community 64 - "SavedServerEntry"
Cohesion: 0.08
Nodes (25): AppPreferences, DefaultQuality, Language, Role, Theme, ClientStoreData, Preferences, Servers (+17 more)

### Community 65 - "ReconnectProbe"
Cohesion: 0.11
Nodes (16): إلغاء التثبيت, الأمان, البناء من المصدر, المتطلبات, برايفت ريموت كنترول, تثبيت السيرفر على الكمبيوتر, تثبيت واقتران جهاز جديد, دخول ويندوز من الموبايل (اختياري) (+8 more)

### Community 68 - "DeviceIdentity"
Cohesion: 0.08
Nodes (17): 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`), 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code), 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`), 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`), 5. Tests & Report, Owner's Goal (2026-12-28), PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service, Requirements (+9 more)

### Community 69 - "system_io"
Cohesion: 0.07
Nodes (7): PrivateServer.App, PrivateServer.Core, PrivateServer.Tests, SetupLauncher, ViewerAudio, StartupManager, StartupStatus

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 72 - "Override"
Cohesion: 0.36
Nodes (4): ClipboardDelivery, Content, Send, ClipboardDeliveryTest

### Community 73 - "ServerNodeProcess"
Cohesion: 0.15
Nodes (9): ServerNodeProcess, BasicLimits, ExitCode, JobLimits, ProcessAttributes, ProcessInfo, SecurityAttributes, StartupInfo (+1 more)

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 83 - "TailnetAlerts"
Cohesion: 0.14
Nodes (4): TailnetAlerts, DecisionReceiver, LaptopPoll.Callbacks, RestartReceiver

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.18
Nodes (8): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 91 - "UacMonitor"
Cohesion: 0.15
Nodes (4): UacMonitor, ITraceWatcher, ManagementTraceWatcher, WatchersHealthy

### Community 92 - "MediaQueue"
Cohesion: 0.11
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 93 - "FileThumbnails"
Cohesion: 0.16
Nodes (3): ItemHolder, FileThumbnails, LruCache<String, Bitmap>

### Community 94 - "fixture.mjs"
Cohesion: 0.70
Nodes (4): clipFile(), PNG_SIG, readMockClip(), writeMockClip()

### Community 95 - "PromptEvent"
Cohesion: 0.16
Nodes (6): PromptEvent, at, id, phase, seq, session

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 101 - "AdminPipeClient"
Cohesion: 0.16
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 103 - "InvalidInput"
Cohesion: 0.35
Nodes (4): TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 104 - "admin.mjs"
Cohesion: 0.26
Nodes (13): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+5 more)

### Community 108 - "ServerResponse"
Cohesion: 0.08
Nodes (44): createServiceAclProtector(), execute, HELD_FILE, HELD_FILE_WAITS_MS, logConsoleToFile(), makeAudit(), emit(), finishTransfer() (+36 more)

### Community 115 - "media.mjs"
Cohesion: 0.52
Nodes (7): makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode(), thumbnail(), withThumbSlot()

### Community 116 - "Window"
Cohesion: 0.14
Nodes (13): FoldedLine, InfoPanel, RootBorder, StatusDot, StopButton, SubtitleText, TitleText, ViewOnlyButton (+5 more)

### Community 127 - "FastScrollBar"
Cohesion: 0.26
Nodes (3): FastScrollBar, RecyclerView.OnScrollListener, Callback

### Community 130 - ".share"
Cohesion: 0.06
Nodes (58): Restart-PrivateRemoteControl(), Cidrs(), Ip(), Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerCaller(), Assert-ServerPackageSources(), Assert-ServerPath() (+50 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 132 - "StopBarWindow"
Cohesion: 0.09
Nodes (9): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation (+1 more)

### Community 134 - "HostBridge.RunViewerTransferAsync"
Cohesion: 0.15
Nodes (10): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, DownloadCheckpoint, Id, Version (+2 more)

### Community 137 - "PhoneHostService"
Cohesion: 0.14
Nodes (4): PhoneHostService, Capture, Link, PhoneHostProjection.Listener

### Community 139 - "security.test.mjs"
Cohesion: 0.29
Nodes (8): fixtureScript, freePort(), generateDevice(), loopbackTailscaleRequest(), makeTempEnv(), pair(), signAndSend(), startStrictServer()

### Community 142 - "ItemHolder"
Cohesion: 0.10
Nodes (4): FastScrollBar.Callback, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>, android.net.ConnectivityManager.NetworkCallback

### Community 146 - "fixture"
Cohesion: 0.54
Nodes (8): fixture(), call(), decide(), frame(), open(), register(), request(), stop()

### Community 148 - "fixture"
Cohesion: 0.33
Nodes (7): fixture(), listen(), open(), mockReader(), line(), read(), response()

### Community 149 - "UacAlerts"
Cohesion: 0.07
Nodes (11): UacAlerts, AnswerReceiver, ConfirmAnswer, Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE (+3 more)

### Community 150 - "Mode"
Cohesion: 0.33
Nodes (6): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK

### Community 161 - "measure-desktop-pointer.mjs"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

## Knowledge Gaps
- **125 isolated node(s):** `ShowWithoutActivation`, `CreateParams`, `ShowWithoutActivation`, `CreateParams`, `ShowWithoutActivation` (+120 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 618 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **90 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Verified Root Causes` connect `DeviceIdentity` to `ServerResponse`?**
  _High betweenness centrality (0.174) - this node is a cross-community bridge._
- **What connects `ShowWithoutActivation`, `CreateParams`, `ShowWithoutActivation` to the rest of the system?**
  _125 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Native` be split into smaller, more focused modules?**
  _Cohesion score 0.06806526806526807 - nodes in this community are weakly interconnected._
- **Why does `protectLocalState()` connect `ServerResponse` to `makeAuth`, `desktop.mjs`, `DeviceIdentity`?**
  _High betweenness centrality (0.173) - this node is a cross-community bridge._
- **Should `.showHud` be split into smaller, more focused modules?**
  _Cohesion score 0.10372340425531915 - nodes in this community are weakly interconnected._
- **Why does `SessionService` connect `SessionService` to `system_io`, `ServerServiceOptions`, `Native`, `DeviceAuth.java`, `Request`, `MediaPlaybackActivity.java`, `Task`, `UacMonitor`, `PinnedTlsClient`?**
  _High betweenness centrality (0.166) - this node is a cross-community bridge._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.04982953055337005 - nodes in this community are weakly interconnected._