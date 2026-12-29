# Graph Report - wt-prc-sysupdate  (2026-12-29)

## Corpus Check
- 184 files · ~218,230 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 30 file(s) not represented in the graph (top: .xml 13, (none) 4, .cmd 4)

## Summary
- 3611 nodes · 10577 edges · 161 communities (72 shown, 89 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 715 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `389e7098`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- AppLockProbe
- AppLock
- DeviceAuth
- SessionService
- HostBridge
- ServerServiceOptions
- app.js
- DesktopActivity
- FileThumbnails
- Native
- FileListAdapter
- PhoneHostProjection
- failure
- MainWindow
- AppSettings
- serve
- makeFiles
- ReconnectPolicy
- ScreenView
- Program
- org.json.JSONObject
- DpapiNative
- AppLockActivity
- android.net.Uri
- .filePage
- .home
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- .menu
- MediaPlaybackService
- makeAuth
- Transfers
- .beginStream
- MainActivity
- measure-desktop-pointer.mjs
- UacMonitor
- TransferProbe
- tailnet-lock.mjs
- Task
- PrivateServer.Core
- server.mjs
- IntPtr
- link-drive.mjs
- LibFreeRDP
- WasapiLoopback.StreamToStdout
- Remote
- GestureProbe
- Override
- ViewerClipboard
- Override
- LaptopPoll
- makeUacAlerts
- ReconnectProbe
- DesktopPower
- AudioEndpoints
- android.widget.LinearLayout
- RdpSession
- Callbacks
- SavedServerEntry
- برايفت ريموت كنترول
- UacAlertProbe
- DeviceIdentity
- system
- DesktopResume
- MediaPlaybackActivity
- fixture
- MainWindow.xaml.cs
- DesktopPointer
- package.json
- DllImport
- session-service-install-paths.ps1
- Override
- Override
- TailnetAlerts
- .localizedContext
- PhoneMic
- PrivateServer.App.csproj
- Response
- android.content.Context
- TwoFinger
- .connect
- PipeStream
- enable-windows-sign-in.ps1
- fixture.mjs
- WindowsPointerMath
- LocalizedActivity
- qr.js
- PatternView
- AdminPipeClient
- InvalidInput
- admin.mjs
- ServerResponse
- IPolicyConfig
- installer-setup.test.mjs
- Window
- IAudioClient
- android.view.View
- server-service-install-paths.ps1
- PointerMode
- StopBarWindow
- IMMDevice
- ViewerTransfer
- .backgroundWarning
- PhoneHostService
- PhoneHostFramesTest.java
- android.content.Intent
- android.graphics.Bitmap
- Requirements
- .intent
- Request
- .attachPlayer
- StartupManager.QueryStatus
- MediaQueue
- makeMedia
- UacAlerts
- HashSet
- PointerWindow.SetProcessDpiAwarenessContext
- android.content.BroadcastReceiver
- Private Remote Control LocalSystem service

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 160 edges
2. `DesktopActivity` - 140 edges
3. `MediaPlaybackActivity` - 121 edges
4. `failure()` - 101 edges
5. `SessionService` - 86 edges
6. `HostBridge` - 82 edges
7. `Transfers` - 54 edges
8. `makeDesktop()` - 54 edges
9. `Remote` - 53 edges
10. `ScreenView` - 51 edges

## Surprising Connections (you probably didn't know these)
- `2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code)` --references--> `protectLocalState()`  [INFERRED]
  docs/briefs/PRC-LOCALSYSTEM-SERVICE.md → config.mjs
- `Verified Root Causes` --references--> `protectLocalState()`  [INFERRED]
  docs/briefs/PRC-LOCALSYSTEM-SERVICE.md → config.mjs
- `Assert-ServerAccess()` --calls--> `Assert-ServerPath()`  [INFERRED]
  test/server-service/MigrationChecks.ps1 → desktop/server-service-install-paths.ps1
- `Restart-PrivateRemoteControl()` --calls--> `Start-ScheduledTask()`  [INFERRED]
  add-shared-folder.ps1 → test/server-service/MigrationChecks.ps1
- `Assert-RegisteredServer()` --calls--> `Get-ItemProperty()`  [INFERRED]
  desktop/server-service-install-paths.ps1 → test/server-service/UpdateCallerChecks.ps1

## Import Cycles
- None detected.

## Communities (161 total, 89 thin omitted)

### Community 1 - "AppLock"
Cohesion: 0.17
Nodes (4): AppLock, Secret, PASSWORD, PATTERN

### Community 2 - "DeviceAuth"
Cohesion: 0.06
Nodes (5): DeviceAuth, Paired, ServerTls, X509ExtendedTrustManager, ServerTlsProbe

### Community 3 - "SessionService"
Cohesion: 0.06
Nodes (18): SessionService, ActiveConsoleSession, BasicJobLimits, ConsoleUser, None, Other, Owner, Unknown (+10 more)

### Community 4 - "HostBridge"
Cohesion: 0.14
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 5 - "ServerServiceOptions"
Cohesion: 0.09
Nodes (6): ServerAdminPipe, SecurityAttributes, ServerService, ServiceLog, ServerServiceOptions, ServerServiceChecks

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 9 - "FileThumbnails"
Cohesion: 0.12
Nodes (3): Listener, FileThumbnails, LruCache<String, Bitmap>

### Community 10 - "Native"
Cohesion: 0.06
Nodes (8): DesktopHost, Native, Input, InputValue, KeyboardInput, MouseInput, VisitWindow, TextFocus

### Community 11 - "FileListAdapter"
Cohesion: 0.10
Nodes (4): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder

### Community 12 - "PhoneHostProjection"
Cohesion: 0.12
Nodes (3): PhoneHostFrames, PhoneHostProjection, Listener

### Community 13 - "failure"
Cohesion: 0.12
Nodes (42): cleanEvents(), describeSessionEnd(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet() (+34 more)

### Community 14 - "MainWindow"
Cohesion: 0.07
Nodes (9): Application, App, AppLaunchOptions, WebView, Window, MainWindow, ClientStore, DirectoryPath (+1 more)

### Community 17 - "serve"
Cohesion: 0.10
Nodes (26): makeAudit(), emit(), finishTransfer(), log(), startTransfer(), transfersSnapshot(), updateTransfer(), watchUacAlerts() (+18 more)

### Community 18 - "makeFiles"
Cohesion: 0.13
Nodes (41): allowedKinds, child(), exists(), inside(), makeFiles(), cacheGet(), cacheSet(), collectTrashDir() (+33 more)

### Community 19 - "ReconnectPolicy"
Cohesion: 0.15
Nodes (10): ReconnectPolicy, Action, OPEN_FRESH_STREAM, RELOAD_SCREENS, RESUME_SESSION, STOP_MANUAL, STOP_TERMINAL, Decision (+2 more)

### Community 21 - "Program"
Cohesion: 0.07
Nodes (6): DesktopControlEvent, PcmHeader, BlockAlign, IdentityStartup, RdpLauncher, Program

### Community 22 - "org.json.JSONObject"
Cohesion: 0.21
Nodes (3): AppError, Progress, Step

### Community 24 - "AppLockActivity"
Cohesion: 0.17
Nodes (3): AppLockActivity, BiometricPrompt.AuthenticationCallback, Task

### Community 25 - "android.net.Uri"
Cohesion: 0.09
Nodes (4): PhoneStorage, SharedPreview, Entry, Stream

### Community 26 - ".filePage"
Cohesion: 0.12
Nodes (3): Section, RecyclerView.OnScrollListener, TextWatcher

### Community 28 - "PinnedTlsClient"
Cohesion: 0.10
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.14
Nodes (25): boundedSize(), isPhoneRelayPath(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate() (+17 more)

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (36): execute, protectPath(), computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest() (+28 more)

### Community 37 - "measure-desktop-pointer.mjs"
Cohesion: 0.20
Nodes (9): adb(), csc, display, events, host, native(), run, target (+1 more)

### Community 38 - "UacMonitor"
Cohesion: 0.09
Nodes (11): StopBarFold, Open, UacMonitor, LivePrompt, PromptEvent, at, id, phase (+3 more)

### Community 39 - "TransferProbe"
Cohesion: 0.09
Nodes (6): TransferProbe, Check, Condition, PretendLaptop, Bytes, Request

### Community 40 - "tailnet-lock.mjs"
Cohesion: 0.15
Nodes (14): DEFAULT_WAIT_MS, makeLongPoll(), wait(), waitMs(), exec, makeTailnetLock(), notifyIfChanged(), pending() (+6 more)

### Community 41 - "Task"
Cohesion: 0.10
Nodes (12): ClientTransferProgress, DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor, OwnerViewOnly (+4 more)

### Community 43 - "server.mjs"
Cohesion: 0.05
Nodes (57): createServiceAclProtector(), HELD_FILE, HELD_FILE_WAITS_MS, logConsoleToFile(), scrubValue(), SECRET_PATTERNS, SENSITIVE_KEYS, useServiceInheritance() (+49 more)

### Community 44 - "IntPtr"
Cohesion: 0.09
Nodes (11): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+3 more)

### Community 45 - "link-drive.mjs"
Cohesion: 0.18
Nodes (21): credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing() (+13 more)

### Community 47 - "WasapiLoopback.StreamToStdout"
Cohesion: 0.21
Nodes (5): WasapiLoopback, IAudioCaptureClient, IMMDevice, IMMDeviceEnumerator, MMDeviceEnumeratorCom

### Community 51 - "Override"
Cohesion: 0.11
Nodes (4): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback, RdpSession.Display

### Community 52 - "ViewerClipboard"
Cohesion: 0.17
Nodes (3): ViewerClipboard, DesktopClipboard, DesktopProtocol

### Community 53 - "Override"
Cohesion: 0.12
Nodes (5): GridLayoutManager.SpanSizeLookup, FastScrollBar.Callback, FileListAdapter.Listener, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>

### Community 57 - "makeUacAlerts"
Cohesion: 0.11
Nodes (32): attachHelper(), openLockScreen(), answerUacPrompt(), captureLockTransition(), connectSessionHost(), desktopPackets(), makeReader(), readFrames() (+24 more)

### Community 59 - "DesktopPower"
Cohesion: 0.28
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.18
Nodes (5): AudioEndpoints, IMMDeviceCollection, IMMDeviceEnumerator, MMDeviceEnumeratorCom, PolicyConfigCom

### Community 64 - "SavedServerEntry"
Cohesion: 0.08
Nodes (25): AppPreferences, DefaultQuality, Language, Role, Theme, ClientStoreData, Preferences, Servers (+17 more)

### Community 65 - "برايفت ريموت كنترول"
Cohesion: 0.11
Nodes (16): إلغاء التثبيت, الأمان, البناء من المصدر, المتطلبات, برايفت ريموت كنترول, تثبيت السيرفر على الكمبيوتر, تثبيت واقتران جهاز جديد, دخول ويندوز من الموبايل (اختياري) (+8 more)

### Community 68 - "DeviceIdentity"
Cohesion: 0.12
Nodes (8): 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`), DeviceIdentity, FingerprintHex, IsExportable, KeyName, PublicKeyPem, PublicKeySpkiDer, ShortFingerprint

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 73 - "fixture"
Cohesion: 0.54
Nodes (8): fixture(), call(), decide(), frame(), open(), register(), request(), stop()

### Community 74 - "MainWindow.xaml.cs"
Cohesion: 0.14
Nodes (3): PrivateServer.App, KeyStoreDialog, ViewerAudio

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 78 - "DllImport"
Cohesion: 0.10
Nodes (13): ServerNodeProcess, BasicLimits, ExitCode, JobLimits, ProcessAttributes, ProcessInfo, SecurityAttributes, StartupInfo (+5 more)

### Community 79 - "session-service-install-paths.ps1"
Cohesion: 0.31
Nodes (10): Assert-InstalledService(), Assert-SessionDirectory(), Assert-SessionExecutable(), Copy-SessionPackageToStage(), Initialize-SessionDirectory(), Invoke-SessionServiceControl(), Set-SessionServiceLabel(), Start-SessionAndWait() (+2 more)

### Community 80 - "Override"
Cohesion: 0.16
Nodes (7): Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll, LaptopPoll.Callbacks

### Community 81 - "Override"
Cohesion: 0.11
Nodes (3): SeekBar.OnSeekBarChangeListener, GestureDetector.SimpleOnGestureListener, View.OnTouchListener

### Community 83 - "TailnetAlerts"
Cohesion: 0.14
Nodes (4): TailnetAlerts, ConfirmSign, DecisionReceiver, LaptopPoll.Callbacks

### Community 85 - "PhoneMic"
Cohesion: 0.25
Nodes (4): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.18
Nodes (8): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 92 - "PipeStream"
Cohesion: 0.12
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 94 - "fixture.mjs"
Cohesion: 0.70
Nodes (4): clipFile(), PNG_SIG, readMockClip(), writeMockClip()

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 101 - "AdminPipeClient"
Cohesion: 0.16
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 104 - "admin.mjs"
Cohesion: 0.26
Nodes (13): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+5 more)

### Community 115 - "installer-setup.test.mjs"
Cohesion: 0.17
Nodes (8): binaries, desktopModules, helpers(), powershell, quote(), root, scripts, serverModules

### Community 116 - "Window"
Cohesion: 0.20
Nodes (11): FoldedLine, InfoPanel, RootBorder, StatusDot, SubtitleText, TitleText, Window, Border (+3 more)

### Community 128 - "android.view.View"
Cohesion: 0.08
Nodes (5): Hero, Icon, FastScrollBar, RecyclerView.OnScrollListener, Callback

### Community 130 - "server-service-install-paths.ps1"
Cohesion: 0.08
Nodes (46): Restart-PrivateRemoteControl(), Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerCaller(), Assert-ServerPackageSources(), Assert-ServerPath(), Copy-VerifiedServerFile(), Get-ChangedServerFiles() (+38 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 132 - "StopBarWindow"
Cohesion: 0.06
Nodes (12): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation (+4 more)

### Community 133 - "IMMDevice"
Cohesion: 0.33
Nodes (4): IMMDevice, IPropertyStore, PropertyKey, PropVariant

### Community 134 - "ViewerTransfer"
Cohesion: 0.22
Nodes (7): ViewerTransfer, Download, Id, Progress, DownloadCheckpoint, Id, Version

### Community 137 - "PhoneHostService"
Cohesion: 0.05
Nodes (7): PhoneControlService, PhoneHostService, Capture, Link, PhoneHostProjection.Listener, PhoneHostSettingsActivity, PhoneRelayClient

### Community 141 - "Requirements"
Cohesion: 0.20
Nodes (9): 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`), 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code), 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`), 5. Tests & Report, Owner's Goal (2026-12-28), PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service, Requirements, Standing Rules (+1 more)

### Community 142 - ".intent"
Cohesion: 0.25
Nodes (6): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK

### Community 148 - "makeMedia"
Cohesion: 0.31
Nodes (10): exec, findFfmpeg(), isFile(), makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode() (+2 more)

### Community 155 - "android.content.BroadcastReceiver"
Cohesion: 0.27
Nodes (3): PhoneHostTrust, AnswerReceiver, RestartReceiver

### Community 161 - "Private Remote Control LocalSystem service"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

## Knowledge Gaps
- **120 isolated node(s):** `PASSWORD`, `PATTERN`, `ActiveChannelFile`, `IsConnected`, `BOTH` (+115 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 596 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **89 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Verified Root Causes` connect `Requirements` to `server.mjs`, `DeviceIdentity`?**
  _High betweenness centrality (0.226) - this node is a cross-community bridge._
- **What connects `PASSWORD`, `PATTERN`, `ActiveChannelFile` to the rest of the system?**
  _120 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `DeviceAuth` be split into smaller, more focused modules?**
  _Cohesion score 0.05536568694463431 - nodes in this community are weakly interconnected._
- **Why does `protectLocalState()` connect `server.mjs` to `makeAuth`, `Requirements`?**
  _High betweenness centrality (0.217) - this node is a cross-community bridge._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.05714285714285714 - nodes in this community are weakly interconnected._
- **Why does `PinnedTlsClient` connect `PinnedTlsClient` to `HostBridge`, `AdminPipeClient`, `DeviceIdentity`, `MediaPlaybackActivity.java`, `Task`, `PrivateServer.Core`, `MainWindow`, `HostBridge.HandleViewerEvent`, `Program`?**
  _High betweenness centrality (0.139) - this node is a cross-community bridge._
- **Should `HostBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.13596491228070176 - nodes in this community are weakly interconnected._