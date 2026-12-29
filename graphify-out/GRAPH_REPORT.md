# Graph Report - wt-prc-241  (2026-12-29)

## Corpus Check
- 189 files · ~228,717 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 30 file(s) not represented in the graph (top: .xml 13, (none) 4, .cmd 4)

## Summary
- 3774 nodes · 11198 edges · 153 communities (76 shown, 77 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 768 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `5b07218a`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- AppLockProbe
- AppLock
- Remote
- SessionService
- HostBridge
- ServerServiceOptions
- app.js
- DesktopActivity
- StopBarWindow
- ServerTlsProbe.java
- Native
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
- ServerTls.java
- android.net.Uri
- .filePage
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- MainActivity
- MediaPlaybackService
- makeAuth
- WindowsDesktopDecision
- .beginStream
- measure-desktop-pointer.mjs
- ManagementTraceWatcher
- TransferProbe
- session-host.mjs
- RemoteDesktopSession
- system_io
- server.mjs
- IntPtr
- makeDrive
- LibFreeRDP
- WasapiLoopback.StreamToStdout
- Request
- GestureProbe
- Override
- CancellationToken
- JSONObject
- java.security.cert.X509Certificate
- MediaPlaybackActivity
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
- .createScreen
- DeviceIdentity
- DesktopResume
- ClipboardDelivery
- fixture
- MainWindow.xaml.cs
- DesktopPointer
- DateTime
- package.json
- DllImport
- session-service-install-paths.ps1
- Override
- DesktopActivity.java
- android.content.Intent
- .askFingerprint
- PhoneMic
- Design
- PrivateServer.App.csproj
- DesktopKeys
- TwoFinger
- UacMonitor
- PipeStream
- enable-windows-sign-in.ps1
- fixture.mjs
- WindowsPointerMath
- fixture
- Mode
- qr.js
- PatternView
- AdminPipeClient
- TaskHost
- admin.mjs
- server.mjs
- IPolicyConfig
- makeMedia
- Window
- IAudioClient
- MediaPlaybackActivity.java
- server-service-install-paths.ps1
- PointerMode
- Indicator
- AudioEndpoints.Name
- HostBridge.RunViewerTransferAsync
- .effectivePosition
- .backgroundWarning
- PhoneHostService
- TextFocus
- Requirements
- Override
- ServerAdminPipe
- system_diagnostics
- StartupManager.QueryStatus
- UacAlerts
- AppPreferences
- PointerWindow.SetProcessDpiAwarenessContext
- LocalizedActivity
- Private Remote Control LocalSystem service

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
- `serve()` --calls--> `watchWindowsSignInPower()`  [EXTRACTED]
  server.mjs → desktop/desktop.mjs

## Import Cycles
- None detected.

## Communities (153 total, 77 thin omitted)

### Community 1 - "AppLock"
Cohesion: 0.16
Nodes (4): AppLock, Secret, PASSWORD, PATTERN

### Community 2 - "Remote"
Cohesion: 0.05
Nodes (5): DeviceAuth, Paired, LaptopPoll, Callbacks, Remote

### Community 3 - "SessionService"
Cohesion: 0.07
Nodes (11): SessionService, Operation, NeedsRelay, Streaming, ActiveConsoleSession, ConsoleUser, None, Other (+3 more)

### Community 4 - "HostBridge"
Cohesion: 0.14
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 5 - "ServerServiceOptions"
Cohesion: 0.11
Nodes (4): ServerService, ServiceLog, ServerServiceOptions, ServerServiceChecks

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 10 - "Native"
Cohesion: 0.05
Nodes (15): DesktopHost, FramedMicrophone, InputLogBudget, Native, AttachedDesktopHandle, AttachedDesktopName, Display, Input (+7 more)

### Community 11 - "FileListAdapter"
Cohesion: 0.06
Nodes (7): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder, Listener, FileThumbnails, LruCache<String, Bitmap>

### Community 12 - "PhoneHostProjection"
Cohesion: 0.06
Nodes (4): PhoneHostFrames, PhoneHostProjection, Listener, PhoneHostFramesTest

### Community 13 - "failure"
Cohesion: 0.10
Nodes (52): cleanEvents(), describeSessionEnd(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet() (+44 more)

### Community 14 - "MainWindow"
Cohesion: 0.06
Nodes (12): Application, App, AppLaunchOptions, WebView, Window, MainWindow, ClientStore, DirectoryPath (+4 more)

### Community 17 - "security.test.mjs"
Cohesion: 0.29
Nodes (8): fixtureScript, freePort(), generateDevice(), loopbackTailscaleRequest(), makeTempEnv(), pair(), signAndSend(), startStrictServer()

### Community 18 - "makeFiles"
Cohesion: 0.15
Nodes (37): child(), exists(), inside(), makeFiles(), cacheGet(), cacheSet(), collectTrashDir(), deleteTrashEntry() (+29 more)

### Community 19 - "ReconnectPolicy"
Cohesion: 0.15
Nodes (10): ReconnectPolicy, Action, OPEN_FRESH_STREAM, RELOAD_SCREENS, RESUME_SESSION, STOP_MANUAL, STOP_TERMINAL, Decision (+2 more)

### Community 21 - "Task"
Cohesion: 0.08
Nodes (6): DesktopControlEvent, DesktopProtocol, PcmHeader, BlockAlign, IdentityStartup, Program

### Community 22 - "org.json.JSONObject"
Cohesion: 0.10
Nodes (8): AppError, InvalidInput, ServerResponse, MediaQueue, Transfers, Paused, Progress, Step

### Community 25 - "android.net.Uri"
Cohesion: 0.07
Nodes (5): PhoneFiles, PhoneStorage, SharedPreview, Entry, Stream

### Community 26 - ".filePage"
Cohesion: 0.10
Nodes (3): Section, RecyclerView.OnScrollListener, TextWatcher

### Community 28 - "PinnedTlsClient"
Cohesion: 0.08
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.11
Nodes (26): boundedSize(), isPhoneRelayPath(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate() (+18 more)

### Community 31 - "MainActivity"
Cohesion: 0.12
Nodes (3): MainActivity, Get, Use

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (35): protectPath(), computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode() (+27 more)

### Community 34 - "WindowsDesktopDecision"
Cohesion: 0.10
Nodes (8): RelayMode, Full, Refused, Secure, SignIn, Request, WindowsDesktopDecision, FakeTraceWatcher

### Community 37 - "measure-desktop-pointer.mjs"
Cohesion: 0.20
Nodes (9): adb(), csc, display, events, host, native(), run, target (+1 more)

### Community 39 - "TransferProbe"
Cohesion: 0.09
Nodes (6): TransferProbe, Check, Condition, PretendLaptop, Bytes, Request

### Community 40 - "session-host.mjs"
Cohesion: 0.15
Nodes (15): DEFAULT_WAIT_MS, makeLongPoll(), wait(), waitMs(), exec, installedTailscaleBinary(), makeTailnetLock(), notifyIfChanged() (+7 more)

### Community 41 - "RemoteDesktopSession"
Cohesion: 0.11
Nodes (11): DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor, OwnerViewOnly, Quality (+3 more)

### Community 42 - "system_io"
Cohesion: 0.14
Nodes (4): PrivateServer.Core, PrivateServer.Tests, ViewerAudio, RdpLauncher

### Community 43 - "server.mjs"
Cohesion: 0.04
Nodes (59): startScheduledServer(), allowedButtons, allowedKeys, CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, CONSOLE_CHANGE_END_REASONS, CONSOLE_CHANGING, PNG_SIGNATURE (+51 more)

### Community 44 - "IntPtr"
Cohesion: 0.09
Nodes (11): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+3 more)

### Community 45 - "makeDrive"
Cohesion: 0.45
Nodes (12): driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing(), manage() (+4 more)

### Community 47 - "WasapiLoopback.StreamToStdout"
Cohesion: 0.18
Nodes (5): WasapiLoopback, IAudioCaptureClient, IMMDevice, IMMDeviceEnumerator, MMDeviceEnumeratorCom

### Community 51 - "Override"
Cohesion: 0.10
Nodes (4): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback, RdpSession.Display

### Community 57 - "makeUacAlerts"
Cohesion: 0.10
Nodes (36): attachHelper(), answerUacPrompt(), captureLockTransition(), connectSessionHost(), desktopPackets(), empty, makeReader(), openSessionOperation() (+28 more)

### Community 58 - "ReconnectProbe"
Cohesion: 0.18
Nodes (3): ReconnectProbe, Check, FrozenLaptop

### Community 59 - "DesktopPower"
Cohesion: 0.23
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.18
Nodes (5): AudioEndpoints, IMMDeviceCollection, IMMDeviceEnumerator, MMDeviceEnumeratorCom, PolicyConfigCom

### Community 64 - "SavedServerEntry"
Cohesion: 0.12
Nodes (17): SavedServerEntry, CertificateKey, DeviceId, Favorite, Host, Id, InputMode, LastConnectedAt (+9 more)

### Community 65 - "برايفت ريموت كنترول"
Cohesion: 0.11
Nodes (16): إلغاء التثبيت, الأمان, البناء من المصدر, المتطلبات, برايفت ريموت كنترول, تثبيت السيرفر على الكمبيوتر, تثبيت واقتران جهاز جديد, دخول ويندوز من الموبايل (اختياري) (+8 more)

### Community 68 - "DeviceIdentity"
Cohesion: 0.13
Nodes (8): 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`), DeviceIdentity, FingerprintHex, IsExportable, KeyName, PublicKeyPem, PublicKeySpkiDer, ShortFingerprint

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 72 - "ClipboardDelivery"
Cohesion: 0.31
Nodes (4): ClipboardDelivery, Content, Send, ClipboardDeliveryTest

### Community 73 - "fixture"
Cohesion: 0.54
Nodes (8): fixture(), call(), decide(), frame(), open(), register(), request(), stop()

### Community 76 - "DateTime"
Cohesion: 0.27
Nodes (3): StopBarFold, Open, ConsentProcessInfo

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
Cohesion: 0.06
Nodes (9): PhoneHostTrust, TailnetAlerts, ConfirmSign, DecisionReceiver, LaptopPoll.Callbacks, TailscaleApp, AnswerReceiver, ConfirmAnswer (+1 more)

### Community 85 - "PhoneMic"
Cohesion: 0.25
Nodes (4): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.18
Nodes (8): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 91 - "UacMonitor"
Cohesion: 0.15
Nodes (9): UacMonitor, LivePrompt, PromptEvent, at, id, phase, seq, session (+1 more)

### Community 92 - "PipeStream"
Cohesion: 0.12
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 94 - "fixture.mjs"
Cohesion: 0.70
Nodes (4): clipFile(), PNG_SIG, readMockClip(), writeMockClip()

### Community 96 - "fixture"
Cohesion: 0.33
Nodes (7): fixture(), listen(), open(), mockReader(), line(), read(), response()

### Community 97 - "Mode"
Cohesion: 0.33
Nodes (6): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK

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

### Community 108 - "server.mjs"
Cohesion: 0.08
Nodes (44): createServiceAclProtector(), execute, HELD_FILE, HELD_FILE_WAITS_MS, logConsoleToFile(), makeAudit(), emit(), finishTransfer() (+36 more)

### Community 115 - "makeMedia"
Cohesion: 0.52
Nodes (7): makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode(), thumbnail(), withThumbSlot()

### Community 116 - "Window"
Cohesion: 0.13
Nodes (14): FoldedLine, InfoPanel, RootBorder, StatusDot, StopButton, SubtitleText, TitleText, ViewOnlyButton (+6 more)

### Community 128 - "MediaPlaybackActivity.java"
Cohesion: 0.04
Nodes (4): Hero, FastScrollBar, RecyclerView.OnScrollListener, Callback

### Community 130 - "server-service-install-paths.ps1"
Cohesion: 0.08
Nodes (46): Restart-PrivateRemoteControl(), Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerCaller(), Assert-ServerPackageSources(), Assert-ServerPath(), Copy-VerifiedServerFile(), Get-ChangedServerFiles() (+38 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 132 - "Indicator"
Cohesion: 0.11
Nodes (8): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation

### Community 133 - "AudioEndpoints.Name"
Cohesion: 0.33
Nodes (4): IMMDevice, IPropertyStore, PropertyKey, PropVariant

### Community 134 - "HostBridge.RunViewerTransferAsync"
Cohesion: 0.15
Nodes (10): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, DownloadCheckpoint, Id, Version (+2 more)

### Community 135 - ".effectivePosition"
Cohesion: 0.13
Nodes (3): SeekBar.OnSeekBarChangeListener, GestureDetector.SimpleOnGestureListener, View.OnTouchListener

### Community 137 - "PhoneHostService"
Cohesion: 0.05
Nodes (7): PhoneControlService, PhoneHostService, Capture, Link, PhoneHostProjection.Listener, PhoneHostSettingsActivity, PhoneRelayClient

### Community 141 - "Requirements"
Cohesion: 0.20
Nodes (9): 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`), 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code), 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`), 5. Tests & Report, Owner's Goal (2026-12-28), PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service, Requirements, Standing Rules (+1 more)

### Community 142 - "Override"
Cohesion: 0.09
Nodes (5): GridLayoutManager.SpanSizeLookup, FastScrollBar.Callback, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>, android.net.ConnectivityManager.NetworkCallback

### Community 149 - "UacAlerts"
Cohesion: 0.09
Nodes (9): UacAlerts, Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll, LaptopPoll.Callbacks (+1 more)

### Community 150 - "AppPreferences"
Cohesion: 0.40
Nodes (5): AppPreferences, DefaultQuality, Language, Role, Theme

### Community 161 - "Private Remote Control LocalSystem service"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

## Knowledge Gaps
- **125 isolated node(s):** `TOUCH`, `MOUSE`, `BOTH`, `UNDECIDED`, `PINCH` (+120 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 614 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **77 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `protectLocalState()` connect `server.mjs` to `makeAuth`, `server.mjs`, `Requirements`?**
  _High betweenness centrality (0.205) - this node is a cross-community bridge._
- **What connects `TOUCH`, `MOUSE`, `BOTH` to the rest of the system?**
  _125 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Remote` be split into smaller, more focused modules?**
  _Cohesion score 0.051490514905149054 - nodes in this community are weakly interconnected._
- **Why does `Verified Root Causes` connect `Requirements` to `server.mjs`, `DeviceIdentity`?**
  _High betweenness centrality (0.203) - this node is a cross-community bridge._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.06894790602655772 - nodes in this community are weakly interconnected._
- **Why does `SessionService` connect `SessionService` to `MediaPlaybackActivity.java`, `WindowsDesktopDecision`, `SessionService.cs`, `ServerServiceOptions`, `Native`, `DateTime`, `DllImport`, `ServerAdminPipe`, `Task`, `PinnedTlsClient`?**
  _High betweenness centrality (0.141) - this node is a cross-community bridge._
- **Should `HostBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.13500876680303917 - nodes in this community are weakly interconnected._