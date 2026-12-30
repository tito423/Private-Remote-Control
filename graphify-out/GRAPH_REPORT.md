# Graph Report - wt-prc-capture  (2026-12-30)

## Corpus Check
- 196 files · ~237,419 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 30 file(s) not represented in the graph (top: .xml 13, (none) 4, .cmd 4)

## Summary
- 3965 nodes · 11740 edges · 177 communities (76 shown, 101 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 830 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `3d806e0c`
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
- .toast
- PhoneHostSettingsActivity
- ServerTlsProbe
- DesktopHost
- FileListAdapter
- PhoneHostProjection
- failure
- MainWindow
- AppSettings
- system
- makeFiles
- ReconnectPolicy
- ScreenView
- Program
- .put
- DpapiNative
- ServerTls
- android.net.Uri
- Override
- .filePage
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- DxgiNative
- MediaPlaybackService
- makeAuth
- WindowsDesktopDecision
- .beginStream
- system_runtime_interopservices
- ManagementTraceWatcher
- TransferProbe
- desktop.mjs
- Task
- DesktopActivity.java
- files.mjs
- IntPtr
- link-drive.mjs
- LibFreeRDP
- WasapiLoopback
- Request
- GestureProbe
- Override
- ViewerClipboard
- MainActivity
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
- DeviceIdentity
- system_io
- DesktopResume
- .fetchRemoteClipboard
- fixture
- DesktopActivity
- DesktopPointer
- UacMonitor.CaptureUntilReady
- package.json
- ServerNodeProcess
- FileThumbnails
- Override
- UacAlerts.java
- UacAlerts
- Native
- PhoneMic
- android.view.View
- PrivateServer.App.csproj
- DesktopKeyboard
- DeviceAuth
- TwoFinger
- UacMonitor
- PipeStream
- DesktopKeys
- measure-desktop-pointer.mjs
- DesktopDuplicationThread
- PhoneControlService
- Mode
- qr.js
- PatternView
- LaptopPoll
- TaskHost
- AdminPipeClient
- server.mjs
- IPolicyConfig
- DxgiCapture
- StopBarWindow
- PreserveSig
- PhoneHostFramesTest
- server-service-install-paths.ps1
- PointerMode
- Indicator
- StubAudioClient
- ViewerTransfer
- .effectivePosition
- .backgroundWarning
- PhoneHostService
- android.content.Intent
- PhoneHostTrust
- .go
- ServerAdminPipe
- Override
- Transfers
- org.json.JSONObject
- .showPrompt
- WasapiLoopback.TryOpenProcessLoopback
- LocalizedActivity
- WindowsDesktopDecision.UacMonitorRecoversWatchersAndPollsSafetyNet
- PointerWindow.SetProcessDpiAwarenessContext
- Requirements
- Contract: Task Manager + one-tap Windows theme (PRC 2.5.0)
- Private Remote Control LocalSystem service
- Override
- DesktopCapture
- WasapiLoopback.TryOpenEndpointLoopback
- makeTailnetLock
- StartupManager.QueryStatus
- PromptEvent
- HashSet
- fixture.mjs
- AppPreferences
- WindowsPointerMath
- Check

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 160 edges
2. `DesktopActivity` - 146 edges
3. `MediaPlaybackActivity` - 121 edges
4. `SessionService` - 113 edges
5. `failure()` - 104 edges
6. `HostBridge` - 82 edges
7. `Native` - 77 edges
8. `makeDesktop()` - 67 edges
9. `DesktopHost` - 54 edges
10. `Transfers` - 54 edges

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

## Communities (177 total, 101 thin omitted)

### Community 1 - "android.content.Context"
Cohesion: 0.17
Nodes (4): AppLock, Secret, PASSWORD, PATTERN

### Community 3 - "SessionService"
Cohesion: 0.05
Nodes (21): SessionService, Operation, NeedsRelay, Streaming, ActiveConsoleSession, BasicJobLimits, ConsoleUser, None (+13 more)

### Community 4 - "HostBridge"
Cohesion: 0.14
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 5 - "ServerServiceOptions"
Cohesion: 0.12
Nodes (4): ServerService, ServiceLog, ServerServiceOptions, ServerServiceChecks

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 10 - "DesktopHost"
Cohesion: 0.08
Nodes (3): DesktopHost, FramedMicrophone, TextFocus

### Community 11 - "FileListAdapter"
Cohesion: 0.10
Nodes (4): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder

### Community 13 - "failure"
Cohesion: 0.09
Nodes (60): describeSessionEnd(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet() (+52 more)

### Community 14 - "MainWindow"
Cohesion: 0.07
Nodes (12): Application, App, AppLaunchOptions, WebView, Window, MainWindow, ClientStore, DirectoryPath (+4 more)

### Community 15 - "AppSettings"
Cohesion: 0.07
Nodes (4): AppSettings, Laptop, android.net.ConnectivityManager.NetworkCallback, TailscaleApp

### Community 18 - "makeFiles"
Cohesion: 0.15
Nodes (34): child(), exists(), inside(), makeFiles(), cacheGet(), cacheSet(), collectTrashDir(), deleteTrashEntry() (+26 more)

### Community 19 - "ReconnectPolicy"
Cohesion: 0.15
Nodes (10): ReconnectPolicy, Action, OPEN_FRESH_STREAM, RELOAD_SCREENS, RESUME_SESSION, STOP_MANUAL, STOP_TERMINAL, Decision (+2 more)

### Community 21 - "Program"
Cohesion: 0.08
Nodes (4): DesktopControlEvent, PcmHeader, BlockAlign, Program

### Community 22 - ".put"
Cohesion: 0.15
Nodes (5): AppError, InvalidInput, ServerResponse, Progress, Step

### Community 25 - "android.net.Uri"
Cohesion: 0.11
Nodes (4): PhoneStorage, SharedPreview, Entry, Stream

### Community 26 - "Override"
Cohesion: 0.07
Nodes (6): Section, GridLayoutManager.SpanSizeLookup, FastScrollBar.Callback, RecyclerView.OnScrollListener, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>

### Community 28 - "PinnedTlsClient"
Cohesion: 0.10
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.11
Nodes (26): boundedSize(), isPhoneRelayPath(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate() (+18 more)

### Community 31 - "DxgiNative"
Cohesion: 0.08
Nodes (15): DxgiNative, Acquire, CopyResource, CreateTexture, Duplicate, Enumerate, FrameInfo, GetOutputDesc (+7 more)

### Community 33 - "makeAuth"
Cohesion: 0.10
Nodes (47): constantEqual(), json(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo(), getTailscaleCached(), persistConfigMutation() (+39 more)

### Community 39 - "TransferProbe"
Cohesion: 0.09
Nodes (6): TransferProbe, Check, Condition, PretendLaptop, Bytes, Request

### Community 40 - "desktop.mjs"
Cohesion: 0.06
Nodes (41): allowedButtons, allowedKeys, CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, CONSOLE_CHANGE_END_REASONS, CONSOLE_CHANGING, attachHelper(), PNG_SIGNATURE (+33 more)

### Community 41 - "Task"
Cohesion: 0.09
Nodes (12): ClientTransferProgress, DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor, OwnerViewOnly (+4 more)

### Community 43 - "files.mjs"
Cohesion: 0.06
Nodes (40): execute, queryTailscaleStatus(), cleanEvents(), state, diskCatalog(), execute, readWindowsDisks(), type (+32 more)

### Community 44 - "IntPtr"
Cohesion: 0.08
Nodes (11): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+3 more)

### Community 45 - "link-drive.mjs"
Cohesion: 0.18
Nodes (20): driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing(), manage() (+12 more)

### Community 47 - "WasapiLoopback"
Cohesion: 0.20
Nodes (4): WasapiLoopback, IAudioCaptureClient, LoopbackOpener, MMDeviceEnumeratorCom

### Community 51 - "Override"
Cohesion: 0.17
Nodes (3): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback

### Community 52 - "ViewerClipboard"
Cohesion: 0.16
Nodes (3): ViewerClipboard, DesktopClipboard, DesktopProtocol

### Community 53 - "MainActivity"
Cohesion: 0.09
Nodes (4): MainActivity, FileListAdapter.Listener, Get, Use

### Community 57 - "desktop-session-host.test.mjs"
Cohesion: 0.08
Nodes (31): startScheduledServer(), eligiblePhone(), isPromptId(), makeUacAlerts(), announce(), answer(), auditViewer(), changed() (+23 more)

### Community 59 - "DesktopPower"
Cohesion: 0.23
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.13
Nodes (9): AudioEndpoints, IMMDevice, IMMDeviceCollection, IMMDeviceEnumerator, IPropertyStore, MMDeviceEnumeratorCom, PolicyConfigCom, PropertyKey (+1 more)

### Community 61 - "AppLockActivity"
Cohesion: 0.15
Nodes (3): AppLockActivity, BiometricPrompt.AuthenticationCallback, Task

### Community 64 - "SavedServerEntry"
Cohesion: 0.12
Nodes (17): SavedServerEntry, CertificateKey, DeviceId, Favorite, Host, Id, InputMode, LastConnectedAt (+9 more)

### Community 65 - "برايفت ريموت كنترول"
Cohesion: 0.11
Nodes (16): إلغاء التثبيت, الأمان, البناء من المصدر, المتطلبات, برايفت ريموت كنترول, تثبيت السيرفر على الكمبيوتر, تثبيت واقتران جهاز جديد, دخول ويندوز من الموبايل (اختياري) (+8 more)

### Community 68 - "DeviceIdentity"
Cohesion: 0.13
Nodes (7): DeviceIdentity, FingerprintHex, IsExportable, KeyName, PublicKeyPem, PublicKeySpkiDer, ShortFingerprint

### Community 69 - "system_io"
Cohesion: 0.15
Nodes (5): PrivateServer.Core, PrivateServer.Tests, ViewerAudio, IdentityStartup, RdpLauncher

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 72 - ".fetchRemoteClipboard"
Cohesion: 0.16
Nodes (5): ClipboardDelivery, Content, Send, RdpSession.Display, ClipboardDeliveryTest

### Community 73 - "fixture"
Cohesion: 0.54
Nodes (8): fixture(), call(), decide(), frame(), open(), register(), request(), stop()

### Community 76 - "UacMonitor.CaptureUntilReady"
Cohesion: 0.19
Nodes (3): StopBarFold, Open, LivePrompt

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 78 - "ServerNodeProcess"
Cohesion: 0.14
Nodes (9): ServerNodeProcess, BasicLimits, ExitCode, JobLimits, ProcessAttributes, ProcessInfo, SecurityAttributes, StartupInfo (+1 more)

### Community 79 - "FileThumbnails"
Cohesion: 0.12
Nodes (3): Listener, FileThumbnails, LruCache<String, Bitmap>

### Community 84 - "Native"
Cohesion: 0.06
Nodes (14): InputLogBudget, Native, AttachedDesktopHandle, AttachedDesktopName, Display, HighResolutionWaiter, Input, InputValue (+6 more)

### Community 85 - "PhoneMic"
Cohesion: 0.27
Nodes (4): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps

### Community 86 - "android.view.View"
Cohesion: 0.09
Nodes (6): Design, Hero, Icon, FastScrollBar, RecyclerView.OnScrollListener, Callback

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.18
Nodes (8): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 88 - "DesktopKeyboard"
Cohesion: 0.18
Nodes (4): DesktopKeyboard, Sink, DesktopKeyboardTest, Recorder

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 92 - "PipeStream"
Cohesion: 0.12
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 94 - "measure-desktop-pointer.mjs"
Cohesion: 0.20
Nodes (9): adb(), csc, display, events, host, native(), run, target (+1 more)

### Community 95 - "DesktopDuplicationThread"
Cohesion: 0.17
Nodes (10): DesktopDuplicationThread, DrawCursor, IDesktopDuplication, DrawCursor, CaptureUpdate, Pending, Unchanged, Updated (+2 more)

### Community 97 - "Mode"
Cohesion: 0.33
Nodes (6): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 103 - "TaskHost"
Cohesion: 0.38
Nodes (4): TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 104 - "AdminPipeClient"
Cohesion: 0.16
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 108 - "server.mjs"
Cohesion: 0.08
Nodes (44): createServiceAclProtector(), execute, HELD_FILE, HELD_FILE_WAITS_MS, logConsoleToFile(), makeAudit(), emit(), finishTransfer() (+36 more)

### Community 116 - "StopBarWindow"
Cohesion: 0.09
Nodes (14): FoldedLine, InfoPanel, RootBorder, StatusDot, StopButton, SubtitleText, TitleText, ViewOnlyButton (+6 more)

### Community 130 - "server-service-install-paths.ps1"
Cohesion: 0.06
Nodes (58): Restart-PrivateRemoteControl(), Cidrs(), Ip(), Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerCaller(), Assert-ServerPackageSources(), Assert-ServerPath() (+50 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 132 - "Indicator"
Cohesion: 0.10
Nodes (9): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation (+1 more)

### Community 134 - "ViewerTransfer"
Cohesion: 0.22
Nodes (7): ViewerTransfer, Download, Id, Progress, DownloadCheckpoint, Id, Version

### Community 137 - "PhoneHostService"
Cohesion: 0.13
Nodes (4): PhoneHostService, Capture, Link, PhoneHostProjection.Listener

### Community 138 - "android.content.Intent"
Cohesion: 0.14
Nodes (5): TailnetAlerts, ConfirmSign, DecisionReceiver, AnswerReceiver, RestartReceiver

### Community 144 - "Override"
Cohesion: 0.21
Nodes (3): ConfirmAnswer, LaptopPoll.Callbacks, ConnectivityManager.NetworkCallback

### Community 149 - ".showPrompt"
Cohesion: 0.19
Nodes (6): Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll

### Community 152 - "WasapiLoopback.TryOpenProcessLoopback"
Cohesion: 0.29
Nodes (4): ActivationWaiter, IActivationCallback, IAgileMarker, IAsyncActivation

### Community 159 - "Requirements"
Cohesion: 0.18
Nodes (10): 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`), 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code), 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`), 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`), 5. Tests & Report, Owner's Goal (2026-12-28), PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service, Requirements (+2 more)

### Community 160 - "Contract: Task Manager + one-tap Windows theme (PRC 2.5.0)"
Cohesion: 0.20
Nodes (9): Android (phone) — what the user sees, Contract: Task Manager + one-tap Windows theme (PRC 2.5.0), Performance, Processes, Rules that apply to every endpoint, Safety return (rollback) for `connection` actions, Services, Startup apps (+1 more)

### Community 161 - "Private Remote Control LocalSystem service"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

### Community 166 - "makeTailnetLock"
Cohesion: 0.39
Nodes (8): makeTailnetLock(), notifyIfChanged(), pending(), read(), refresh(), sign(), watch(), parseStatus()

### Community 171 - "PromptEvent"
Cohesion: 0.33
Nodes (6): PromptEvent, at, id, phase, seq, session

### Community 173 - "fixture.mjs"
Cohesion: 0.70
Nodes (4): clipFile(), PNG_SIG, readMockClip(), writeMockClip()

### Community 174 - "AppPreferences"
Cohesion: 0.40
Nodes (5): AppPreferences, DefaultQuality, Language, Role, Theme

## Knowledge Gaps
- **134 isolated node(s):** `DrawCursor`, `DrawCursor`, `DrawCursor`, `ShowWithoutActivation`, `CreateParams` (+129 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 651 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **101 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Verified Root Causes` connect `Requirements` to `server.mjs`, `DeviceIdentity`?**
  _High betweenness centrality (0.210) - this node is a cross-community bridge._
- **What connects `DrawCursor`, `DrawCursor`, `DrawCursor` to the rest of the system?**
  _134 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Remote` be split into smaller, more focused modules?**
  _Cohesion score 0.10188261351052048 - nodes in this community are weakly interconnected._
- **Why does `protectLocalState()` connect `server.mjs` to `makeAuth`, `files.mjs`, `Requirements`?**
  _High betweenness centrality (0.210) - this node is a cross-community bridge._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.0500738188976378 - nodes in this community are weakly interconnected._
- **Why does `SessionService` connect `SessionService` to `WindowsDesktopDecision`, `ServerServiceOptions`, `Task`, `SessionService.cs`, `UacMonitor.CaptureUntilReady`, `PointerProbe.java`, `UacMonitor`, `PinnedTlsClient`?**
  _High betweenness centrality (0.160) - this node is a cross-community bridge._
- **Should `HostBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.1367231638418079 - nodes in this community are weakly interconnected._