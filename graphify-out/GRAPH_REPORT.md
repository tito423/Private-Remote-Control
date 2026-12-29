# Graph Report - wt-prc-service  (2026-12-29)

## Corpus Check
- 179 files · ~213,913 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 31 file(s) not represented in the graph (top: .xml 13, (none) 4, .cmd 4)

## Summary
- 3554 nodes · 10457 edges · 171 communities (68 shown, 103 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 690 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `b3646bbd`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- system_diagnostics
- .onPlayerError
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
- PointerProbe.java
- ScreenView
- Task
- DesktopHost
- ServerTls.java
- AppLockActivity
- android.net.Uri
- MediaPlaybackActivity
- .home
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
- WindowsDesktopDecision
- files.mjs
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
- RemoteDesktopSession
- Override
- PhoneControlService
- LaptopPoll
- makeUacAlerts
- AppLockProbe
- DesktopPower
- AudioEndpoints
- Callbacks
- .ended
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
- PhoneMic
- UacAlerts.java
- android.content.Intent
- DesktopActivity.java
- android.graphics.Bitmap
- MainWindow.xaml.cs
- PrivateServer.App.csproj
- Override
- DesktopKeys
- TwoFinger
- MainActivity
- PhoneRelayClient
- enable-windows-sign-in.ps1
- fixture.mjs
- PhoneHostSettingsActivity
- .uploadJob
- qr.js
- PatternView
- AppError
- .localizedContext
- PhoneHostSettingsActivity
- StartupManager.QueryStatus
- server-service-install-paths.ps1
- PointerMode
- StopBarWindow
- ItemHolder
- IPolicyConfig
- .backgroundWarning
- PhoneControlService.java
- ioexception
- DownloadCheckpoint
- AppPreferences
- Requirements
- IAudioClient
- PinnedTlsClient
- Request
- fixture
- Override
- media.mjs
- .settings
- security.test.mjs
- WindowsDesktopDecision
- IMMDevice
- Override
- PhoneHostTrust
- LocalizedActivity
- ServerService
- ServerTlsProbe
- .effectiveDuration
- .startProjection
- measure-desktop-pointer.mjs
- Response
- .onScale
- Mode
- PointerProbe.java
- DpapiNative
- Private Remote Control LocalSystem service

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 160 edges
2. `DesktopActivity` - 140 edges
3. `MediaPlaybackActivity` - 121 edges
4. `failure()` - 101 edges
5. `SessionService` - 86 edges
6. `HostBridge` - 80 edges
7. `makeDesktop()` - 54 edges
8. `Transfers` - 54 edges
9. `Remote` - 53 edges
10. `ScreenView` - 51 edges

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

## Communities (171 total, 103 thin omitted)

### Community 1 - ".onPlayerError"
Cohesion: 0.08
Nodes (30): allowedButtons, allowedKeys, CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, CONSOLE_CHANGE_END_REASONS, CONSOLE_CHANGING, attachHelper(), openLockScreen() (+22 more)

### Community 3 - "SessionService"
Cohesion: 0.06
Nodes (15): ServerAdminPipe, SecurityAttributes, SessionService, ActiveConsoleSession, BasicJobLimits, ConsoleUser, None, Other (+7 more)

### Community 4 - "HostBridge"
Cohesion: 0.11
Nodes (8): Identity, HostBridge, CanCaptureViewerKeys, Ui, ViewerTransfer, Download, Id, Progress

### Community 5 - "ServerServiceOptions"
Cohesion: 0.11
Nodes (4): ServerService, ServiceLog, ServerServiceOptions, ServerServiceChecks

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 9 - "Window"
Cohesion: 0.13
Nodes (15): KeyStoreDialog, FoldedLine, InfoPanel, RootBorder, StatusDot, StopButton, SubtitleText, TitleText (+7 more)

### Community 10 - "Native"
Cohesion: 0.06
Nodes (8): DesktopHost, Native, Input, InputValue, KeyboardInput, MouseInput, TextFocus, WindowsPointerMath

### Community 11 - "FileListAdapter"
Cohesion: 0.13
Nodes (3): FileListAdapter, Listener, MediaQueue

### Community 13 - "failure"
Cohesion: 0.12
Nodes (41): cleanEvents(), describeSessionEnd(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet() (+33 more)

### Community 14 - "MainWindow"
Cohesion: 0.06
Nodes (12): Application, App, AppLaunchOptions, WebView, Window, MainWindow, ClientStore, DirectoryPath (+4 more)

### Community 17 - "server.mjs"
Cohesion: 0.22
Nodes (16): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+8 more)

### Community 18 - "makeFiles"
Cohesion: 0.13
Nodes (41): allowedKinds, child(), exists(), inside(), makeFiles(), cacheGet(), cacheSet(), collectTrashDir() (+33 more)

### Community 19 - "PointerProbe.java"
Cohesion: 0.15
Nodes (10): ReconnectPolicy, Action, OPEN_FRESH_STREAM, RELOAD_SCREENS, RESUME_SESSION, STOP_MANUAL, STOP_TERMINAL, Decision (+2 more)

### Community 21 - "Task"
Cohesion: 0.10
Nodes (3): PcmHeader, BlockAlign, Program

### Community 22 - "DesktopHost"
Cohesion: 0.16
Nodes (4): AppLock, Secret, PASSWORD, PATTERN

### Community 25 - "android.net.Uri"
Cohesion: 0.08
Nodes (4): PhoneStorage, SharedPreview, Entry, Stream

### Community 30 - "makePhoneRelay"
Cohesion: 0.22
Nodes (21): boundedSize(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate(), log() (+13 more)

### Community 31 - ".filePage"
Cohesion: 0.12
Nodes (3): Section, RecyclerView.OnScrollListener, TextWatcher

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (34): computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode(), ensureServerIdentity() (+26 more)

### Community 38 - "UacMonitor"
Cohesion: 0.13
Nodes (8): UacMonitor, LivePrompt, PromptEvent, at, id, phase, seq, session

### Community 39 - "WindowsDesktopDecision"
Cohesion: 0.11
Nodes (11): RelayMode, Full, Refused, Secure, SignIn, Snapshot, jpeg, program (+3 more)

### Community 40 - "files.mjs"
Cohesion: 0.15
Nodes (14): DEFAULT_WAIT_MS, makeLongPoll(), wait(), waitMs(), exec, makeTailnetLock(), notifyIfChanged(), pending() (+6 more)

### Community 42 - "system_io"
Cohesion: 0.15
Nodes (5): PrivateServer.Core, PrivateServer.Tests, ViewerAudio, IdentityStartup, RdpLauncher

### Community 43 - "desktop.mjs"
Cohesion: 0.06
Nodes (52): createServiceAclProtector(), HELD_FILE, HELD_FILE_WAITS_MS, logConsoleToFile(), scrubValue(), SECRET_PATTERNS, SENSITIVE_KEYS, useServiceInheritance() (+44 more)

### Community 44 - "IntPtr"
Cohesion: 0.07
Nodes (8): VisitWindow, UacPrompt, LastInput, WindowRect, WindowVisitor, PointerWindow, ViewerWindowInput, HookProc

### Community 45 - "server.test.mjs"
Cohesion: 0.17
Nodes (21): credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing() (+13 more)

### Community 47 - "WasapiLoopback.StreamToStdout"
Cohesion: 0.21
Nodes (5): WasapiLoopback, IAudioCaptureClient, IMMDevice, IMMDeviceEnumerator, MMDeviceEnumeratorCom

### Community 51 - "Override"
Cohesion: 0.09
Nodes (4): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback, RdpSession.Display

### Community 52 - "RemoteDesktopSession"
Cohesion: 0.07
Nodes (16): DesktopControlEvent, DesktopProtocol, ClientTransferProgress, FileTransferClient, LocalFsEntry, DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard (+8 more)

### Community 53 - "Override"
Cohesion: 0.09
Nodes (5): GridLayoutManager.SpanSizeLookup, FastScrollBar.Callback, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>, android.net.ConnectivityManager.NetworkCallback

### Community 57 - "makeUacAlerts"
Cohesion: 0.16
Nodes (22): eligiblePhone(), isPromptId(), makeUacAlerts(), announce(), answer(), auditViewer(), changed(), control() (+14 more)

### Community 59 - "DesktopPower"
Cohesion: 0.28
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.18
Nodes (5): AudioEndpoints, IMMDeviceCollection, IMMDeviceEnumerator, MMDeviceEnumeratorCom, PolicyConfigCom

### Community 64 - "SavedServerEntry"
Cohesion: 0.06
Nodes (9): ReconnectProbe, Check, FrozenLaptop, TransferProbe, Check, Condition, PretendLaptop, Bytes (+1 more)

### Community 68 - "DeviceIdentity"
Cohesion: 0.13
Nodes (7): DeviceIdentity, FingerprintHex, IsExportable, KeyName, PublicKeyPem, PublicKeySpkiDer, ShortFingerprint

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 73 - "UacAlerts"
Cohesion: 0.14
Nodes (6): Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll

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
Cohesion: 0.40
Nodes (5): Assert-InstalledService(), Assert-SessionDirectory(), Initialize-SessionDirectory(), Invoke-SessionServiceControl(), Set-SessionServiceLabel()

### Community 80 - "makeAudit"
Cohesion: 0.46
Nodes (7): makeAudit(), emit(), finishTransfer(), log(), startTransfer(), transfersSnapshot(), updateTransfer()

### Community 81 - "PhoneMic"
Cohesion: 0.25
Nodes (4): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps

### Community 83 - "android.content.Intent"
Cohesion: 0.21
Nodes (3): ConfirmAnswer, LaptopPoll.Callbacks, ConnectivityManager.NetworkCallback

### Community 85 - "android.graphics.Bitmap"
Cohesion: 0.24
Nodes (3): TailnetAlerts, ConfirmSign, DecisionReceiver

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.15
Nodes (8): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 94 - "fixture.mjs"
Cohesion: 0.70
Nodes (4): clipFile(), PNG_SIG, readMockClip(), writeMockClip()

### Community 95 - "PhoneHostSettingsActivity"
Cohesion: 0.12
Nodes (17): SavedServerEntry, CertificateKey, DeviceId, Favorite, Host, Id, InputMode, LastConnectedAt (+9 more)

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 103 - "AppError"
Cohesion: 0.29
Nodes (3): AppError, InvalidInput, ServerResponse

### Community 130 - "server-service-install-paths.ps1"
Cohesion: 0.25
Nodes (18): Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerPath(), Copy-VerifiedServerFile(), Get-LegacyTask(), Get-ServerImage(), Initialize-ServerDirectory(), Invoke-ServerControl() (+10 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 132 - "StopBarWindow"
Cohesion: 0.06
Nodes (11): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation (+3 more)

### Community 137 - "PhoneControlService.java"
Cohesion: 0.12
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 138 - "ioexception"
Cohesion: 0.15
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 139 - "DownloadCheckpoint"
Cohesion: 0.40
Nodes (3): DownloadCheckpoint, Id, Version

### Community 140 - "AppPreferences"
Cohesion: 0.40
Nodes (5): AppPreferences, DefaultQuality, Language, Role, Theme

### Community 141 - "Requirements"
Cohesion: 0.18
Nodes (10): 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`), 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code), 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`), 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`), 5. Tests & Report, Owner's Goal (2026-12-28), PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service, Requirements (+2 more)

### Community 144 - "PinnedTlsClient"
Cohesion: 0.08
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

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
Cohesion: 0.08
Nodes (6): Design, Hero, Icon, FastScrollBar, RecyclerView.OnScrollListener, Callback

### Community 153 - "IMMDevice"
Cohesion: 0.33
Nodes (4): IMMDevice, IPropertyStore, PropertyKey, PropVariant

### Community 161 - "measure-desktop-pointer.mjs"
Cohesion: 0.20
Nodes (9): adb(), csc, display, events, host, native(), run, target (+1 more)

### Community 165 - "Mode"
Cohesion: 0.33
Nodes (6): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK

### Community 169 - "Private Remote Control LocalSystem service"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

## Knowledge Gaps
- **120 isolated node(s):** `TOUCH`, `MOUSE`, `BOTH`, `UNDECIDED`, `PINCH` (+115 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 580 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **103 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Verified Root Causes` connect `Requirements` to `desktop.mjs`, `DeviceIdentity`?**
  _High betweenness centrality (0.195) - this node is a cross-community bridge._
- **What connects `TOUCH`, `MOUSE`, `BOTH` to the rest of the system?**
  _120 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `.onPlayerError` be split into smaller, more focused modules?**
  _Cohesion score 0.07751937984496124 - nodes in this community are weakly interconnected._
- **Why does `protectLocalState()` connect `desktop.mjs` to `server.mjs`, `Requirements`?**
  _High betweenness centrality (0.194) - this node is a cross-community bridge._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.05787545787545788 - nodes in this community are weakly interconnected._
- **Why does `HostBridge` connect `HostBridge` to `DeviceIdentity`, `ServerServiceOptions`, `RemoteDesktopSession`, `system_io`, `ioexception`, `android.content.Intent`, `IntPtr`, `MainWindow`, `PinnedTlsClient`, `RemoteDesktopSession`, `Task`, `PrivateServer.App.csproj`, `HostBridge.HandleViewerEvent`?**
  _High betweenness centrality (0.152) - this node is a cross-community bridge._
- **Should `HostBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.10641821946169772 - nodes in this community are weakly interconnected._