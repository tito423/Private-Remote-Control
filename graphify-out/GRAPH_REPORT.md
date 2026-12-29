# Graph Report - Private Remote Control - GitHub  (2026-12-29)

## Corpus Check
- 176 files · ~217,392 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 29 file(s) not represented in the graph (top: .xml 13, .cmd 4, (none) 3)

## Summary
- 3631 nodes · 10649 edges · 171 communities (73 shown, 98 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 733 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- SetupLauncher.cs
- .showHud
- DeviceAuth
- SessionService
- HostBridge
- ServerServiceOptions
- app.js
- Indicator
- android.graphics.Bitmap
- Native
- FileListAdapter
- PhoneHostProjection
- failure
- MainWindow
- AppSettings
- admin.mjs
- makeFiles
- AppLock
- ScreenView
- Task
- DpapiNative
- AppLockActivity
- SharedPreview.java
- MediaPlaybackActivity
- .filePage
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- .menu
- MediaPlaybackService
- makeAuth
- Transfers
- JSONObject
- .poll
- UacMonitor
- TransferProbe
- server.mjs
- ViewerClipboard
- PinnedTlsClient.cs
- desktop.mjs
- IntPtr
- link-drive.mjs
- LibFreeRDP
- IAudioClient
- Remote
- GestureProbe
- Override
- Indicator
- .menu
- Indicator
- Override
- .showHud
- makeUacAlerts
- ReconnectProbe
- DesktopPower
- AudioEndpoints
- LocalizedActivity
- RdpSession
- Callbacks
- SavedServerEntry
- ReconnectProbe
- GestureProbe
- DeviceIdentity
- .attachPlayer
- DesktopResume
- MediaPlaybackActivity
- PointerProbe.java
- DllImport
- DesktopPointer
- package.json
- .showPrompt
- session-service-install-paths.ps1
- android.net.Uri
- .seekAbsolute
- DesktopActivity.java
- android.content.Intent
- .sizeOf
- TailnetAlerts
- MainWindow.xaml.cs
- PrivateServer.App.csproj
- .uploadJob
- DesktopKeys
- TwoFinger
- MainActivity
- MediaQueue
- enable-windows-sign-in.ps1
- fixture.mjs
- FastScrollBar
- DpapiNative
- qr.js
- PatternView
- AdminPipeClient
- ViewerTransfer
- admin.mjs
- android.widget.LinearLayout
- StartupManager.QueryStatus
- .share
- PointerMode
- StopBarWindow
- java.security.cert.X509Certificate
- ServerStore.cs
- PointerWindow.SetProcessDpiAwarenessContext
- PhoneHostService
- PhoneHostFramesTest
- HostBridge.RunViewerTransferAsync
- PhoneStorage
- .retrying
- Request
- Action
- .showControls
- Window
- MediaQueue
- makeMedia
- .addLaptop
- Response
- android.content.BroadcastReceiver
- ServerTls
- Override
- android.os.Bundle
- .fingerprintEnabled
- .intent
- measure-desktop-pointer.mjs
- TextWatcher
- Override
- AudioEndpoints.Name
- .effectiveDuration

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 160 edges
2. `DesktopActivity` - 144 edges
3. `MediaPlaybackActivity` - 121 edges
4. `failure()` - 101 edges
5. `SessionService` - 86 edges
6. `HostBridge` - 80 edges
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
- `Restore-LegacyTasks()` --calls--> `Enable-ScheduledTask()`  [INFERRED]
  desktop/server-service-install-paths.ps1 → test/server-service/MigrationChecks.ps1
- `Restore-LegacyTasks()` --calls--> `Start-ScheduledTask()`  [INFERRED]
  desktop/server-service-install-paths.ps1 → test/server-service/MigrationChecks.ps1

## Import Cycles
- None detected.

## Communities (171 total, 98 thin omitted)

### Community 1 - ".showHud"
Cohesion: 0.17
Nodes (4): AppLock, Secret, PASSWORD, PATTERN

### Community 3 - "SessionService"
Cohesion: 0.07
Nodes (14): SessionService, ActiveConsoleSession, ConsoleUser, None, Other, Owner, Unknown, RelayMode (+6 more)

### Community 4 - "HostBridge"
Cohesion: 0.13
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 5 - "ServerServiceOptions"
Cohesion: 0.09
Nodes (6): ServerAdminPipe, SecurityAttributes, ServerService, ServiceLog, ServerServiceOptions, ServerServiceChecks

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 7 - "Indicator"
Cohesion: 0.09
Nodes (3): DesktopActivity, RemoteChoice, SessionEndEvent

### Community 10 - "Native"
Cohesion: 0.05
Nodes (10): DesktopHost, Native, Input, InputValue, KeyboardInput, MouseInput, VisitWindow, TextFocus (+2 more)

### Community 11 - "FileListAdapter"
Cohesion: 0.07
Nodes (6): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder, Listener, FileThumbnails

### Community 12 - "PhoneHostProjection"
Cohesion: 0.11
Nodes (3): PhoneHostFrames, PhoneHostProjection, Listener

### Community 13 - "failure"
Cohesion: 0.13
Nodes (40): describeSessionEnd(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet() (+32 more)

### Community 14 - "MainWindow"
Cohesion: 0.06
Nodes (12): Application, App, AppLaunchOptions, WebView, Window, MainWindow, ClientStore, DirectoryPath (+4 more)

### Community 17 - "admin.mjs"
Cohesion: 0.08
Nodes (44): createServiceAclProtector(), HELD_FILE, HELD_FILE_WAITS_MS, logConsoleToFile(), makeAudit(), emit(), finishTransfer(), log() (+36 more)

### Community 18 - "makeFiles"
Cohesion: 0.15
Nodes (37): child(), exists(), inside(), makeFiles(), cacheGet(), cacheSet(), collectTrashDir(), deleteTrashEntry() (+29 more)

### Community 19 - "AppLock"
Cohesion: 0.15
Nodes (10): ReconnectPolicy, Action, OPEN_FRESH_STREAM, RELOAD_SCREENS, RESUME_SESSION, STOP_MANUAL, STOP_TERMINAL, Decision (+2 more)

### Community 21 - "Task"
Cohesion: 0.08
Nodes (3): PcmHeader, BlockAlign, Program

### Community 25 - "SharedPreview.java"
Cohesion: 0.10
Nodes (3): SharedPreview, Entry, Stream

### Community 26 - "MediaPlaybackActivity"
Cohesion: 0.23
Nodes (3): AnswerReceiver, ConfirmAnswer, RestartReceiver

### Community 28 - "PinnedTlsClient"
Cohesion: 0.09
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.09
Nodes (34): boundedSize(), isPhoneRelayPath(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate() (+26 more)

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (34): computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode(), ensureServerIdentity() (+26 more)

### Community 34 - "Transfers"
Cohesion: 0.12
Nodes (3): Transfers, Paused, Step

### Community 38 - "UacMonitor"
Cohesion: 0.15
Nodes (8): UacMonitor, LivePrompt, PromptEvent, at, id, phase, seq, session

### Community 39 - "TransferProbe"
Cohesion: 0.09
Nodes (6): TransferProbe, Check, Condition, PretendLaptop, Bytes, Request

### Community 40 - "server.mjs"
Cohesion: 0.11
Nodes (24): attachHelper(), openLockScreen(), answerUacPrompt(), captureLockTransition(), connectSessionHost(), desktopPackets(), makeReader(), readFrames() (+16 more)

### Community 41 - "ViewerClipboard"
Cohesion: 0.09
Nodes (12): ViewerClipboard, DesktopClipboard, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor, OwnerViewOnly (+4 more)

### Community 42 - "PinnedTlsClient.cs"
Cohesion: 0.17
Nodes (4): PrivateServer.Core, PrivateServer.Tests, IdentityStartup, RdpLauncher

### Community 43 - "desktop.mjs"
Cohesion: 0.04
Nodes (57): startScheduledServer(), allowedButtons, allowedKeys, cleanEvents(), CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, CONSOLE_CHANGE_END_REASONS, CONSOLE_CHANGING (+49 more)

### Community 44 - "IntPtr"
Cohesion: 0.08
Nodes (12): ProcessInformation, UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window (+4 more)

### Community 45 - "link-drive.mjs"
Cohesion: 0.18
Nodes (20): driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing(), manage() (+12 more)

### Community 47 - "IAudioClient"
Cohesion: 0.23
Nodes (5): WasapiLoopback, IAudioCaptureClient, IMMDevice, IMMDeviceEnumerator, MMDeviceEnumeratorCom

### Community 51 - "Override"
Cohesion: 0.07
Nodes (7): Keyboard, BaseInputConnection, BaseInputConnection, ConnectivityManager.NetworkCallback, ConnectivityManager.NetworkCallback, RdpSession.Display, RdpSession.Display

### Community 52 - "Indicator"
Cohesion: 0.07
Nodes (11): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation (+3 more)

### Community 53 - ".menu"
Cohesion: 0.07
Nodes (6): Section, GridLayoutManager.SpanSizeLookup, FastScrollBar.Callback, RecyclerView.OnScrollListener, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>

### Community 57 - "makeUacAlerts"
Cohesion: 0.16
Nodes (22): eligiblePhone(), isPromptId(), makeUacAlerts(), announce(), answer(), auditViewer(), changed(), control() (+14 more)

### Community 58 - "ReconnectProbe"
Cohesion: 0.08
Nodes (5): AppLockProbe, Check, ReconnectProbe, Check, FrozenLaptop

### Community 59 - "DesktopPower"
Cohesion: 0.28
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.20
Nodes (5): AudioEndpoints, IMMDevice, IMMDeviceCollection, IMMDeviceEnumerator, MMDeviceEnumeratorCom

### Community 61 - "LocalizedActivity"
Cohesion: 0.12
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 64 - "SavedServerEntry"
Cohesion: 0.12
Nodes (17): SavedServerEntry, CertificateKey, DeviceId, Favorite, Host, Id, InputMode, LastConnectedAt (+9 more)

### Community 65 - "ReconnectProbe"
Cohesion: 0.11
Nodes (16): إلغاء التثبيت, الأمان, البناء من المصدر, المتطلبات, برايفت ريموت كنترول, تثبيت السيرفر على الكمبيوتر, تثبيت واقتران جهاز جديد, دخول ويندوز من الموبايل (اختياري) (+8 more)

### Community 68 - "DeviceIdentity"
Cohesion: 0.14
Nodes (7): DeviceIdentity, FingerprintHex, IsExportable, KeyName, PublicKeyPem, PublicKeySpkiDer, ShortFingerprint

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 73 - "PointerProbe.java"
Cohesion: 0.18
Nodes (6): Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll

### Community 74 - "DllImport"
Cohesion: 0.35
Nodes (4): TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 78 - ".showPrompt"
Cohesion: 0.10
Nodes (12): ServerNodeProcess, BasicLimits, ExitCode, JobLimits, ProcessAttributes, ProcessInfo, SecurityAttributes, StartupInfo (+4 more)

### Community 79 - "session-service-install-paths.ps1"
Cohesion: 0.31
Nodes (10): Assert-InstalledService(), Assert-SessionDirectory(), Assert-SessionExecutable(), Copy-SessionPackageToStage(), Initialize-SessionDirectory(), Invoke-SessionServiceControl(), Set-SessionServiceLabel(), Start-SessionAndWait() (+2 more)

### Community 83 - "android.content.Intent"
Cohesion: 0.24
Nodes (3): TailnetAlerts, ConfirmSign, DecisionReceiver

### Community 84 - ".sizeOf"
Cohesion: 0.07
Nodes (3): AppError, InvalidInput, ServerResponse

### Community 85 - "TailnetAlerts"
Cohesion: 0.22
Nodes (5): PolicyConfigCom, PhoneMic, WaveFormat, WaveHeader, WaveOutCaps

### Community 86 - "MainWindow.xaml.cs"
Cohesion: 0.15
Nodes (3): PrivateServer.App, KeyStoreDialog, ViewerAudio

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.15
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
Cohesion: 0.14
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 103 - "ViewerTransfer"
Cohesion: 0.14
Nodes (7): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, FileTransferClient, LocalFsEntry

### Community 104 - "admin.mjs"
Cohesion: 0.22
Nodes (16): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+8 more)

### Community 128 - "android.widget.LinearLayout"
Cohesion: 0.08
Nodes (6): Design, Hero, Icon, FastScrollBar, RecyclerView.OnScrollListener, Callback

### Community 130 - ".share"
Cohesion: 0.11
Nodes (39): Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerPackageSources(), Assert-ServerPath(), Copy-VerifiedServerFile(), Get-ChangedServerFiles(), Get-LegacyTask(), Get-ServerImage() (+31 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 132 - "StopBarWindow"
Cohesion: 0.12
Nodes (4): StopButton, ViewOnlyButton, StopBarWindow, Button

### Community 137 - "PhoneHostService"
Cohesion: 0.19
Nodes (3): PhoneHostService, Capture, PhoneHostProjection.Listener

### Community 139 - "HostBridge.RunViewerTransferAsync"
Cohesion: 0.40
Nodes (3): DownloadCheckpoint, Id, Version

### Community 140 - "PhoneStorage"
Cohesion: 0.40
Nodes (5): AppPreferences, DefaultQuality, Language, Role, Theme

### Community 141 - ".retrying"
Cohesion: 0.18
Nodes (10): 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`), 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code), 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`), 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`), 5. Tests & Report, Owner's Goal (2026-12-28), PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service, Requirements (+2 more)

### Community 144 - "Action"
Cohesion: 0.27
Nodes (3): DesktopControlEvent, DesktopProtocol, DesktopFrameEvent

### Community 146 - "Window"
Cohesion: 0.20
Nodes (11): FoldedLine, InfoPanel, RootBorder, StatusDot, SubtitleText, TitleText, Window, Border (+3 more)

### Community 148 - "makeMedia"
Cohesion: 0.52
Nodes (7): makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode(), thumbnail(), withThumbSlot()

### Community 150 - "Response"
Cohesion: 0.29
Nodes (8): fixtureScript, freePort(), generateDevice(), loopbackTailscaleRequest(), makeTempEnv(), pair(), signAndSend(), startStrictServer()

### Community 160 - ".intent"
Cohesion: 0.29
Nodes (6): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK

### Community 161 - "measure-desktop-pointer.mjs"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

### Community 167 - "AudioEndpoints.Name"
Cohesion: 0.36
Nodes (3): IPropertyStore, PropertyKey, PropVariant

## Knowledge Gaps
- **120 isolated node(s):** `net10.0-windows`, `Microsoft.Web.WebView2 (1.0.3124.44)`, `NAudio.WinMM ([2.2.1])`, `Microsoft.NET.Sdk`, `net10.0-windows` (+115 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 605 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **98 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Verified Root Causes` connect `.retrying` to `admin.mjs`, `DeviceIdentity`?**
  _High betweenness centrality (0.168) - this node is a cross-community bridge._
- **What connects `net10.0-windows`, `Microsoft.Web.WebView2 (1.0.3124.44)`, `NAudio.WinMM ([2.2.1])` to the rest of the system?**
  _120 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.06626706626706627 - nodes in this community are weakly interconnected._
- **Why does `protectLocalState()` connect `admin.mjs` to `admin.mjs`, `.retrying`?**
  _High betweenness centrality (0.167) - this node is a cross-community bridge._
- **Should `HostBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.1282051282051282 - nodes in this community are weakly interconnected._
- **Why does `PinnedTlsClient` connect `PinnedTlsClient` to `HostBridge`, `AdminPipeClient`, `DeviceIdentity`, `ViewerTransfer`, `ViewerClipboard`, `PinnedTlsClient.cs`, `PhoneControlService.java`, `MainWindow`, `Task`, `HostBridge.HandleViewerEvent`?**
  _High betweenness centrality (0.138) - this node is a cross-community bridge._
- **Should `ServerServiceOptions` be split into smaller, more focused modules?**
  _Cohesion score 0.08686868686868687 - nodes in this community are weakly interconnected._