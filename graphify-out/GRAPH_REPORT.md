# Graph Report - wt-prc-241  (2026-12-29)

## Corpus Check
- 184 files · ~222,162 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 30 file(s) not represented in the graph (top: .xml 13, (none) 4, .cmd 4)

## Summary
- 3698 nodes · 10909 edges · 159 communities (70 shown, 89 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 732 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `9c756077`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- AppLockProbe
- AppLockActivity
- DeviceAuth
- SessionService
- HostBridge
- ServerServiceOptions
- app.js
- DesktopActivity
- Native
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
- Task
- org.json.JSONObject
- DpapiNative
- android.net.Uri
- .filePage
- .home
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- .menu
- MediaPlaybackService
- makeAuth
- WindowsDesktopDecision
- .beginStream
- MainActivity
- measure-desktop-pointer.mjs
- UacMonitor
- TransferProbe
- session-host.mjs
- RemoteDesktopSession
- system_io
- server.mjs
- IntPtr
- link-drive.mjs
- LibFreeRDP
- WasapiLoopback.StreamToStdout
- Remote
- GestureProbe
- Override
- CancellationToken
- JSONObject
- MediaPlaybackActivity
- LaptopPoll
- .showHud
- makeUacAlerts
- ReconnectProbe
- DesktopPower
- AudioEndpoints
- android.os.Bundle
- RdpSession
- Callbacks
- SavedServerEntry
- برايفت ريموت كنترول
- UacAlertProbe
- DeviceIdentity
- DesktopResume
- PhoneControlService
- fixture
- MainWindow.xaml.cs
- DesktopPointer
- package.json
- DllImport
- session-service-install-paths.ps1
- PhoneRelayClient
- Override
- android.content.Intent
- android.app.Instrumentation
- PhoneMic
- ServerService
- PrivateServer.App.csproj
- Response
- DesktopKeys
- TwoFinger
- PromptEvent
- PipeStream
- enable-windows-sign-in.ps1
- fixture.mjs
- WindowsPointerMath
- ManagementTraceWatcher
- qr.js
- PatternView
- AdminPipeClient
- TaskHost
- admin.mjs
- makeAudit
- IPolicyConfig
- installer-setup.test.mjs
- Window
- IAudioClient
- android.view.View
- server-service-install-paths.ps1
- PointerMode
- StopBarWindow
- AudioEndpoints.Name
- HostBridge.RunViewerTransferAsync
- .onEvents
- .backgroundWarning
- PhoneHostService
- PhoneHostFramesTest.java
- .sendLatest
- android.graphics.Bitmap
- Requirements
- ServerAdminPipe
- system_diagnostics
- TextWatcher
- StartupManager.QueryStatus
- MediaQueue
- UacAlerts
- AppPreferences
- PointerWindow.SetProcessDpiAwarenessContext
- android.content.Context
- Private Remote Control LocalSystem service

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 160 edges
2. `DesktopActivity` - 140 edges
3. `MediaPlaybackActivity` - 121 edges
4. `failure()` - 101 edges
5. `SessionService` - 90 edges
6. `HostBridge` - 82 edges
7. `Native` - 67 edges
8. `Transfers` - 54 edges
9. `makeDesktop()` - 54 edges
10. `Remote` - 53 edges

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

## Communities (159 total, 89 thin omitted)

### Community 1 - "AppLockActivity"
Cohesion: 0.06
Nodes (14): AppLock, Secret, PASSWORD, PATTERN, AppLockActivity, BiometricPrompt.AuthenticationCallback, Mode, CONFIRM (+6 more)

### Community 2 - "DeviceAuth"
Cohesion: 0.05
Nodes (5): DeviceAuth, Paired, ServerTls, X509ExtendedTrustManager, ServerTlsProbe

### Community 3 - "SessionService"
Cohesion: 0.07
Nodes (14): SessionService, ActiveConsoleSession, ConsoleUser, None, Other, Owner, Unknown, RelayMode (+6 more)

### Community 4 - "HostBridge"
Cohesion: 0.13
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 9 - "Native"
Cohesion: 0.08
Nodes (12): Native, AttachedDesktopHandle, AttachedDesktopName, Display, Input, InputValue, KeyboardInput, MonitorEnumProc (+4 more)

### Community 11 - "FileListAdapter"
Cohesion: 0.06
Nodes (7): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder, Listener, FileThumbnails, LruCache<String, Bitmap>

### Community 13 - "failure"
Cohesion: 0.12
Nodes (42): cleanEvents(), describeSessionEnd(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet() (+34 more)

### Community 14 - "MainWindow"
Cohesion: 0.07
Nodes (12): Application, App, AppLaunchOptions, WebView, Window, MainWindow, ClientStore, DirectoryPath (+4 more)

### Community 15 - "AppSettings"
Cohesion: 0.11
Nodes (3): AppSettings, Laptop, android.net.ConnectivityManager.NetworkCallback

### Community 17 - "security.test.mjs"
Cohesion: 0.29
Nodes (8): fixtureScript, freePort(), generateDevice(), loopbackTailscaleRequest(), makeTempEnv(), pair(), signAndSend(), startStrictServer()

### Community 18 - "makeFiles"
Cohesion: 0.11
Nodes (45): diskCatalog(), execute, readWindowsDisks(), type, allowedKinds, child(), exists(), inside() (+37 more)

### Community 19 - "ReconnectPolicy"
Cohesion: 0.15
Nodes (10): ReconnectPolicy, Action, OPEN_FRESH_STREAM, RELOAD_SCREENS, RESUME_SESSION, STOP_MANUAL, STOP_TERMINAL, Decision (+2 more)

### Community 21 - "Task"
Cohesion: 0.08
Nodes (5): PcmHeader, BlockAlign, IdentityStartup, RdpLauncher, Program

### Community 22 - "org.json.JSONObject"
Cohesion: 0.11
Nodes (7): AppError, InvalidInput, ServerResponse, Transfers, Paused, Progress, Step

### Community 25 - "android.net.Uri"
Cohesion: 0.11
Nodes (4): PhoneStorage, SharedPreview, Entry, Stream

### Community 26 - ".filePage"
Cohesion: 0.10
Nodes (4): Section, GridLayoutManager.SpanSizeLookup, FastScrollBar.Callback, RecyclerView.OnScrollListener

### Community 28 - "PinnedTlsClient"
Cohesion: 0.07
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.14
Nodes (25): boundedSize(), isPhoneRelayPath(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate() (+17 more)

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (36): execute, protectPath(), computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest() (+28 more)

### Community 34 - "WindowsDesktopDecision"
Cohesion: 0.13
Nodes (3): InputLogBudget, WindowsDesktopDecision, FakeTraceWatcher

### Community 37 - "measure-desktop-pointer.mjs"
Cohesion: 0.20
Nodes (9): adb(), csc, display, events, host, native(), run, target (+1 more)

### Community 38 - "UacMonitor"
Cohesion: 0.18
Nodes (3): UacMonitor, ConsentProcessInfo, WatchersHealthy

### Community 39 - "TransferProbe"
Cohesion: 0.09
Nodes (6): TransferProbe, Check, Condition, PretendLaptop, Bytes, Request

### Community 40 - "session-host.mjs"
Cohesion: 0.11
Nodes (25): attachHelper(), openLockScreen(), answerUacPrompt(), captureLockTransition(), connectSessionHost(), desktopPackets(), makeReader(), readFrames() (+17 more)

### Community 41 - "RemoteDesktopSession"
Cohesion: 0.08
Nodes (13): DesktopControlEvent, DesktopProtocol, DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor (+5 more)

### Community 42 - "system_io"
Cohesion: 0.18
Nodes (3): PrivateServer.Core, PrivateServer.Tests, ViewerAudio

### Community 43 - "server.mjs"
Cohesion: 0.05
Nodes (63): createServiceAclProtector(), HELD_FILE, HELD_FILE_WAITS_MS, logConsoleToFile(), SECRET_PATTERNS, SENSITIVE_KEYS, useServiceInheritance(), validOwnerSid() (+55 more)

### Community 44 - "IntPtr"
Cohesion: 0.08
Nodes (11): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+3 more)

### Community 45 - "link-drive.mjs"
Cohesion: 0.17
Nodes (21): credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing() (+13 more)

### Community 47 - "WasapiLoopback.StreamToStdout"
Cohesion: 0.21
Nodes (5): WasapiLoopback, IAudioCaptureClient, IMMDevice, IMMDeviceEnumerator, MMDeviceEnumeratorCom

### Community 51 - "Override"
Cohesion: 0.08
Nodes (7): Keyboard, BaseInputConnection, BaseInputConnection, ConnectivityManager.NetworkCallback, ConnectivityManager.NetworkCallback, RdpSession.Display, RdpSession.Display

### Community 57 - "makeUacAlerts"
Cohesion: 0.17
Nodes (21): eligiblePhone(), isPromptId(), makeUacAlerts(), announce(), answer(), auditViewer(), changed(), control() (+13 more)

### Community 58 - "ReconnectProbe"
Cohesion: 0.11
Nodes (4): ReconnectProbe, Check, FrozenLaptop, Request

### Community 59 - "DesktopPower"
Cohesion: 0.28
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.20
Nodes (5): AudioEndpoints, IMMDevice, IMMDeviceCollection, IMMDeviceEnumerator, MMDeviceEnumeratorCom

### Community 64 - "SavedServerEntry"
Cohesion: 0.12
Nodes (17): SavedServerEntry, CertificateKey, DeviceId, Favorite, Host, Id, InputMode, LastConnectedAt (+9 more)

### Community 65 - "برايفت ريموت كنترول"
Cohesion: 0.11
Nodes (16): إلغاء التثبيت, الأمان, البناء من المصدر, المتطلبات, برايفت ريموت كنترول, تثبيت السيرفر على الكمبيوتر, تثبيت واقتران جهاز جديد, دخول ويندوز من الموبايل (اختياري) (+8 more)

### Community 68 - "DeviceIdentity"
Cohesion: 0.13
Nodes (7): DeviceIdentity, FingerprintHex, IsExportable, KeyName, PublicKeyPem, PublicKeySpkiDer, ShortFingerprint

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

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

### Community 83 - "android.content.Intent"
Cohesion: 0.09
Nodes (7): TailnetAlerts, ConfirmSign, DecisionReceiver, LaptopPoll.Callbacks, AnswerReceiver, ConfirmAnswer, RestartReceiver

### Community 85 - "PhoneMic"
Cohesion: 0.22
Nodes (5): PolicyConfigCom, PhoneMic, WaveFormat, WaveHeader, WaveOutCaps

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.18
Nodes (8): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 91 - "PromptEvent"
Cohesion: 0.22
Nodes (7): LivePrompt, PromptEvent, at, id, phase, seq, session

### Community 92 - "PipeStream"
Cohesion: 0.15
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 94 - "fixture.mjs"
Cohesion: 0.70
Nodes (4): clipFile(), PNG_SIG, readMockClip(), writeMockClip()

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 101 - "AdminPipeClient"
Cohesion: 0.21
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 103 - "TaskHost"
Cohesion: 0.38
Nodes (4): TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 104 - "admin.mjs"
Cohesion: 0.26
Nodes (13): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+5 more)

### Community 108 - "makeAudit"
Cohesion: 0.39
Nodes (8): makeAudit(), emit(), finishTransfer(), log(), startTransfer(), transfersSnapshot(), updateTransfer(), scrubValue()

### Community 115 - "installer-setup.test.mjs"
Cohesion: 0.11
Nodes (18): exec, findFfmpeg(), isFile(), makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode() (+10 more)

### Community 116 - "Window"
Cohesion: 0.20
Nodes (11): FoldedLine, InfoPanel, RootBorder, StatusDot, SubtitleText, TitleText, Window, Border (+3 more)

### Community 128 - "android.view.View"
Cohesion: 0.08
Nodes (6): Design, Hero, Icon, FastScrollBar, RecyclerView.OnScrollListener, Callback

### Community 130 - "server-service-install-paths.ps1"
Cohesion: 0.08
Nodes (46): Restart-PrivateRemoteControl(), Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerCaller(), Assert-ServerPackageSources(), Assert-ServerPath(), Copy-VerifiedServerFile(), Get-ChangedServerFiles() (+38 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 132 - "StopBarWindow"
Cohesion: 0.06
Nodes (14): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation (+6 more)

### Community 133 - "AudioEndpoints.Name"
Cohesion: 0.36
Nodes (3): IPropertyStore, PropertyKey, PropVariant

### Community 134 - "HostBridge.RunViewerTransferAsync"
Cohesion: 0.14
Nodes (10): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, DownloadCheckpoint, Id, Version (+2 more)

### Community 137 - "PhoneHostService"
Cohesion: 0.19
Nodes (3): PhoneHostService, Capture, Link

### Community 141 - "Requirements"
Cohesion: 0.18
Nodes (10): 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`), 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code), 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`), 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`), 5. Tests & Report, Owner's Goal (2026-12-28), PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service, Requirements (+2 more)

### Community 149 - "UacAlerts"
Cohesion: 0.09
Nodes (9): UacAlerts, Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll, LaptopPoll.Callbacks (+1 more)

### Community 150 - "AppPreferences"
Cohesion: 0.40
Nodes (5): AppPreferences, DefaultQuality, Language, Role, Theme

### Community 155 - "android.content.Context"
Cohesion: 0.14
Nodes (3): PhoneFiles, PhoneHostTrust, TailscaleApp

### Community 161 - "Private Remote Control LocalSystem service"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

## Knowledge Gaps
- **123 isolated node(s):** `AttachedDesktopHandle`, `AttachedDesktopName`, `ActiveChannelFile`, `IsConnected`, `BOTH` (+118 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 603 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **89 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Verified Root Causes` connect `Requirements` to `server.mjs`, `DeviceIdentity`?**
  _High betweenness centrality (0.194) - this node is a cross-community bridge._
- **What connects `AttachedDesktopHandle`, `AttachedDesktopName`, `ActiveChannelFile` to the rest of the system?**
  _123 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `AppLockActivity` be split into smaller, more focused modules?**
  _Cohesion score 0.05818395533352924 - nodes in this community are weakly interconnected._
- **Why does `protectLocalState()` connect `server.mjs` to `makeAuth`, `Requirements`?**
  _High betweenness centrality (0.193) - this node is a cross-community bridge._
- **Should `DeviceAuth` be split into smaller, more focused modules?**
  _Cohesion score 0.0515406162464986 - nodes in this community are weakly interconnected._
- **Why does `HostBridge` connect `HostBridge` to `DeviceIdentity`, `AdminPipeClient`, `HostBridge.RunViewerTransferAsync`, `RemoteDesktopSession`, `system_io`, `DesktopHost`, `IntPtr`, `MainWindow`, `CancellationToken`, `Task`, `PinnedTlsClient`?**
  _High betweenness centrality (0.146) - this node is a cross-community bridge._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.07441688263606072 - nodes in this community are weakly interconnected._