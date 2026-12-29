# Graph Report - Private Remote Control - GitHub  (2026-12-30)

## Corpus Check
- 185 files · ~233,430 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 29 file(s) not represented in the graph (top: .xml 13, .cmd 4, (none) 3)

## Summary
- 3872 nodes · 11522 edges · 162 communities (76 shown, 86 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 816 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- Native
- .showHud
- Remote
- SessionService
- HostBridge
- ServerServiceOptions
- app.js
- DesktopActivity
- MediaPlaybackActivity.java
- DeviceAuth.java
- Native
- FileListAdapter
- PhoneHostProjection
- failure
- MainWindow
- AppSettings
- MediaPlaybackActivity.java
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
- .menu
- MediaPlaybackService
- makeAuth
- Transfers
- .beginStream
- ManagementTraceWatcher
- TransferProbe
- server.mjs
- RemoteDesktopSession
- desktop.mjs
- IntPtr
- server.test.mjs
- LibFreeRDP
- WasapiLoopback
- LaptopPoll
- GestureProbe
- Override
- DesktopHost
- JSONObject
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
- ServerNodeProcess
- DesktopPointer
- DateTime
- package.json
- PhoneHostSettingsActivity
- FileThumbnails
- Override
- UacAlerts.java
- UacAlerts
- .fingerprintAccepted
- PhoneRelayClient
- TextFocus
- PrivateServer.App.csproj
- .onPlayerError
- Transfers
- TwoFinger
- UacMonitor
- MediaQueue
- android.content.Context
- measure-desktop-pointer.mjs
- .localizedContext
- .signWithDeviceKey
- MediaQueue
- qr.js
- PatternView
- AdminPipeClient
- InvalidInput
- AdminPipeClient
- ServerResponse
- DesktopKeys
- media.mjs
- Window
- PreserveSig
- PhoneHostFramesTest.java
- .share
- PointerMode
- StopBarWindow
- StubAudioClient
- HostBridge.RunViewerTransferAsync
- .effectivePosition
- PointerWindow.SetProcessDpiAwarenessContext
- PhoneHostService
- ServerTlsProbe
- .send
- ItemHolder
- Request
- Override
- org.json.JSONObject
- AppError
- UacAlerts
- ActivationWaiter
- .ended
- android.content.BroadcastReceiver
- Response
- PointerWindow.SetProcessDpiAwarenessContext
- measure-desktop-pointer.mjs

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 160 edges
2. `DesktopActivity` - 146 edges
3. `MediaPlaybackActivity` - 121 edges
4. `SessionService` - 113 edges
5. `failure()` - 104 edges
6. `HostBridge` - 82 edges
7. `Native` - 77 edges
8. `makeDesktop()` - 67 edges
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

## Communities (162 total, 86 thin omitted)

### Community 1 - ".showHud"
Cohesion: 0.15
Nodes (4): AppLock, Secret, PASSWORD, PATTERN

### Community 3 - "SessionService"
Cohesion: 0.06
Nodes (12): SessionService, Operation, NeedsRelay, Streaming, ActiveConsoleSession, ConsoleUser, None, Other (+4 more)

### Community 4 - "HostBridge"
Cohesion: 0.13
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 5 - "ServerServiceOptions"
Cohesion: 0.12
Nodes (4): ServerService, ServiceLog, ServerServiceOptions, ServerServiceChecks

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 10 - "Native"
Cohesion: 0.07
Nodes (3): DesktopHost, FramedMicrophone, TextFocus

### Community 11 - "FileListAdapter"
Cohesion: 0.10
Nodes (4): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder

### Community 12 - "PhoneHostProjection"
Cohesion: 0.11
Nodes (3): PhoneHostFrames, PhoneHostProjection, Listener

### Community 13 - "failure"
Cohesion: 0.11
Nodes (50): describeSessionEnd(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet() (+42 more)

### Community 14 - "MainWindow"
Cohesion: 0.07
Nodes (9): Application, App, AppLaunchOptions, WebView, Window, MainWindow, ClientStore, DirectoryPath (+1 more)

### Community 17 - "MediaPlaybackActivity.java"
Cohesion: 0.29
Nodes (8): fixtureScript, freePort(), generateDevice(), loopbackTailscaleRequest(), makeTempEnv(), pair(), signAndSend(), startStrictServer()

### Community 18 - "makeFiles"
Cohesion: 0.13
Nodes (41): allowedKinds, child(), exists(), inside(), makeFiles(), cacheGet(), cacheSet(), collectTrashDir() (+33 more)

### Community 19 - "AppLock"
Cohesion: 0.15
Nodes (10): ReconnectPolicy, Action, OPEN_FRESH_STREAM, RELOAD_SCREENS, RESUME_SESSION, STOP_MANUAL, STOP_TERMINAL, Decision (+2 more)

### Community 21 - "Task"
Cohesion: 0.08
Nodes (7): DesktopControlEvent, DesktopProtocol, PcmHeader, BlockAlign, IdentityStartup, RdpLauncher, Program

### Community 22 - "desktop.mjs"
Cohesion: 0.13
Nodes (3): Transfers, Paused, Step

### Community 25 - "SharedPreview.java"
Cohesion: 0.07
Nodes (5): PhoneStorage, SharedPreview, Entry, Stream, TailscaleApp

### Community 26 - ".loadPage"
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

### Community 34 - "Transfers"
Cohesion: 0.11
Nodes (7): RelayMode, Full, Refused, Secure, SignIn, WindowsDesktopDecision, FakeTraceWatcher

### Community 39 - "TransferProbe"
Cohesion: 0.09
Nodes (6): TransferProbe, Check, Condition, PretendLaptop, Bytes, Request

### Community 40 - "server.mjs"
Cohesion: 0.09
Nodes (29): attachHelper(), answerUacPrompt(), captureLockTransition(), connectSessionHost(), desktopPackets(), empty, makeReader(), openSessionOperation() (+21 more)

### Community 41 - "RemoteDesktopSession"
Cohesion: 0.12
Nodes (11): DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor, OwnerViewOnly, Quality (+3 more)

### Community 43 - "desktop.mjs"
Cohesion: 0.05
Nodes (46): startScheduledServer(), allowedButtons, allowedKeys, cleanEvents(), CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, CONSOLE_CHANGE_END_REASONS, CONSOLE_CHANGING (+38 more)

### Community 44 - "IntPtr"
Cohesion: 0.08
Nodes (11): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+3 more)

### Community 45 - "server.test.mjs"
Cohesion: 0.13
Nodes (24): credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing() (+16 more)

### Community 47 - "WasapiLoopback"
Cohesion: 0.21
Nodes (4): WasapiLoopback, IAudioCaptureClient, LoopbackOpener, MMDeviceEnumeratorCom

### Community 51 - "Override"
Cohesion: 0.14
Nodes (3): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback

### Community 57 - "makeUacAlerts"
Cohesion: 0.16
Nodes (22): eligiblePhone(), isPromptId(), makeUacAlerts(), announce(), answer(), auditViewer(), changed(), control() (+14 more)

### Community 58 - "ReconnectProbe"
Cohesion: 0.15
Nodes (3): ReconnectProbe, Check, FrozenLaptop

### Community 59 - "DesktopPower"
Cohesion: 0.23
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.14
Nodes (9): AudioEndpoints, IMMDevice, IMMDeviceCollection, IMMDeviceEnumerator, IPropertyStore, MMDeviceEnumeratorCom, PolicyConfigCom, PropertyKey (+1 more)

### Community 61 - "Design"
Cohesion: 0.13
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
Cohesion: 0.06
Nodes (13): PrivateServer.App, PrivateServer.Core, PrivateServer.Tests, SetupLauncher, WindowsPointerMath, ViewerAudio, AppPreferences, DefaultQuality (+5 more)

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 72 - ".syncPhoneClipboardToLaptop"
Cohesion: 0.10
Nodes (5): ClipboardDelivery, Content, Send, RdpSession.Display, ClipboardDeliveryTest

### Community 73 - "ServerNodeProcess"
Cohesion: 0.54
Nodes (8): fixture(), call(), decide(), frame(), open(), register(), request(), stop()

### Community 76 - "DateTime"
Cohesion: 0.24
Nodes (3): StopBarFold, Open, ConsentProcessInfo

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 78 - "PhoneHostSettingsActivity"
Cohesion: 0.08
Nodes (13): ServerNodeProcess, BasicLimits, ExitCode, JobLimits, ProcessAttributes, ProcessInfo, SecurityAttributes, StartupInfo (+5 more)

### Community 79 - "FileThumbnails"
Cohesion: 0.13
Nodes (3): Listener, FileThumbnails, LruCache<String, Bitmap>

### Community 84 - ".fingerprintAccepted"
Cohesion: 0.07
Nodes (14): InputLogBudget, Native, AttachedDesktopHandle, AttachedDesktopName, Display, HighResolutionWaiter, Input, InputValue (+6 more)

### Community 85 - "PhoneRelayClient"
Cohesion: 0.27
Nodes (4): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps

### Community 86 - "TextFocus"
Cohesion: 0.08
Nodes (6): Design, Hero, Icon, FastScrollBar, RecyclerView.OnScrollListener, Callback

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.18
Nodes (8): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 88 - ".onPlayerError"
Cohesion: 0.18
Nodes (4): DesktopKeyboard, Sink, DesktopKeyboardTest, Recorder

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 91 - "UacMonitor"
Cohesion: 0.15
Nodes (9): UacMonitor, LivePrompt, PromptEvent, at, id, phase, seq, session (+1 more)

### Community 92 - "MediaQueue"
Cohesion: 0.12
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 94 - "measure-desktop-pointer.mjs"
Cohesion: 0.13
Nodes (13): diskCatalog(), execute, readWindowsDisks(), type, adb(), csc, display, events (+5 more)

### Community 96 - ".signWithDeviceKey"
Cohesion: 0.33
Nodes (7): fixture(), listen(), open(), mockReader(), line(), read(), response()

### Community 97 - "MediaQueue"
Cohesion: 0.25
Nodes (6): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 103 - "InvalidInput"
Cohesion: 0.35
Nodes (4): TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 104 - "AdminPipeClient"
Cohesion: 0.21
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 108 - "ServerResponse"
Cohesion: 0.07
Nodes (57): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+49 more)

### Community 115 - "media.mjs"
Cohesion: 0.33
Nodes (10): exec, findFfmpeg(), isFile(), makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode() (+2 more)

### Community 116 - "Window"
Cohesion: 0.12
Nodes (15): KeyStoreDialog, FoldedLine, InfoPanel, RootBorder, StatusDot, StopButton, SubtitleText, TitleText (+7 more)

### Community 127 - "PreserveSig"
Cohesion: 0.18
Nodes (3): IAudioClient, IMMDevice, IMMDeviceEnumerator

### Community 130 - ".share"
Cohesion: 0.06
Nodes (58): Restart-PrivateRemoteControl(), Cidrs(), Ip(), Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerCaller(), Assert-ServerPackageSources(), Assert-ServerPath() (+50 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 132 - "StopBarWindow"
Cohesion: 0.11
Nodes (8): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation

### Community 134 - "HostBridge.RunViewerTransferAsync"
Cohesion: 0.15
Nodes (10): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, DownloadCheckpoint, Id, Version (+2 more)

### Community 137 - "PhoneHostService"
Cohesion: 0.05
Nodes (7): PhoneControlService, PhoneHostService, Capture, Link, PhoneHostProjection.Listener, PhoneHostSettingsActivity, PhoneRelayClient

### Community 138 - "ServerTlsProbe"
Cohesion: 0.14
Nodes (4): TailnetAlerts, ConfirmSign, DecisionReceiver, LaptopPoll.Callbacks

### Community 140 - ".send"
Cohesion: 0.27
Nodes (3): PhoneHostTrust, AnswerReceiver, RestartReceiver

### Community 142 - "ItemHolder"
Cohesion: 0.09
Nodes (4): FastScrollBar.Callback, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>, android.net.ConnectivityManager.NetworkCallback

### Community 144 - "Override"
Cohesion: 0.21
Nodes (3): ConfirmAnswer, LaptopPoll.Callbacks, ConnectivityManager.NetworkCallback

### Community 147 - "AppError"
Cohesion: 0.25
Nodes (4): AppError, InvalidInput, ServerResponse, Progress

### Community 149 - "UacAlerts"
Cohesion: 0.19
Nodes (6): Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll

### Community 152 - "ActivationWaiter"
Cohesion: 0.31
Nodes (4): ActivationWaiter, IActivationCallback, IAgileMarker, IAsyncActivation

### Community 161 - "measure-desktop-pointer.mjs"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

## Knowledge Gaps
- **125 isolated node(s):** `TOUCH`, `MOUSE`, `BOTH`, `UNDECIDED`, `PINCH` (+120 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 619 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **86 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `protectLocalState()` connect `ServerResponse` to `DeviceIdentity`?**
  _High betweenness centrality (0.210) - this node is a cross-community bridge._
- **What connects `TOUCH`, `MOUSE`, `BOTH` to the rest of the system?**
  _125 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.0649736902310684 - nodes in this community are weakly interconnected._
- **Why does `Verified Root Causes` connect `DeviceIdentity` to `ServerResponse`?**
  _High betweenness centrality (0.210) - this node is a cross-community bridge._
- **Should `HostBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.1344632768361582 - nodes in this community are weakly interconnected._
- **Why does `PinnedTlsClient` connect `PinnedTlsClient` to `HostBridge`, `system_io`, `HostBridge.RunViewerTransferAsync`, `DeviceIdentity`, `AdminPipeClient`, `DeviceAuth.java`, `RemoteDesktopSession`, `MainWindow`, `Task`?**
  _High betweenness centrality (0.129) - this node is a cross-community bridge._
- **Should `ServerServiceOptions` be split into smaller, more focused modules?**
  _Cohesion score 0.11942959001782531 - nodes in this community are weakly interconnected._