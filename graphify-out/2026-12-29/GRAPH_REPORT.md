# Graph Report - Private Remote Control - GitHub  (2026-12-29)

## Corpus Check
- 182 files · ~228,717 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 29 file(s) not represented in the graph (top: .xml 13, .cmd 4, (none) 3)

## Summary
- 3767 nodes · 11181 edges · 154 communities (69 shown, 85 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 773 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `4f83385d`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- Native
- .showHud
- Remote
- SessionService
- HostBridge
- ServerServiceOptions
- app.js
- Indicator
- MediaPlaybackActivity.java
- DeviceAuth.java
- Native
- FileListAdapter
- PhoneHostProjection
- failure
- MainWindow
- AppSettings
- makeFiles
- AppLock
- ScreenView
- Task
- desktop.mjs
- desktop.mjs
- AppLockActivity
- SharedPreview.java
- .loadPage
- .filePage
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- MainActivity
- MediaPlaybackService
- makeAuth
- Transfers
- security.test.mjs
- DeviceAuth
- TransferProbe
- server.mjs
- Action
- PhoneHostFramesTest.java
- desktop-reconnect.test.mjs
- IntPtr
- ref_node_fs
- LibFreeRDP
- IAudioClient
- LaptopPoll
- GestureProbe
- Override
- DesktopHost
- JSONObject
- Override
- makeUacAlerts
- ReconnectProbe
- DesktopPower
- AudioEndpoints
- Design
- RdpSession
- Callbacks
- SavedServerEntry
- ReconnectProbe
- GestureProbe
- .createScreen
- DeviceIdentity
- system_io
- DesktopResume
- Override
- MediaPlaybackActivity
- PhoneControlService
- DesktopPointer
- DeviceAuth.java
- package.json
- PhoneHostSettingsActivity
- .menu
- Override
- UacAlerts.java
- TailnetAlerts
- DesktopActivity.java
- PhoneRelayClient
- TextFocus
- PrivateServer.App.csproj
- android.content.Context
- TwoFinger
- MainActivity
- MediaQueue
- .onStartCommand
- fixture.mjs
- Indicator
- MediaQueue
- qr.js
- PatternView
- AdminPipeClient
- InvalidInput
- admin.mjs
- ServerResponse
- IPolicyConfig
- media.mjs
- Window
- IAudioClient
- PointerProbe.java
- Button
- .share
- PointerMode
- StopBarWindow
- java.security.cert.X509Certificate
- HostBridge.RunViewerTransferAsync
- .showControls
- PointerWindow.SetProcessDpiAwarenessContext
- PhoneHostService
- android.net.Network
- IMMDeviceCollection
- Response
- .retrying
- ItemHolder
- Request
- TextWatcher
- UacAlerts
- PointerWindow.SetProcessDpiAwarenessContext
- android.content.BroadcastReceiver
- measure-desktop-pointer.mjs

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
- `startFixture()` --calls--> `serve()`  [EXTRACTED]
  test/big-folders.test.mjs → server.mjs

## Import Cycles
- None detected.

## Communities (154 total, 85 thin omitted)

### Community 0 - "Native"
Cohesion: 0.09
Nodes (13): InputLogBudget, Native, AttachedDesktopHandle, AttachedDesktopName, Display, Input, InputValue, KeyboardInput (+5 more)

### Community 1 - ".showHud"
Cohesion: 0.16
Nodes (4): AppLock, Secret, PASSWORD, PATTERN

### Community 3 - "SessionService"
Cohesion: 0.06
Nodes (11): SessionService, Operation, NeedsRelay, Streaming, ActiveConsoleSession, BasicJobLimits, JobLimits, ProcessInformation (+3 more)

### Community 4 - "HostBridge"
Cohesion: 0.13
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 5 - "ServerServiceOptions"
Cohesion: 0.11
Nodes (4): ServerService, ServiceLog, ServerServiceOptions, ServerServiceChecks

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 7 - "Indicator"
Cohesion: 0.08
Nodes (3): DesktopActivity, RemoteChoice, SessionEndEvent

### Community 10 - "Native"
Cohesion: 0.08
Nodes (3): DesktopHost, FramedMicrophone, TextFocus

### Community 11 - "FileListAdapter"
Cohesion: 0.06
Nodes (7): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder, Listener, FileThumbnails, LruCache<String, Bitmap>

### Community 13 - "failure"
Cohesion: 0.11
Nodes (51): cleanEvents(), describeSessionEnd(), execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet() (+43 more)

### Community 14 - "MainWindow"
Cohesion: 0.09
Nodes (4): WebView, Window, MainWindow, WebView2

### Community 18 - "makeFiles"
Cohesion: 0.13
Nodes (41): allowedKinds, child(), exists(), inside(), makeFiles(), cacheGet(), cacheSet(), collectTrashDir() (+33 more)

### Community 19 - "AppLock"
Cohesion: 0.15
Nodes (10): ReconnectPolicy, Action, OPEN_FRESH_STREAM, RELOAD_SCREENS, RESUME_SESSION, STOP_MANUAL, STOP_TERMINAL, Decision (+2 more)

### Community 21 - "Task"
Cohesion: 0.09
Nodes (5): PcmHeader, BlockAlign, IdentityStartup, RdpLauncher, Program

### Community 22 - "desktop.mjs"
Cohesion: 0.12
Nodes (7): AppError, InvalidInput, ServerResponse, Transfers, Paused, Progress, Step

### Community 23 - "desktop.mjs"
Cohesion: 0.08
Nodes (32): allowedButtons, allowedKeys, CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, CONSOLE_CHANGE_END_REASONS, CONSOLE_CHANGING, attachHelper(), openLockScreen() (+24 more)

### Community 25 - "SharedPreview.java"
Cohesion: 0.07
Nodes (5): PhoneStorage, SharedPreview, Entry, Stream, TailscaleApp

### Community 26 - ".loadPage"
Cohesion: 0.10
Nodes (6): FastScrollBar, RecyclerView.OnScrollListener, Callback, Section, GridLayoutManager.SpanSizeLookup, RecyclerView.OnScrollListener

### Community 28 - "PinnedTlsClient"
Cohesion: 0.08
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.16
Nodes (28): boundedSize(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate(), log() (+20 more)

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (35): protectPath(), computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode() (+27 more)

### Community 34 - "Transfers"
Cohesion: 0.10
Nodes (12): ConsoleUser, None, Other, Owner, Unknown, RelayMode, Full, Refused (+4 more)

### Community 37 - "security.test.mjs"
Cohesion: 0.11
Nodes (17): adb(), csc, display, events, host, native(), run, target (+9 more)

### Community 39 - "TransferProbe"
Cohesion: 0.09
Nodes (6): TransferProbe, Check, Condition, PretendLaptop, Bytes, Request

### Community 40 - "server.mjs"
Cohesion: 0.15
Nodes (15): DEFAULT_WAIT_MS, makeLongPoll(), wait(), waitMs(), exec, installedTailscaleBinary(), makeTailnetLock(), notifyIfChanged() (+7 more)

### Community 43 - "desktop-reconnect.test.mjs"
Cohesion: 0.06
Nodes (28): watchWindowsSignInPower(), startFixture(), powershell, script, windows, int32(), lockFrame, onHeader() (+20 more)

### Community 44 - "IntPtr"
Cohesion: 0.05
Nodes (24): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps, ServerNodeProcess, BasicLimits, ExitCode, JobLimits (+16 more)

### Community 45 - "ref_node_fs"
Cohesion: 0.11
Nodes (28): diskCatalog(), execute, readWindowsDisks(), type, credentialsFile(), driveSession(), googleError(), makeDrive() (+20 more)

### Community 47 - "IAudioClient"
Cohesion: 0.18
Nodes (5): WasapiLoopback, IAudioCaptureClient, IMMDevice, IMMDeviceEnumerator, MMDeviceEnumeratorCom

### Community 51 - "Override"
Cohesion: 0.14
Nodes (3): Keyboard, BaseInputConnection, RdpSession.Display

### Community 52 - "DesktopHost"
Cohesion: 0.08
Nodes (13): ViewerClipboard, DesktopClipboard, DesktopProtocol, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor (+5 more)

### Community 57 - "makeUacAlerts"
Cohesion: 0.09
Nodes (28): startScheduledServer(), eligiblePhone(), isPromptId(), makeUacAlerts(), announce(), answer(), auditViewer(), changed() (+20 more)

### Community 58 - "ReconnectProbe"
Cohesion: 0.11
Nodes (4): ReconnectProbe, Check, FrozenLaptop, Request

### Community 59 - "DesktopPower"
Cohesion: 0.23
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.28
Nodes (3): AudioEndpoints, MMDeviceEnumeratorCom, PolicyConfigCom

### Community 64 - "SavedServerEntry"
Cohesion: 0.07
Nodes (25): Application, App, AppLaunchOptions, ClientStore, DirectoryPath, ClientStoreData, Preferences, Servers (+17 more)

### Community 65 - "ReconnectProbe"
Cohesion: 0.11
Nodes (16): إلغاء التثبيت, الأمان, البناء من المصدر, المتطلبات, برايفت ريموت كنترول, تثبيت السيرفر على الكمبيوتر, تثبيت واقتران جهاز جديد, دخول ويندوز من الموبايل (اختياري) (+8 more)

### Community 66 - "GestureProbe"
Cohesion: 0.08
Nodes (4): AppLockProbe, Check, UacAlertProbe, Check

### Community 68 - "DeviceIdentity"
Cohesion: 0.12
Nodes (10): 4. Graceful CNG Error Handling in `windows-app` (`PrivateRemoteControl.exe`), DeviceIdentity, DpapiNative, DataBlob, FingerprintHex, IsExportable, KeyName, PublicKeyPem (+2 more)

### Community 69 - "system_io"
Cohesion: 0.06
Nodes (14): PrivateServer.App, PrivateServer.Core, PrivateServer.Tests, SetupLauncher, WindowsPointerMath, KeyStoreDialog, ViewerAudio, AppPreferences (+6 more)

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 72 - "Override"
Cohesion: 0.36
Nodes (4): ClipboardDelivery, Content, Send, ClipboardDeliveryTest

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 79 - ".menu"
Cohesion: 0.19
Nodes (3): Get, ArrayAdapter<String>, Use

### Community 83 - "TailnetAlerts"
Cohesion: 0.11
Nodes (6): TailnetAlerts, ConfirmSign, DecisionReceiver, LaptopPoll.Callbacks, AnswerReceiver, RestartReceiver

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.18
Nodes (8): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 91 - "MainActivity"
Cohesion: 0.08
Nodes (12): UacMonitor, ConsentProcessInfo, ITraceWatcher, LivePrompt, ManagementTraceWatcher, PromptEvent, at, id (+4 more)

### Community 92 - "MediaQueue"
Cohesion: 0.12
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 94 - "fixture.mjs"
Cohesion: 0.70
Nodes (4): clipFile(), PNG_SIG, readMockClip(), writeMockClip()

### Community 95 - "Indicator"
Cohesion: 0.29
Nodes (3): Indicator, CreateParams, ShowWithoutActivation

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 101 - "AdminPipeClient"
Cohesion: 0.16
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 103 - "InvalidInput"
Cohesion: 0.35
Nodes (4): TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 104 - "admin.mjs"
Cohesion: 0.26
Nodes (13): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+5 more)

### Community 108 - "ServerResponse"
Cohesion: 0.09
Nodes (41): createServiceAclProtector(), execute, HELD_FILE, HELD_FILE_WAITS_MS, logConsoleToFile(), makeAudit(), emit(), finishTransfer() (+33 more)

### Community 115 - "media.mjs"
Cohesion: 0.33
Nodes (10): exec, findFfmpeg(), isFile(), makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode() (+2 more)

### Community 116 - "Window"
Cohesion: 0.20
Nodes (11): FoldedLine, InfoPanel, RootBorder, StatusDot, SubtitleText, TitleText, Window, Border (+3 more)

### Community 129 - "Button"
Cohesion: 0.33
Nodes (3): StopButton, ViewOnlyButton, Button

### Community 130 - ".share"
Cohesion: 0.06
Nodes (58): Restart-PrivateRemoteControl(), Cidrs(), Ip(), Assert-RegisteredServer(), Assert-ServerAccess(), Assert-ServerCaller(), Assert-ServerPackageSources(), Assert-ServerPath() (+50 more)

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 132 - "StopBarWindow"
Cohesion: 0.15
Nodes (5): ChatBanner, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation

### Community 133 - "java.security.cert.X509Certificate"
Cohesion: 0.33
Nodes (4): IMMDevice, IPropertyStore, PropertyKey, PropVariant

### Community 134 - "HostBridge.RunViewerTransferAsync"
Cohesion: 0.15
Nodes (10): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, DownloadCheckpoint, Id, Version (+2 more)

### Community 137 - "PhoneHostService"
Cohesion: 0.12
Nodes (4): PhoneHostService, Capture, Link, PhoneHostProjection.Listener

### Community 141 - ".retrying"
Cohesion: 0.20
Nodes (9): 1. Native Compiled C# Windows Service (`desktop/ServerService.cs` -> `PrivateRemoteControlServer.exe`), 2. Server Mode `--service` (`server.mjs` + `config.mjs` + `audit.mjs` + handoff code), 3. Safe Installer / Migration & Rollback Scripts (`desktop/install-server-service.ps1` + `desktop/uninstall-server-service.ps1`), 5. Tests & Report, Owner's Goal (2026-12-28), PRC-LOCALSYSTEM-SERVICE · Run Private Remote Control Server as a True `LocalSystem` Windows Service, Requirements, Standing Rules (+1 more)

### Community 149 - "UacAlerts"
Cohesion: 0.09
Nodes (9): UacAlerts, ConfirmAnswer, Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll (+1 more)

### Community 155 - "android.content.BroadcastReceiver"
Cohesion: 0.14
Nodes (7): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK, LocalizedActivity

### Community 161 - "measure-desktop-pointer.mjs"
Cohesion: 0.33
Nodes (5): Implement, Plan, organize and design, Private Remote Control LocalSystem service, Remaining verification, Review

## Knowledge Gaps
- **125 isolated node(s):** `PASSWORD`, `PATTERN`, `UNLOCK`, `CONFIRM`, `NEW_PASSWORD` (+120 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 614 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **85 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Verified Root Causes` connect `.retrying` to `ServerResponse`, `DeviceIdentity`?**
  _High betweenness centrality (0.198) - this node is a cross-community bridge._
- **What connects `PASSWORD`, `PATTERN`, `UNLOCK` to the rest of the system?**
  _125 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Native` be split into smaller, more focused modules?**
  _Cohesion score 0.08758503401360544 - nodes in this community are weakly interconnected._
- **Why does `protectLocalState()` connect `ServerResponse` to `makeAuth`, `.retrying`?**
  _High betweenness centrality (0.197) - this node is a cross-community bridge._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.05641592920353982 - nodes in this community are weakly interconnected._
- **Why does `SessionService` connect `SessionService` to `PointerProbe.java`, `Transfers`, `system_io`, `ServerServiceOptions`, `Native`, `DeviceAuth.java`, `IntPtr`, `Request`, `Task`, `MainActivity`, `PinnedTlsClient`?**
  _High betweenness centrality (0.137) - this node is a cross-community bridge._
- **Should `HostBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.12852022529441884 - nodes in this community are weakly interconnected._