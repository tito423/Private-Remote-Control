# Graph Report - Private Remote Control - GitHub  (2026-12-24)

## Corpus Check
- 149 files · ~188,357 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 27 file(s) not represented in the graph (top: .xml 11, .cmd 4, (none) 3)

## Summary
- 3036 nodes · 8811 edges · 141 communities (56 shown, 85 thin omitted)
- Extraction: 94% EXTRACTED · 6% INFERRED · 0% AMBIGUOUS · INFERRED: 527 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `db1fbdc4`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- .effectivePosition
- DeviceAuth
- DllImport
- HostBridge
- android.content.Intent
- app.js
- Indicator
- MediaPlaybackActivity.java
- StopBarWindow
- Native
- FileListAdapter
- PhoneHostProjection
- failure
- MainWindow
- AppSettings
- admin.mjs
- makeFiles
- Override
- ScreenView
- Task
- DesktopHost
- IntPtr
- android.content.Context
- SharedPreview.java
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
- server.mjs
- ViewerClipboard
- PinnedTlsClient.cs
- desktop.mjs
- UacPrompt
- link-drive.mjs
- LibFreeRDP
- IAudioClient
- Remote
- PhoneControlService
- GestureProbe
- Override
- PipeStream
- HostBridge.RunViewerTransferAsync
- DesktopActivity
- .menu
- AdminPipeClient
- makeUacAlerts
- .endStream
- DesktopPower
- AudioEndpoints
- FileThumbnails
- RdpSession
- Callbacks
- SavedServerEntry
- .filePage
- GestureProbe
- DeviceIdentity
- Override
- DesktopResume
- .poll
- IPolicyConfig
- TaskHost
- DesktopPointer
- package.json
- TextWatcher
- session-service-install-paths.ps1
- makeAudit
- Design
- DeviceAuth.java
- IMMDeviceCollection
- DesktopActivity.java
- SessionService.cs
- MainWindow.xaml.cs
- PrivateServer.App.csproj
- IMMDevice
- TwoFinger
- MainActivity
- java.net.HttpURLConnection
- enable-windows-sign-in.ps1
- fixture.mjs
- FastScrollBar
- DpapiNative
- RdpSession
- qr.js
- PatternView
- system_io
- android.view.View
- StartupManager.QueryStatus
- ItemHolder
- PointerMode
- TextFocus
- WindowsPointerMath
- MediaPlaybackActivity
- .dp
- PhoneHostFramesTest
- security.test.mjs
- .ask

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 141 edges
2. `DesktopActivity` - 124 edges
3. `MediaPlaybackActivity` - 121 edges
4. `failure()` - 97 edges
5. `HostBridge` - 81 edges
6. `SessionService` - 74 edges
7. `ScreenView` - 51 edges
8. `LibFreeRDP` - 50 edges
9. `Remote` - 50 edges
10. `makeDesktop()` - 49 edges

## Surprising Connections (you probably didn't know these)
- `decideApproval()` --calls--> `failure()`  [EXTRACTED]
  desktop/desktop.mjs → files.mjs
- `pingStream()` --calls--> `failure()`  [EXTRACTED]
  desktop/desktop.mjs → files.mjs
- `StopBarWindow` --references--> `StopBarFold`  [EXTRACTED]
  windows-app/PrivateServer.App/StopBarWindow.xaml.cs → desktop/StopBarFold.cs
- `setup()` --calls--> `makeDesktop()`  [EXTRACTED]
  test/desktop-session-host.test.mjs → desktop/desktop.mjs
- `cleanEvents()` --calls--> `failure()`  [EXTRACTED]
  desktop/desktop.mjs → files.mjs

## Import Cycles
- None detected.

## Communities (141 total, 85 thin omitted)

### Community 1 - ".effectivePosition"
Cohesion: 0.13
Nodes (3): SeekBar.OnSeekBarChangeListener, GestureDetector.SimpleOnGestureListener, View.OnTouchListener

### Community 2 - "DeviceAuth"
Cohesion: 0.06
Nodes (5): DeviceAuth, Paired, ServerTls, X509ExtendedTrustManager, ServerTlsProbe

### Community 3 - "DllImport"
Cohesion: 0.07
Nodes (13): SessionService, ActiveConsoleSession, BasicJobLimits, ConsoleUser, None, Other, Owner, Unknown (+5 more)

### Community 4 - "HostBridge"
Cohesion: 0.14
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 5 - "android.content.Intent"
Cohesion: 0.09
Nodes (8): PhoneHostTrust, TailnetAlerts, ConfirmSign, DecisionReceiver, UacAlerts, AnswerReceiver, ConfirmAnswer, RestartReceiver

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 7 - "Indicator"
Cohesion: 0.10
Nodes (8): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation

### Community 9 - "StopBarWindow"
Cohesion: 0.09
Nodes (15): FoldedLine, InfoPanel, RootBorder, StatusDot, StopButton, SubtitleText, TitleText, ViewOnlyButton (+7 more)

### Community 10 - "Native"
Cohesion: 0.11
Nodes (6): Native, Input, InputValue, KeyboardInput, MouseInput, VisitWindow

### Community 11 - "FileListAdapter"
Cohesion: 0.11
Nodes (4): FileListAdapter, DiffUtil.Callback, FooterHolder, Listener

### Community 13 - "failure"
Cohesion: 0.11
Nodes (39): execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet(), control() (+31 more)

### Community 14 - "MainWindow"
Cohesion: 0.07
Nodes (8): Application, App, AppLaunchOptions, WebView, Window, MainWindow, ClientStore, WebView2

### Community 17 - "admin.mjs"
Cohesion: 0.16
Nodes (19): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+11 more)

### Community 18 - "makeFiles"
Cohesion: 0.12
Nodes (42): allowedKinds, child(), chunkSize, exists(), inside(), makeFiles(), cacheGet(), cacheSet() (+34 more)

### Community 19 - "Override"
Cohesion: 0.12
Nodes (4): GridLayoutManager.SpanSizeLookup, FastScrollBar.Callback, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>

### Community 21 - "Task"
Cohesion: 0.08
Nodes (3): DesktopControlEvent, DesktopProtocol, Program

### Community 23 - "IntPtr"
Cohesion: 0.12
Nodes (7): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps, PointerWindow, ViewerWindowInput, HookProc

### Community 24 - "android.content.Context"
Cohesion: 0.05
Nodes (14): AppLock, Secret, PASSWORD, PATTERN, AppLockActivity, BiometricPrompt.AuthenticationCallback, Mode, CONFIRM (+6 more)

### Community 25 - "SharedPreview.java"
Cohesion: 0.09
Nodes (4): SharedPreview, Entry, Stream, TailscaleApp

### Community 28 - "PinnedTlsClient"
Cohesion: 0.07
Nodes (11): PcmHeader, BlockAlign, PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader (+3 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.09
Nodes (34): boundedSize(), isPhoneRelayPath(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate() (+26 more)

### Community 31 - "RemoteDesktopSession"
Cohesion: 0.10
Nodes (11): DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor, OwnerViewOnly, Quality (+3 more)

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (34): computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode(), ensureServerIdentity() (+26 more)

### Community 34 - "org.json.JSONObject"
Cohesion: 0.12
Nodes (6): AppError, InvalidInput, ServerResponse, MediaQueue, Transfers, Paused

### Community 37 - "PhoneHostService"
Cohesion: 0.19
Nodes (3): PhoneHostService, Capture, PhoneHostProjection.Listener

### Community 38 - "UacMonitor"
Cohesion: 0.07
Nodes (16): RelayMode, Full, Refused, Secure, SignIn, StopBarFold, Open, UacMonitor (+8 more)

### Community 40 - "server.mjs"
Cohesion: 0.14
Nodes (21): watchWindowsSignInPower(), watchUacAlerts(), type(), deliverables, directory, disposition(), json(), publicError() (+13 more)

### Community 43 - "desktop.mjs"
Cohesion: 0.06
Nodes (39): SECRET_PATTERNS, SENSITIVE_KEYS, startScheduledServer(), allowedButtons, allowedKeys, cleanEvents(), CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES (+31 more)

### Community 44 - "UacPrompt"
Cohesion: 0.12
Nodes (9): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+1 more)

### Community 45 - "link-drive.mjs"
Cohesion: 0.14
Nodes (29): credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing() (+21 more)

### Community 47 - "IAudioClient"
Cohesion: 0.12
Nodes (6): WasapiLoopback, IAudioCaptureClient, IAudioClient, IMMDevice, IMMDeviceEnumerator, MMDeviceEnumeratorCom

### Community 48 - "Remote"
Cohesion: 0.11
Nodes (7): Remote, Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll

### Community 51 - "Override"
Cohesion: 0.17
Nodes (3): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback

### Community 52 - "PipeStream"
Cohesion: 0.12
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 53 - "HostBridge.RunViewerTransferAsync"
Cohesion: 0.18
Nodes (9): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, DownloadCheckpoint, Id, Version (+1 more)

### Community 56 - "AdminPipeClient"
Cohesion: 0.15
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 57 - "makeUacAlerts"
Cohesion: 0.14
Nodes (27): answerUacPrompt(), captureLockTransition(), connectSessionHost(), desktopPackets(), makeReader(), readFrames(), readUacSnapshot(), requestSessionHost() (+19 more)

### Community 59 - "DesktopPower"
Cohesion: 0.28
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.28
Nodes (3): AudioEndpoints, MMDeviceEnumeratorCom, PolicyConfigCom

### Community 64 - "SavedServerEntry"
Cohesion: 0.08
Nodes (25): AppPreferences, DefaultQuality, Language, Role, Theme, ClientStoreData, Preferences, Servers (+17 more)

### Community 65 - ".filePage"
Cohesion: 0.12
Nodes (3): RecyclerView.OnScrollListener, Section, RecyclerView.OnScrollListener

### Community 66 - "GestureProbe"
Cohesion: 0.06
Nodes (4): AppLockProbe, Check, UacAlertProbe, Check

### Community 68 - "DeviceIdentity"
Cohesion: 0.13
Nodes (7): DeviceIdentity, FingerprintHex, IsExportable, KeyName, PublicKeyPem, PublicKeySpkiDer, ShortFingerprint

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 74 - "TaskHost"
Cohesion: 0.35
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

### Community 86 - "MainWindow.xaml.cs"
Cohesion: 0.16
Nodes (3): PrivateServer.App, PrivateServer.Core, ViewerAudio

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.18
Nodes (8): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk, net10.0-windows, Microsoft.NET.Sdk

### Community 89 - "IMMDevice"
Cohesion: 0.33
Nodes (4): IMMDevice, IPropertyStore, PropertyKey, PropVariant

### Community 90 - "TwoFinger"
Cohesion: 0.40
Nodes (5): TwoFinger, PAN, PINCH, UNDECIDED, WHEEL

### Community 94 - "fixture.mjs"
Cohesion: 0.70
Nodes (4): clipFile(), PNG_SIG, readMockClip(), writeMockClip()

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 142 - "security.test.mjs"
Cohesion: 0.27
Nodes (8): fixtureScript, freePort(), generateDevice(), loopbackTailscaleRequest(), makeTempEnv(), pair(), signAndSend(), startStrictServer()

## Knowledge Gaps
- **115 isolated node(s):** `ShowWithoutActivation`, `CreateParams`, `ShowWithoutActivation`, `CreateParams`, `ShowWithoutActivation` (+110 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 521 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **85 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `HostBridge` connect `HostBridge` to `DeviceIdentity`, `ViewerClipboard`, `PinnedTlsClient.cs`, `MainWindow`, `IntPtr`, `HostBridge.RunViewerTransferAsync`, `DesktopHost`, `MainWindow.xaml.cs`, `AdminPipeClient`, `Task`, `PinnedTlsClient`, `RemoteDesktopSession`?**
  _High betweenness centrality (0.125) - this node is a cross-community bridge._
- **What connects `ShowWithoutActivation`, `CreateParams`, `ShowWithoutActivation` to the rest of the system?**
  _115 weakly-connected nodes found - possible missing edges._
- **Should `.effectivePosition` be split into smaller, more focused modules?**
  _Cohesion score 0.12615384615384614 - nodes in this community are weakly interconnected._
- **Why does `PinnedTlsClient` connect `PinnedTlsClient` to `HostBridge`, `DeviceIdentity`, `PinnedTlsClient.cs`, `PhoneHostProjection`, `MainWindow`, `HostBridge.RunViewerTransferAsync`, `Task`, `AdminPipeClient`, `RemoteDesktopSession`?**
  _High betweenness centrality (0.088) - this node is a cross-community bridge._
- **Should `DeviceAuth` be split into smaller, more focused modules?**
  _Cohesion score 0.05555555555555555 - nodes in this community are weakly interconnected._
- **Why does `ViewerWindowInput` connect `IntPtr` to `HostBridge`, `MainWindow`, `HostBridge.RunViewerTransferAsync`, `MainWindow.xaml.cs`, `AdminPipeClient`?**
  _High betweenness centrality (0.088) - this node is a cross-community bridge._
- **Should `DllImport` be split into smaller, more focused modules?**
  _Cohesion score 0.06830601092896176 - nodes in this community are weakly interconnected._