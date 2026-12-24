# Graph Report - Private Remote Control - GitHub  (2026-12-24)

## Corpus Check
- 140 files · ~182,296 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 26 file(s) not represented in the graph (top: .xml 10, .cmd 4, (none) 3)

## Summary
- 2872 nodes · 8233 edges · 131 communities (59 shown, 72 thin omitted)
- Extraction: 94% EXTRACTED · 6% INFERRED · 0% AMBIGUOUS · INFERRED: 502 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `0a4399d2`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- desktop.mjs
- DeviceAuth
- DllImport
- HostBridge
- android.content.Intent
- app.js
- Override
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
- Task
- SharedPreview.java
- MediaPlaybackActivity
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- RemoteDesktopSession
- MediaPlaybackService
- makeAuth
- org.json.JSONObject
- .beginStream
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
- DesktopPower
- AudioEndpoints
- fixture
- RdpSession
- Callbacks
- SavedServerEntry
- Override
- GestureProbe
- DeviceIdentity
- .onScale
- DesktopResume
- IPolicyConfig
- TaskHost
- DesktopPointer
- package.json
- session-service-install-paths.ps1
- makeAudit
- PointerProbe.java
- IMMDeviceEnumerator
- media.mjs
- MainWindow.xaml.cs
- PrivateServer.App.csproj
- DpapiNative
- IPropertyStore
- TwoFinger
- TextWatcher
- enable-windows-sign-in.ps1
- fixture.mjs
- IMMDevice
- ConsoleUser
- RelayMode
- qr.js
- IAudioClient
- android.graphics.Canvas
- StartupManager.QueryStatus
- ServerStore.cs
- PointerMode
- PointerWindow.SetProcessDpiAwarenessContext
- WindowsPointerMath
- Design
- system_io
- TextFocus

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 138 edges
2. `DesktopActivity` - 124 edges
3. `MediaPlaybackActivity` - 121 edges
4. `failure()` - 97 edges
5. `HostBridge` - 82 edges
6. `SessionService` - 73 edges
7. `ScreenView` - 51 edges
8. `LibFreeRDP` - 50 edges
9. `Remote` - 50 edges
10. `makeDesktop()` - 49 edges

## Surprising Connections (you probably didn't know these)
- `decideApproval()` --calls--> `failure()`  [EXTRACTED]
  desktop/desktop.mjs → files.mjs
- `pingStream()` --calls--> `failure()`  [EXTRACTED]
  desktop/desktop.mjs → files.mjs
- `spawnClipboardWrite()` --indirect_call--> `binary()`  [INFERRED]
  desktop/desktop.mjs → media.mjs
- `startScheduledServer()` --calls--> `protectPath()`  [EXTRACTED]
  desktop/boot-server.mjs → audit.mjs
- `cleanEvents()` --calls--> `failure()`  [EXTRACTED]
  desktop/desktop.mjs → files.mjs

## Import Cycles
- None detected.

## Communities (131 total, 72 thin omitted)

### Community 1 - "desktop.mjs"
Cohesion: 0.05
Nodes (45): SECRET_PATTERNS, SENSITIVE_KEYS, makePairingCode(), startScheduledServer(), allowedButtons, allowedKeys, cleanEvents(), CLIPBOARD_IMAGE_MAX_BYTES (+37 more)

### Community 2 - "DeviceAuth"
Cohesion: 0.05
Nodes (5): DeviceAuth, Paired, ServerTls, X509ExtendedTrustManager, ServerTlsProbe

### Community 3 - "DllImport"
Cohesion: 0.09
Nodes (4): SessionService, ActiveConsoleSession, Request, SecurityAttributes

### Community 4 - "HostBridge"
Cohesion: 0.13
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 5 - "android.content.Intent"
Cohesion: 0.08
Nodes (11): TailnetAlerts, ConfirmSign, DecisionReceiver, UacAlerts, AnswerReceiver, ConfirmAnswer, Stage, BUTTONS (+3 more)

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 7 - "Override"
Cohesion: 0.13
Nodes (4): FastScrollBar.Callback, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>, android.net.ConnectivityManager.NetworkCallback

### Community 9 - "StopBarWindow"
Cohesion: 0.08
Nodes (15): CollapseButton, InfoPanel, RootBorder, StatusDot, StopButton, SubtitleText, TitleText, ViewOnlyButton (+7 more)

### Community 10 - "Native"
Cohesion: 0.11
Nodes (6): Native, Input, InputValue, KeyboardInput, MouseInput, VisitWindow

### Community 11 - "FileListAdapter"
Cohesion: 0.07
Nodes (7): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder, Listener, FileThumbnails, LruCache<String, Bitmap>

### Community 13 - "failure"
Cohesion: 0.13
Nodes (36): execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), control(), decideApproval() (+28 more)

### Community 14 - "MainWindow"
Cohesion: 0.06
Nodes (11): Application, App, AppLaunchOptions, WebView, Window, MainWindow, ClientStore, ClientStoreData (+3 more)

### Community 18 - "makeFiles"
Cohesion: 0.12
Nodes (47): clipboardSet(), spawnClipboardWrite(), read(), allowedKinds, child(), chunkSize, exists(), failure() (+39 more)

### Community 21 - "Task"
Cohesion: 0.08
Nodes (5): DesktopControlEvent, PcmHeader, BlockAlign, RdpLauncher, Program

### Community 23 - "IntPtr"
Cohesion: 0.08
Nodes (8): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps, ProcessInformation, StartupInfo, ViewerWindowInput, HookProc

### Community 25 - "SharedPreview.java"
Cohesion: 0.10
Nodes (3): SharedPreview, Entry, Stream

### Community 28 - "PinnedTlsClient"
Cohesion: 0.10
Nodes (8): PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint, RequireTailnetHost

### Community 30 - "makePhoneRelay"
Cohesion: 0.12
Nodes (25): boundedSize(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate(), log() (+17 more)

### Community 31 - "RemoteDesktopSession"
Cohesion: 0.11
Nodes (11): DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor, OwnerViewOnly, Quality (+3 more)

### Community 33 - "makeAuth"
Cohesion: 0.17
Nodes (31): computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode(), ensureServerIdentity() (+23 more)

### Community 34 - "org.json.JSONObject"
Cohesion: 0.12
Nodes (6): AppError, InvalidInput, ServerResponse, MediaQueue, Transfers, Paused

### Community 37 - "PhoneHostService"
Cohesion: 0.05
Nodes (7): PhoneControlService, PhoneHostService, Capture, Link, PhoneHostProjection.Listener, PhoneHostSettingsActivity, PhoneRelayClient

### Community 38 - "UacMonitor"
Cohesion: 0.10
Nodes (9): UacMonitor, LivePrompt, PromptEvent, at, id, phase, seq, session (+1 more)

### Community 39 - ".effectivePosition"
Cohesion: 0.10
Nodes (3): SeekBar.OnSeekBarChangeListener, GestureDetector.SimpleOnGestureListener, View.OnTouchListener

### Community 40 - "server.mjs"
Cohesion: 0.14
Nodes (22): watchWindowsSignInPower(), watchUacAlerts(), type(), isPhoneRelayPath(), deliverables, directory, disposition(), json() (+14 more)

### Community 41 - "ViewerClipboard"
Cohesion: 0.19
Nodes (3): ViewerClipboard, DesktopClipboard, DesktopProtocol

### Community 42 - "PinnedTlsClient.cs"
Cohesion: 0.14
Nodes (3): PrivateServer.Core, PrivateServer.Tests, ViewerAudio

### Community 43 - "admin.mjs"
Cohesion: 0.16
Nodes (19): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+11 more)

### Community 44 - "UacPrompt"
Cohesion: 0.14
Nodes (7): UacPrompt, Snapshot, jpeg, program, publisher, window, WindowRect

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
Cohesion: 0.13
Nodes (3): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback

### Community 52 - "PipeStream"
Cohesion: 0.12
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 53 - "HostBridge.RunViewerTransferAsync"
Cohesion: 0.18
Nodes (9): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, DownloadCheckpoint, Id, Version (+1 more)

### Community 56 - "AdminPipeClient"
Cohesion: 0.21
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 57 - "makeUacAlerts"
Cohesion: 0.13
Nodes (28): attachHelper(), openLockScreen(), answerUacPrompt(), captureLockTransition(), connectSessionHost(), desktopPackets(), makeReader(), readFrames() (+20 more)

### Community 59 - "DesktopPower"
Cohesion: 0.21
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.20
Nodes (6): AudioEndpoints, IMMDeviceCollection, MMDeviceEnumeratorCom, PolicyConfigCom, PropertyKey, PropVariant

### Community 61 - "fixture"
Cohesion: 0.54
Nodes (8): fixture(), call(), decide(), frame(), open(), register(), request(), stop()

### Community 64 - "SavedServerEntry"
Cohesion: 0.12
Nodes (17): SavedServerEntry, CertificateKey, DeviceId, Favorite, Host, Id, InputMode, LastConnectedAt (+9 more)

### Community 65 - "Override"
Cohesion: 0.09
Nodes (6): FastScrollBar, RecyclerView.OnScrollListener, Callback, Section, GridLayoutManager.SpanSizeLookup, RecyclerView.OnScrollListener

### Community 66 - "GestureProbe"
Cohesion: 0.05
Nodes (6): PhoneHostFrames, GestureProbe, Step, UacAlertProbe, Check, PhoneHostFramesTest

### Community 68 - "DeviceIdentity"
Cohesion: 0.15
Nodes (7): DeviceIdentity, FingerprintHex, IsExportable, KeyName, PublicKeyPem, PublicKeySpkiDer, ShortFingerprint

### Community 70 - "DesktopResume"
Cohesion: 0.31
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 74 - "TaskHost"
Cohesion: 0.16
Nodes (6): BasicJobLimits, JobLimits, TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 79 - "session-service-install-paths.ps1"
Cohesion: 0.40
Nodes (5): Assert-InstalledService(), Assert-SessionDirectory(), Initialize-SessionDirectory(), Invoke-SessionServiceControl(), Set-SessionServiceLabel()

### Community 80 - "makeAudit"
Cohesion: 0.39
Nodes (8): makeAudit(), emit(), finishTransfer(), log(), startTransfer(), transfersSnapshot(), updateTransfer(), scrubValue()

### Community 81 - "PointerProbe.java"
Cohesion: 0.07
Nodes (3): LocalizedActivity, PhoneViewer, LocalFsEntry

### Community 85 - "media.mjs"
Cohesion: 0.33
Nodes (8): exec, findFfmpeg(), isFile(), makeMedia(), ready(), runThumbFfmpeg(), thumbnail(), withThumbSlot()

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.29
Nodes (4): net10.0-windows, Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), Microsoft.NET.Sdk

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 94 - "fixture.mjs"
Cohesion: 0.70
Nodes (4): clipFile(), PNG_SIG, readMockClip(), writeMockClip()

### Community 96 - "ConsoleUser"
Cohesion: 0.40
Nodes (5): ConsoleUser, None, Other, Owner, Unknown

### Community 97 - "RelayMode"
Cohesion: 0.40
Nodes (5): RelayMode, Full, Refused, Secure, SignIn

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 130 - "ServerStore.cs"
Cohesion: 0.18
Nodes (5): AppPreferences, DefaultQuality, Language, Role, Theme

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

## Knowledge Gaps
- **103 isolated node(s):** `OPEN_ONLY`, `BUTTONS`, `PICTURE`, `net10.0-windows`, `Microsoft.Web.WebView2 (1.0.3124.44)` (+98 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 510 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **72 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `HostBridge` connect `HostBridge` to `DeviceIdentity`, `ViewerClipboard`, `PinnedTlsClient.cs`, `DesktopActivity.java`, `MainWindow`, `HostBridge.RunViewerTransferAsync`, `DesktopHost`, `IntPtr`, `AdminPipeClient`, `Task`, `PinnedTlsClient`, `RemoteDesktopSession`?**
  _High betweenness centrality (0.127) - this node is a cross-community bridge._
- **What connects `OPEN_ONLY`, `BUTTONS`, `PICTURE` to the rest of the system?**
  _103 weakly-connected nodes found - possible missing edges._
- **Should `desktop.mjs` be split into smaller, more focused modules?**
  _Cohesion score 0.05364314400458979 - nodes in this community are weakly interconnected._
- **Why does `PinnedTlsClient` connect `PinnedTlsClient` to `HostBridge`, `DeviceIdentity`, `PinnedTlsClient.cs`, `MainWindow`, `PointerProbe.java`, `HostBridge.RunViewerTransferAsync`, `Task`, `Task`, `AdminPipeClient`, `RemoteDesktopSession`?**
  _High betweenness centrality (0.102) - this node is a cross-community bridge._
- **Should `DeviceAuth` be split into smaller, more focused modules?**
  _Cohesion score 0.054069938289744345 - nodes in this community are weakly interconnected._
- **Why does `ViewerWindowInput` connect `IntPtr` to `DeviceIdentity`, `HostBridge`, `StopBarWindow`, `DesktopActivity.java`, `MainWindow`, `MainWindow.xaml.cs`?**
  _High betweenness centrality (0.072) - this node is a cross-community bridge._
- **Should `DllImport` be split into smaller, more focused modules?**
  _Cohesion score 0.08701298701298701 - nodes in this community are weakly interconnected._