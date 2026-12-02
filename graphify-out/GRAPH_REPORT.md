# Graph Report - Private Remote Control - GitHub  (2026-12-02)

## Corpus Check
- cluster-only mode — file stats not available

## Summary
- 2783 nodes · 7926 edges · 127 communities (56 shown, 71 thin omitted)
- Extraction: 95% EXTRACTED · 5% INFERRED · 0% AMBIGUOUS · INFERRED: 423 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- system_io
- desktop.mjs
- DeviceAuth
- DllImport
- HostBridge
- android.content.Intent
- app.js
- DesktopActivity.java
- StopBarWindow
- Native
- FileListAdapter
- UacAlerts.java
- failure
- MainWindow
- AppSettings
- DesktopActivity
- PhoneHostProjection
- makeFiles
- MainActivity
- ScreenView
- Task
- DesktopHost
- IntPtr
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
- PhoneHostSettingsActivity
- admin.mjs
- UacPrompt
- link-drive.mjs
- LibFreeRDP
- IAudioClient
- Remote
- Override
- android.content.Context
- Override
- PhoneControlService
- HostBridge.RunViewerTransferAsync
- .showHud
- AdminPipeClient
- makeUacAlerts
- DesktopPower
- AudioEndpoints
- RdpSession
- Callbacks
- SavedServerEntry
- .loadPage
- DeviceIdentity
- PhoneRelayClient
- DesktopResume
- PhoneMic
- FastScrollBar
- IPolicyConfig
- TaskHost
- DesktopPointer
- PhoneHostFramesTest
- package.json
- session-service-install-paths.ps1
- makeAudit
- SessionService.SelectRelayMode
- IMMDevice
- fixture
- MediaQueue
- Override
- PrivateServer.App.csproj
- TextFocus
- IPropertyStore
- TwoFinger
- TextWatcher
- enable-windows-sign-in.ps1
- fixture.mjs
- IMMDevice
- ConsoleUser
- RelayMode
- qr.js
- .sizeOf

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 138 edges
2. `DesktopActivity` - 124 edges
3. `MediaPlaybackActivity` - 121 edges
4. `failure()` - 97 edges
5. `HostBridge` - 82 edges
6. `SessionService` - 73 edges
7. `LibFreeRDP` - 50 edges
8. `Remote` - 50 edges
9. `makeDesktop()` - 49 edges
10. `ScreenView` - 48 edges

## Surprising Connections (you probably didn't know these)
- `startScheduledServer()` --calls--> `protectPath()`  [EXTRACTED]
  desktop/boot-server.mjs → audit.mjs
- `cleanEvents()` --calls--> `failure()`  [EXTRACTED]
  desktop/desktop.mjs → files.mjs
- `setup()` --calls--> `makeDesktop()`  [EXTRACTED]
  test/desktop-session-host.test.mjs → desktop/desktop.mjs
- `setupServer()` --calls--> `serve()`  [EXTRACTED]
  test/remote-parity.test.mjs → server.mjs
- `startStrictServer()` --calls--> `serve()`  [EXTRACTED]
  test/security.test.mjs → server.mjs

## Import Cycles
- None detected.

## Communities (127 total, 71 thin omitted)

### Community 0 - "system_io"
Cohesion: 0.05
Nodes (14): PrivateServer.App, PrivateServer.Core, PrivateServer.Tests, SetupLauncher, WindowsPointerMath, ViewerAudio, RdpLauncher, AppPreferences (+6 more)

### Community 1 - "desktop.mjs"
Cohesion: 0.05
Nodes (51): makePairingCode(), startScheduledServer(), allowedButtons, allowedKeys, cleanEvents(), CLIPBOARD_IMAGE_MAX_BYTES, CLIPBOARD_TEXT_MAX_BYTES, PNG_SIGNATURE (+43 more)

### Community 2 - "DeviceAuth"
Cohesion: 0.06
Nodes (5): DeviceAuth, Paired, ServerTls, X509ExtendedTrustManager, ServerTlsProbe

### Community 3 - "DllImport"
Cohesion: 0.07
Nodes (7): SessionService, ActiveConsoleSession, BasicJobLimits, JobLimits, Request, SecurityAttributes, StartupInfo

### Community 4 - "HostBridge"
Cohesion: 0.13
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 5 - "android.content.Intent"
Cohesion: 0.08
Nodes (6): TailnetAlerts, ConfirmSign, DecisionReceiver, UacAlerts, ConfirmAnswer, UacPoll

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 7 - "DesktopActivity.java"
Cohesion: 0.05
Nodes (3): Design, Hero, Icon

### Community 9 - "StopBarWindow"
Cohesion: 0.06
Nodes (23): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation (+15 more)

### Community 10 - "Native"
Cohesion: 0.08
Nodes (6): Native, Input, InputValue, KeyboardInput, MouseInput, VisitWindow

### Community 11 - "FileListAdapter"
Cohesion: 0.08
Nodes (6): FileListAdapter, DiffUtil.Callback, FooterHolder, ItemHolder, Listener, FileThumbnails

### Community 13 - "failure"
Cohesion: 0.11
Nodes (47): execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet(), control() (+39 more)

### Community 14 - "MainWindow"
Cohesion: 0.07
Nodes (11): Application, App, AppLaunchOptions, WebView, Window, MainWindow, ClientStore, ClientStoreData (+3 more)

### Community 16 - "DesktopActivity"
Cohesion: 0.07
Nodes (5): DesktopActivity, PointerMode, BOTH, MOUSE, TOUCH

### Community 18 - "makeFiles"
Cohesion: 0.12
Nodes (42): allowedKinds, child(), chunkSize, exists(), inside(), makeFiles(), cacheGet(), cacheSet() (+34 more)

### Community 21 - "Task"
Cohesion: 0.10
Nodes (3): PcmHeader, BlockAlign, Program

### Community 23 - "IntPtr"
Cohesion: 0.09
Nodes (6): ProcessInformation, PointerWindow, ViewerWindowInput, HookProc, DpapiNative, DataBlob

### Community 25 - "SharedPreview.java"
Cohesion: 0.09
Nodes (3): SharedPreview, Entry, Stream

### Community 28 - "PinnedTlsClient"
Cohesion: 0.07
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

### Community 30 - "makePhoneRelay"
Cohesion: 0.12
Nodes (25): boundedSize(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate(), log() (+17 more)

### Community 31 - "RemoteDesktopSession"
Cohesion: 0.10
Nodes (13): DesktopControlEvent, DesktopProtocol, DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor (+5 more)

### Community 33 - "makeAuth"
Cohesion: 0.17
Nodes (31): computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode(), ensureServerIdentity() (+23 more)

### Community 34 - "org.json.JSONObject"
Cohesion: 0.17
Nodes (5): AppError, InvalidInput, ServerResponse, Transfers, Paused

### Community 36 - "JSONObject"
Cohesion: 0.18
Nodes (3): FileListAdapter.Listener, Get, Use

### Community 37 - "PhoneHostService"
Cohesion: 0.17
Nodes (3): PhoneHostService, Capture, Link

### Community 38 - "UacMonitor"
Cohesion: 0.12
Nodes (8): UacMonitor, LivePrompt, PromptEvent, at, id, phase, seq, session

### Community 39 - ".effectivePosition"
Cohesion: 0.11
Nodes (3): SeekBar.OnSeekBarChangeListener, GestureDetector.SimpleOnGestureListener, View.OnTouchListener

### Community 40 - "server.mjs"
Cohesion: 0.12
Nodes (25): watchWindowsSignInPower(), watchUacAlerts(), type(), exec, findFfmpeg(), isFile(), isPhoneRelayPath(), deliverables (+17 more)

### Community 43 - "admin.mjs"
Cohesion: 0.15
Nodes (21): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+13 more)

### Community 44 - "UacPrompt"
Cohesion: 0.16
Nodes (7): UacPrompt, Snapshot, jpeg, program, publisher, window, WindowRect

### Community 45 - "link-drive.mjs"
Cohesion: 0.18
Nodes (21): credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing() (+13 more)

### Community 47 - "IAudioClient"
Cohesion: 0.13
Nodes (5): WasapiLoopback, IAudioCaptureClient, IAudioClient, IMMDevice, MMDeviceEnumeratorCom

### Community 49 - "Override"
Cohesion: 0.10
Nodes (5): FastScrollBar.Callback, RecyclerView.OnScrollListener, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>, android.net.ConnectivityManager.NetworkCallback

### Community 50 - "android.content.Context"
Cohesion: 0.20
Nodes (3): DesktopKeys, PhoneHostTrust, AnswerReceiver

### Community 51 - "Override"
Cohesion: 0.13
Nodes (3): Keyboard, BaseInputConnection, ConnectivityManager.NetworkCallback

### Community 53 - "HostBridge.RunViewerTransferAsync"
Cohesion: 0.13
Nodes (10): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, DownloadCheckpoint, Id, Version (+2 more)

### Community 56 - "AdminPipeClient"
Cohesion: 0.16
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 57 - "makeUacAlerts"
Cohesion: 0.20
Nodes (18): eligiblePhone(), isPromptId(), makeUacAlerts(), answer(), auditViewer(), changed(), control(), image() (+10 more)

### Community 59 - "DesktopPower"
Cohesion: 0.21
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.20
Nodes (6): AudioEndpoints, IMMDeviceCollection, MMDeviceEnumeratorCom, PolicyConfigCom, PropertyKey, PropVariant

### Community 64 - "SavedServerEntry"
Cohesion: 0.12
Nodes (17): SavedServerEntry, CertificateKey, DeviceId, Favorite, Host, Id, InputMode, LastConnectedAt (+9 more)

### Community 68 - "DeviceIdentity"
Cohesion: 0.15
Nodes (7): DeviceIdentity, FingerprintHex, IsExportable, KeyName, PublicKeyPem, PublicKeySpkiDer, ShortFingerprint

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 71 - "PhoneMic"
Cohesion: 0.24
Nodes (4): PhoneMic, WaveFormat, WaveHeader, WaveOutCaps

### Community 72 - "FastScrollBar"
Cohesion: 0.26
Nodes (3): FastScrollBar, RecyclerView.OnScrollListener, Callback

### Community 74 - "TaskHost"
Cohesion: 0.22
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

### Community 84 - "fixture"
Cohesion: 0.54
Nodes (8): fixture(), call(), decide(), frame(), open(), register(), request(), stop()

### Community 87 - "PrivateServer.App.csproj"
Cohesion: 0.48
Nodes (4): Microsoft.Web.WebView2 (1.0.3124.44), NAudio.WinMM ([2.2.1]), net10.0-windows, Microsoft.NET.Sdk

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

## Knowledge Gaps
- **93 isolated node(s):** `DefaultQuality`, `Language`, `Role`, `Theme`, `Preferences` (+88 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 501 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **71 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `ViewerWindowInput` connect `IntPtr` to `system_io`, `HostBridge`, `UacAlerts.java`, `MainWindow`, `AdminPipeClient`?**
  _High betweenness centrality (0.121) - this node is a cross-community bridge._
- **What connects `DefaultQuality`, `Language`, `Role` to the rest of the system?**
  _93 weakly-connected nodes found - possible missing edges._
- **Should `system_io` be split into smaller, more focused modules?**
  _Cohesion score 0.05106382978723404 - nodes in this community are weakly interconnected._
- **Why does `HostBridge` connect `HostBridge` to `system_io`, `DeviceIdentity`, `ViewerClipboard`, `Native`, `UacAlerts.java`, `MainWindow`, `HostBridge.RunViewerTransferAsync`, `Task`, `IntPtr`, `AdminPipeClient`, `PinnedTlsClient`, `RemoteDesktopSession`?**
  _High betweenness centrality (0.109) - this node is a cross-community bridge._
- **Should `desktop.mjs` be split into smaller, more focused modules?**
  _Cohesion score 0.05286006128702758 - nodes in this community are weakly interconnected._
- **Why does `PinnedTlsClient` connect `PinnedTlsClient` to `system_io`, `HostBridge`, `DeviceIdentity`, `MainWindow`, `HostBridge.RunViewerTransferAsync`, `Task`, `AdminPipeClient`, `DeviceAuth.java`, `RemoteDesktopSession`?**
  _High betweenness centrality (0.083) - this node is a cross-community bridge._
- **Should `DeviceAuth` be split into smaller, more focused modules?**
  _Cohesion score 0.05980861244019139 - nodes in this community are weakly interconnected._