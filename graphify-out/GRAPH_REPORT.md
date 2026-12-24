# Graph Report - Private Remote Control - GitHub  (2026-12-24)

## Corpus Check
- 145 files · ~187,033 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 27 file(s) not represented in the graph (top: .xml 11, .cmd 4, (none) 3)

## Summary
- 3026 nodes · 8713 edges · 144 communities (61 shown, 83 thin omitted)
- Extraction: 94% EXTRACTED · 6% INFERRED · 0% AMBIGUOUS · INFERRED: 494 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `bdbdb006`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- desktop.mjs
- DeviceAuth
- DllImport
- HostBridge
- android.content.Intent
- app.js
- StopBarWindow
- Native
- FileListAdapter
- failure
- MainWindow
- AppSettings
- PhoneHostProjection
- makeFiles
- MainActivity
- ScreenView
- Task
- DesktopHost
- IntPtr
- AppLockActivity
- SharedPreview.java
- MediaPlaybackActivity
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- RemoteDesktopSession
- MediaPlaybackService
- makeAuth
- org.json.JSONObject
- JSONObject
- PhoneHostService
- UacMonitor
- .effectivePosition
- server.mjs
- ViewerClipboard
- PinnedTlsClient.cs
- admin.mjs
- UacPrompt
- link-drive.mjs
- LibFreeRDP
- IAudioClient
- Remote
- ChatBanner
- android.content.Context
- Override
- PipeStream
- HostBridge.RunViewerTransferAsync
- DesktopActivity
- AdminPipeClient
- makeUacAlerts
- AppLock
- DesktopPower
- AudioEndpoints
- fixture
- RdpSession
- Callbacks
- SavedServerEntry
- .filePage
- GestureProbe
- DeviceIdentity
- Override
- DesktopResume
- AppLockProbe
- IPolicyConfig
- TaskHost
- DesktopPointer
- package.json
- session-service-install-paths.ps1
- makeAudit
- android.graphics.Bitmap
- IMMDeviceEnumerator
- media.mjs
- MainWindow.xaml.cs
- PrivateServer.App.csproj
- DpapiNative
- IPropertyStore
- TwoFinger
- .toast
- java.net.HttpURLConnection
- enable-windows-sign-in.ps1
- fixture.mjs
- IMMDevice
- TailnetAlerts
- RelayMode
- qr.js
- PatternView
- LocalizedActivity
- IAudioClient
- android.view.View
- StartupManager.QueryStatus
- ServerStore.cs
- PointerMode
- PointerWindow.SetProcessDpiAwarenessContext
- WindowsPointerMath
- UacPoll
- Design
- system_io
- PhoneHostFramesTest
- .intent
- MediaQueue
- .getView

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 140 edges
2. `DesktopActivity` - 124 edges
3. `MediaPlaybackActivity` - 121 edges
4. `failure()` - 97 edges
5. `HostBridge` - 82 edges
6. `SessionService` - 74 edges
7. `ScreenView` - 51 edges
8. `LibFreeRDP` - 50 edges
9. `Remote` - 50 edges
10. `makeDesktop()` - 49 edges

## Surprising Connections (you probably didn't know these)
- `cleanEvents()` --calls--> `failure()`  [EXTRACTED]
  desktop/desktop.mjs → files.mjs
- `makeDesktop()` --calls--> `protectPath()`  [EXTRACTED]
  desktop/desktop.mjs → audit.mjs
- `makeDesktop()` --calls--> `makeAuth()`  [EXTRACTED]
  desktop/desktop.mjs → auth.mjs
- `serve()` --calls--> `makeDesktop()`  [EXTRACTED]
  server.mjs → desktop/desktop.mjs
- `setup()` --calls--> `makeDesktop()`  [EXTRACTED]
  test/desktop-session-host.test.mjs → desktop/desktop.mjs

## Import Cycles
- None detected.

## Communities (144 total, 83 thin omitted)

### Community 1 - "desktop.mjs"
Cohesion: 0.05
Nodes (45): SECRET_PATTERNS, SENSITIVE_KEYS, makePairingCode(), startScheduledServer(), allowedButtons, allowedKeys, cleanEvents(), CLIPBOARD_IMAGE_MAX_BYTES (+37 more)

### Community 2 - "DeviceAuth"
Cohesion: 0.06
Nodes (5): DeviceAuth, Paired, ServerTls, X509ExtendedTrustManager, ServerTlsProbe

### Community 3 - "DllImport"
Cohesion: 0.07
Nodes (13): SessionService, ActiveConsoleSession, BasicJobLimits, ConsoleUser, None, Other, Owner, Unknown (+5 more)

### Community 4 - "HostBridge"
Cohesion: 0.13
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 5 - "android.content.Intent"
Cohesion: 0.14
Nodes (5): ConfirmSign, UacAlerts, AnswerReceiver, ConfirmAnswer, RestartReceiver

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 9 - "StopBarWindow"
Cohesion: 0.08
Nodes (15): CollapseButton, InfoPanel, RootBorder, StatusDot, StopButton, SubtitleText, TitleText, ViewOnlyButton (+7 more)

### Community 10 - "Native"
Cohesion: 0.09
Nodes (7): Native, Input, InputValue, KeyboardInput, MouseInput, VisitWindow, TextFocus

### Community 11 - "FileListAdapter"
Cohesion: 0.07
Nodes (7): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder, Listener, FileThumbnails, LruCache<String, Bitmap>

### Community 13 - "failure"
Cohesion: 0.14
Nodes (38): execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet(), control() (+30 more)

### Community 14 - "MainWindow"
Cohesion: 0.06
Nodes (11): Application, App, AppLaunchOptions, WebView, Window, MainWindow, ClientStore, ClientStoreData (+3 more)

### Community 17 - "PhoneHostProjection"
Cohesion: 0.10
Nodes (3): PhoneHostFrames, PhoneHostProjection, Listener

### Community 18 - "makeFiles"
Cohesion: 0.12
Nodes (42): allowedKinds, child(), chunkSize, exists(), inside(), makeFiles(), cacheGet(), cacheSet() (+34 more)

### Community 21 - "Task"
Cohesion: 0.09
Nodes (5): DesktopControlEvent, PcmHeader, BlockAlign, RdpLauncher, Program

### Community 23 - "IntPtr"
Cohesion: 0.08
Nodes (6): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps, ViewerWindowInput, HookProc

### Community 24 - "AppLockActivity"
Cohesion: 0.14
Nodes (3): AppLockActivity, BiometricPrompt.AuthenticationCallback, Task

### Community 25 - "SharedPreview.java"
Cohesion: 0.16
Nodes (3): SharedPreview, Entry, Stream

### Community 28 - "PinnedTlsClient"
Cohesion: 0.07
Nodes (12): ClientTransferProgress, FileTransferClient, LocalFsEntry, PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost (+4 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.16
Nodes (24): boundedSize(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate(), log() (+16 more)

### Community 31 - "RemoteDesktopSession"
Cohesion: 0.11
Nodes (11): DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor, OwnerViewOnly, Quality (+3 more)

### Community 33 - "makeAuth"
Cohesion: 0.17
Nodes (31): computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode(), ensureServerIdentity() (+23 more)

### Community 34 - "org.json.JSONObject"
Cohesion: 0.14
Nodes (5): AppError, InvalidInput, ServerResponse, Transfers, Paused

### Community 37 - "PhoneHostService"
Cohesion: 0.05
Nodes (8): BackgroundAccess, PhoneControlService, PhoneHostService, Capture, Link, PhoneHostProjection.Listener, PhoneHostSettingsActivity, RdpProbe

### Community 38 - "UacMonitor"
Cohesion: 0.11
Nodes (9): UacMonitor, LivePrompt, PromptEvent, at, id, phase, seq, session (+1 more)

### Community 40 - "server.mjs"
Cohesion: 0.14
Nodes (22): watchWindowsSignInPower(), watchUacAlerts(), type(), isPhoneRelayPath(), deliverables, directory, disposition(), json() (+14 more)

### Community 41 - "ViewerClipboard"
Cohesion: 0.15
Nodes (3): ViewerClipboard, DesktopClipboard, DesktopProtocol

### Community 42 - "PinnedTlsClient.cs"
Cohesion: 0.14
Nodes (3): PrivateServer.Core, PrivateServer.Tests, ViewerAudio

### Community 43 - "admin.mjs"
Cohesion: 0.16
Nodes (19): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+11 more)

### Community 44 - "UacPrompt"
Cohesion: 0.13
Nodes (9): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+1 more)

### Community 45 - "link-drive.mjs"
Cohesion: 0.18
Nodes (21): credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing() (+13 more)

### Community 47 - "IAudioClient"
Cohesion: 0.23
Nodes (5): WasapiLoopback, IAudioCaptureClient, IMMDevice, IMMDeviceEnumerator, MMDeviceEnumeratorCom

### Community 49 - "ChatBanner"
Cohesion: 0.13
Nodes (8): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation

### Community 51 - "Override"
Cohesion: 0.09
Nodes (4): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback, RdpSession.Display

### Community 52 - "PipeStream"
Cohesion: 0.11
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 53 - "HostBridge.RunViewerTransferAsync"
Cohesion: 0.20
Nodes (7): ViewerTransfer, Download, Id, Progress, DownloadCheckpoint, Id, Version

### Community 56 - "AdminPipeClient"
Cohesion: 0.19
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 57 - "makeUacAlerts"
Cohesion: 0.13
Nodes (29): attachHelper(), openLockScreen(), answerUacPrompt(), captureLockTransition(), connectSessionHost(), desktopPackets(), makeReader(), readFrames() (+21 more)

### Community 58 - "AppLock"
Cohesion: 0.17
Nodes (4): AppLock, Secret, PASSWORD, PATTERN

### Community 59 - "DesktopPower"
Cohesion: 0.21
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.20
Nodes (6): AudioEndpoints, IMMDeviceCollection, MMDeviceEnumeratorCom, PolicyConfigCom, PropertyKey, PropVariant

### Community 61 - "fixture"
Cohesion: 0.24
Nodes (9): fixture(), call(), decide(), frame(), open(), register(), request(), stop() (+1 more)

### Community 64 - "SavedServerEntry"
Cohesion: 0.12
Nodes (17): SavedServerEntry, CertificateKey, DeviceId, Favorite, Host, Id, InputMode, LastConnectedAt (+9 more)

### Community 65 - ".filePage"
Cohesion: 0.09
Nodes (5): Section, GridLayoutManager.SpanSizeLookup, FastScrollBar.Callback, RecyclerView.OnScrollListener, TextWatcher

### Community 66 - "GestureProbe"
Cohesion: 0.06
Nodes (4): GestureProbe, Step, UacAlertProbe, Check

### Community 68 - "DeviceIdentity"
Cohesion: 0.14
Nodes (7): DeviceIdentity, FingerprintHex, IsExportable, KeyName, PublicKeyPem, PublicKeySpkiDer, ShortFingerprint

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 74 - "TaskHost"
Cohesion: 0.21
Nodes (4): TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 79 - "session-service-install-paths.ps1"
Cohesion: 0.40
Nodes (5): Assert-InstalledService(), Assert-SessionDirectory(), Initialize-SessionDirectory(), Invoke-SessionServiceControl(), Set-SessionServiceLabel()

### Community 80 - "makeAudit"
Cohesion: 0.39
Nodes (8): makeAudit(), emit(), finishTransfer(), log(), startTransfer(), transfersSnapshot(), updateTransfer(), scrubValue()

### Community 85 - "media.mjs"
Cohesion: 0.33
Nodes (10): exec, findFfmpeg(), isFile(), makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode() (+2 more)

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.29
Nodes (4): net10.0-windows, Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), Microsoft.NET.Sdk

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 94 - "fixture.mjs"
Cohesion: 0.70
Nodes (4): clipFile(), PNG_SIG, readMockClip(), writeMockClip()

### Community 97 - "RelayMode"
Cohesion: 0.40
Nodes (5): RelayMode, Full, Refused, Secure, SignIn

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 128 - "android.view.View"
Cohesion: 0.10
Nodes (5): Hero, Icon, FastScrollBar, RecyclerView.OnScrollListener, Callback

### Community 130 - "ServerStore.cs"
Cohesion: 0.18
Nodes (5): AppPreferences, DefaultQuality, Language, Role, Theme

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 136 - "UacPoll"
Cohesion: 0.23
Nodes (6): Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll

### Community 140 - ".intent"
Cohesion: 0.25
Nodes (6): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK

## Knowledge Gaps
- **111 isolated node(s):** `PASSWORD`, `PATTERN`, `UNLOCK`, `CONFIRM`, `NEW_PASSWORD` (+106 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 524 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **83 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `HostBridge` connect `HostBridge` to `DeviceIdentity`, `ViewerClipboard`, `PinnedTlsClient.cs`, `UacAlerts.java`, `MainWindow`, `IntPtr`, `Task`, `DesktopHost`, `HostBridge.RunViewerTransferAsync`, `AdminPipeClient`, `PinnedTlsClient`, `RemoteDesktopSession`?**
  _High betweenness centrality (0.125) - this node is a cross-community bridge._
- **What connects `PASSWORD`, `PATTERN`, `UNLOCK` to the rest of the system?**
  _111 weakly-connected nodes found - possible missing edges._
- **Should `desktop.mjs` be split into smaller, more focused modules?**
  _Cohesion score 0.054069938289744345 - nodes in this community are weakly interconnected._
- **Why does `ViewerWindowInput` connect `IntPtr` to `DeviceIdentity`, `HostBridge`, `StopBarWindow`, `UacAlerts.java`, `UacPrompt`, `MainWindow`, `MainWindow.xaml.cs`?**
  _High betweenness centrality (0.083) - this node is a cross-community bridge._
- **Should `DeviceAuth` be split into smaller, more focused modules?**
  _Cohesion score 0.05727605727605728 - nodes in this community are weakly interconnected._
- **Why does `MainActivity` connect `MainActivity` to `android.view.View`, `.filePage`, `GestureProbe`, `JSONObject`, `LocalizedActivity`, `.toast`, `FileListAdapter`, `.intent`, `AppSettings`, `Remote`, `SharedPreview.java`, `AppLock`, `.filePage`?**
  _High betweenness centrality (0.069) - this node is a cross-community bridge._
- **Should `DllImport` be split into smaller, more focused modules?**
  _Cohesion score 0.0654490106544901 - nodes in this community are weakly interconnected._