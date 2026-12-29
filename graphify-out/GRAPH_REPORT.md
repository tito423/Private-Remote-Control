# Graph Report - wt-prc-install  (2026-12-29)

## Corpus Check
- 180 files · ~211,593 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 30 file(s) not represented in the graph (top: .xml 13, (none) 4, .cmd 4)

## Summary
- 3535 nodes · 10318 edges · 170 communities (71 shown, 99 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 688 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `ab10461d`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- SetupLauncher
- AppLock
- DeviceAuth
- DllImport
- HostBridge
- ServerServiceOptions
- app.js
- DesktopActivity
- FileThumbnails
- Native
- FileListAdapter
- PhoneHostProjection
- makeDesktop
- MainWindow
- AppSettings
- server.mjs
- failure
- AdminPipeClient
- ScreenView
- Task
- DesktopHost
- IntPtr
- AppLockActivity
- android.net.Uri
- android.content.Intent
- .filePage
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- MainActivity
- MediaPlaybackService
- makeAuth
- Transfers
- JSONObject
- PhoneHostService
- UacMonitor
- TransferProbe
- desktop.mjs
- ViewerClipboard
- system_io
- measure-desktop-pointer.mjs
- UacPrompt
- server.test.mjs
- LibFreeRDP
- WasapiLoopback.StreamToStdout
- Remote
- GestureProbe
- Override
- Indicator
- Override
- ServerTlsProbe.java
- LaptopPoll
- MediaPlaybackActivity
- desktop-session-host.test.mjs
- AppLockProbe
- DesktopPower
- AudioEndpoints
- PipeStream
- Display
- Callbacks
- SavedServerEntry
- برايفت ريموت كنترول
- UacAlertProbe
- DeviceIdentity
- Override
- DesktopResume
- Override
- TaskHost
- DesktopPointer
- package.json
- ServerNodeProcess
- session-service-install-paths.ps1
- makeAudit
- .effectivePosition
- UacAlerts.java
- TailnetAlerts
- PhoneMic
- MainWindow.xaml.cs
- PrivateServer.App.csproj
- PhoneControlService
- android.content.Context
- TwoFinger
- .toast
- java.net.HttpURLConnection
- enable-windows-sign-in.ps1
- fixture.mjs
- PhoneHostSettingsActivity
- LocalizedActivity
- RdpSession
- qr.js
- PatternView
- AppError
- CancellationToken
- android.view.View
- StartupManager.QueryStatus
- server-service-install-paths.ps1
- PointerMode
- StopBarWindow
- DesktopHost.MapCoordinate
- IPolicyConfig
- .backgroundWarning
- .stopHosting
- PhoneHostFramesTest
- DownloadCheckpoint
- AppPreferences
- Requirements
- RemoteDesktopSession
- IAudioClient
- fixture
- org.json.JSONObject
- media.mjs
- UacAlerts
- security.test.mjs
- WindowsDesktopDecision
- makeTailnetLock
- StopBarFold
- .onStartCommand
- ServerServiceChecks.Main
- ServerService
- android.app.Instrumentation
- IMMDeviceCollection
- Mode
- Private Remote Control LocalSystem service
- TextWatcher
- android.net.Network
- Request.MatchesSecret
- PointerWindow.SetProcessDpiAwarenessContext

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 160 edges
2. `DesktopActivity` - 134 edges
3. `MediaPlaybackActivity` - 121 edges
4. `failure()` - 101 edges
5. `HostBridge` - 80 edges
6. `SessionService` - 74 edges
7. `Transfers` - 54 edges
8. `Remote` - 53 edges
9. `makeDesktop()` - 51 edges
10. `ScreenView` - 51 edges

## Surprising Connections (you probably didn't know these)
- `2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code)` --references--> `protectLocalState()`  [INFERRED]
  docs/briefs/PRC-LOCALSYSTEM-SERVICE.md → config.mjs
- `Verified Root Causes` --references--> `protectLocalState()`  [INFERRED]
  docs/briefs/PRC-LOCALSYSTEM-SERVICE.md → config.mjs
- `decideApproval()` --calls--> `failure()`  [EXTRACTED]
  desktop/desktop.mjs → files.mjs
- `pingStream()` --calls--> `failure()`  [EXTRACTED]
  desktop/desktop.mjs → files.mjs
- `Assert-ServerAccess()` --calls--> `Assert-ServerPath()`  [INFERRED]
  test/server-service/MigrationChecks.ps1 → desktop/server-service-install-paths.ps1

## Import Cycles
- None detected.

## Communities (170 total, 99 thin omitted)

### Community 1 - "AppLock"
Cohesion: 0.16
Nodes (4): AppLock, Secret, PASSWORD, PATTERN

### Community 2 - "DeviceAuth"
Cohesion: 0.06
Nodes (5): DeviceAuth, Paired, ServerTls, X509ExtendedTrustManager, Request

### Community 3 - "DllImport"
Cohesion: 0.10
Nodes (12): SessionService, ActiveConsoleSession, BasicJobLimits, ConsoleUser, None, Other, Owner, Unknown (+4 more)

### Community 4 - "HostBridge"
Cohesion: 0.09
Nodes (13): Identity, HostBridge, CanCaptureViewerKeys, Ui, ViewerTransfer, Download, Id, Progress (+5 more)

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 9 - "FileThumbnails"
Cohesion: 0.13
Nodes (3): Listener, FileThumbnails, LruCache<String, Bitmap>

### Community 10 - "Native"
Cohesion: 0.08
Nodes (7): Native, Input, InputValue, KeyboardInput, MouseInput, VisitWindow, TextFocus

### Community 11 - "FileListAdapter"
Cohesion: 0.10
Nodes (4): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder

### Community 12 - "PhoneHostProjection"
Cohesion: 0.12
Nodes (3): PhoneHostFrames, PhoneHostProjection, Listener

### Community 13 - "makeDesktop"
Cohesion: 0.11
Nodes (37): execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet(), control() (+29 more)

### Community 14 - "MainWindow"
Cohesion: 0.06
Nodes (8): Application, App, AppLaunchOptions, KeyStoreDialog, WebView, Window, MainWindow, WebView2

### Community 17 - "server.mjs"
Cohesion: 0.07
Nodes (53): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+45 more)

### Community 18 - "failure"
Cohesion: 0.14
Nodes (43): requestApproval(), allowedKinds, child(), exists(), failure(), inside(), makeFiles(), cacheGet() (+35 more)

### Community 19 - "AdminPipeClient"
Cohesion: 0.16
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 21 - "Task"
Cohesion: 0.09
Nodes (6): DesktopControlEvent, PcmHeader, BlockAlign, IdentityStartup, RdpLauncher, Program

### Community 23 - "IntPtr"
Cohesion: 0.16
Nodes (4): ViewerWindowInput, HookProc, DpapiNative, DataBlob

### Community 24 - "AppLockActivity"
Cohesion: 0.14
Nodes (3): AppLockActivity, BiometricPrompt.AuthenticationCallback, Task

### Community 25 - "android.net.Uri"
Cohesion: 0.07
Nodes (5): PhoneStorage, SharedPreview, Entry, Stream, TailscaleApp

### Community 26 - "android.content.Intent"
Cohesion: 0.22
Nodes (4): DecisionReceiver, AnswerReceiver, ConfirmAnswer, RestartReceiver

### Community 28 - "PinnedTlsClient"
Cohesion: 0.06
Nodes (12): ClientTransferProgress, FileTransferClient, LocalFsEntry, PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost (+4 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.11
Nodes (25): boundedSize(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate(), log() (+17 more)

### Community 33 - "makeAuth"
Cohesion: 0.17
Nodes (31): computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode(), ensureServerIdentity() (+23 more)

### Community 34 - "Transfers"
Cohesion: 0.15
Nodes (4): Transfers, Paused, Progress, Step

### Community 38 - "UacMonitor"
Cohesion: 0.15
Nodes (8): UacMonitor, LivePrompt, PromptEvent, at, id, phase, seq, session

### Community 39 - "TransferProbe"
Cohesion: 0.06
Nodes (9): ReconnectProbe, Check, FrozenLaptop, TransferProbe, Check, Condition, PretendLaptop, Bytes (+1 more)

### Community 40 - "desktop.mjs"
Cohesion: 0.09
Nodes (29): makePairingCode(), allowedButtons, allowedKeys, cleanEvents(), CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, CONSOLE_CHANGING, attachHelper() (+21 more)

### Community 41 - "ViewerClipboard"
Cohesion: 0.15
Nodes (3): ViewerClipboard, DesktopClipboard, DesktopProtocol

### Community 42 - "system_io"
Cohesion: 0.16
Nodes (3): PrivateServer.Core, PrivateServer.Tests, ViewerAudio

### Community 43 - "measure-desktop-pointer.mjs"
Cohesion: 0.06
Nodes (24): diskCatalog(), execute, readWindowsDisks(), type, adb(), csc, display, events (+16 more)

### Community 44 - "UacPrompt"
Cohesion: 0.12
Nodes (9): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+1 more)

### Community 45 - "server.test.mjs"
Cohesion: 0.13
Nodes (24): credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing() (+16 more)

### Community 47 - "WasapiLoopback.StreamToStdout"
Cohesion: 0.21
Nodes (5): WasapiLoopback, IAudioCaptureClient, IMMDevice, IMMDeviceEnumerator, MMDeviceEnumeratorCom

### Community 51 - "Override"
Cohesion: 0.11
Nodes (4): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback, RdpSession.Display

### Community 52 - "Indicator"
Cohesion: 0.06
Nodes (22): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation (+14 more)

### Community 53 - "Override"
Cohesion: 0.07
Nodes (7): Design, GridLayoutManager.SpanSizeLookup, FastScrollBar.Callback, RecyclerView.OnScrollListener, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>, android.net.ConnectivityManager.NetworkCallback

### Community 57 - "desktop-session-host.test.mjs"
Cohesion: 0.10
Nodes (26): eligiblePhone(), isPromptId(), makeUacAlerts(), announce(), answer(), auditViewer(), changed(), control() (+18 more)

### Community 59 - "DesktopPower"
Cohesion: 0.28
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.18
Nodes (7): AudioEndpoints, IMMDevice, IPropertyStore, MMDeviceEnumeratorCom, PolicyConfigCom, PropertyKey, PropVariant

### Community 61 - "PipeStream"
Cohesion: 0.12
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 64 - "SavedServerEntry"
Cohesion: 0.12
Nodes (17): SavedServerEntry, CertificateKey, DeviceId, Favorite, Host, Id, InputMode, LastConnectedAt (+9 more)

### Community 65 - "برايفت ريموت كنترول"
Cohesion: 0.11
Nodes (16): إلغاء التثبيت, الأمان, البناء من المصدر, المتطلبات, برايفت ريموت كنترول, تثبيت السيرفر على الكمبيوتر, تثبيت واقتران جهاز جديد, دخول ويندوز من الموبايل (اختياري) (+8 more)

### Community 68 - "DeviceIdentity"
Cohesion: 0.11
Nodes (8): Verified Root Causes, DeviceIdentity, FingerprintHex, IsExportable, KeyName, PublicKeyPem, PublicKeySpkiDer, ShortFingerprint

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 73 - "Override"
Cohesion: 0.16
Nodes (7): Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll, LaptopPoll.Callbacks

### Community 74 - "TaskHost"
Cohesion: 0.35
Nodes (4): TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 78 - "ServerNodeProcess"
Cohesion: 0.13
Nodes (9): ServerNodeProcess, BasicLimits, ExitCode, JobLimits, ProcessAttributes, ProcessInfo, SecurityAttributes, StartupInfo (+1 more)

### Community 79 - "session-service-install-paths.ps1"
Cohesion: 0.31
Nodes (10): Assert-InstalledService(), Assert-SessionDirectory(), Assert-SessionExecutable(), Copy-SessionPackageToStage(), Initialize-SessionDirectory(), Invoke-SessionServiceControl(), Set-SessionServiceLabel(), Start-SessionAndWait() (+2 more)

### Community 80 - "makeAudit"
Cohesion: 0.46
Nodes (7): makeAudit(), emit(), finishTransfer(), log(), startTransfer(), transfersSnapshot(), updateTransfer()

### Community 81 - ".effectivePosition"
Cohesion: 0.13
Nodes (3): SeekBar.OnSeekBarChangeListener, GestureDetector.SimpleOnGestureListener, View.OnTouchListener

### Community 83 - "TailnetAlerts"
Cohesion: 0.18
Nodes (3): TailnetAlerts, ConfirmSign, LaptopPoll.Callbacks

### Community 85 - "PhoneMic"
Cohesion: 0.24
Nodes (4): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps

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

### Community 103 - "AppError"
Cohesion: 0.29
Nodes (3): AppError, InvalidInput, ServerResponse

### Community 128 - "android.view.View"
Cohesion: 0.08
Nodes (5): Hero, Icon, FastScrollBar, RecyclerView.OnScrollListener, Callback

### Community 130 - "server-service-install-paths.ps1"
Cohesion: 0.11
Nodes (39): Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerPackageSources(), Assert-ServerPath(), Copy-VerifiedServerFile(), Get-ChangedServerFiles(), Get-LegacyTask(), Get-ServerImage() (+31 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 139 - "DownloadCheckpoint"
Cohesion: 0.40
Nodes (3): DownloadCheckpoint, Id, Version

### Community 140 - "AppPreferences"
Cohesion: 0.40
Nodes (5): AppPreferences, DefaultQuality, Language, Role, Theme

### Community 141 - "Requirements"
Cohesion: 0.20
Nodes (9): 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`), 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code), 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`), 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`), 5. Tests & Report, Owner's Goal (2026-12-28), PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service, Requirements (+1 more)

### Community 144 - "RemoteDesktopSession"
Cohesion: 0.09
Nodes (11): DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor, OwnerViewOnly, Quality (+3 more)

### Community 146 - "fixture"
Cohesion: 0.54
Nodes (8): fixture(), call(), decide(), frame(), open(), register(), request(), stop()

### Community 148 - "media.mjs"
Cohesion: 0.33
Nodes (10): exec, findFfmpeg(), isFile(), makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode() (+2 more)

### Community 150 - "security.test.mjs"
Cohesion: 0.29
Nodes (8): fixtureScript, freePort(), generateDevice(), loopbackTailscaleRequest(), makeTempEnv(), pair(), signAndSend(), startStrictServer()

### Community 152 - "WindowsDesktopDecision"
Cohesion: 0.18
Nodes (6): RelayMode, Full, Refused, Secure, SignIn, WindowsDesktopDecision

### Community 153 - "makeTailnetLock"
Cohesion: 0.46
Nodes (7): makeTailnetLock(), notifyIfChanged(), pending(), read(), refresh(), sign(), watch()

### Community 160 - "Mode"
Cohesion: 0.33
Nodes (6): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK

### Community 161 - "Private Remote Control LocalSystem service"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

## Knowledge Gaps
- **115 isolated node(s):** `RFC-3279`, `Download`, `Id`, `Progress`, `BOTH` (+110 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 586 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **99 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `protectLocalState()` connect `server.mjs` to `DeviceIdentity`, `Requirements`?**
  _High betweenness centrality (0.215) - this node is a cross-community bridge._
- **What connects `RFC-3279`, `Download`, `Id` to the rest of the system?**
  _115 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `DeviceAuth` be split into smaller, more focused modules?**
  _Cohesion score 0.05898021308980213 - nodes in this community are weakly interconnected._
- **Why does `Verified Root Causes` connect `DeviceIdentity` to `server.mjs`, `Requirements`?**
  _High betweenness centrality (0.214) - this node is a cross-community bridge._
- **Should `DllImport` be split into smaller, more focused modules?**
  _Cohesion score 0.10106382978723404 - nodes in this community are weakly interconnected._
- **Why does `HostBridge` connect `HostBridge` to `DeviceIdentity`, `ServerServiceOptions`, `CancellationToken`, `ViewerClipboard`, `system_io`, `MainWindow`, `RemoteDesktopSession`, `AdminPipeClient`, `Task`, `MainWindow.xaml.cs`, `IntPtr`, `PinnedTlsClient`?**
  _High betweenness centrality (0.149) - this node is a cross-community bridge._
- **Should `HostBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.08607594936708861 - nodes in this community are weakly interconnected._