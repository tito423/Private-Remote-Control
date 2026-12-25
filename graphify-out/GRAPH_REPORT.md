# Graph Report - prc  (2026-12-25)

## Corpus Check
- 158 files · ~195,763 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 29 file(s) not represented in the graph (top: .xml 13, .cmd 4, (none) 3)

## Summary
- 3276 nodes · 9653 edges · 159 communities (62 shown, 97 thin omitted)
- Extraction: 94% EXTRACTED · 6% INFERRED · 0% AMBIGUOUS · INFERRED: 599 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `ab8ef613`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- system_io
- DeviceAuth
- SessionService
- HostBridge
- android.content.Intent
- app.js
- Indicator
- StopBarWindow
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
- DesktopHost
- DllImport
- AppLockActivity
- SharedPreview.java
- .filePage
- PinnedTlsClient
- PointerProbe
- makePhoneRelay
- ViewerTransfer
- MediaPlaybackService
- makeAuth
- Transfers
- JSONObject
- PhoneHostService
- UacMonitor
- TransferProbe
- server.mjs
- ViewerClipboard
- PinnedTlsClient.cs
- desktop.mjs
- IntPtr
- link-drive.mjs
- LibFreeRDP
- WasapiLoopback.StreamToStdout
- Remote
- GestureProbe
- Override
- PipeStream
- ReconnectProbe
- DesktopActivity
- .connect
- AdminPipeClient
- makeUacAlerts
- AppLockProbe
- DesktopPower
- AudioEndpoints
- LocalizedActivity
- Callbacks
- SavedServerEntry
- Override
- UacAlertProbe
- DeviceIdentity
- Override
- DesktopResume
- org.json.JSONObject
- TaskHost
- DesktopPointer
- package.json
- UacAlerts
- session-service-install-paths.ps1
- makeAudit
- .effectivePosition
- TailnetAlerts
- DesktopActivity.java
- PhoneMic
- system_runtime_interopservices
- PrivateServer.App.csproj
- android.graphics.Bitmap
- android.content.Context
- TwoFinger
- MainActivity
- PhoneRelayClient
- enable-windows-sign-in.ps1
- fixture.mjs
- FastScrollBar
- DpapiNative
- RdpSession
- qr.js
- PatternView
- FileThumbnails
- Mode
- android.view.View
- StartupManager.QueryStatus
- java.security.cert.X509Certificate
- PointerMode
- android.content.BroadcastReceiver
- WindowsPointerMath
- IPolicyConfig
- MediaPlaybackActivity
- Request
- PhoneHostSettingsActivity
- PhoneHostFramesTest.java
- Window
- android.net.Uri
- AppError
- FileListAdapter.java
- measure-desktop-pointer.mjs
- RemoteDesktopSession
- IAudioClient
- fixture
- MediaQueue
- makeMedia
- .backgroundWarning
- ServerTlsProbe
- Design
- IMMDevice
- ServerTls
- .askFingerprint
- TextWatcher
- FileTransferClient.ListLocalDirectory

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 160 edges
2. `DesktopActivity` - 134 edges
3. `MediaPlaybackActivity` - 121 edges
4. `failure()` - 97 edges
5. `HostBridge` - 82 edges
6. `SessionService` - 74 edges
7. `Transfers` - 54 edges
8. `ScreenView` - 51 edges
9. `Remote` - 51 edges
10. `LibFreeRDP` - 50 edges

## Surprising Connections (you probably didn't know these)
- `StopBarWindow` --references--> `StopBarFold`  [EXTRACTED]
  windows-app/PrivateServer.App/StopBarWindow.xaml.cs → desktop/StopBarFold.cs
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

## Communities (159 total, 97 thin omitted)

### Community 3 - "SessionService"
Cohesion: 0.07
Nodes (14): SessionService, ActiveConsoleSession, ConsoleUser, None, Other, Owner, Unknown, RelayMode (+6 more)

### Community 4 - "HostBridge"
Cohesion: 0.12
Nodes (4): Identity, HostBridge, CanCaptureViewerKeys, Ui

### Community 6 - "app.js"
Cohesion: 0.12
Nodes (56): adaptViewerQuality(), addViewerChat(), applyThemeAndLang(), clearRemoteViewer(), decideActiveApproval(), esc(), fmtBytes(), fmtCode() (+48 more)

### Community 7 - "Indicator"
Cohesion: 0.08
Nodes (11): ChatBanner, ShowWithoutActivation, Indicator, CreateParams, ShowWithoutActivation, PrivacyCurtain, CreateParams, ShowWithoutActivation (+3 more)

### Community 10 - "Native"
Cohesion: 0.10
Nodes (6): Native, Input, InputValue, KeyboardInput, MouseInput, VisitWindow

### Community 11 - "FileListAdapter"
Cohesion: 0.10
Nodes (3): FileListAdapter, DiffUtil.Callback, Listener

### Community 13 - "failure"
Cohesion: 0.14
Nodes (38): execute, makeDesktop(), audioStream(), authorize(), available(), clipboardGet(), clipboardSet(), control() (+30 more)

### Community 14 - "MainWindow"
Cohesion: 0.07
Nodes (11): Application, App, AppLaunchOptions, WebView, Window, MainWindow, ClientStore, ClientStoreData (+3 more)

### Community 15 - "AppSettings"
Cohesion: 0.08
Nodes (3): AppSettings, Laptop, Use

### Community 17 - "admin.mjs"
Cohesion: 0.18
Nodes (18): constantEqual(), execute, json(), queryTailscaleStatus(), readJson(), sha256File(), startAdminChannel(), getApkReleaseInfo() (+10 more)

### Community 18 - "makeFiles"
Cohesion: 0.15
Nodes (37): child(), exists(), inside(), makeFiles(), cacheGet(), cacheSet(), collectTrashDir(), deleteTrashEntry() (+29 more)

### Community 19 - "AppLock"
Cohesion: 0.16
Nodes (4): AppLock, Secret, PASSWORD, PATTERN

### Community 21 - "Task"
Cohesion: 0.09
Nodes (6): DesktopControlEvent, DesktopProtocol, PcmHeader, BlockAlign, RdpLauncher, Program

### Community 23 - "DllImport"
Cohesion: 0.10
Nodes (5): ProcessInformation, StartupInfo, PointerWindow, ViewerWindowInput, HookProc

### Community 25 - "SharedPreview.java"
Cohesion: 0.10
Nodes (3): SharedPreview, Entry, Stream

### Community 28 - "PinnedTlsClient"
Cohesion: 0.08
Nodes (9): PairingResult, PinnedTlsClient, BaseUri, DeviceId, ExpectedHost, OriginHeader, PinnedCertificateKey, PinnedServerFingerprint (+1 more)

### Community 29 - "PointerProbe"
Cohesion: 0.08
Nodes (3): PhoneControlService, RdpProbe, PointerProbe

### Community 30 - "makePhoneRelay"
Cohesion: 0.15
Nodes (24): boundedSize(), makePhoneRelay(), approve(), changed(), close(), endViewer(), invalidate(), log() (+16 more)

### Community 31 - "ViewerTransfer"
Cohesion: 0.15
Nodes (6): ViewerTransfer, Download, Id, Progress, ClientTransferProgress, FileTransferClient

### Community 33 - "makeAuth"
Cohesion: 0.14
Nodes (34): computePairingFingerprint(), equalHex64(), formatShortFingerprint(), hashHex(), makeAuth(), authenticateRequest(), createAdminPairingCode(), ensureServerIdentity() (+26 more)

### Community 37 - "PhoneHostService"
Cohesion: 0.14
Nodes (4): PhoneHostService, Capture, Link, PhoneHostProjection.Listener

### Community 38 - "UacMonitor"
Cohesion: 0.09
Nodes (11): StopBarFold, Open, UacMonitor, LivePrompt, PromptEvent, at, id, phase (+3 more)

### Community 39 - "TransferProbe"
Cohesion: 0.09
Nodes (6): TransferProbe, Check, Condition, PretendLaptop, Bytes, Request

### Community 40 - "server.mjs"
Cohesion: 0.13
Nodes (23): watchWindowsSignInPower(), watchUacAlerts(), textLimit, type(), isPhoneRelayPath(), deliverables, directory, disposition() (+15 more)

### Community 42 - "PinnedTlsClient.cs"
Cohesion: 0.09
Nodes (11): PrivateServer.Core, PrivateServer.Tests, ViewerAudio, DownloadCheckpoint, Id, Version, AppPreferences, DefaultQuality (+3 more)

### Community 43 - "desktop.mjs"
Cohesion: 0.06
Nodes (44): execute, SECRET_PATTERNS, SENSITIVE_KEYS, startScheduledServer(), allowedButtons, allowedKeys, cleanEvents(), CLIPBOARD_IMAGE_MAX_BYTES (+36 more)

### Community 44 - "IntPtr"
Cohesion: 0.12
Nodes (9): UacPrompt, LastInput, Snapshot, jpeg, program, publisher, window, WindowRect (+1 more)

### Community 45 - "link-drive.mjs"
Cohesion: 0.17
Nodes (21): credentialsFile(), driveSession(), googleError(), makeDrive(), apiCall(), auth(), createSession(), existing() (+13 more)

### Community 47 - "WasapiLoopback.StreamToStdout"
Cohesion: 0.21
Nodes (5): WasapiLoopback, IAudioCaptureClient, IMMDevice, IMMDeviceEnumerator, MMDeviceEnumeratorCom

### Community 51 - "Override"
Cohesion: 0.10
Nodes (3): Keyboard, BaseInputConnection, RdpSession.Display

### Community 52 - "PipeStream"
Cohesion: 0.12
Nodes (6): PipeStream, CanRead, CanSeek, CanWrite, Length, Position

### Community 53 - "ReconnectProbe"
Cohesion: 0.16
Nodes (3): ReconnectProbe, Check, FrozenLaptop

### Community 56 - "AdminPipeClient"
Cohesion: 0.18
Nodes (5): AdminChannelMeta, AdminPipeClient, ActiveChannelFile, IsConnected, AdminSseEvent

### Community 57 - "makeUacAlerts"
Cohesion: 0.13
Nodes (29): attachHelper(), openLockScreen(), answerUacPrompt(), captureLockTransition(), connectSessionHost(), desktopPackets(), makeReader(), readFrames() (+21 more)

### Community 59 - "DesktopPower"
Cohesion: 0.28
Nodes (5): DesktopPower, ReasonContext, RequestType, ExecutionRequired, SystemRequired

### Community 60 - "AudioEndpoints"
Cohesion: 0.18
Nodes (5): AudioEndpoints, IMMDeviceCollection, IMMDeviceEnumerator, MMDeviceEnumeratorCom, PolicyConfigCom

### Community 64 - "SavedServerEntry"
Cohesion: 0.12
Nodes (17): SavedServerEntry, CertificateKey, DeviceId, Favorite, Host, Id, InputMode, LastConnectedAt (+9 more)

### Community 65 - "Override"
Cohesion: 0.08
Nodes (6): Section, GridLayoutManager.SpanSizeLookup, FastScrollBar.Callback, RecyclerView.OnScrollListener, GestureDetector.SimpleOnGestureListener, ArrayAdapter<String>

### Community 68 - "DeviceIdentity"
Cohesion: 0.13
Nodes (7): DeviceIdentity, FingerprintHex, IsExportable, KeyName, PublicKeyPem, PublicKeySpkiDer, ShortFingerprint

### Community 70 - "DesktopResume"
Cohesion: 0.30
Nodes (3): DesktopResume, digest(), eventPacket()

### Community 74 - "TaskHost"
Cohesion: 0.28
Nodes (6): BasicJobLimits, JobLimits, TaskHost, IO_COUNTERS, JOBOBJECT_BASIC_LIMIT_INFORMATION, JOBOBJECT_EXTENDED_LIMIT_INFORMATION

### Community 77 - "package.json"
Cohesion: 0.18
Nodes (10): engines, node, license, name, private, scripts, start, test (+2 more)

### Community 78 - "UacAlerts"
Cohesion: 0.08
Nodes (9): ConnectivityManager.NetworkCallback, UacAlerts, Stage, BUTTONS, LOCKED, OPEN_ONLY, PICTURE, UacPoll (+1 more)

### Community 79 - "session-service-install-paths.ps1"
Cohesion: 0.40
Nodes (5): Assert-InstalledService(), Assert-SessionDirectory(), Initialize-SessionDirectory(), Invoke-SessionServiceControl(), Set-SessionServiceLabel()

### Community 80 - "makeAudit"
Cohesion: 0.39
Nodes (8): makeAudit(), emit(), finishTransfer(), log(), startTransfer(), transfersSnapshot(), updateTransfer(), scrubValue()

### Community 81 - ".effectivePosition"
Cohesion: 0.12
Nodes (3): SeekBar.OnSeekBarChangeListener, GestureDetector.SimpleOnGestureListener, View.OnTouchListener

### Community 85 - "PhoneMic"
Cohesion: 0.25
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

### Community 95 - "FastScrollBar"
Cohesion: 0.26
Nodes (3): FastScrollBar, RecyclerView.OnScrollListener, Callback

### Community 98 - "qr.js"
Cohesion: 0.80
Nodes (4): encodeQr(), gfMul(), rsGenerator(), rsRemainder()

### Community 127 - "Mode"
Cohesion: 0.33
Nodes (6): Mode, CONFIRM, NEW_FINGERPRINT, NEW_PASSWORD, NEW_PATTERN, UNLOCK

### Community 131 - "PointerMode"
Cohesion: 0.40
Nodes (4): PointerMode, BOTH, MOUSE, TOUCH

### Community 132 - "android.content.BroadcastReceiver"
Cohesion: 0.25
Nodes (3): PhoneHostTrust, AnswerReceiver, RestartReceiver

### Community 139 - "Window"
Cohesion: 0.20
Nodes (11): FoldedLine, InfoPanel, RootBorder, StatusDot, SubtitleText, TitleText, Window, Border (+3 more)

### Community 141 - "AppError"
Cohesion: 0.29
Nodes (3): AppError, InvalidInput, ServerResponse

### Community 143 - "measure-desktop-pointer.mjs"
Cohesion: 0.20
Nodes (9): adb(), csc, display, events, host, native(), run, target (+1 more)

### Community 144 - "RemoteDesktopSession"
Cohesion: 0.10
Nodes (11): DesktopFrameEvent, RemoteDesktopSession, CanWriteClipboard, ClipboardEnabled, ConnectionToken, Monitor, OwnerViewOnly, Quality (+3 more)

### Community 146 - "fixture"
Cohesion: 0.24
Nodes (9): fixture(), call(), decide(), frame(), open(), register(), request(), stop() (+1 more)

### Community 148 - "makeMedia"
Cohesion: 0.52
Nodes (7): makeMedia(), binary(), ready(), runThumbFfmpeg(), streamTranscode(), thumbnail(), withThumbSlot()

### Community 153 - "IMMDevice"
Cohesion: 0.33
Nodes (4): IMMDevice, IPropertyStore, PropertyKey, PropVariant

## Knowledge Gaps
- **115 isolated node(s):** `TOUCH`, `MOUSE`, `BOTH`, `UNDECIDED`, `PINCH` (+110 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 537 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **97 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `ViewerWindowInput` connect `DllImport` to `DeviceIdentity`, `HostBridge`, `IntPtr`, `MainWindow`, `system_runtime_interopservices`, `ViewerTransfer`?**
  _High betweenness centrality (0.105) - this node is a cross-community bridge._
- **What connects `TOUCH`, `MOUSE`, `BOTH` to the rest of the system?**
  _115 weakly-connected nodes found - possible missing edges._
- **Should `system_io` be split into smaller, more focused modules?**
  _Cohesion score 0.13763440860215054 - nodes in this community are weakly interconnected._
- **Why does `HostBridge` connect `HostBridge` to `DeviceIdentity`, `ViewerClipboard`, `PinnedTlsClient.cs`, `MainWindow`, `RemoteDesktopSession`, `DllImport`, `Task`, `DesktopHost`, `system_runtime_interopservices`, `AdminPipeClient`, `PinnedTlsClient`, `ViewerTransfer`?**
  _High betweenness centrality (0.098) - this node is a cross-community bridge._
- **Should `SessionService` be split into smaller, more focused modules?**
  _Cohesion score 0.07103825136612021 - nodes in this community are weakly interconnected._
- **Why does `PinnedTlsClient` connect `PinnedTlsClient` to `HostBridge`, `DeviceIdentity`, `PhoneControlService.java`, `PinnedTlsClient.cs`, `MainWindow`, `RemoteDesktopSession`, `Task`, `AdminPipeClient`, `ViewerTransfer`?**
  _High betweenness centrality (0.076) - this node is a cross-community bridge._
- **Should `HostBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.12400793650793651 - nodes in this community are weakly interconnected._