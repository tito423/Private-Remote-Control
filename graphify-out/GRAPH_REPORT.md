# Graph Report - wt-prc-typing  (2026-12-30)

## Corpus Check
- 192 files · ~231,433 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 30 file(s) not represented in the graph (top: .xml 13, (none) 4, .cmd 4)

## Summary
- 3831 nodes · 11390 edges · 162 communities (77 shown, 85 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 805 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `4f83385d`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- AppLockProbe
- android.content.Context
- Remote
- SessionService
- HostBridge
- ServerServiceOptions
- app.js
- DesktopActivity
- StopBarWindow
- ServerTlsProbe
- DesktopHost
- FileListAdapter
- PhoneHostProjection
- failure
- MainWindow
- AppSettings
- security.test.mjs
- makeFiles
- ReconnectPolicy
- ScreenView
- Program
- org.json.JSONObject
- DpapiNative
- ServerTls
- android.net.Uri
- .loadPage
- .filePage
- Task
- PointerProbe
- makePhoneRelay
- .menu
- MediaPlaybackService
- makeAuth
- WindowsDesktopDecision
- MainActivity
- ManagementTraceWatcher
- TransferProbe
- tailnet-lock.mjs
- RemoteDesktopSession
- PrivateServer.Core
- desktop.mjs
- IntPtr
- makeDrive
- LibFreeRDP
- WasapiLoopback.StreamAudio
- Request
- GestureProbe
- Override
- ViewerClipboard
- JSONObject
- java.security.cert.X509Certificate
- MediaPlaybackActivity
- desktop-session-host.test.mjs
- ReconnectProbe
- DesktopPower
- AudioEndpoints
- AppLockActivity
- RdpSession
- Callbacks
- SavedServerEntry
- برايفت ريموت كنترول
- UacAlertProbe
- .createScreen
- DeviceIdentity
- DesktopResume
- ClipboardDelivery
- fixture
- MainWindow.xaml.cs
- DesktopPointer
- StopBarFold
- package.json
- DllImport
- session-service-install-paths.ps1
- Override
- UacAlerts.java
- UacAlerts
- Native
- PhoneMic
- Design.java
- PrivateServer.App.csproj
- DesktopKeyboard
- DeviceAuth
- TwoFinger
- UacMonitor.CaptureUntilReady
- PipeStream
- enable-windows-sign-in.ps1
- UacMonitor
- DesktopHost.MapCoordinate
- fixture
- Mode
- qr.js
- PatternView
- LaptopPoll
- TaskHost
- admin.mjs
- server.mjs
- IPolicyConfig
- media.mjs
- Window
- IAudioClient
- server-service-install-paths.ps1
- PointerMode
- Indicator
- IMMDevice
- HashSet
- android.view.View
- .backgroundWarning
- PhoneHostService
- TailnetAlerts
- android.content.BroadcastReceiver
- Override
- ServerAdminPipe
- system_io
- MediaQueue
- StartupManager.QueryStatus
- App
- UacPoll
- AppPreferences
- TextWatcher
- LocalizedActivity
- DownloadCheckpoint
- Private Remote Control LocalSystem service

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 160 edges
2. `DesktopActivity` - 146 edges
3. `MediaPlaybackActivity` - 121 edges
4. `SessionService` - 112 edges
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
- `fixture()` --calls--> `makeDesktop()`  [EXTRACTED]
  test/desktop-service-operations.test.mjs → desktop/desktop.mjs

## Import Cycles
- None detected.

## Communities (162 total, 85 thin omitted)

### Community 1 - "android.content.Context"
Cohesion: 0.10
Nodes (6): AppLock, Secret, PASSWORD, PATTERN, DesktopKeys, PhoneFiles

### Community 3 - "SessionService"
Cohesion: 0.06
Nodes (16): SessionService, Operation, NeedsRelay, Streaming, ActiveConsoleSession, ConsoleUser, None, Other (+8 more)

### Community 4 - "HostBridge"
Cohesion: 0.12
Nodes (8): Identity, HostBridge, CanCaptureViewerKeys, Ui, ViewerTransfer, Download, Id, Progress

### Community 5 - "ServerServiceOptions"
Cohesion: 0.11
Nodes (4): ServerService, ServiceLog, ServerServiceOptions, ServerServiceChecks

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 7 - "DesktopActivity"
Cohesion: 0.08
Nodes (3): DesktopActivity, RemoteChoice, SessionEndEvent

### Community 10 - "DesktopHost"
Cohesion: 0.08
Nodes (3): DesktopHost, FramedMicrophone, TextFocus

### Community 11 - "FileListAdapter"
Cohesion: 0.06
Nodes (7): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder, Listener, FileThumbnails, LruCache<String, Bitmap>

### Community 12 - "PhoneHostProjection"
Cohesion: 0.10
Nodes (4): PhoneHostFrames, PhoneHostProjection, Listener, PhoneHostFramesTest

### Community 13 - "failure"
Cohesion: 0.11
Nodes (50): describeSessionEnd(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet() (+42 more)

### Community 14 - "MainWindow"
Cohesion: 0.06
Nodes (14): WebView, Window, MainWindow, AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent (+6 more)

### Community 17 - "security.test.mjs"
Cohesion: 0.29
Nodes (8): fixtureScript, freePort(), generateDevice(), loopbackTailscaleRequest(), makeTempEnv(), pair(), signAndSend(), startStrictServer()

### Community 18 - "makeFiles"
Cohesion: 0.13
Nodes (41): allowedKinds, child(), exists(), inside(), makeFiles(), cacheGet(), cacheSet(), collectTrashDir() (+33 more)

### Community 19 - "ReconnectPolicy"
Cohesion: 0.15
Nodes (10): ReconnectPolicy, Action, OPEN_FRESH_STREAM, RELOAD_SCREENS, RESUME_SESSION, STOP_MANUAL, STOP_TERMINAL, Decision (+2 more)

### Community 21 - "Program"
Cohesion: 0.07
Nodes (5): PcmHeader, BlockAlign, IdentityStartup, RdpLauncher, Program

### Community 22 - "org.json.JSONObject"
Cohesion: 0.11
Nodes (7): AppError, InvalidInput, ServerResponse, Transfers, Paused, Progress, Step

### Community 25 - "android.net.Uri"
Cohesion: 0.08
Nodes (5): PhoneStorage, SharedPreview, Entry, Stream, TailscaleApp

### Community 26 - ".loadPage"
Cohesion: 0.09
Nodes (6): FastScrollBar, RecyclerView.OnScrollListener, Callback, Section, GridLayoutManager.SpanSizeLookup, RecyclerView.OnScrollListener

### Community 28 - "Task"
Cohesion: 0.11
Nodes (10): ClientTransferProgress, PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey (+2 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.11
Nodes (26): boundedSize(), isPhoneRelayPath(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate() (+18 more)

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (35): protectPath(), computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode() (+27 more)

### Community 34 - "WindowsDesktopDecision"
Cohesion: 0.11
Nodes (3): Request, WindowsDesktopDecision, FakeTraceWatcher

### Community 39 - "TransferProbe"
Cohesion: 0.09
Nodes (6): TransferProbe, Check, Condition, PretendLaptop, Bytes, Request

### Community 40 - "tailnet-lock.mjs"
Cohesion: 0.15
Nodes (15): DEFAULT_WAIT_MS, makeLongPoll(), wait(), waitMs(), exec, installedTailscaleBinary(), makeTailnetLock(), notifyIfChanged() (+7 more)

### Community 41 - "RemoteDesktopSession"
Cohesion: 0.11
Nodes (11): DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor, OwnerViewOnly, Quality (+3 more)

### Community 42 - "PrivateServer.Core"
Cohesion: 0.16
Nodes (3): PrivateServer.Core, PrivateServer.Tests, ViewerAudio

### Community 43 - "desktop.mjs"
Cohesion: 0.04
Nodes (53): allowedButtons, allowedKeys, cleanEvents(), CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, CONSOLE_CHANGE_END_REASONS, CONSOLE_CHANGING, PNG_SIGNATURE (+45 more)

### Community 44 - "IntPtr"
Cohesion: 0.07
Nodes (12): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+4 more)

### Community 45 - "makeDrive"
Cohesion: 0.45
Nodes (12): driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing(), manage() (+4 more)

### Community 47 - "WasapiLoopback.StreamAudio"
Cohesion: 0.18
Nodes (5): WasapiLoopback, IAudioCaptureClient, IMMDevice, IMMDeviceEnumerator, MMDeviceEnumeratorCom

### Community 51 - "Override"
Cohesion: 0.10
Nodes (4): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback, RdpSession.Display

### Community 52 - "ViewerClipboard"
Cohesion: 0.12
Nodes (4): ViewerClipboard, DesktopClipboard, DesktopControlEvent, DesktopProtocol

### Community 57 - "desktop-session-host.test.mjs"
Cohesion: 0.07
Nodes (43): startScheduledServer(), attachHelper(), openLockScreen(), answerUacPrompt(), captureLockTransition(), connectSessionHost(), desktopPackets(), empty (+35 more)

### Community 58 - "ReconnectProbe"
Cohesion: 0.16
Nodes (3): ReconnectProbe, Check, FrozenLaptop

### Community 59 - "DesktopPower"
Cohesion: 0.23
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.18
Nodes (5): AudioEndpoints, IMMDeviceCollection, IMMDeviceEnumerator, MMDeviceEnumeratorCom, PolicyConfigCom

### Community 61 - "AppLockActivity"
Cohesion: 0.10
Nodes (3): AppLockActivity, BiometricPrompt.AuthenticationCallback, Task

### Community 64 - "SavedServerEntry"
Cohesion: 0.12
Nodes (17): SavedServerEntry, CertificateKey, DeviceId, Favorite, Host, Id, InputMode, LastConnectedAt (+9 more)

### Community 65 - "برايفت ريموت كنترول"
Cohesion: 0.11
Nodes (16): إلغاء التثبيت, الأمان, البناء من المصدر, المتطلبات, برايفت ريموت كنترول, تثبيت السيرفر على الكمبيوتر, تثبيت واقتران جهاز جديد, دخول ويندوز من الموبايل (اختياري) (+8 more)

### Community 68 - "DeviceIdentity"
Cohesion: 0.07
Nodes (17): 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`), 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code), 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`), 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`), 5. Tests & Report, Owner's Goal (2026-12-28), PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service, Requirements (+9 more)

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 72 - "ClipboardDelivery"
Cohesion: 0.36
Nodes (4): ClipboardDelivery, Content, Send, ClipboardDeliveryTest

### Community 73 - "fixture"
Cohesion: 0.54
Nodes (8): fixture(), call(), decide(), frame(), open(), register(), request(), stop()

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 78 - "DllImport"
Cohesion: 0.09
Nodes (13): ServerNodeProcess, BasicLimits, ExitCode, JobLimits, ProcessAttributes, ProcessInfo, SecurityAttributes, StartupInfo (+5 more)

### Community 79 - "session-service-install-paths.ps1"
Cohesion: 0.31
Nodes (10): Assert-InstalledService(), Assert-SessionDirectory(), Assert-SessionExecutable(), Copy-SessionPackageToStage(), Initialize-SessionDirectory(), Invoke-SessionServiceControl(), Set-SessionServiceLabel(), Start-SessionAndWait() (+2 more)

### Community 83 - "UacAlerts"
Cohesion: 0.08
Nodes (4): ConfirmSign, UacAlerts, ConfirmAnswer, ConnectivityManager.NetworkCallback

### Community 84 - "Native"
Cohesion: 0.06
Nodes (14): InputLogBudget, Native, AttachedDesktopHandle, AttachedDesktopName, Display, HighResolutionWaiter, Input, InputValue (+6 more)

### Community 85 - "PhoneMic"
Cohesion: 0.27
Nodes (4): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.18
Nodes (8): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 88 - "DesktopKeyboard"
Cohesion: 0.18
Nodes (4): DesktopKeyboard, Sink, DesktopKeyboardTest, Recorder

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 91 - "UacMonitor.CaptureUntilReady"
Cohesion: 0.22
Nodes (7): LivePrompt, PromptEvent, at, id, phase, seq, session

### Community 92 - "PipeStream"
Cohesion: 0.12
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 94 - "UacMonitor"
Cohesion: 0.18
Nodes (3): UacMonitor, ConsentProcessInfo, WatchersHealthy

### Community 96 - "fixture"
Cohesion: 0.33
Nodes (7): fixture(), listen(), open(), mockReader(), line(), read(), response()

### Community 97 - "Mode"
Cohesion: 0.33
Nodes (6): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 103 - "TaskHost"
Cohesion: 0.38
Nodes (4): TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 104 - "admin.mjs"
Cohesion: 0.26
Nodes (13): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+5 more)

### Community 108 - "server.mjs"
Cohesion: 0.07
Nodes (51): createServiceAclProtector(), execute, HELD_FILE, HELD_FILE_WAITS_MS, logConsoleToFile(), makeAudit(), emit(), finishTransfer() (+43 more)

### Community 115 - "media.mjs"
Cohesion: 0.33
Nodes (10): exec, findFfmpeg(), isFile(), makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode() (+2 more)

### Community 116 - "Window"
Cohesion: 0.13
Nodes (14): KeyStoreDialog, FoldedLine, InfoPanel, RootBorder, StatusDot, StopButton, SubtitleText, TitleText (+6 more)

### Community 130 - "server-service-install-paths.ps1"
Cohesion: 0.08
Nodes (46): Restart-PrivateRemoteControl(), Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerCaller(), Assert-ServerPackageSources(), Assert-ServerPath(), Copy-VerifiedServerFile(), Get-ChangedServerFiles() (+38 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 132 - "Indicator"
Cohesion: 0.09
Nodes (9): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation (+1 more)

### Community 133 - "IMMDevice"
Cohesion: 0.33
Nodes (4): IMMDevice, IPropertyStore, PropertyKey, PropVariant

### Community 135 - "android.view.View"
Cohesion: 0.12
Nodes (3): SeekBar.OnSeekBarChangeListener, GestureDetector.SimpleOnGestureListener, View.OnTouchListener

### Community 137 - "PhoneHostService"
Cohesion: 0.06
Nodes (6): PhoneControlService, PhoneHostService, Capture, Link, PhoneHostProjection.Listener, PhoneHostSettingsActivity

### Community 138 - "TailnetAlerts"
Cohesion: 0.18
Nodes (3): TailnetAlerts, DecisionReceiver, LaptopPoll.Callbacks

### Community 140 - "android.content.BroadcastReceiver"
Cohesion: 0.27
Nodes (3): PhoneHostTrust, AnswerReceiver, RestartReceiver

### Community 142 - "Override"
Cohesion: 0.10
Nodes (4): FastScrollBar.Callback, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>, android.net.ConnectivityManager.NetworkCallback

### Community 147 - "App"
Cohesion: 0.38
Nodes (3): Application, App, AppLaunchOptions

### Community 149 - "UacPoll"
Cohesion: 0.18
Nodes (7): Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll, LaptopPoll.Callbacks

### Community 150 - "AppPreferences"
Cohesion: 0.40
Nodes (5): AppPreferences, DefaultQuality, Language, Role, Theme

### Community 156 - "DownloadCheckpoint"
Cohesion: 0.40
Nodes (3): DownloadCheckpoint, Id, Version

### Community 161 - "Private Remote Control LocalSystem service"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

## Knowledge Gaps
- **125 isolated node(s):** `TOUCH`, `MOUSE`, `BOTH`, `UNDECIDED`, `PINCH` (+120 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 615 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **85 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Verified Root Causes` connect `DeviceIdentity` to `server.mjs`?**
  _High betweenness centrality (0.205) - this node is a cross-community bridge._
- **What connects `TOUCH`, `MOUSE`, `BOTH` to the rest of the system?**
  _125 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `android.content.Context` be split into smaller, more focused modules?**
  _Cohesion score 0.09803921568627451 - nodes in this community are weakly interconnected._
- **Why does `protectLocalState()` connect `server.mjs` to `makeAuth`, `DeviceIdentity`?**
  _High betweenness centrality (0.196) - this node is a cross-community bridge._
- **Should `Remote` be split into smaller, more focused modules?**
  _Cohesion score 0.1014799154334038 - nodes in this community are weakly interconnected._
- **Why does `SessionService` connect `SessionService` to `MediaPlaybackActivity.java`, `WindowsDesktopDecision`, `SessionService.cs`, `ServerServiceOptions`, `DllImport`, `Program`, `Task`, `UacMonitor`?**
  _High betweenness centrality (0.141) - this node is a cross-community bridge._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.059781488352916926 - nodes in this community are weakly interconnected._