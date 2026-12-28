# Graph Report - wt-prc-service  (2026-12-28)

## Corpus Check
- 175 files · ~206,240 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 30 file(s) not represented in the graph (top: .xml 13, (none) 4, .cmd 4)

## Summary
- 3458 nodes · 10158 edges · 158 communities (67 shown, 91 thin omitted)
- Extraction: 94% EXTRACTED · 6% INFERRED · 0% AMBIGUOUS · INFERRED: 650 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `b4b0948d`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- system_diagnostics
- DeviceAuth
- SessionService
- HostBridge
- ServerServiceOptions
- app.js
- DesktopActivity
- Window
- Native
- FileListAdapter
- PhoneHostProjection
- failure
- MainWindow
- AppSettings
- server.mjs
- makeFiles
- ScreenView
- Task
- DesktopHost
- IntPtr
- AppLockActivity
- android.net.Uri
- MediaPlaybackActivity
- .home
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- .filePage
- MediaPlaybackService
- makeAuth
- android.content.Context
- .beginStream
- JSONObject
- PhoneHostService
- UacMonitor
- TransferProbe
- files.mjs
- RemoteDesktopSession
- system_io
- desktop.mjs
- UacPrompt
- server.test.mjs
- LibFreeRDP
- WasapiLoopback.StreamToStdout
- Remote
- GestureProbe
- Override
- Indicator
- Override
- PhoneHostSettingsActivity.java
- LaptopPoll
- makeUacAlerts
- AppLockProbe
- DesktopPower
- AudioEndpoints
- HostBridge.HandleViewerEvent
- Callbacks
- SavedServerEntry
- ConsoleUser
- UacAlertProbe
- .createScreen
- DeviceIdentity
- Override
- DesktopResume
- UacAlerts
- TaskHost
- DesktopPointer
- package.json
- ServerNodeProcess
- session-service-install-paths.ps1
- makeAudit
- .effectivePosition
- android.content.Intent
- MainWindow.xaml.cs
- PrivateServer.App.csproj
- PhoneControlService
- DesktopKeys
- TwoFinger
- MainActivity
- PhoneRelayClient
- enable-windows-sign-in.ps1
- fixture.mjs
- PhoneHostSettingsActivity
- .uploadJob
- RdpSession
- qr.js
- PatternView
- AppError
- ViewerTransfer
- Design.java
- StartupManager.QueryStatus
- server-service-install-paths.ps1
- PointerMode
- StopBarWindow
- WindowsPointerMath
- IPolicyConfig
- .backgroundWarning
- ioexception
- DownloadCheckpoint
- AppPreferences
- Requirements
- RemoteDesktopSession
- fixture
- org.json.JSONObject
- media.mjs
- security.test.mjs
- WindowsDesktopDecision
- IMMDevice
- StopBarFold
- .onStartCommand
- ServerService
- IMMDeviceCollection

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 160 edges
2. `DesktopActivity` - 134 edges
3. `MediaPlaybackActivity` - 121 edges
4. `failure()` - 100 edges
5. `HostBridge` - 80 edges
6. `SessionService` - 74 edges
7. `Transfers` - 54 edges
8. `Remote` - 53 edges
9. `ScreenView` - 51 edges
10. `LibFreeRDP` - 50 edges

## Surprising Connections (you probably didn't know these)
- `2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code)` --references--> `protectLocalState()`  [INFERRED]
  docs/briefs/PRC-LOCALSYSTEM-SERVICE.md → config.mjs
- `Verified Root Causes` --references--> `protectLocalState()`  [INFERRED]
  docs/briefs/PRC-LOCALSYSTEM-SERVICE.md → config.mjs
- `Assert-ServerAccess()` --calls--> `Assert-ServerPath()`  [INFERRED]
  test/server-service/MigrationChecks.ps1 → desktop/server-service-install-paths.ps1
- `Restore-LegacyTasks()` --calls--> `Enable-ScheduledTask()`  [INFERRED]
  desktop/server-service-install-paths.ps1 → test/server-service/MigrationChecks.ps1
- `Restore-LegacyTasks()` --calls--> `Start-ScheduledTask()`  [INFERRED]
  desktop/server-service-install-paths.ps1 → test/server-service/MigrationChecks.ps1

## Import Cycles
- None detected.

## Communities (158 total, 91 thin omitted)

### Community 2 - "DeviceAuth"
Cohesion: 0.06
Nodes (5): DeviceAuth, Paired, ServerTls, X509ExtendedTrustManager, ServerTlsProbe

### Community 3 - "SessionService"
Cohesion: 0.08
Nodes (8): SessionService, ActiveConsoleSession, BasicJobLimits, JobLimits, ProcessInformation, Request, SecurityAttributes, StartupInfo

### Community 4 - "HostBridge"
Cohesion: 0.12
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 9 - "Window"
Cohesion: 0.13
Nodes (15): KeyStoreDialog, FoldedLine, InfoPanel, RootBorder, StatusDot, StopButton, SubtitleText, TitleText (+7 more)

### Community 10 - "Native"
Cohesion: 0.10
Nodes (6): Native, Input, InputValue, KeyboardInput, MouseInput, VisitWindow

### Community 11 - "FileListAdapter"
Cohesion: 0.06
Nodes (7): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder, Listener, FileThumbnails, LruCache<String, Bitmap>

### Community 13 - "failure"
Cohesion: 0.14
Nodes (38): execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet(), control() (+30 more)

### Community 14 - "MainWindow"
Cohesion: 0.05
Nodes (12): Application, App, AppLaunchOptions, WebView, Window, MainWindow, AdminChannelMeta, AdminPipeClient (+4 more)

### Community 15 - "AppSettings"
Cohesion: 0.13
Nodes (3): AppSettings, Laptop, android.net.ConnectivityManager.NetworkCallback

### Community 17 - "server.mjs"
Cohesion: 0.10
Nodes (39): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+31 more)

### Community 18 - "makeFiles"
Cohesion: 0.15
Nodes (37): child(), exists(), inside(), makeFiles(), cacheGet(), cacheSet(), collectTrashDir(), deleteTrashEntry() (+29 more)

### Community 21 - "Task"
Cohesion: 0.06
Nodes (11): DesktopControlEvent, DesktopProtocol, IdentityStartup, RdpLauncher, Program, PipeStream, CanRead, CanSeek (+3 more)

### Community 23 - "IntPtr"
Cohesion: 0.10
Nodes (8): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps, ViewerWindowInput, HookProc, DpapiNative, DataBlob

### Community 24 - "AppLockActivity"
Cohesion: 0.06
Nodes (14): AppLock, Secret, PASSWORD, PATTERN, AppLockActivity, BiometricPrompt.AuthenticationCallback, Mode, CONFIRM (+6 more)

### Community 25 - "android.net.Uri"
Cohesion: 0.07
Nodes (5): PhoneStorage, SharedPreview, Entry, Stream, TailscaleApp

### Community 28 - "PinnedTlsClient"
Cohesion: 0.08
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.15
Nodes (25): boundedSize(), isPhoneRelayPath(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate() (+17 more)

### Community 31 - ".filePage"
Cohesion: 0.12
Nodes (3): Section, RecyclerView.OnScrollListener, TextWatcher

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (34): computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode(), ensureServerIdentity() (+26 more)

### Community 34 - "android.content.Context"
Cohesion: 0.10
Nodes (4): Transfers, Paused, Progress, Step

### Community 37 - "PhoneHostService"
Cohesion: 0.12
Nodes (4): PhoneHostService, Capture, Link, PhoneHostProjection.Listener

### Community 38 - "UacMonitor"
Cohesion: 0.15
Nodes (8): UacMonitor, LivePrompt, PromptEvent, at, id, phase, seq, session

### Community 39 - "TransferProbe"
Cohesion: 0.05
Nodes (10): ReconnectProbe, Check, FrozenLaptop, Request, TransferProbe, Check, Condition, PretendLaptop (+2 more)

### Community 40 - "files.mjs"
Cohesion: 0.13
Nodes (18): allowedKinds, nameCollator, subtitleExtensions, textLimit, DEFAULT_WAIT_MS, makeLongPoll(), wait(), waitMs() (+10 more)

### Community 42 - "system_io"
Cohesion: 0.16
Nodes (3): PrivateServer.Core, PrivateServer.Tests, ViewerAudio

### Community 43 - "desktop.mjs"
Cohesion: 0.05
Nodes (51): SECRET_PATTERNS, SENSITIVE_KEYS, startScheduledServer(), allowedButtons, allowedKeys, cleanEvents(), CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES (+43 more)

### Community 44 - "UacPrompt"
Cohesion: 0.11
Nodes (9): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+1 more)

### Community 45 - "server.test.mjs"
Cohesion: 0.17
Nodes (22): credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing() (+14 more)

### Community 47 - "WasapiLoopback.StreamToStdout"
Cohesion: 0.12
Nodes (6): WasapiLoopback, IAudioCaptureClient, IAudioClient, IMMDevice, IMMDeviceEnumerator, MMDeviceEnumeratorCom

### Community 51 - "Override"
Cohesion: 0.13
Nodes (3): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback

### Community 52 - "Indicator"
Cohesion: 0.11
Nodes (8): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation

### Community 53 - "Override"
Cohesion: 0.12
Nodes (4): GridLayoutManager.SpanSizeLookup, FastScrollBar.Callback, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>

### Community 57 - "makeUacAlerts"
Cohesion: 0.19
Nodes (19): eligiblePhone(), isPromptId(), makeUacAlerts(), announce(), answer(), auditViewer(), changed(), control() (+11 more)

### Community 59 - "DesktopPower"
Cohesion: 0.28
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.28
Nodes (3): AudioEndpoints, MMDeviceEnumeratorCom, PolicyConfigCom

### Community 64 - "SavedServerEntry"
Cohesion: 0.08
Nodes (22): ClientStore, DirectoryPath, ClientStoreData, Preferences, Servers, SavedServerEntry, CertificateKey, DeviceId (+14 more)

### Community 65 - "ConsoleUser"
Cohesion: 0.18
Nodes (10): ConsoleUser, None, Other, Owner, Unknown, RelayMode, Full, Refused (+2 more)

### Community 68 - "DeviceIdentity"
Cohesion: 0.13
Nodes (8): 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`), DeviceIdentity, FingerprintHex, IsExportable, KeyName, PublicKeyPem, PublicKeySpkiDer, ShortFingerprint

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 73 - "UacAlerts"
Cohesion: 0.08
Nodes (9): UacAlerts, Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll, LaptopPoll.Callbacks (+1 more)

### Community 74 - "TaskHost"
Cohesion: 0.22
Nodes (5): TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION, PointerWindow

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 78 - "ServerNodeProcess"
Cohesion: 0.14
Nodes (9): ServerNodeProcess, BasicLimits, ExitCode, JobLimits, ProcessAttributes, ProcessInfo, SecurityAttributes, StartupInfo (+1 more)

### Community 79 - "session-service-install-paths.ps1"
Cohesion: 0.40
Nodes (5): Assert-InstalledService(), Assert-SessionDirectory(), Initialize-SessionDirectory(), Invoke-SessionServiceControl(), Set-SessionServiceLabel()

### Community 80 - "makeAudit"
Cohesion: 0.39
Nodes (8): makeAudit(), emit(), finishTransfer(), log(), startTransfer(), transfersSnapshot(), updateTransfer(), scrubValue()

### Community 83 - "android.content.Intent"
Cohesion: 0.09
Nodes (7): TailnetAlerts, ConfirmSign, DecisionReceiver, LaptopPoll.Callbacks, AnswerReceiver, ConfirmAnswer, RestartReceiver

### Community 86 - "MainWindow.xaml.cs"
Cohesion: 0.13
Nodes (5): PrivateServer.App, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.40
Nodes (4): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 91 - "MainActivity"
Cohesion: 0.12
Nodes (3): MainActivity, Get, Use

### Community 94 - "fixture.mjs"
Cohesion: 0.70
Nodes (4): clipFile(), PNG_SIG, readMockClip(), writeMockClip()

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 103 - "AppError"
Cohesion: 0.29
Nodes (3): AppError, InvalidInput, ServerResponse

### Community 104 - "ViewerTransfer"
Cohesion: 0.14
Nodes (7): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, FileTransferClient, LocalFsEntry

### Community 128 - "Design.java"
Cohesion: 0.08
Nodes (6): Design, Hero, Icon, FastScrollBar, RecyclerView.OnScrollListener, Callback

### Community 130 - "server-service-install-paths.ps1"
Cohesion: 0.25
Nodes (18): Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerPath(), Copy-VerifiedServerFile(), Get-LegacyTask(), Get-ServerImage(), Initialize-ServerDirectory(), Invoke-ServerControl() (+10 more)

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
Nodes (9): 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`), 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code), 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`), 5. Tests & Report, Owner's Goal (2026-12-28), PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service, Requirements, Standing Rules (+1 more)

### Community 144 - "RemoteDesktopSession"
Cohesion: 0.12
Nodes (11): DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor, OwnerViewOnly, Quality (+3 more)

### Community 146 - "fixture"
Cohesion: 0.24
Nodes (9): fixture(), call(), decide(), frame(), open(), register(), request(), stop() (+1 more)

### Community 148 - "media.mjs"
Cohesion: 0.52
Nodes (7): makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode(), thumbnail(), withThumbSlot()

### Community 150 - "security.test.mjs"
Cohesion: 0.27
Nodes (8): fixtureScript, freePort(), generateDevice(), loopbackTailscaleRequest(), makeTempEnv(), pair(), signAndSend(), startStrictServer()

### Community 153 - "IMMDevice"
Cohesion: 0.33
Nodes (4): IMMDevice, IPropertyStore, PropertyKey, PropVariant

### Community 157 - "ServerService"
Cohesion: 0.11
Nodes (5): TextFocus, ServerAdminPipe, SecurityAttributes, ServerService, ServiceLog

## Knowledge Gaps
- **115 isolated node(s):** `ActiveChannelFile`, `IsConnected`, `Download`, `Id`, `Progress` (+110 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 553 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **91 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `protectLocalState()` connect `server.mjs` to `Requirements`?**
  _High betweenness centrality (0.210) - this node is a cross-community bridge._
- **What connects `ActiveChannelFile`, `IsConnected`, `Download` to the rest of the system?**
  _115 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `DeviceAuth` be split into smaller, more focused modules?**
  _Cohesion score 0.05789473684210526 - nodes in this community are weakly interconnected._
- **Why does `Verified Root Causes` connect `Requirements` to `server.mjs`, `DeviceIdentity`?**
  _High betweenness centrality (0.210) - this node is a cross-community bridge._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.07629107981220658 - nodes in this community are weakly interconnected._
- **Why does `PinnedTlsClient` connect `PinnedTlsClient` to `SavedServerEntry`, `HostBridge`, `DeviceIdentity`, `ViewerTransfer`, `system_io`, `MainWindow`, `RemoteDesktopSession`, `PointerProbe.java`, `Task`, `HostBridge.HandleViewerEvent`?**
  _High betweenness centrality (0.173) - this node is a cross-community bridge._
- **Should `HostBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.1201923076923077 - nodes in this community are weakly interconnected._