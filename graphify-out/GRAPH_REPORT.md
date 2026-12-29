# Graph Report - wt-prc-uac  (2026-12-29)

## Corpus Check
- 183 files · ~221,325 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 30 file(s) not represented in the graph (top: .xml 13, (none) 4, .cmd 4)

## Summary
- 3672 nodes · 10786 edges · 160 communities (69 shown, 91 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 718 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `389e7098`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- AppLockProbe
- Native
- DeviceAuth
- SessionService
- HostBridge
- ServerServiceOptions
- app.js
- DesktopActivity
- MediaPlaybackActivity.java
- ViewerClipboard
- Native
- FileListAdapter
- PhoneHostProjection
- failure
- MainWindow
- AppSettings
- server.mjs
- makeFiles
- ReconnectPolicy
- ScreenView
- Program
- DesktopActivity.java
- DpapiNative
- AppLockActivity
- android.net.Uri
- .filePage
- .home
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- MainActivity
- MediaPlaybackService
- makeAuth
- org.json.JSONObject
- PhoneRelayClient
- JSONObject
- HostBridge.QueueViewerFilesAsync
- UacMonitor
- TransferProbe
- session-host.mjs
- RemoteDesktopSession
- system_io
- desktop.mjs
- IntPtr
- server.test.mjs
- LibFreeRDP
- WasapiLoopback.StreamToStdout
- Remote
- GestureProbe
- Override
- Override
- LaptopPoll
- makeUacAlerts
- ReconnectProbe
- DesktopPower
- AudioEndpoints
- PhoneHostSettingsActivity
- RdpSession
- Callbacks
- SavedServerEntry
- برايفت ريموت كنترول
- UacAlertProbe
- DeviceIdentity
- PhoneControlService
- DesktopResume
- Override
- fixture
- TaskHost
- DesktopPointer
- DeviceAuth.java
- package.json
- ServerNodeProcess
- session-service-install-paths.ps1
- MainWindow.xaml.cs
- .prepareCurrentSource
- android.content.Intent
- TailnetAlerts
- PipeStream
- WindowsDesktopDecision
- Window
- PrivateServer.App.csproj
- .object
- android.content.Context
- TwoFinger
- IPolicyConfig
- .showControls
- enable-windows-sign-in.ps1
- fixture.mjs
- .prompt
- Override
- qr.js
- PatternView
- AdminPipeClient
- admin.mjs
- App.xaml.cs
- system_diagnostics
- android.content.Context
- ServerTlsProbe
- security.test.mjs
- android.view.View
- StartupManager.QueryStatus
- server-service-install-paths.ps1
- PointerMode
- StopBarWindow
- java.security.cert.X509Certificate
- AppPreferences
- MediaPlaybackActivity
- .backgroundWarning
- PhoneHostService
- ioexception
- IMMDevice
- ServerAdminPipe
- Requirements
- WindowsPointerMath
- Request
- IMMDeviceCollection
- ServerTls
- ClientStoreData
- MediaQueue
- makeMedia
- UacAlerts
- Response
- Private Remote Control LocalSystem service
- TextWatcher
- PointerWindow.SetProcessDpiAwarenessContext

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 160 edges
2. `DesktopActivity` - 140 edges
3. `MediaPlaybackActivity` - 121 edges
4. `failure()` - 101 edges
5. `SessionService` - 89 edges
6. `HostBridge` - 82 edges
7. `Native` - 64 edges
8. `Transfers` - 54 edges
9. `makeDesktop()` - 54 edges
10. `Remote` - 53 edges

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

## Communities (160 total, 91 thin omitted)

### Community 1 - "Native"
Cohesion: 0.08
Nodes (12): Native, AttachedDesktopHandle, AttachedDesktopName, Display, Input, InputValue, KeyboardInput, MonitorEnumProc (+4 more)

### Community 3 - "SessionService"
Cohesion: 0.06
Nodes (13): SessionService, ActiveConsoleSession, BasicJobLimits, ConsoleUser, None, Other, Owner, Unknown (+5 more)

### Community 4 - "HostBridge"
Cohesion: 0.14
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 5 - "ServerServiceOptions"
Cohesion: 0.11
Nodes (4): ServerService, ServiceLog, ServerServiceOptions, ServerServiceChecks

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 9 - "ViewerClipboard"
Cohesion: 0.15
Nodes (3): ViewerClipboard, DesktopClipboard, DesktopProtocol

### Community 11 - "FileListAdapter"
Cohesion: 0.07
Nodes (6): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder, Listener, FileThumbnails

### Community 13 - "failure"
Cohesion: 0.12
Nodes (41): describeSessionEnd(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet() (+33 more)

### Community 14 - "MainWindow"
Cohesion: 0.07
Nodes (6): WebView, Window, MainWindow, ClientStore, DirectoryPath, WebView2

### Community 17 - "server.mjs"
Cohesion: 0.08
Nodes (43): createServiceAclProtector(), execute, HELD_FILE, HELD_FILE_WAITS_MS, logConsoleToFile(), makeAudit(), emit(), finishTransfer() (+35 more)

### Community 18 - "makeFiles"
Cohesion: 0.13
Nodes (41): allowedKinds, child(), exists(), inside(), makeFiles(), cacheGet(), cacheSet(), collectTrashDir() (+33 more)

### Community 19 - "ReconnectPolicy"
Cohesion: 0.15
Nodes (10): ReconnectPolicy, Action, OPEN_FRESH_STREAM, RELOAD_SCREENS, RESUME_SESSION, STOP_MANUAL, STOP_TERMINAL, Decision (+2 more)

### Community 21 - "Program"
Cohesion: 0.08
Nodes (4): DesktopControlEvent, PcmHeader, BlockAlign, Program

### Community 24 - "AppLockActivity"
Cohesion: 0.06
Nodes (14): AppLock, Secret, PASSWORD, PATTERN, AppLockActivity, BiometricPrompt.AuthenticationCallback, Mode, CONFIRM (+6 more)

### Community 25 - "android.net.Uri"
Cohesion: 0.11
Nodes (4): PhoneStorage, SharedPreview, Entry, Stream

### Community 26 - ".filePage"
Cohesion: 0.15
Nodes (3): Section, GridLayoutManager.SpanSizeLookup, RecyclerView.OnScrollListener

### Community 28 - "PinnedTlsClient"
Cohesion: 0.08
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.20
Nodes (22): boundedSize(), isPhoneRelayPath(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate() (+14 more)

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (35): protectPath(), computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode() (+27 more)

### Community 34 - "org.json.JSONObject"
Cohesion: 0.11
Nodes (7): AppError, InvalidInput, ServerResponse, Transfers, Paused, Progress, Step

### Community 37 - "HostBridge.QueueViewerFilesAsync"
Cohesion: 0.13
Nodes (10): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, DownloadCheckpoint, Id, Version (+2 more)

### Community 38 - "UacMonitor"
Cohesion: 0.06
Nodes (15): StopBarFold, Open, UacMonitor, ConsentProcessInfo, ITraceWatcher, LivePrompt, ManagementTraceWatcher, PromptEvent (+7 more)

### Community 39 - "TransferProbe"
Cohesion: 0.09
Nodes (6): TransferProbe, Check, Condition, PretendLaptop, Bytes, Request

### Community 40 - "session-host.mjs"
Cohesion: 0.11
Nodes (25): attachHelper(), openLockScreen(), answerUacPrompt(), captureLockTransition(), connectSessionHost(), desktopPackets(), makeReader(), readFrames() (+17 more)

### Community 41 - "RemoteDesktopSession"
Cohesion: 0.11
Nodes (11): DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor, OwnerViewOnly, Quality (+3 more)

### Community 42 - "system_io"
Cohesion: 0.15
Nodes (5): PrivateServer.Core, PrivateServer.Tests, ViewerAudio, IdentityStartup, RdpLauncher

### Community 43 - "desktop.mjs"
Cohesion: 0.04
Nodes (50): startScheduledServer(), allowedButtons, allowedKeys, cleanEvents(), CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, CONSOLE_CHANGE_END_REASONS, CONSOLE_CHANGING (+42 more)

### Community 44 - "IntPtr"
Cohesion: 0.08
Nodes (11): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+3 more)

### Community 45 - "server.test.mjs"
Cohesion: 0.11
Nodes (28): diskCatalog(), execute, readWindowsDisks(), type, credentialsFile(), driveSession(), googleError(), makeDrive() (+20 more)

### Community 47 - "WasapiLoopback.StreamToStdout"
Cohesion: 0.12
Nodes (6): WasapiLoopback, IAudioCaptureClient, IAudioClient, IMMDevice, IMMDeviceEnumerator, MMDeviceEnumeratorCom

### Community 51 - "Override"
Cohesion: 0.15
Nodes (4): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback, RdpSession.Display

### Community 53 - "Override"
Cohesion: 0.09
Nodes (5): FastScrollBar.Callback, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>, android.net.ConnectivityManager.NetworkCallback, TailscaleApp

### Community 57 - "makeUacAlerts"
Cohesion: 0.17
Nodes (21): eligiblePhone(), isPromptId(), makeUacAlerts(), announce(), answer(), auditViewer(), changed(), control() (+13 more)

### Community 58 - "ReconnectProbe"
Cohesion: 0.15
Nodes (3): ReconnectProbe, Check, FrozenLaptop

### Community 59 - "DesktopPower"
Cohesion: 0.28
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.28
Nodes (3): AudioEndpoints, MMDeviceEnumeratorCom, PolicyConfigCom

### Community 64 - "SavedServerEntry"
Cohesion: 0.12
Nodes (17): SavedServerEntry, CertificateKey, DeviceId, Favorite, Host, Id, InputMode, LastConnectedAt (+9 more)

### Community 65 - "برايفت ريموت كنترول"
Cohesion: 0.11
Nodes (16): إلغاء التثبيت, الأمان, البناء من المصدر, المتطلبات, برايفت ريموت كنترول, تثبيت السيرفر على الكمبيوتر, تثبيت واقتران جهاز جديد, دخول ويندوز من الموبايل (اختياري) (+8 more)

### Community 68 - "DeviceIdentity"
Cohesion: 0.15
Nodes (7): DeviceIdentity, FingerprintHex, IsExportable, KeyName, PublicKeyPem, PublicKeySpkiDer, ShortFingerprint

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 73 - "fixture"
Cohesion: 0.54
Nodes (8): fixture(), call(), decide(), frame(), open(), register(), request(), stop()

### Community 74 - "TaskHost"
Cohesion: 0.35
Nodes (4): TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 78 - "ServerNodeProcess"
Cohesion: 0.09
Nodes (13): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps, ServerNodeProcess, BasicLimits, ExitCode, JobLimits (+5 more)

### Community 79 - "session-service-install-paths.ps1"
Cohesion: 0.31
Nodes (10): Assert-InstalledService(), Assert-SessionDirectory(), Assert-SessionExecutable(), Copy-SessionPackageToStage(), Initialize-SessionDirectory(), Invoke-SessionServiceControl(), Set-SessionServiceLabel(), Start-SessionAndWait() (+2 more)

### Community 83 - "TailnetAlerts"
Cohesion: 0.16
Nodes (4): TailnetAlerts, ConfirmSign, DecisionReceiver, LaptopPoll.Callbacks

### Community 84 - "PipeStream"
Cohesion: 0.12
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 85 - "WindowsDesktopDecision"
Cohesion: 0.13
Nodes (7): InputLogBudget, RelayMode, Full, Refused, Secure, SignIn, WindowsDesktopDecision

### Community 86 - "Window"
Cohesion: 0.20
Nodes (11): FoldedLine, InfoPanel, RootBorder, StatusDot, SubtitleText, TitleText, Window, Border (+3 more)

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.18
Nodes (8): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 94 - "fixture.mjs"
Cohesion: 0.70
Nodes (4): clipFile(), PNG_SIG, readMockClip(), writeMockClip()

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 101 - "AdminPipeClient"
Cohesion: 0.21
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 104 - "admin.mjs"
Cohesion: 0.26
Nodes (13): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+5 more)

### Community 108 - "App.xaml.cs"
Cohesion: 0.36
Nodes (3): Application, App, AppLaunchOptions

### Community 127 - "security.test.mjs"
Cohesion: 0.29
Nodes (8): fixtureScript, freePort(), generateDevice(), loopbackTailscaleRequest(), makeTempEnv(), pair(), signAndSend(), startStrictServer()

### Community 128 - "android.view.View"
Cohesion: 0.07
Nodes (6): Design, Hero, Icon, FastScrollBar, RecyclerView.OnScrollListener, Callback

### Community 130 - "server-service-install-paths.ps1"
Cohesion: 0.10
Nodes (40): Restart-PrivateRemoteControl(), Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerPackageSources(), Assert-ServerPath(), Copy-VerifiedServerFile(), Get-ChangedServerFiles(), Get-LegacyTask() (+32 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 132 - "StopBarWindow"
Cohesion: 0.06
Nodes (12): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation (+4 more)

### Community 134 - "AppPreferences"
Cohesion: 0.40
Nodes (5): AppPreferences, DefaultQuality, Language, Role, Theme

### Community 137 - "PhoneHostService"
Cohesion: 0.19
Nodes (3): PhoneHostService, Capture, Link

### Community 139 - "IMMDevice"
Cohesion: 0.33
Nodes (4): IMMDevice, IPropertyStore, PropertyKey, PropVariant

### Community 141 - "Requirements"
Cohesion: 0.18
Nodes (10): 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`), 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code), 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`), 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`), 5. Tests & Report, Owner's Goal (2026-12-28), PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service, Requirements (+2 more)

### Community 146 - "ClientStoreData"
Cohesion: 0.67
Nodes (3): ClientStoreData, Preferences, Servers

### Community 148 - "makeMedia"
Cohesion: 0.52
Nodes (7): makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode(), thumbnail(), withThumbSlot()

### Community 149 - "UacAlerts"
Cohesion: 0.08
Nodes (10): UacAlerts, ConfirmAnswer, Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll (+2 more)

### Community 161 - "Private Remote Control LocalSystem service"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

## Knowledge Gaps
- **123 isolated node(s):** `ShowWithoutActivation`, `CreateParams`, `ShowWithoutActivation`, `CreateParams`, `ShowWithoutActivation` (+118 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 604 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **91 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Verified Root Causes` connect `Requirements` to `server.mjs`, `Program`?**
  _High betweenness centrality (0.206) - this node is a cross-community bridge._
- **What connects `ShowWithoutActivation`, `CreateParams`, `ShowWithoutActivation` to the rest of the system?**
  _123 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Native` be split into smaller, more focused modules?**
  _Cohesion score 0.07918367346938776 - nodes in this community are weakly interconnected._
- **Why does `protectLocalState()` connect `server.mjs` to `makeAuth`, `Requirements`?**
  _High betweenness centrality (0.205) - this node is a cross-community bridge._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.06442127773322641 - nodes in this community are weakly interconnected._
- **Why does `PinnedTlsClient` connect `PinnedTlsClient` to `HostBridge`, `AdminPipeClient`, `HostBridge.QueueViewerFilesAsync`, `DeviceIdentity`, `MediaPlaybackActivity.java`, `RemoteDesktopSession`, `system_io`, `MainWindow`, `Program`?**
  _High betweenness centrality (0.141) - this node is a cross-community bridge._
- **Should `HostBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.13909994155464642 - nodes in this community are weakly interconnected._